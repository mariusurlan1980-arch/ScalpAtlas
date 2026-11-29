package com.scalpatlas.app

/** Read-only bridge from validated screen evidence to the research engine.
 * Coordinates must be established by a calibrated chart adapter, not guessed.
 * Price is an independently verified visible quote, never a pixel Y coordinate.
 */
internal class VisionLiveBridgeM5(private val visibleWick:Boolean=false) {
  data class Chart(
    val pair:String,val brokerSecond:Long,val captured:Long,
    val demo:Boolean,val realVisible:Boolean,val m5:Boolean,val payout:Int,
    val unobstructed:Boolean,val scaleKey:String,val previousX:Int,val liveX:Int,
    val halfWidth:Int,val y0:Int,val y1:Int,val liveAnchorVerified:Boolean,
    val quoteTicks:Long?,val quoteScale:Int?
  )
  data class Status(val message:String,val stats:VisionEvaluationM5.Stats,
    val pending:VisionEvaluationM5.Entry?,val confirmed:VisionDemoExecutionM5.Signal?=null)
  private val detector=VisionObserverM5.Session(visibleWick)
  private val evaluation=VisionEvaluationM5()
  private var lastCapture=-1L
  private var lastBrokerSecond=-1L
  private var lastPair=""
  private var lastAcceptedCapture=-1L
  fun records()=evaluation.records()
  fun invalidate(){detector.reset();lastBrokerSecond=-1L;lastAcceptedCapture=-1L;lastPair=""}
  private fun status(message:String,confirmed:VisionDemoExecutionM5.Signal?=null)=Status(message,evaluation.stats(),evaluation.active(),confirmed)
  fun onFrame(c:Chart,width:Int,height:Int,pixel:(Int,Int)->Int,trackVirtual:Boolean=true):Status {
    if(c.captured<=lastCapture)return status("CADRU DUPLICAT / VECHI")
    lastCapture=c.captured
    if(!c.demo || c.realVisible || !c.m5 || c.payout!=92 || !c.unobstructed ||
      !c.liveAnchorVerified || c.pair.isBlank() || c.scaleKey.isBlank() ||
      c.brokerSecond<0 || c.brokerSecond>Long.MAX_VALUE/1000-303){
      detector.reset()
      return status("GRAFIC DEMO M5 NECONFIRMAT")
    }
    if(lastPair==c.pair && lastBrokerSecond>=0 && lastAcceptedCapture>=0){
      val elapsed=c.captured-lastAcceptedCapture
      val clockElapsed=(c.brokerSecond-lastBrokerSecond)*1000
      if(clockElapsed<0 || kotlin.math.abs(clockElapsed-elapsed)>2500){
        invalidate()
        return status("TIMP BROKER NECONFIRMAT")
      }
    }else detector.reset()
    lastPair=c.pair;lastBrokerSecond=c.brokerSecond;lastAcceptedCapture=c.captured
    val now=c.brokerSecond*1000
    val pending=evaluation.active()
    val quote=if(c.quoteTicks!=null && c.quoteScale!=null)
      VisionEvaluationM5.Quote(c.pair,now,c.quoteTicks,c.quoteScale,true,true) else null
    if(trackVirtual && pending!=null){
      if(quote!=null){
        val result=evaluation.settle(quote)
        if(result!=null){detector.reset();return status("VIRTUAL "+result.outcome.name)}
      }
      val expired=evaluation.expire(now)
      if(expired!=null){detector.reset();return status("VIRTUAL NECONFIRMAT")}
      return status("EVALUARE ACTIVA "+((pending.expiry-now).coerceAtLeast(0)/1000)+" s")
    }
    if(c.previousX>=c.liveX || c.liveX-c.previousX<=2*c.halfWidth ||
       c.liveX-c.previousX>6*c.halfWidth){detector.reset();return status("LUMANARI NECONFIRMATE")}
    val previous=VisionObserverM5.read(width,height,c.previousX,c.halfWidth,c.y0,c.y1,pixel)
    val live=VisionObserverM5.read(width,height,c.liveX,c.halfWidth,c.y0,c.y1,pixel)
    if(previous==null || live==null){detector.reset();return status("CORP / FITIL NECITIT")}
    // Candle IDs are derived only from a verified M5 broker clock and
    // chart anchor. No extrapolation of missing price data.
    val candleId=(c.brokerSecond/300).toString()
    val frame=VisionObserverM5.Frame(c.pair,candleId,c.captured,true,true,92,c.scaleKey,
      previous,live,true,true)
    val observed=detector.observe(frame)
    if(observed!=null){
      if(quote==null){return status("SEMNAL FARA COTATIE VERIFICATA")}
      // Detection uses monotonic capture time; evaluation uses broker time.
      if(!trackVirtual || evaluation.enter(frame.copy(at=now),observed,quote))
        {
          val side=if(observed.color==VisionObserverM5.Color.GREEN)VisionDemoExecutionM5.Side.BUY else VisionDemoExecutionM5.Side.SELL
          val signal=VisionDemoExecutionM5.Signal(c.pair,candleId,c.captured,side)
          return status((if(trackVirtual)"SEMNAL VIRTUAL " else "SEMNAL CONFIRMAT ")+side.name,signal)
        }
    }
    return status(if(visibleWick)detector.detail else "OBSERV M5")
  }
}
