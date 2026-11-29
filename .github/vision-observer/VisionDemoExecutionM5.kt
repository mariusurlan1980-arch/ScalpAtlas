package com.scalpatlas.app

/** Isolated one-shot DEMO execution contract. Never authorize a candidate,
 * a timer alone, or a signal from a previous session. A submitted gesture is
 * not proof of an order. Keep locked until matching verified open + close.
 */
internal class VisionDemoExecutionM5 {
  enum class Side { BUY, SELL }
  enum class State { DISARMED, READY, AWAIT_OPEN, AWAIT_CLOSE, UNCERTAIN }
  data class Signal internal constructor(val pair:String,val candleId:String,
    val captured:Long,val side:Side)
  data class Preflight(val pkg:String,val pair:String,val at:Long,val demo:Boolean,
    val realVisible:Boolean,val m5:Boolean,val payout:Int,val stakeCents:Long,
    val expirySeconds:Int,val explicitlyZeroOpen:Boolean,val chartClear:Boolean)
  data class Receipt(val pkg:String,val pair:String,val orderId:String,
    val side:Side,val stakeCents:Long,val openedAt:Long,val closedAt:Long?,
    val demo:Boolean,val verifiedTwice:Boolean)
  private data class Attempt(val signal:Signal,val pkg:String,val sentAt:Long,val orderId:String?=null,val openedAt:Long?=null)
  private var attempt:Attempt?=null
  private val consumed=mutableSetOf<Pair<String,String>>()
  var state=State.DISARMED
    private set
  @Synchronized fun arm(calibrationValidated:Boolean,explicitDemoOptIn:Boolean):Boolean {
    if(state!=State.DISARMED || attempt!=null || !calibrationValidated || !explicitDemoOptIn)return false
    state=State.READY;return true
  }
  @Synchronized fun stop(){
    state=if(attempt==null)State.DISARMED else State.UNCERTAIN
  }
  @Synchronized fun execute(signal:Signal,now:Long,preflight:Preflight,
    send:(Side,String)->String):String {
    if(state!=State.READY)return "BLOCAT: EXECUTOR NEARMAT / ORDIN NECONFIRMAT"
    if(now-signal.captured !in 0L..2000L || now-preflight.at !in 0L..1000L ||
      !preflight.demo || preflight.realVisible || !preflight.m5 || !preflight.chartClear ||
      !preflight.explicitlyZeroOpen || preflight.pkg.isBlank() || preflight.pair!=signal.pair ||
      signal.pair.isBlank() || signal.candleId.isBlank() || preflight.payout!=92 ||
      preflight.stakeCents!=109L || preflight.expirySeconds!=300)
      return "BLOCAT: PRECHECK QT DEMO"
    if(!consumed.add(signal.pair to signal.candleId))return "BLOCAT: SEMNAL DEJA CONSUMAT"
    // Lock before invoking the platform adapter, even if it throws.
    attempt=Attempt(signal,preflight.pkg,now);state=State.AWAIT_OPEN
    val result=try{send(signal.side,signal.pair)}catch(_:Throwable){"GEST NECONFIRMAT"}
    if(result.startsWith("PRECHECK_NO_GESTURE:")){
      attempt=null;state=State.READY
    }else if(!result.startsWith("GEST QT DEMO "+signal.side.name+" TRANSMIS")){
      state=State.UNCERTAIN
    }
    return result
  }
  @Synchronized fun open(receipt:Receipt):Boolean {
    val a=attempt ?: return false
    if(state!=State.AWAIT_OPEN || !matches(a,receipt) || receipt.closedAt!=null ||
      receipt.orderId.isBlank() || receipt.openedAt-a.sentAt !in 0L..15000L)return false
    attempt=a.copy(orderId=receipt.orderId,openedAt=receipt.openedAt);state=State.AWAIT_CLOSE
    return true
  }
  @Synchronized fun close(receipt:Receipt):Boolean {
    val a=attempt ?: return false
    val closed=receipt.closedAt ?: return false
    val opened=a.openedAt ?: return false
    if(state!=State.AWAIT_CLOSE || !matches(a,receipt) || receipt.orderId!=a.orderId ||
      receipt.openedAt!=opened || closed-opened !in 300000L..330000L)return false
    attempt=null;state=State.READY;return true
  }
  @Synchronized fun checkTimeout(now:Long){
    val a=attempt ?: return
    if((state==State.AWAIT_OPEN && now-a.sentAt>15000L) ||
      (state==State.AWAIT_CLOSE && now-(a.openedAt ?: a.sentAt)>330000L))state=State.UNCERTAIN
  }
  private fun matches(a:Attempt,r:Receipt)=r.demo && r.verifiedTwice && r.pkg==a.pkg &&
    r.pair==a.signal.pair && r.side==a.signal.side && r.stakeCents==109L
}
