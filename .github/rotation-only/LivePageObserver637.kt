package com.scalpatlas.app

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
  private val settlement:()->Unit,
  private val brokerTiming:(Long,Long?)->Unit,
  private val stakeReadback:(String,String,Long?,Long?,Long,Boolean,Long?,Long?,Boolean)->Unit,
  private val applyStake:(String,String,Long,Long,Long)->String
) {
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
          .addOnSuccessListener{ result ->
            if(!closed) {
              fun label(text:String,rect:android.graphics.Rect?)=rect?.let {
                LiveMartingalePreview637.VisualLabel(text,
                  it.left.toFloat()/bitmap.width,it.top.toFloat()/bitmap.height,
                  it.right.toFloat()/bitmap.width,it.bottom.toFloat()/bitmap.height)
              }
              val lines=result.textBlocks.flatMap{it.lines}
              val labels=lines.flatMap{line->line.elements.mapNotNull{label(it.text,it.boundingBox)}}
              val lineLabels=lines.mapNotNull{label(it.text,it.boundingBox)}
              inspect(result.textBlocks.map{it.text},labels,lineLabels,captured,visualBadge)
            }
          }
          .addOnCompleteListener{
            bitmap.recycle(); handler.post{busy=false}
          }
      }catch(_:Throwable){bitmap.recycle();busy=false}
    },handler)
  }

  private fun inspect(blocks:List<String>, labels:List<LiveMartingalePreview637.VisualLabel>, lineLabels:List<LiveMartingalePreview637.VisualLabel>, captured:Long,visualBadge:Boolean) {
    if(closed || SystemClock.elapsedRealtime()-captured !in 0L..2_500L)return
    val screenText=blocks.joinToString(" ").uppercase(java.util.Locale.ROOT)
    val compact=screenText.replace(Regex("""[\s()]"""),"")
    val hint=LiveMartingalePreview637.readPositionHint(labels)
    val zoneCount=LiveMartingalePreview637.readBadgeCount(labels)
    val demoFrame=compact.contains("QTDEMO") && !compact.contains("QTREAL")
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
      keypadFrame=null;panelEvidence=null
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
    val chartText=compact.contains("QTDEMO") && compact.contains(pairText)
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
    // A non-eligible chart can still show the live balance and prove a quiet
    // navigation frame, but must never arm MG, verify an edit or settle a trade.
    if(snap.payout!=92){
      if(attempt==null && !unmatchedActive){baseline=null;idleCandidate=null;idleCandidateAt=0L}
      zeroAt=0L;zeroLastAt=0L;zeroResult=null
      health(if(freshChart)2 else 1,captured,
        "Payout "+snap.payout+"% • sold: "+(bal?.let(LiveMartingalePreview637::format)?:"necunoscut")+
        " • caut 92%")
      render(mgSuspended ?: ("LIVE • SOLD "+(bal?.let(LiveMartingalePreview637::format)?:"?")+" • PAYOUT "+snap.payout+"%"))
      return
    }
    // An unreadable keypad is not evidence that the calculator has closed.
    val calculatorVisible=keypadFrame!=null || LiveMartingalePreview637.calculatorCaptionVisible(labels+lineLabels) ||
      (labels+lineLabels).any { it.text.trim().equals("Calculator",true) && it.top in .30f.. .65f }
    panelEvidence=if(calculatorVisible && demoFrame && chartText && snap.payout==92 &&
      !positive && bal!=null) PanelEvidence(captured,pair,bal) else null
    stakeReadback(snap.pkg,pair,displayedStake,bal,captured,clearChart && !calculatorVisible,
      stake,visualStake,calculatorVisible)
    val stakeDetail=when {
      displayedStake==null -> "necunoscută"
      stake==null -> "OCR (doar citire)"
      else -> "accesibilitate"
    }
    health(if(freshChart)2 else 1,captured,
      "Pereche: "+pair+" • sumă: "+stakeDetail+
        " • sold: "+(if(bal!=null)"citit" else "necunoscut")+
        " • poziții: "+(snap.openCount?.toString() ?: if(visualQuiet)"liber vizual" else "necunoscute")+
        " • MG: "+(if(baseline!=null)"sold memorat" else "aștept sold stabil"))
    // An unknown settlement is sticky for this running session. A new idle
    // balance cannot prove the old outcome or authorize a new MG baseline.
    mgSuspended?.let{reason->
      render(reason)
      return
    }
    val fmt=LiveMartingalePreview637::format
    val now=SystemClock.elapsedRealtime()
    val pending=attempt
    if(pending==null){
      // A manual stake change is not an outcome. Invalidate the old idle
      // reference before the next order; never arm from an open calculator.
      if(!positive && !unmatchedActive && demoFrame &&
        LiveMartingalePreview637.invalidateIdleStakeReference(clearChart,calculatorVisible,
          baseline?.stake ?: idleCandidate?.stake,displayedStake)){
        baseline=null;baselineAt=0L;idleCandidate=null;idleCandidateAt=0L;reported=null
      }
      if(!positive && !unmatchedActive && calculatorVisible){
        render("MG • AȘTEPT ÎNCHIDEREA CALCULATORULUI")
        return
      }
      val previous=baseline
      val debit=chartText && previous!=null &&
        LiveMartingalePreview637.entryDebit(displayedStake,previous.balance,bal,
          captured-baselineAt,previous.pkg==snap.pkg && previous.stake==displayedStake)
      // An exact debit supports entry verification only; it cannot start the
      // five-minute lock. Preserve the earlier idle sample until an order appears.
      if(positive || unmatchedActive){
        val frozen=entryLatch
        val activeMarker=marker.takeIf{chartText && positive}
        val observedStake=when{
          displayedStake!=null && activeMarker!=null && displayedStake!=activeMarker -> null
          displayedStake!=null -> displayedStake
          else -> activeMarker
        }
        val single=(snap.openCount==1 || badge==1) &&
          (snap.openCount ?: 1)<=1 && (badge ?: 1)<=1
        if(frozen!=null && chartText && positive){
          val conflicting=(snap.openCount ?: 0)>1 || (badge ?: 0)>1 ||
            (displayedStake!=null && activeMarker!=null && displayedStake!=activeMarker)
          val entryBal=LiveMartingalePreview637.entryBalance(frozen.before,frozen.stake,visualBalance,snap.balance,single)
          if(frozen.verify(pair,snap.pkg,observedStake,entryBal,captured,single,conflicting)){
            val actual=Sample(pair,snap.pkg,frozen.stake,frozen.before)
            attempt=Attempt(actual,frozen.detectedAt)
            unmatchedActive=false;entryLatch=null;entryFailure=""
            candidate=null;candidateAt=0;confirmedResult=false;zeroAt=0;zeroLastAt=0;zeroResult=null;reported=null
            baseline=null
          }else entryFailure=when {
            captured-frozen.detectedAt>270_000L -> "DEBIT EXPIRAT • "+entryFailure.removePrefix("DEBIT EXPIRAT • ").take(55)
            observedStake==null -> "AȘTEPT MIZA ORDINULUI"
            observedStake!=frozen.stake -> "MIZĂ DIFERITĂ"
            !single -> "NUMĂR ORDINE NECONFIRMAT"
            entryBal==null -> "B:"+fmt(frozen.before)+" V:"+(visualBalance?.let(fmt)?:"?")+" A:"+(snap.balance?.let(fmt)?:"?")
            else -> "CONFIRM DEBITUL"
          }
        }
      }else if(debit){
        idleCandidate=null;idleCandidateAt=0L
        // Wait for an independently confirmed order; do not replace the baseline.
      }else if(!unmatchedActive && clearChart &&
          displayedStake!=null && bal!=null && displayedStake in LiveMartingalePreview637.ladder){
        val current=Sample(pair,snap.pkg,displayedStake,bal)
        val idle=idleCandidate
        if(idle!=null && LiveMartingalePreview637.stableIdleSample(idle.balance,idle.stake,
            current.balance,current.stake,captured-idleCandidateAt,idle.pkg==current.pkg)){
          baseline=current;baselineAt=captured
          idleCandidate=current;idleCandidateAt=captured
        }else if(idle==null || idle.pkg!=current.pkg || idle.stake!=current.stake ||
          idle.balance!=current.balance || captured-idleCandidateAt>15_000L){
          idleCandidate=current;idleCandidateAt=captured
        }
      }else {
        if(captured-idleCandidateAt>15_000L){idleCandidate=null;idleCandidateAt=0L}
        // Briefly unreadable OCR frames do not discard a verified idle sample.
      }
      val detail="LIVE • MIZĂ "+(displayedStake?.let(fmt)?:"?")+" • SOLD "+(bal?.let(fmt)?:"?")
      val armed=baseline?.let{
        !positive && !unmatchedActive && chartText && (snap.openCount==0 || visualQuiet) &&
          it.pkg==snap.pkg && it.balance==bal && it.stake==displayedStake &&
          captured-baselineAt in 0L..5_000L
      }==true
      render(when {
        attempt!=null -> "MG • TRADE MEMORAT • "+(bal?.let(fmt)?:"?")
        unmatchedActive -> "MG • "+entryFailure.ifEmpty{"SOLD INIȚIAL NECONFIRMAT"}
        armed -> "MG ARMAT • "+fmt(baseline!!.balance)+" • "+fmt(baseline!!.stake)
        reported!=null -> reported!!
        debit -> "MG • VERIFIC SOLDUL"
        !chartText -> "MG • VERIFIC GRAFICUL"
        displayedStake==null || bal==null -> "MG • VERIFIC MIZĂ/SOLD"
        !(snap.openCount==0 || visualQuiet) -> "MG • VERIFIC POZIȚIILE"
        else -> "MG • AȘTEPT SOLD STABIL"
      })
      return
    }
    if(pending.baseline.pkg!=snap.pkg || pair!=pending.baseline.pair || snap.openCount?.let{it>1}==true || badge?.let{it>1}==true || now-pending.opened>420_000L){
      attempt=null;baseline=null;candidate=null;zeroAt=0;unmatchedActive=true;entryFailure="REZULTAT NECONFIRMAT"
      reported="MG • REZULTAT NECONFIRMAT"
      render(reported!!);return
    }
    val verifiedClock=orderClock.expiry("${pending.baseline.pkg}|${pending.baseline.pair}|${pending.baseline.stake}")
    // Only an already verified entry can use this clock for settlement.
    val effectiveOpened=verifiedClock?.minus(300_000L) ?: pending.opened
    if(now-effectiveOpened !in 285_000L..420_000L){
      render("LIVE • AȘTEPT REZULTAT");return
    }
    val result=LiveMartingalePreview637.parse(blocks,pending.baseline.pair,pending.baseline.stake)
    if(result!=null){
      if(candidate!=null && candidate!=result){
        attempt=null;baseline=null;candidate=null;unmatchedActive=true;entryFailure="DATE CONTRADICTORII";reported="MG • DATE CONTRADICTORII"
        render(reported!!);return
      }
      if(candidate==null){candidate=result;candidateAt=captured}
      else if(captured-candidateAt>=1_000L) confirmedResult=true
    }
    // No ephemeral receipt is required if the one observed debit and stable
    // post-expiry balance agree exactly and the visible Trades badge is gone.
    val before=pending.baseline.balance
    val quiet=chartText && !positive && (snap.openCount==0 || visualQuiet)
    val inferred=bal?.let{LiveMartingalePreview637.settledBalance(pair,pending.baseline.stake,before,it,
      now-effectiveOpened,quiet)}
    val verified=if(inferred!=null && (candidate==null || candidate==inferred)) inferred else null
    if(verified!=null && displayedStake==pending.baseline.stake && bal!=null && bal-before==verified.net){
      if(zeroResult!=verified || zeroAt==0L || captured-zeroLastAt>4_000L){
        zeroResult=verified;zeroAt=captured
      }
      zeroLastAt=captured
      if(captured-zeroAt>=3_000L){
        val next=LiveMartingalePreview637.next(pending.baseline.stake,verified)
        val old=pending.baseline.stake
        // Consume this trade once. The overlay performs one edit only after
        // releasing the existing five-minute protection.
        attempt=null;baseline=null;candidate=null;zeroAt=0;zeroLastAt=0;zeroResult=null;confirmedResult=false
        unmatchedActive=false;entryLatch=null;entryFailure="";idleCandidate=null;idleCandidateAt=0L
        val editStatus=if(verified.draw) "MG • MIZĂ PĂSTRATĂ"
          else if(next==null) "MG STOP • LIMITĂ 10"
          else if(!LiveMartingalePreview637.permitsEdit(old,next,displayedStake,bal,0,before+verified.net))
            "MG • MIZĂ NESCHIMBATĂ"
          else try { applyStake(snap.pkg,pair,old,next,bal) }
            catch(_:Throwable) { "MG • EDITARE NEVERIFICATĂ" }
        settlement()
        orderClock.reset()
        reported=(if(verified.draw)"DRAW" else if(verified.win)"WIN" else "LOSS")+" • "+editStatus
        render(reported!!);return
      }
    }else {zeroAt=0;zeroLastAt=0;zeroResult=null}
    render(if(positive)"LIVE • TRADE ACTIV" else "LIVE • VERIFIC SOLD FINAL")
  }

  fun diagnostic():String=when {
    attempt!=null -> "SOLD FINAL NECONFIRMAT"
    entryFailure.isNotEmpty() -> entryFailure
    else -> "SOLD INIȚIAL NECONFIRMAT"
  }
  // Called only after the overlay's two fresh matching chart readbacks.
  // Carry the verified post-settlement balance and new stake into the next
  // entry latch, rather than waiting for a separate idle sampling cycle.
  fun confirmEditedBaseline(pkg:String,pair:String,stake:Long,balance:Long,at:Long):Boolean {
    if(closed || mgSuspended!=null || attempt!=null || unmatchedActive ||
      stake !in LiveMartingalePreview637.ladder || balance<stake)return false
    val sample=Sample(pair,pkg,stake,balance)
    baseline=sample;baselineAt=at
    idleCandidate=sample;idleCandidateAt=at
    reported=null
    return true
  }
  fun reportEdit(value:String){reported=value;render(value)}
  fun suspendMg(reason:String){
    mgSuspended=reason
    orderClock.reset()
    attempt=null;baseline=null;entryLatch=null;unmatchedActive=false
    idleCandidate=null;idleCandidateAt=0L;candidate=null;zeroResult=null
    zeroAt=0L;zeroLastAt=0L;reported=reason
    render(reason)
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
