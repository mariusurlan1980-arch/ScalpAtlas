package com.scalpatlas.livealerts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/** Independent observer with one verified demo stake edit after settlement. */
internal class LivePageObserver637(
  private val context:Context,
  private val main:Handler,
  private val render:(String)->Unit,
  private val health:(Int,Long,String)->Unit,
  private val position:(Long,Boolean,Boolean)->Unit,
  private val navigationQuiet:(Long,Boolean)->Unit,
  private val settlement:()->Unit,
  private val brokerTiming:(Long,Long?)->Unit,
  private val stakeReadback:(String,String,Long?,Long?,Long,Boolean,Long?,Long?,Boolean)->Unit,
  private val applyStake:(String,String,Long,Long,Long)->String,
  private val shock:(ShockFrame647)->String?,
  private val orderPending:()->Boolean
) {
  private val bridge=com.scalpatlas.app.VisionLiveBridgeM5(sameColorOnly=true)
  private val entryDiag661=com.scalpatlas.app.EntryDiagnostics661()
  fun diagnostics661()=entryDiag661.summary()
  private val mainExecutor=java.util.concurrent.Executor{ task -> main.post(task) }
  data class ShockFrame647(val pair:String,val pkg:String,val at:Long,val count:Int?,val balance:Long?,val stake:Long?,val clear:Boolean,val signal:com.scalpatlas.app.VisionDemoExecutionM5.Signal?,val recoveryClear:Boolean=false,val recoveryExplicitZero:Boolean=false,val recoveryOpticalFooter:Boolean=false)
  private val worker=HandlerThread("ScalpLiveRead637")
  private var reader:ImageReader?=null
  private var display:VirtualDisplay?=null
  private val recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
  @Volatile private var closed=false
  private var busy=false
  private var lastFrame=0L
  private data class Sample(val pair:String,val pkg:String,val stake:Long,val balance:Long)
  private data class Attempt(val baseline:Sample,val opened:Long)
  private var baseline:Sample?=null
  private var baselineAt=0L
  private var idleCandidate:Sample?=null
  private var idleCandidateAt=0L
  private var unmatchedActive=false
  private var entryLatch:LiveMartingalePreview637.EntryLatch?=null
  private var entryFailure=""
  private var attempt:Attempt?=null
  private val orderClock=LiveMartingalePreview637.OrderClock()
  private var candidate:LiveMartingalePreview637.Result?=null
  private var candidateAt=0L
  private var confirmedResult=false
  private var zeroAt=0L
  private var zeroLastAt=0L
  private var zeroResult:LiveMartingalePreview637.Result?=null
  private var reported:String?=null
  private var mgSuspended:String?=null
  private var keypadFrame:LiveMartingalePreview637.CalculatorFrame?=null
  private data class PanelEvidence(val at:Long,val pair:String,val balance:Long)
  private var panelEvidence:PanelEvidence?=null
  fun calculatorCaptionSeen(now:Long,pair:String,balance:Long)=panelEvidence?.let{
    now-it.at in 0L..2_500L && it.pair==pair && it.balance==balance
  }==true
  fun calculatorFrame(now:Long,pair:String,balance:Long)=keypadFrame?.takeIf{
    now-it.at in 0L..2_500L && it.pair==pair && it.balance==balance
  }

  // Runs on the main handler, before reading any post-tap chart fields.
  private fun freezeEntry(at:Long) {
    if(mgSuspended!=null || attempt!=null || unmatchedActive)return
    unmatchedActive=true
    orderClock.reset()
    val saved=baseline
    if(saved!=null && at-baselineAt in 0L..45_000L){
      entryLatch=LiveMartingalePreview637.EntryLatch(saved.pkg,saved.stake,saved.balance,at)
      entryFailure="AȘTEPT DEBITUL"
    }else entryFailure="SOLD INIȚIAL NECONFIRMAT"
    idleCandidate=null;idleCandidateAt=0L
  }

  fun start(projection:MediaProjection) {
    val m=context.resources.displayMetrics
    worker.start()
    val handler=Handler(worker.looper)
    val images=ImageReader.newInstance(m.widthPixels,m.heightPixels,PixelFormat.RGBA_8888,2)
    reader=images
    display=projection.createVirtualDisplay("ScalpAtlasLiveReader",m.widthPixels,m.heightPixels,m.densityDpi,
      DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,images.surface,null,handler)
    images.setOnImageAvailableListener({ source ->
      val image=try{source.acquireLatestImage()}catch(_:Throwable){null} ?: return@setOnImageAvailableListener
      if(closed || busy || SystemClock.elapsedRealtime()-lastFrame<1_200L){
        image.close();return@setOnImageAvailableListener
      }
      lastFrame=SystemClock.elapsedRealtime()
      val captured=lastFrame
      val bitmap=try{
        val plane=image.planes[0]
        val padded=plane.rowStride/plane.pixelStride
        val raw=Bitmap.createBitmap(padded,image.height,Bitmap.Config.ARGB_8888)
        raw.copyPixelsFromBuffer(plane.buffer)
        val crop=Bitmap.createBitmap(raw,0,0,image.width,image.height)
        if(crop!==raw)raw.recycle()
        crop
      }catch(_:Throwable){null}finally{image.close()}
      if(bitmap==null)return@setOnImageAvailableListener
      busy=true
      val visualBadge=try{LiveMartingalePreview637.bluePositionBadge(bitmap.width,bitmap.height,bitmap::getPixel)}
        catch(_:Throwable){false}
      // A geometry-and-digit matched broker badge pauses immediately; no
      // OCR amount or debit is required for this navigation-only protection.
      if(LiveMartingalePreview637.shouldPauseForBadge(visualBadge))main.post{
        if(!closed && SystemClock.elapsedRealtime()-captured in 0L..2_500L &&
          TouchTestService.demoFxAccountInForeground() && !TouchTestService.realFxAccountVisible()){
          freezeEntry(captured)
          position(captured,true,false)
        }
      }
      try{
        recognizer.process(InputImage.fromBitmap(bitmap,0))
          .addOnSuccessListener(mainExecutor){ result ->
            if(!closed) {
              fun label(text:String,rect:android.graphics.Rect?)=rect?.let {
                LiveMartingalePreview637.VisualLabel(text,
                  it.left.toFloat()/bitmap.width,it.top.toFloat()/bitmap.height,
                  it.right.toFloat()/bitmap.width,it.bottom.toFloat()/bitmap.height)
              }
              val lines=result.textBlocks.flatMap{it.lines}
              val labels=lines.flatMap{line->line.elements.mapNotNull{label(it.text,it.boundingBox)}}
              val lineLabels=lines.mapNotNull{label(it.text,it.boundingBox)}
              inspect(result.textBlocks.map{it.text},labels,lineLabels,captured,visualBadge,bitmap)
            }
          }
          .addOnCompleteListener(mainExecutor){
            bitmap.recycle(); handler.post{busy=false}
          }
      }catch(_:Throwable){bitmap.recycle();busy=false}
    },handler)
  }

  private fun inspect(blocks:List<String>, labels:List<LiveMartingalePreview637.VisualLabel>, lineLabels:List<LiveMartingalePreview637.VisualLabel>, captured:Long,visualBadge:Boolean,bitmap:Bitmap) {
    if(closed)return
    entryDiag661.frame()
    if(SystemClock.elapsedRealtime()-captured !in 0L..2_500L){entryDiag661.stale();return}
    val screenText=blocks.joinToString(" ").uppercase(java.util.Locale.ROOT)
    val compact=screenText.replace(Regex("""[\s()]"""),"")
    val hint=LiveMartingalePreview637.readPositionHint(labels)
    val zoneCount=LiveMartingalePreview637.readBadgeCount(labels)
    // Only the upper-right broker account tile can prove visual Demo.
    val accountText=(labels+lineLabels).filter{it.left>=.46f && it.right<=.92f &&
      it.top>=.025f && it.bottom<=.145f}.joinToString(" "){it.text.uppercase(java.util.Locale.ROOT)}
      .replace(Regex("""[\s()]"""),"")
    val demoFrame=accountText.contains("QTDEMO") && !accountText.contains("QTREAL") && !compact.contains("QTREAL")
    val marker=if(demoFrame)LiveMartingalePreview637.readActiveStake(labels,lineLabels) else null
    val visualCount=LiveMartingalePreview637.confirmedVisualBadge(visualBadge,
      zoneCount ?: hint.positive,marker)
    val accessibleBadge=if(demoFrame)TouchTestService.positiveOpenBadge637() else null
    val badge=if(demoFrame) LiveMartingalePreview637.corroboratedOrderCount(accessibleBadge,visualCount,hint,zoneCount,marker) else null
    // Positive badge must be processed BEFORE requiring a chart snapshot.
    if(demoFrame && badge!=null && TouchTestService.demoFxAccountInForeground() &&
       !TouchTestService.realFxAccountVisible()){
      freezeEntry(captured)
      position(captured,true,false)
    }
    val snap=TouchTestService.readLiveSnapshot637(readOnlyAnyPayout=true)
    val pair=TouchTestService.readVisibleFxPair(false)
    if(snap==null || pair==null){
      entryDiag661.stage("GRAFIC / PERECHE NECONFIRMATĂ")
      bridge.invalidate()
      keypadFrame=null;panelEvidence=null
      navigationQuiet(captured,false)
      if(badge==null && !visualBadge)position(captured,false,false)
      zeroAt=0L;zeroLastAt=0L;zeroResult=null
      if(captured-idleCandidateAt>15_000L){idleCandidate=null;idleCandidateAt=0L}
      health(1,captured,if(badge!=null)"Trade activ • selector deschis" else "Grafic QT Demo sau payout 92% neconfirmat")
      render(if(badge!=null)"LIVE • TRADE ACTIV • ÎNCHIDE LISTA" else reported ?: "LIVE • AȘTEPT GRAFICUL")
      return
    }
    val stake=snap.stake
    // OCR and accessibility may refer to different moments just after a tap.
    // Use the balance from the captured frame, rejecting conflicting reads.
    val visualBalance=if(demoFrame)LiveMartingalePreview637.readHeaderBalance(labels,lineLabels) else null
    val bal=if(visualBalance!=null && snap.balance!=null && visualBalance!=snap.balance)
      null else visualBalance ?: snap.balance
    // Eye state is diagnostic only: it cannot grant stake or rotation permission.
    val pairText=pair.uppercase(java.util.Locale.ROOT).replace(Regex("""[\s()]"""),"")
    val headerPair=(labels+lineLabels).filter{it.left<.50f && it.right<=.62f &&
      it.top>=.105f && it.bottom<=.205f}.joinToString(" "){it.text.uppercase(java.util.Locale.ROOT)}
      .replace(Regex("""[\s()]"""),"")
    val chartText=demoFrame && headerPair.contains(pairText)
    val visualStake=if(chartText) LiveMartingalePreview637.readDisplayedStake(labels,lineLabels) else null
    // Reject conflicting sources. OCR alone is a display reading, not an editable field.
    keypadFrame=if(snap.payout==92 && demoFrame && chartText && !visualBadge && badge==null &&
      (snap.openCount ?: 0)==0 && visualBalance!=null &&
      (snap.balance==null || snap.balance==visualBalance)){
      LiveMartingalePreview637.calculatorLayout(labels,lineLabels)?.let{
        LiveMartingalePreview637.CalculatorFrame(captured,pair,visualBalance,it)
      }
    }else null
    val displayedStake=if(stake!=null && visualStake!=null && stake!=visualStake) null else stake ?: visualStake
    val freshChart=chartText && displayedStake!=null && bal!=null
    val positive=(snap.openCount ?: 0)>0 || badge!=null || (demoFrame && visualBadge)
    if(positive)freezeEntry(captured)
    val visualQuiet=chartText && (hint.tabSeen || snap.tradesFooterSeen) && badge==null && !visualBadge && (snap.openCount==null || snap.openCount==0)
    // A fresh readable chart, footer and absent marker are needed for a
    // navigation-only release when the outcome has not been verified.
    val clearChart=chartText && !positive && !visualBadge && marker==null &&
      (snap.openCount==0 || visualQuiet) && bal!=null && displayedStake!=null
    // Navigation needs account, pair, footer and no position evidence, not money OCR.
    // The stricter clearChart remains mandatory for entry and trade-lock release.
    val navClear=chartText && !positive && !visualBadge && marker==null &&
      hint.positive==null && zoneCount==null && (hint.tabSeen || snap.tradesFooterSeen) &&
      (snap.openCount==null || snap.openCount==0) &&
      !LiveMartingalePreview637.calculatorCaptionVisible(labels+lineLabels) &&
      !TouchTestService.fxListVisible(false)
    navigationQuiet(captured,navClear)
    position(captured,positive,clearChart)
    // Clock synchronization is read-only and is tied to a single observed
    // position, pair and exact stake. It cannot create an entry reference.
    val clockKey=marker?.let{"${snap.pkg}|$pair|$it"}
    val singleClock=(snap.openCount==1 || badge==1) &&
      (snap.openCount ?: 1)<=1 && (badge ?: 1)<=1
    if(positive && demoFrame && chartText && snap.payout==92 && singleClock && marker!=null &&
      displayedStake==marker && clockKey!=null){
      val remaining=LiveMartingalePreview637.readOrderRemaining(labels,lineLabels,marker)
      if(remaining!=null){
        orderClock.observe(clockKey,captured,remaining)
        brokerTiming(captured,orderClock.expiry(clockKey))
      }
    }
    health(if(freshChart)2 else 1,captured,"Pereche: "+pair+" • payout: "+snap.payout+"% • poziții: "+(snap.openCount?.toString() ?: if(visualQuiet)"liber vizual" else "necunoscute"))
    var signal:com.scalpatlas.app.VisionDemoExecutionM5.Signal?=null
    var diagnostic="CULORI • AȘTEPT GRAFIC"
    val covered=LiveMartingalePreview637.calculatorCaptionVisible(labels+lineLabels)
    val count=if((snap.openCount ?: 0)>0)snap.openCount else if(badge!=null)badge else if(clearChart && !covered)0 else null
    // Recovery requires an independently readable visual account, balance,
    // amount and position area; absence of one accessibility label is insufficient.
    // On the broker's ordinary chart, the zero-count label may be absent.
    // Require readable visual chart identity and footer plus non-conflicting
    // monetary evidence; retain stricter evidence for timestamp-less fast recovery.
    val recoveryClear=demoFrame && chartText && clearChart && !covered &&
      snap.payout==92 && bal!=null && (displayedStake ?: 0L)>0L &&
      (visualBalance!=null || (visualStake ?: 0L)>0L) &&
      (snap.openCount==0 || visualQuiet) && (hint.tabSeen || snap.tradesFooterSeen) &&
      hint.positive==null && zoneCount==null
    val explicitZero=recoveryClear && snap.openCount==0 &&
      visualBalance!=null && (visualStake ?: 0L)>0L && hint.tabSeen
    val recoveryDetail=when {
      positive || marker!=null || hint.positive!=null || zoneCount!=null -> "POZIȚIE / MARCAJ DETECTAT"
      !chartText || !demoFrame -> "QT DEMO / PERECHE NECITITĂ"
      covered -> "CALCULATOR DESCHIS"
      snap.payout!=92 -> "PAYOUT DIFERIT"
      bal==null -> "SOLD NECONFIRMAT"
      (displayedStake ?: 0L)<=0L -> "MIZĂ NECONFIRMATĂ"
      visualBalance==null && (visualStake ?: 0L)<=0L -> "CITIRE OPTICĂ NECONFIRMATĂ"
      !hint.tabSeen && !snap.tradesFooterSeen -> "ZONĂ POZIȚII NECITITĂ"
      recoveryClear -> "GRAFIC LIBER • DOVEZI STABILE?"
      else -> "GRAFIC NECONFIRMAT"
    }

    // Reconcile existing orders before expensive candle scanning. Never
    // consume a new SHOC signal while the previous order is unresolved.
    if(!com.scalpatlas.app.FrameGate655.mayAnalyze(orderPending())){
      entryDiag661.pending()
      bridge.invalidate()
      val action=shock(ShockFrame647(pair,snap.pkg,captured,count,bal,displayedStake,clearChart && !covered,null,recoveryClear,explicitZero,recoveryClear && hint.tabSeen))
      entryDiag661.stage(action ?: "ORDIN • VERIFICARE")
      render(if(action=="ORDIN VECHI • RECUPERARE AUTOMATĂ" || action=="ORDIN INCERT • VERIFIC GRAFICUL") recoveryDetail
        else action ?: "ORDIN • VERIFICARE ÎN CURS")
      return
    }
    if(clearChart && demoFrame && !covered && snap.payout==92 && (displayedStake ?: 0L)>0L){
      entryDiag661.eligible()
      val w=bitmap.width;val h=bitmap.height
      val c=com.scalpatlas.app.VisionCalibrationM5.scan(w,h,bitmap::getPixel)
      if(c!=null)entryDiag661.candles()
      var proofFailure="PERECHE DIFERITĂ"
      val proof=c?.let{candidate->
        fun convert(items:List<LiveMartingalePreview637.VisualLabel>)=items.map{l->com.scalpatlas.app.VisionChartProofM5.Label(l.text,((l.left+l.right)*w/2).toInt(),((l.top+l.bottom)*h/2).toInt())}
        val ls=com.scalpatlas.app.VisionChartProofM5.merge(convert(lineLabels),convert(labels),w,h)
        val wallNow=System.currentTimeMillis()/1000L
        com.scalpatlas.app.VisionChartProofM5.read(ls,w,h,candidate,wallNow/86400L*86400L,wallNow){proofFailure=it}
      }
      if(c!=null && proof!=null && proof.pair==pair){
        entryDiag661.proof()
        val status=bridge.onFrame(com.scalpatlas.app.VisionLiveBridgeM5.Chart(pair,proof.brokerSecond,captured,true,false,true,92,true,proof.scaleKey,c.previousX,c.currentX,c.halfWidth,(h*.20).toInt(),(h*.70).toInt(),true,proof.ticks,proof.decimals),w,h,bitmap::getPixel,trackVirtual=false)
        signal=status.confirmed;diagnostic=status.message
      }else {bridge.invalidate();diagnostic=if(c==null)"CULORI • CORP/FITIL NECITIT" else "CULORI • "+proofFailure}
    }else {
      bridge.invalidate()
      diagnostic=when {
        !demoFrame -> "CULORI • QT DEMO NECITIT"
        covered -> "CULORI • CALCULATOR DESCHIS"
        snap.payout!=92 -> "CULORI • PAYOUT DIFERIT"
        (displayedStake ?: 0L)<=0L -> "CULORI • MIZĂ NECITITĂ"
        else -> "CULORI • GRAFIC OCUPAT"
      }
    }
    val action=shock(ShockFrame647(pair,snap.pkg,captured,count,bal,displayedStake,clearChart && !covered,signal,recoveryClear,explicitZero,recoveryClear && hint.tabSeen))
    // Once a signal is emitted, the next candidate must reconfirm twice.
    // The service also remembers every dispatched candle to prevent repeats.
    entryDiag661.stage(action ?: diagnostic)
    if(signal!=null){entryDiag661.signal(action);bridge.invalidate()}
    render(action ?: if(positive)"LIVE • TRADE ACTIV" else diagnostic)
  }

  fun close(){
    closed=true
    try{reader?.setOnImageAvailableListener(null,null)}catch(_:Throwable){}
    try{display?.release()}catch(_:Throwable){}
    try{reader?.close()}catch(_:Throwable){}
    try{recognizer.close()}catch(_:Throwable){}
    try{worker.quitSafely()}catch(_:Throwable){}
  }
}
