package com.scalpatlas.app

/** Pure analysis only; prices must share a common scale. */
object BreakoutMotor {
    data class Candle(val open: Double, val high: Double, val low: Double, val close: Double)
    data class Zone(val lower: Double, val upper: Double)
    data class Signal(val side: String, val zone: Zone)
    fun detect(bars: List<Candle>): Signal? {
        if (bars.size < 13 || bars.any { b -> listOf(b.open,b.high,b.low,b.close).any { !it.isFinite() } ||
            b.high < maxOf(b.open,b.close) || b.low > minOf(b.open,b.close) }) return null
        val history = bars.dropLast(1).takeLast(24)
        val current = bars.last()
        val previous = history.last()
        val inspection = history.takeLast(3)
        val scale = history.map { it.high-it.low }.sorted()[history.size/2]
        if (scale <= 0.0) return null
        val tolerance = scale * 0.25
        val highs = (1 until history.lastIndex).filter { i -> history[i].high >= history[i-1].high && history[i].high > history[i+1].high }.map { history[it].high }
        val lows = (1 until history.lastIndex).filter { i -> history[i].low <= history[i-1].low && history[i].low < history[i+1].low }.map { history[it].low }
        if (highs.size < 2 || lows.size < 2) return null
        val resistance = highs.maxOrNull() ?: return null
        val support = lows.minOrNull() ?: return null
        val r = Zone(resistance-tolerance,resistance+tolerance)
        val s = Zone(support-tolerance,support+tolerance)
        if (highs.count { kotlin.math.abs(it-resistance)<=tolerance } >= 2 &&
            lows.last()>lows[lows.lastIndex-1] && previous.close<=r.upper &&
            inspection.count { it.high>=r.lower && it.close<=r.upper } >= 2 && current.open<=r.upper && current.close>r.upper)
            return Signal("BUY",r)
        if (lows.count { kotlin.math.abs(it-support)<=tolerance } >= 2 &&
            highs.last()<highs[highs.lastIndex-1] && previous.close>=s.lower &&
            inspection.count { it.low<=s.upper && it.close>=s.lower } >= 2 && current.open>=s.lower && current.close<s.lower)
            return Signal("SELL",s)
        return null
    }
    fun belowUsdTarget(verifiedUsdBalance: Double?): Boolean =
        verifiedUsdBalance != null && verifiedUsdBalance.isFinite() &&
        verifiedUsdBalance >= 0.0 && verifiedUsdBalance < 2000.0
}
