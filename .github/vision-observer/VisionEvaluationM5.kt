package com.scalpatlas.app

/** Virtual evaluation only. No access to broker UI or real orders.
 * Quotes must be verified for the same pair and expressed at the same decimal scale.
 * No stale/nearest quote substitution: unknown expiry quotes remain unknown.
 */
internal class VisionEvaluationM5 {
  enum class Outcome { WIN, LOSS, DRAW, UNKNOWN }
  data class Quote(val pair:String,val at:Long,val ticks:Long,val scale:Int,val demo:Boolean,val verified:Boolean)
  data class Entry(val pair:String,val candleId:String,val at:Long,val expiry:Long,
    val color:VisionObserverM5.Color,val ticks:Long,val scale:Int)
  data class Record(val entry:Entry,val outcome:Outcome,val close:Long?)
  data class Stats(val total:Int,val wins:Int,val losses:Int,val draws:Int,val unknown:Int,val pending:Int)
  private val seen=mutableSetOf<Pair<String,String>>()
  private val records=mutableListOf<Record>()
  private var pending:Entry?=null
  fun active():Entry?=pending
  fun records():List<Record> = records.toList()
  fun enter(frame:VisionObserverM5.Frame, signal:VisionObserverM5.Observation, quote:Quote):Boolean {
    if(pending!=null || !frame.demo || !frame.m5 || !frame.previousClosed || !frame.liveForming ||
      frame.payout!=92 || frame.previous.color!=signal.color || frame.live.color!=signal.color ||
      !signal.retracement.isFinite() || !signal.recovery.isFinite() || signal.retracement<.40 || signal.recovery<.30 ||
      !quote.demo || !quote.verified || quote.pair!=frame.pair || quote.at!=frame.at || quote.ticks<=0 ||
      quote.scale !in 0..9 || frame.at<0 || frame.at>Long.MAX_VALUE-300_000L)return false
    if(!seen.add(frame.pair to frame.candleId))return false
    pending=Entry(frame.pair,frame.candleId,frame.at,frame.at+300_000L,signal.color,quote.ticks,quote.scale)
    return true
  }
  fun settle(quote:Quote):Record? {
    val e=pending ?: return null
    if(quote.at!=e.expiry || quote.pair!=e.pair || !quote.demo || !quote.verified ||
      quote.scale!=e.scale || quote.ticks<=0)return null
    val outcome=when {
      quote.ticks==e.ticks -> Outcome.DRAW
      (quote.ticks>e.ticks)==(e.color==VisionObserverM5.Color.GREEN) -> Outcome.WIN
      else -> Outcome.LOSS
    }
    return finish(e,outcome,quote.ticks)
  }
  fun expire(now:Long):Record? {
    val e=pending ?: return null
    return if(now>e.expiry+2_000L)finish(e,Outcome.UNKNOWN,null) else null
  }
  private fun finish(e:Entry,outcome:Outcome,close:Long?):Record {
    val r=Record(e,outcome,close);records.add(r);pending=null;return r
  }
  fun stats()=Stats(records.size+if(pending!=null)1 else 0,
    records.count{it.outcome==Outcome.WIN},records.count{it.outcome==Outcome.LOSS},
    records.count{it.outcome==Outcome.DRAW},records.count{it.outcome==Outcome.UNKNOWN},
    if(pending!=null)1 else 0)
}
