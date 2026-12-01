package com.scalpatlas.app

/** Only releases a known single Demo attempt using independently observed
 * debit, two open readings and two settled readings on the same chart. */
internal class VisionCycle640(private val pair:String,private val before:Long,private val sent:Long,private val stake:Long=109L){
  init { require(stake>0L && stake<=before && stake<=Long.MAX_VALUE/92L) }
  private val profitFloor=stake*92L/100L
  private val profitCeil=(stake*92L+99L)/100L
  data class Sample(val pair:String,val at:Long,val count:Int,val balance:Long)
  enum class State { WAIT_OPEN, ACTIVE, WAIT_CLOSE, CLOSED, UNKNOWN }
  var state=State.WAIT_OPEN;private set
  private var firstOpen:Long?=null
  private var opened:Long?=null
  private var firstClose:Long?=null
  private var closeBalance:Long?=null
  private var last=-1L
  // Clock expiry is fail-closed even when no readable broker frames arrive.
  fun tick(now:Long):State{
    if(state==State.CLOSED || state==State.UNKNOWN)return state
    val openAt=opened
    if((openAt==null && now-sent>45_000L) ||
      (openAt!=null && now-openAt>345_000L))state=State.UNKNOWN
    return state
  }
  fun sample(s:Sample):State{
    if(state==State.CLOSED || state==State.UNKNOWN)return state
    if(s.at<=last || s.at<sent)return state
    last=s.at
    if(s.pair!=pair || s.count !in 0..1){state=State.UNKNOWN;return state}
    if(opened==null){
      if(s.at-sent>45000){state=State.UNKNOWN;return state}
      if(s.count==1 && s.balance==before-stake){
        val first=firstOpen
        if(first==null)firstOpen=s.at
        else if(s.at-first>=1000){opened=first;state=State.ACTIVE}
      }else firstOpen=null
      return state
    }
    if(s.count==1){
      firstClose=null;closeBalance=null
      state=State.ACTIVE
      if(s.balance!=before-stake || s.at-opened!!>345_000L)state=State.UNKNOWN
      return state
    }
    // A briefly unreadable open badge must not be treated as a closed order.
    if(s.at-opened!!<300_000L){firstClose=null;closeBalance=null;state=State.ACTIVE;return state}
    if(s.at-opened!!>345_000L || s.balance !in setOf(before-stake,before,before+profitFloor,before+profitCeil)){
      state=State.UNKNOWN;return state
    }
    val previous=firstClose
    if(previous==null || closeBalance!=s.balance){firstClose=s.at;closeBalance=s.balance;state=State.WAIT_CLOSE}
    else if(s.at-previous>=2000)state=State.CLOSED
    return state
  }
}

/** Legacy records contain only a Boolean. The private preferences file's
 * last-write time can corroborate age, but must be plausible within this boot.
 * A missing or ambiguous timestamp must not shorten protection. */
internal fun legacyAttempt652(now:Long,wallNow:Long,modified:Long):Long?{
  if(modified<=0L || wallNow<modified)return null
  val age=wallNow-modified
  if(age<360_000L || age>=now)return null
  return now-age
}

/** Recovery of an uncertain DEMO attempt, not an order outcome.
 * Never unlock on elapsed time or missing position labels alone. */
internal class VisionRecovery650 {
  private var notBefore=Long.MAX_VALUE
  private var first=-1L
  private var last=-1L
  private var strongFirst=-1L
  private var key=""
  private var legacyFast=false
  // Same-boot monotonic timestamps preserve the original safety window across updates.
  // Unknown legacy age is eligible for fast recovery only with explicit zero positions.
  fun begin(at:Long, previousAttempt:Long?=null, legacy:Boolean=false){
    notBefore=(previousAttempt?.takeIf{it in 1L..at} ?: at)+360_000L
    legacyFast=legacy
    invalidate()
  }
  fun invalidate(){first=-1L;last=-1L;strongFirst=-1L;key=""}
  fun positive(at:Long){
    notBefore=maxOf(notBefore,at+360_000L)
    legacyFast=false
    invalidate()
  }
  fun observe(at:Long, identity:String, clear:Boolean, explicitZero:Boolean=false){
    if(!clear || identity.isBlank()){invalidate();return}
    if(identity!=key || at-last !in 1L..3_500L){
      first=at;key=identity;strongFirst=-1L
    }
    if(!explicitZero)strongFirst=-1L
    else if(strongFirst<0L)strongFirst=at
    last=at
  }
  fun remainingQuiet(now:Long):Long =
    if(first<0L || now-last !in 0L..2_000L)15_000L else (15_000L-(last-first)).coerceAtLeast(0L)
  fun remainingProtection(now:Long):Long =
    (notBefore-now).coerceAtLeast(0L)
  fun ready(now:Long, explicitZeroNow:Boolean=false):Boolean {
    val fresh=first>=0L && last-first>=15_000L && now-last in 0L..2_000L
    val legacyProof=legacyFast && explicitZeroNow && strongFirst>=0L && last-strongFirst>=15_000L
    return fresh && (now>=notBefore || legacyProof)
  }
}

/** Navigation permission is not order authorization. A restored orphan
 * may permit Demo-only navigation after sustained quiet evidence, but
 * never a second order until the independent recovery gate clears it. */
internal object RotationGate653 {
  fun orphanScan(restored:Boolean, cycleMissing:Boolean, observedPositive:Boolean,
    tradeLocked:Boolean, quietStable:Boolean, fresh:Boolean):Boolean =
    restored && cycleMissing && !observedPositive && !tradeLocked && quietStable && fresh
}

/** Recovery can consume slower read-only frames; a new order cannot. */
internal object FrameGate655 {
  fun fresh(now:Long,captured:Long,pending:Boolean):Boolean =
    now-captured in 0L..(if(pending)2_500L else 2_000L)
  fun mayAnalyze(pending:Boolean):Boolean = !pending
}


/** Monotonic timer: an expired timer never rearms on the same pair. */
internal class RotationClock670(private val dwell:Long){
  init{require(dwell>0L)}
  var deadline=0L;private set
  private var pair:String?=null
  fun clear(){pair=null;deadline=0L}
  fun start(next:String,now:Long){if(pair!=next || deadline==0L){pair=next;deadline=now+dwell}}
  fun expire(next:String,now:Long){pair=next;deadline=now}
  fun seconds(now:Long)=((deadline-now).coerceAtLeast(0L)+999L)/1000L
}


/** Coalesce repeated event-triggered tree scans; never used to authorize an action. */
internal class EventScanGate676(private val interval:Long){
  private var queued=false
  private var nextAt=0L
  fun request(now:Long):Long?{
    if(queued)return null
    queued=true
    return (nextAt-now).coerceAtLeast(0L)
  }
  fun completed(now:Long){queued=false;nextAt=now+interval}
  fun reset(){queued=false;nextAt=0L}
}


/** A stale optical position frame never authorizes navigation, but cannot block clock initialization. */
internal object RotationFrameGate677{
  fun fresh(now:Long,frame:Long):Boolean=frame>0L && now-frame in 0L..4500L
}


/** Native ACTION_CLICK acknowledgement is NOT confirmation of an open list. */
internal class SelectorOpenGate678(private val timeout:Long){
  private var attempts=0
  private var awaiting=false
  private var until=0L
  fun reset(){attempts=0;awaiting=false;until=0L}
  fun begin(now:Long):Int?{
    if(awaiting || attempts>=2)return null
    awaiting=true;until=now+timeout
    return attempts++
  }
  fun dispatched(accepted:Boolean,now:Long){
    awaiting=accepted;until=if(accepted)now+timeout else 0L
  }
  fun waitForList(now:Long,visible:Boolean):Boolean{
    if(visible){reset();return false}
    if(!awaiting)return false
    if(now<until)return true
    awaiting=false;return false
  }
}
