package com.scalpatlas.app

/** Nucleu nativ de observare. Nu efectuează ordine sau gesturi. */
class ScaritaMotor {
    enum class Trend { ASC, DESC, NONE }
    enum class Action { WAIT, ROTATE, OBSERVE_SIGNAL }
    data class Candle(val start: Long, val open: Double, val close: Double, val closed: Boolean)
    data class Frame(val now: Long, val pair: String, val payout: Double?, val trend: Trend,
                     val bars: List<Candle>, val typicalBody: Double, val intervalMs: Long)
    data class Decision(val action: Action, val reason: String, val side: String? = null,
                        val candleStart: Long? = null, val remainingMs: Long? = null)
    companion object {
        const val SCAN_MS = 10_000L
        const val WATCH_MS = 300_000L
        /** Optical-only candidate. Slot indices are ordinal, not broker timestamps. */
        fun detectOptical(trend: Trend, bodies: List<Double>, typicalBody: Double, payout: Int?): Decision {
            if (payout != 92) return Decision(Action.WAIT, "PAYOUT_NOT_92")
            if (bodies.size != 3 || bodies.any { !it.isFinite() })
                return Decision(Action.WAIT, "UNREADABLE")
            val bars = bodies.mapIndexed { i, body -> Candle(i.toLong(), 0.0, body, i < 2) }
            return detect(Frame(0L, "OPTICAL", payout.toDouble(), trend, bars, typicalBody, 1L))
                .copy(candleStart = null)
        }
        fun detect(f: Frame): Decision {
            fun wait(reason: String) = Decision(Action.WAIT, reason)
            if (f.trend == Trend.NONE) return wait("NO_STAIRCASE")
            if (f.bars.size < 3 || !f.typicalBody.isFinite() || f.typicalBody <= 0 || f.intervalMs <= 0) return wait("UNREADABLE")
            val b = f.bars.takeLast(3)
            if (b.withIndex().any { (i,c) -> !c.open.isFinite() || !c.close.isFinite() || c.closed != (i < 2) ||
                        (i > 0 && (c.start <= b[i-1].start || c.start-b[i-1].start != f.intervalMs)) }) return wait("UNREADABLE")
            val d = if (f.trend == Trend.ASC) 1 else -1
            val (pullback,c1,c2) = b.map { d*(it.close-it.open) }
            if (pullback >= 0 || c1 <= 0 || c2 <= 0) return wait("WAIT_SECOND")
            if (c1 > f.typicalBody || c2 > f.typicalBody) return wait("BODY_TOO_LONG")
            return Decision(Action.OBSERVE_SIGNAL,"SECOND_CANDLE",if(d==1) "BUY" else "SELL",b[2].start)
        }
    }
    private var pair: String? = null
    private var interval: Long? = null
    private var started = 0L
    private var watchSince: Long? = null
    private var rotateRequested = false
    private var lastNow = Long.MIN_VALUE
    private val seen = mutableMapOf<Pair<String,Long>,Long>()
    @Synchronized fun evaluate(f: Frame): Decision {
        fun wait(reason: String, remaining: Long? = null) = Decision(Action.WAIT,reason,remainingMs=remaining)
        if (f.now < 0 || f.now < lastNow || f.pair.isBlank()) return wait("INVALID_FRAME")
        lastNow=f.now
        if (pair != f.pair || interval != f.intervalMs) {
            pair=f.pair;interval=f.intervalMs;started=f.now;watchSince=null;rotateRequested=false
        }
        if (rotateRequested) return wait("WAIT_PAIR_CHANGE")
        fun rotate(reason: String): Decision { rotateRequested=true;return Decision(Action.ROTATE,reason) }
        if (f.payout != 92.0) return rotate("PAYOUT_NOT_92")
        val watch = watchSince
        if (watch != null && f.now-watch >= WATCH_MS) return rotate("WATCH_EXPIRED")
        if (watch == null && f.now-started >= SCAN_MS) return rotate("NO_POTENTIAL_10S")
        if (watch == null && f.trend != Trend.NONE) watchSince=f.now
        val active = watchSince ?: return wait("SCAN",SCAN_MS-(f.now-started))
        val result=detect(f)
        val start=result.candleStart ?: return wait(result.reason,WATCH_MS-(f.now-active))
        val key=f.pair to f.intervalMs
        if (seen[key]?.let { start <= it } == true) return wait("ALREADY_OBSERVED")
        seen[key]=start
        return result
    }
}
