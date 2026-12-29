package com.scalpatlas.app

import android.animation.ValueAnimator
import android.app.Notification
import android.app.PendingIntent
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.content.ContentValues
import android.provider.MediaStore
import android.os.Environment
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import android.media.MediaPlayer
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.text.TextUtils
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Base64
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Suppress("DEPRECATION")
class ScalpOverlayService : Service() {

  companion object {
    const val ACTION_START = "com.scalpatlas.app.START_OVERLAY"
    const val ACTION_STOP = "com.scalpatlas.app.STOP_OVERLAY"
    private const val ACTION_CF_CSV_716 = "com.scalpatlas.app.CF_CSV_716"
    const val EXTRA_RESULT_CODE = "resultCode"
    const val EXTRA_RESULT_DATA = "resultData"

    @Volatile private var activeOverlayService: ScalpOverlayService? = null
    // Android's security settings must never be obscured by our overlay.
    // Hide only the WINDOW while the settings screen is open; do not stop
    // the MediaProjection service and force another screen-share permission.
    fun setHiddenDuringAndroidSettings(hidden: Boolean) {
      val service = activeOverlayService ?: return
      val applyVisibility = {
        if (hidden) {
          service.clearMoneyBurst512()
          service.clearChannelMarker555()
          service.stopDiagnosticRec566()
          service.autoDemoArmed = false
          service.autoDemoMarket = null
          service.autoDemoExpiry = 0L
          service.autoDemoButton?.text = "🤖 PORNEȘTE • ON"
        }
        service.overlayView?.visibility = if (hidden) View.GONE else View.VISIBLE
      }
      if (Looper.myLooper() == Looper.getMainLooper()) applyVisibility()
      else service.mainHandler.post { applyVisibility() }
    }

    private const val CHANNEL_ID = "scalp_atlas_overlay"
    private const val NOTIFICATION_ID = 4816
    private const val MIN_FRAME_INTERVAL_MS = 700L
    private const val ANALYSIS_TIMEOUT_MS = 5000L
    // A visually correct pattern is useless if the analyzed frame is stale.
    // Fail closed before any candidate confirmation or audible alert.
    private const val MAX_ALERT_ANALYSIS_AGE_MS = 3000L
    private const val CONFIRMATION_SPACING_MS = 1500L
    private const val BREAKOUT_CONFIRMATION_SPACING_611_MS = MIN_FRAME_INTERVAL_MS
    private const val REQUIRED_CONFIRMATIONS = 2
    private const val ENTRY_WINDOW_624_MS = 2500L
    // 428: moderated optical DEMO SHOCK; maintain two confirmations and broker safety.
    private const val SHOCK_MIN_DEPTH = 20
    private const val SHOCK_MIN_RECOVERY = 20
    private const val SHOCK_MIN_TREND = 25
    private const val SHOCK_MAX_DROP_MS = 18_000L
    private const val SCALP_MIN_TREND = 50
    // If optical evidence disappears, an old candidate must not recover as
    // if it had been continuously confirmed for the past minute.
    private const val CANDIDATE_EVIDENCE_GRACE_MS = 6_000L
    private const val CANDIDATE_MAX_AGE_MS = 15_000L
    // A direction's 5-7 minute lock is NOT a 5-7 minute window for NEW entries.
    private const val ALERT_FRESH_MS = 30_000L
    private const val OCR_INTERVAL_MS = 3000L
    // 462: intentional one-order safety mode; never enter history UI.
    // Do NOT change this to allow consecutive orders without settlement.
    private const val CHART_ONLY_DEMO_462 = true
    // SA703: retain five minutes for unlabelled legacy/manual attempts;
    // new automatic attempts store their verified three-minute duration.
    // Time alone never proves CLOSED.
    private const val DEMO_TEST_EXPIRY_MS_465 = 5 * 60_000L // legacy/manual attempts
    private const val TREND_EXPIRY_MS_703 = 180_000L
    private const val SETTLE_MARGIN_MS_703 = 5_000L
    private const val TF_STALE_MS = 18000L
    private const val MARKET_STALE_MS = 12_000L
    private const val MARKET_SETTLE_MS = 6_000L
    private const val MARKET_OCR_CONFIRMATIONS = 2
  }

  // Use only the duration persisted before the exact 180 s automatic gesture;
  // old/unlabelled attempts retain their conservative five-minute window.
  private fun attemptExpiry703(prefs: android.content.SharedPreferences): Long =
    if (prefs.getLong("expectedExpiryMs703", 0L) == TREND_EXPIRY_MS_703)
      TREND_EXPIRY_MS_703 else DEMO_TEST_EXPIRY_MS_465

  private var rearmBadgeKey703 = ""
  private var rearmBadgeReadAt703 = 0L
  private lateinit var windowManager: WindowManager
  private var rotatingBrainAnimator467: android.animation.ObjectAnimator? = null
  private var overlayView: View? = null
  @Volatile private var diagnosticRec566: DiagnosticRec566? = null
  private var diagnosticRecButton566: TextView? = null
  private var diagnosticTradeRec618 = false
  private var pendingTradeRec618: String? = null
  private var pendingTradeDeadline618 = 0L

  private fun stopDiagnosticRec566() {
    pendingTradeRec618 = null
    pendingTradeDeadline618 = 0L
    val rec = diagnosticRec566 ?: return
    diagnosticRecButton566?.apply { text = "SALV"; isEnabled = false }
    rec.stop()
  }

  private fun toggleDiagnosticRec566() {
    if (diagnosticRec566 != null) { stopDiagnosticRec566(); return }
    startDiagnosticRec566(TREND_EXPIRY_MS_703, null)
  }

  private fun startTradeDiagnosticRec618(pair: String, side: String, diagnostic740: Boolean = false) {
    // Diagnostic only: this is called after Android accepted the existing
    // automatic DEMO gesture. It never authorizes or confirms an order.
    if (shuttingDown || mediaProjection == null ||
        side !in listOf("BUY","SELL")) return
    val label = (if(diagnostic740) "TEST_" else "AUTO_") + pair.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40) + "_" + side
    val duration = TREND_EXPIRY_MS_703 // SA756: exactly three minutes of recording
    val current = diagnosticRec566
    if (current == null) {
      startDiagnosticRec566(duration, label)
    } else if (!diagnosticTradeRec618 && current.isAccepting() &&
        current.extendForTrade618(duration, label)) {
      // Preserve a manual clip's pre-entry frames, and record the full trade.
      diagnosticTradeRec618 = true
    } else {
      // One encoder at a time; a new accepted gesture must get its own clip.
      pendingTradeRec618 = label
      pendingTradeDeadline618 = android.os.SystemClock.elapsedRealtime() + duration
      diagnosticRecButton566?.apply { text = "SALV"; isEnabled = false }
      current.stop()
    }
  }

  private fun startDiagnosticRec566(durationMs: Long, label: String?) {
    if (diagnosticRec566 != null || shuttingDown || durationMs <= 0L) return
    if (Build.VERSION.SDK_INT < 29 || mediaProjection == null ||
        !TouchTestService.demoFxAccountInForeground() ||
        TouchTestService.realFxAccountVisible()) {
      diagnosticRecButton566?.apply { text="REC!";isEnabled=true }
      Toast.makeText(this, "REC indisponibil: pornește LIVE pe QT Demo", Toast.LENGTH_LONG).show()
      cfDiagnostic717(currentPair(System.currentTimeMillis()),System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"REC776_REJECT_DEMO_OR_LIVE")
      return
    }
    diagnosticTradeRec618 = label != null
    val rec = try { DiagnosticRec566(applicationContext, durationMs, label) { ok, message ->
      mainHandler.post {
        diagnosticRec566 = null
        diagnosticTradeRec618 = false
        cfDiagnostic717(currentPair(System.currentTimeMillis()),System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"REC776_FINISH_"+message)
        diagnosticRecButton566?.apply {
          text = if(ok) "REC✓" else "REC!"; isEnabled = true
          setTextColor(Color.rgb(185, 35, 45))
        }
        // Visible confirmation once the recording is published (or fails).
        if (!shuttingDown)
          Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
        val next = pendingTradeRec618
        val left = pendingTradeDeadline618 - android.os.SystemClock.elapsedRealtime()
        pendingTradeRec618 = null
        pendingTradeDeadline618 = 0L
        if (!shuttingDown && next != null && left > 0L) {
          try { startDiagnosticRec566(left, next) }
          catch (e: Throwable) { android.util.Log.w("ScalpAtlasRec618", "Next REC failed", e) }
        }
      }
    } } catch(e:Throwable) {
      diagnosticTradeRec618=false
      diagnosticRecButton566?.apply { text="REC!";isEnabled=true }
      Toast.makeText(this,"REC nu a pornit: "+e.javaClass.simpleName,Toast.LENGTH_LONG).show()
      return
    }
    diagnosticRec566 = rec
    cfDiagnostic717(currentPair(System.currentTimeMillis()),System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"REC776_STARTED")
    if(label==null)Toast.makeText(this,"REC pornit • 3 minute",Toast.LENGTH_SHORT).show()
    diagnosticRecButton566?.apply {
      text="●180"
      isEnabled = true
      setTextColor(Color.rgb(205, 30, 45))
    }
    mainHandler.post(object : Runnable {
      override fun run() {
        if (diagnosticRec566 !== rec || !rec.isAccepting()) return
        val left = rec.remainingMs618()
        if (left == 0L) {
          diagnosticRecButton566?.apply { text = "SALV"; isEnabled = false }
          rec.stop()
          return
        }
        diagnosticRecButton566?.text = "●"+((left+999L)/1000L)
        mainHandler.postDelayed(this, 1000L)
      }
    })
  }
  @Volatile private var overlayWindowParams: WindowManager.LayoutParams? = null
  private var compactStatusText: TextView? = null
  private var signalText: TextView? = null
  private var strategyHeaderText: TextView? = null
  private var detailText: TextView? = null
  private var modelText: TextView? = null
  private var journalControl: TextView? = null
  private var testStatusText: TextView? = null
  private var touchProbeRow: LinearLayout? = null
  private var touchProbeCommandRow: LinearLayout? = null
  private var calculatorTestRow: LinearLayout? = null
  private var touchProbeStatus: TextView? = null
  // Opt-in single-pair evaluation: touches ONLY our own visible test buttons.
  // Never route gestures to Pocket Option or any financial order UI.
  private var onePairEvalEnabled = false
  private var onePairEvalPair: String? = null
  private var onePairEvalLastLockAt = 0L
  private var onePairEvalTouch: ((String) -> Unit)? = null
  private var onePairEvalButton: TextView? = null
  private var onePairEvalRow: LinearLayout? = null
  private var demoBrokerInspectionRow: LinearLayout? = null
  private var demoBrokerOrderRow: LinearLayout? = null
  private var demoAmountCheckRow: LinearLayout? = null
  // 448: ONE active QT Demo position at any time, never overlapping.
  // The next independent SHOCK can be considered only AFTER the preceding
  // order has an exact authenticated CLOSED receipt and two ZERO-OPEN reads.
  // The session stays user-approved; QT Real and duplicate orders stay blocked.
  private var fxRotationStatusButton513: TextView? = null
  private var retryDemoRotationAfterLiveRestart: (() -> Unit)? = null
  private var resumeVerifiedRotation772: (() -> Unit)? = null
  private var resetRotationAfterDemo793: (() -> Unit)? = null
  private var fxRotationNavigating = false
  @Volatile private var rotationConfirmPending774 = false
  // 516: LIVE scanning may be armed while FX rotation pauses for an active
  // QT DEMO order. Never confuse a rotation pause with order settlement.
  private var fxRotationTradePaused516 = false
  // 517: after QT REAL is ever observed, halt automatic navigation and
  // order dispatch for this LIVE session. Only the user may return to DEMO.
  private var realAccountSafetyStop517 = false
  @Volatile private var resumeAfterChooser771 = false
  @Volatile private var accountRecheckPending = false
  // 513: the user's LIVE authorization keeps the ROBOT ARMED in scan mode
  // through FX rotation, pending receipts and temporary accessibility gaps.
  // Distinct from autoDemoArmed, which is the STRICT permission to dispatch
  // ONE verified QT DEMO order on the CURRENT chart. Never arm real trading.
  private var robotArmedContinuously513 = false
  private var autoDemoSessionRequested = false
  private var autoDemoSessionConsumed = false
  private var demoOrderVerificationReason: String? = null
  private var autoDemoSessionEndAt = 0L
  // 546: read-only, session-scoped diagnostics. These never authorize orders.
  private var demoDiagConfirmedShocks546 = 0
  private var demoDiagConfirmedTrends547 = 0
  private var demoDiagMaxObservedDepth548 = 0
  private var lastFxRotationMismatch548 = "AȘTEPT CONFIRMAREA PERECHII"
  // 549: Read-only per-pair evidence. Never used by a trade/order gate.
  private var chartDwellStartedAt549 = 0L
  private var currentDwellPair549 = ""
  private var channelScanDeadline558 = 0L
  private var chartIdentityGeneration560 = 0L
  private var channelScanReason561 = "AȘTEPT CADRE"
  private var staircaseLabel574 = ""
  private var staircaseDominant593 = "NEUTRAL"
  private var staircaseScoreText576: TextView? = null
  private var staircaseScore576 = -1
  private val expireStaircaseScore576 = Runnable {
    staircaseScore576 = -1
    staircaseScoreText576?.text = "BREAKOUT —/100"
  }
  private var staircaseAt574 = 0L
  private var staircasePair574 = ""
  private var staircaseEpoch574 = -1L
  private fun clearStaircase574() {
    mainHandler.removeCallbacks(expireStaircaseScore576)
    staircaseScore576 = -1
    staircaseScoreText576?.text = "BREAKOUT —/100"
    staircaseLabel574 = ""
    staircaseDominant593 = "NEUTRAL"
    staircaseAt574 = 0L
    staircasePair574 = ""
    staircaseEpoch574 = -1L
  }
  private fun freshStaircase574(now: Long): Boolean = staircaseLabel574.isNotBlank() &&
    now-staircaseAt574 in 0L..2500L && staircaseEpoch574 == marketEpoch &&
    staircasePair574 == currentPair(now) && !fxRotationNavigating &&
    (try { channelDisplayAllowed555() } catch (_: Throwable) { false })
  private var channelScanFrames561 = 0
  private var channelLastScan561 = ""
  private var channelWatchDirection561 = ""
  private fun channelReason561(status: String, count: Int): String = when(status) {
    "WATCH","OBSERVED" -> "STRUCTURĂ • CONFIRM"
    "INSUFFICIENT_CANDLES","INSUFFICIENT_CONTIGUOUS_CANDLES" -> "LUMÂNĂRI $count/21"
    "SIMPLE632" -> "STRUCTURĂ NECONFIRMATĂ • $count LUM."
    "LIVE_CANDLE_UNVERIFIED" -> "LUMÂNARE ACTIVĂ NECITITĂ"
    "NO_CHANNEL_SIGNAL" -> "FĂRĂ BREAKOUT"
    "CHANNEL_OUTSIDE_FRAME" -> "CANAL ÎN AFARA CADRULUI"
    "AMBIGUOUS_SPACING" -> "DISTANȚE NECONFIRMATE"
    "M5_REQUIRED" -> "M5 NECONFIRMAT"
    "INVALID_FRAME","OPTICAL_ERROR" -> "CADRU NECITIBIL"
    else -> "FĂRĂ CADRU CHANNEL"
  }
  private var contraryStart587 = 0L
  private var contraryLast587 = 0L
  private var channelWatchUntil558 = 0L
  // SA704: observation only, never order authorization.
  private var nearWatchLast704 = 0L
  private val nearWatchLimit704 = 300_000L
  private val nearWatchGrace704 = 8_000L
  // SA707: one bounded recheck for a strictly valid zone still visible at
  // the end of the normal scan. This NEVER authorizes an order.
  private val zoneRecheckLimit707 = 8_000L
  private var zoneRecheckUsed707 = false
  private var strictZoneAt707 = 0L
  private var strictZoneFirst707 = 0L
  private var strictZoneKey707 = ""
  private var strictZoneLine707: Line624? = null

  // Distance is measured in the existing optical body's scale, not a time
  // prediction. Only a genuine approach, or a fresh valid crossing, can
  // justify an extended watch. Entry validation remains SA702 unchanged.
  private fun nearReference704(evidence: JSONObject?): Boolean {
    if (evidence == null || !evidence.optBoolean("trend702",false) ||
        evidence.optBoolean("late617",false)) return false
    val departure = evidence.optDouble("departure650",Double.NaN)
    val maxDeparture = evidence.optDouble("maxDeparture650",Double.NaN)
    if (!departure.isFinite() || !maxDeparture.isFinite() || maxDeparture <= 0.0) return false
    val side = evidence.optString("side","NONE")
    if (side in listOf("BUY","SELL")) return departure in 0.0..maxDeparture
    return evidence.optBoolean("approach701",false) &&
      departure in (-2.0*maxDeparture)..0.0
  }
  // Separate WATCH eligibility from exact intra-candle entry eligibility.
  // A fresh aligned structural zone within roughly two median body widths
  // on the approach side can be monitored, even before approach701 is true.
  // Already-departed/late or malformed levels are never watched.
  private fun watchCandidate707(evidence: JSONObject?): Boolean {
    if(evidence==null || !evidence.optBoolean("trend702",false) ||
       evidence.optBoolean("late617",false)) return false
    val departure=evidence.optDouble("departure650",Double.NaN)
    val maxDeparture=evidence.optDouble("maxDeparture650",Double.NaN)
    if(!departure.isFinite() || !maxDeparture.isFinite() || maxDeparture<=0.0 ||
       evidence.optString("trend") !in listOf("UP","DOWN")) return false
    return departure in (-4.0*maxDeparture)..maxDeparture
  }
  private var channelScanKey558 = ""
  private var channelScanFirst558 = 0L
  private var channelScanLast558 = 0L
  private var channelScanFrame558 = -1L
  private var channelScanQualified558 = false
  private fun resetChannelScan558() {
    channelScanKey558 = ""
    channelScanFirst558 = 0L
    channelScanLast558 = 0L
    channelScanFrame558 = -1L
    channelScanQualified558 = false
  }
  private fun clearChannelPhase558() {
    contraryStart587 = 0L
    contraryLast587 = 0L
    clearStaircase574()
    resetChannelScan558()
    channelScanDeadline558 = 0L
    channelWatchUntil558 = 0L
    nearWatchLast704 = 0L
    zoneRecheckUsed707 = false
    strictZoneAt707 = 0L
    strictZoneFirst707 = 0L
    strictZoneKey707 = ""
    strictZoneLine707 = null
  }
  private fun channelWatchActive558(): Boolean {
    val elapsed = android.os.SystemClock.elapsedRealtime()
    return !fxRotationNavigating && channelWatchUntil558 > elapsed &&
      currentDwellPair549 == currentPair(System.currentTimeMillis())
  }
  private fun recordChannelScan558(key: String, frame: Long, elapsed: Long) {
    if (channelScanDeadline558 <= 0L || elapsed > channelScanDeadline558 ||
        channelWatchUntil558 > 0L) return
    if (key.isEmpty()) {
      // Allow a short optical gap while a fresh same-direction candidate
      // is being measured. The dwell gate independently requires freshness.
      if(channelScanLast558==0L || elapsed-channelScanLast558>3000L) resetChannelScan558()
      return
    }
    if (frame == channelScanFrame558) return
    if (key != channelScanKey558 || elapsed-channelScanLast558 > 6_000L) {
      resetChannelScan558()
      channelScanKey558 = key
      channelScanFirst558 = elapsed
    }
    channelScanFrame558 = frame
    channelScanLast558 = elapsed
    if (elapsed-channelScanFirst558 >= 1500L) channelScanQualified558 = true
  }
  private var pairAnalysisFrames549 = 0
  private var lastShockReject549 = "AȘTEAPTĂ DATE"
  private var lastTrendReject549 = "AȘTEAPTĂ DATE"
  private var lastCompletedPair549 = "FĂRĂ PERECHE ANALIZATĂ"
  private var demoDiagPreflightEverReady546 = false
  private var demoDiagGestureChecks546 = 0
  private var demoDiagLastGesture546 = "FĂRĂ VERIFICARE GEST"
  // 552: diagnostic-only, explicitly initiated once by a TWO-TAP user action.
  // Never trigger a broker order from this field, without user confirmation.
  private var manualDemoTapStatus552: String? = null
  // True only in the user-triggered diagnostic. Blocks automatic entries.
  private var manualDemoDiagnosticActive552 = false
  // Wall-clock start of the currently authorized, verified DEMO entry cycle.
  // A BIP from before this boundary must never become a broker order.
  private var autoDemoEntryCycleStartedAt = 0L
  // Dedicated 386 TEST BUILD. A single QT Demo BUY (1 USD) may be attempted
  // in the first 60s of an explicitly started LIVE capture, WITHOUT SHOCK.
  // A successful attempt is consumed persistently; NO ordinary SHOCK orders
  // run in this diagnostic build. Never tap when Android cannot verify demo.
  private var demoClickTestPending = false
  private var demoClickTestUntil = 0L
  private var demoClickTestLastCheck = 0L
  private var demoClickMonitorRunning = false
  private val demoClickTestPrefs = "scalp_atlas_demo_click_test_398"
  private val autoShockAttemptPrefs = "scalp_atlas_demo_shock_400"
  private val sell404TestPrefs = "scalp_atlas_sell_pilot_404"
  private var sell404Diagnostic: String? = null
  // 399: REAL/DEMO visible-account checks are read-only. No REAL gesture path.
  private var brokerAccountMonitorRunning = false
  private var lastBrokerAccountStatus = ""
  private var lastDemoTradeStatus = "ÎNCHIDERE NECONFIRMATĂ"
  // 409: two separate broker reads of Transactions > Open > explicitly empty.
  // This is deliberately NOT inferred from a missing badge on the chart.
  private var demoEmptyReviewReads = 0
  private var demoEmptyReviewFirstAt = 0L
  private var lastAutoDemoHistoryNavAt = 0L
  // 418: Keep the last history-navigation outcome visible in the compact
  // panel. The analyzer refreshes frequently and otherwise overwrites it
  // with the generic last read-only page error from the CHART screen.
  private var lastAutoDemoHistoryNavStatus = ""
  private var lastAutoDemoHistoryNavStatusAt = 0L
  // 431: Do not mistake an Android-accepted navigation tap for a broker
  // page transition. Three failed page transitions stop automatic attempts
  // at opening history; only a verified QT Demo history page resets this.
  // This NEVER clears an old trade marker or unlocks an order.
  private var historyNavPending431 = false
  private var historyNavPendingAt431 = 0L
  private var historyNavFailed431 = 0
  private var historyNavStalled431 = false
  // 441: navigation failures pause scanning briefly but do not permanently
  // prohibit verified, read-only history navigation. NEVER clear old trades.
  private var historyNavStallSince441 = 0L
  // 432: two independent LIVE OCR reads of the lower-left broker
  // "Tranzacții" NAV LABEL. Never infer a control from fixed coordinates.
  @Volatile private var historyNavOcrAt432 = 0L
  @Volatile private var historyNavOcrPackage432: String? = null
  @Volatile private var historyNavOcrX432 = -1f
  @Volatile private var historyNavOcrY432 = -1f
  @Volatile private var historyNavOcrSamples432 = 0
  // 433: Distinguish the broker's history page from an active price chart.
  // History pairs are OLD trades, never a current broker instrument.
  // Only MediaProjection OCR of the page title AND both history tabs
  // can set this. The history mode expires without fresh visual evidence.
  @Volatile private var historyPageVisible433 = false
  @Volatile private var historyPageLastSeen433 = 0L
  @Volatile private var historyPageTab433 = "NECUNOSCUT"
  // 437: A recently observed, individually identified CLOSED DEMO receipt
  // must have TWO independent live OCR reads, and is never an order itself.
  private data class ClosedDetail437(
    val brokerPackage: String,
    val pair: String,
    val positionId: String,
    val stakeCents: Long,
    val payoutPercent: Int,
    val netProfitCents: Long,
    val side: String,
    val openedSecondsOfDay: Int
  )
  private var firstClosedDetail437: ClosedDetail437? = null
  private var firstClosedDetailAt437 = 0L
  @Volatile private var verifiedClosedDetail437: ClosedDetail437? = null
  @Volatile private var verifiedClosedDetailAt437 = 0L
  // 438: OCR-derived CLOSED row coordinates are navigation hints only.
  // They cannot count as a transaction receipt or release a prior lock.
  @Volatile private var closedRowAt438 = 0L
  @Volatile private var closedRowX438 = -1f
  @Volatile private var closedRowY438 = -1f
  @Volatile private var closedRowSamples438 = 0
  private var lastClosedRowTapAt438 = 0L
  // 458: At most ONE closed-row probe per persisted DEMO attempt.
  // If it cannot produce a unique authenticated receipt, switch to OPEN
  // and verify zero positions rather than clicking completed trades again.
  private var closedRowProbeKey458: String? = null
  private var openTabFirstObservedAt458 = 0L
  // 454: An unmatched CLOSED-history page must not trap the G24 broker
  // indefinitely. These timers authorize navigation ONLY, never a trade.
  private var closedListFirstObservedAt454 = 0L
  private var lastClosedListOpenNavAt454 = 0L
  // 457: Navigation is not settlement. A bounded history read should
  // leave the user on the chart, while the unverified old ID stays locked.
  private var lastPerspectiveReturnAttempt457 = 0L
  private var historyReturnPauseUntil457 = 0L
  @Volatile private var perspectiveOcrAt457 = 0L
  @Volatile private var perspectiveOcrPackage457: String? = null
  @Volatile private var perspectiveOcrX457 = -1f
  @Volatile private var perspectiveOcrY457 = -1f
  @Volatile private var perspectiveOcrSamples457 = 0
  private var lastVerifiedDetailBackId438: String? = null
  // 442: One CLOSED-history scan per outstanding DEMO attempt in a bounded
  // interval. Navigation is not settlement proof, and this cooldown NEVER
  // changes the saved attempted flag, ledger, or position gate.
  private var lastClosedHistoryScanAt442 = 0L
  private var lastClosedHistoryScanKey442: String? = null
  private val closedHistoryScanPauseMs442 = 180_000L
  // 455: Each actual OCR-targeted OPEN-tab gesture must be followed by
  // independent VISUAL proof of a changed tab. Android's ACTION_CLICK
  // returning true alone is never proof of a Pocket Option page change.
  // Three failed navigation attempts cap the loop until the LIVE session
  // or broker page is explicitly restarted; this never arms an order.
  private var lastOpenTabNavigationAt455 = 0L
  private var openTabNavigationAttempts455 = 0

  // 435: independently observed OPEN-tab LABEL, not a fixed touch point.
  @Volatile private var historyOpenOcrAt435 = 0L
  @Volatile private var historyOpenOcrX435 = -1f
  @Volatile private var historyOpenOcrY435 = -1f
  @Volatile private var historyOpenOcrCount435 = 0
  // 424: background QT Demo amount preparation. It is eligible only after
  // a broker receipt has updated the independent recovery ledger.
  private var lastAutoDemoStakeEditAt = 0L
  private var lastAutoDemoStakeEditResult = ""
  private var lastAutoDemoStakeEditResultAt = 0L
  // 425: read-only Closed-tab evidence review, never an inferred WIN/LOSS.
  private var closedHistoryInspectionInProgress = false
  private var lastClosedInspectionDiagnostic = ""
  private var lastClosedInspectionAt = 0L
  // 410: QT Demo can disappear from the header on Transactions > Open.
  // Retain a short read-only proof for the SAME broker package only.
  // Broker ORDER preflight still requires a fresh visible QT Demo header.
  private var verifiedDemoAccountAt = 0L
  private var verifiedDemoAccountPackage: String? = null
  // 414: Two independent OCR reads of the ACTUAL broker Transactions > Open
  // screen, with an explicit no-open-trades message and selected Open tab.
  // A stale screenshot or an unknown broker can never clear old order safety.
  @Volatile private var lastEmptyOpenOcrAt = 0L
  @Volatile private var lastEmptyOpenOcrPackage: String? = null
  @Volatile private var emptyOpenOcrConsecutive = 0
  @Volatile private var lastOpenTabVisualAt429 = 0L
  @Volatile private var lastOpenTabVisualPackage429: String? = null
  @Volatile private var openTabVisualConsecutive429 = 0
  @Volatile private var lastClosedTabVisualAt = 0L
  @Volatile private var lastClosedTabVisualPackage: String? = null
  @Volatile private var closedTabVisualConsecutive = 0
  private val tradePositionGate = TradePositionGate()
  // 421: DEMO recovery calculator is read-only until a broker CLOSED receipt
  // with matching position ID and audited WIN/LOSS can be verified.
  // Never turn an Android gesture or an empty Open tab into a trade result.
  private val demoRecoveryLedger by lazy {
    DemoRecoveryLedger(getSharedPreferences("scalp_atlas_demo_recovery_421", Context.MODE_PRIVATE))
  }
  private var autoDemoLastPreflightAt = 0L
  // Read-only reason shown even while the advanced diagnostics are hidden.
  private var lastShockOrderStatus: String? = null
  private var executorReject613 = ""
  private var executorRejectLock613 = 0L
  private var autoDemoLastPreflightReason = "AȘTEAPTĂ VERIFICAREA"
  private var autoDemoArmed = false
  private var autoDemoMarket: String? = null
  private var autoDemoLockedAt = 0L
  private var autoDemoExpiry = 0L
  private var autoDemoRow: LinearLayout? = null
  private var autoDemoButton: TextView? = null
  private var onePairEvalAutoPending = false
  private lateinit var journal: SignalJournal
  private lateinit var liveTest: LiveTestMonitor
  private var lastTestStatusAt = 0L
  @Volatile private var keepScreenForTest = false
  @Volatile private var latestMarket = "NEIDENTIFICAT"
  @Volatile private var latestMarketAt = 0L
  @Volatile private var marketVerified = false
  @Volatile private var marketLabelAmbiguous = false
  @Volatile private var marketStableAt = 0L
  @Volatile private var marketEpoch = 0L
  private var pendingMarket: String? = null
  private var pendingMarketCount = 0
  private var pendingMarketAt = 0L
  private var pendingMarketSince = 0L
  @Volatile private var frameMarketEpoch = -1L
  @Volatile private var frameMarket = "NEIDENTIFICAT"
  @Volatile private var latestChartJpegBytes: ByteArray? = null

  private var mediaProjection: MediaProjection? = null
  private var virtualDisplay: VirtualDisplay? = null
  private var imageReader: ImageReader? = null
  private var captureThread: HandlerThread? = null
  private var captureHandler: Handler? = null

  private var analyzerWebView: WebView? = null
  @Volatile private var analyzerReady = false
  // 504: a long-lived LIVE capture can continue delivering screenshots
  // after the embedded WebView analyzer has stopped returning results.
  // Reload ONLY that private engine, never Pocket Option/the broker page.
  @Volatile private var analyzerLoadingAt504 = 0L
  @Volatile private var analyzerLastReloadAt504 = 0L
  @Volatile private var analysisBusy = false
  @Volatile private var analysisStartedAt = 0L
  @Volatile private var lastFrameAt = 0L
  @Volatile private var lastCapturedImageAt = 0L
  @Volatile private var lastAnalysisResultAt = 0L
  @Volatile private var lastFreezeNoticeAt = 0L
  private var lastRenderedSignal = ""
  @Volatile private var lastShockQuality = 0
  // Only measured live-candle shock RETRACEMENT is displayed as percentage.
  @Volatile private var observedShockPercent = 0
  @Volatile private var observedShockAt = 0L
  @Volatile private var observedShockDurationMs = 0L
  @Volatile private var lastConfirmedShockDurationMs = 0L
  @Volatile private var observedTrendDirection = "NONE"
  @Volatile private var observedTrendMeasured = false
  // Diagnostic only: verified prior candle bodies, 0..3; no order implication.
  @Volatile private var observedTrendHistoryCount = 0
  @Volatile private var observedTrendStrengthPercent = 0
  @Volatile private var observedTrendPoints = floatArrayOf()
  @Volatile private var observedTrendAt = 0L
  @Volatile private var lastConfirmedShockPercent = 0
  @Volatile private var lastConfirmedScalpPercent = 0
  @Volatile private var lastConfirmedSimple553 = false
  private var demoDiagConfirmedSimple553 = 0
  @Volatile private var activeStrategy = "NONE"
  @Volatile private var observedWickPercent = 0
  @Volatile private var observedWickAt = 0L
  @Volatile private var shockBlocker = "AȘTEAPTĂ DATE"
  @Volatile private var scalpBlocker = "AȘTEAPTĂ DATE"
  @Volatile private var observedCandleDirection = "NONE"
  @Volatile private var observedOpticalQuality = 0
  @Volatile private var observedCandleAt = 0L
  @Volatile private var observedBodyPx = 24
  @Volatile private var observedUpperWickPx = 8
  @Volatile private var observedLowerWickPx = 8
  private var lastRenderedDetails = ""
  private var lastRenderedModel = ""
  private var lastRenderedCounterAt = 0L
  @Volatile private var activeFrameId = -1L
  @Volatile private var previousVisualSample: IntArray? = null
  @Volatile private var lastVisualChangeAt = 0L
  @Volatile private var frameCount = 0L
  @Volatile private var resultCount = 0L
  @Volatile private var errorCount = 0L
  // Lightweight LIVE heartbeat for the MAIN app screen only; no screenshots
  // or personal broker information are persisted as diagnostic data.
  private var lastDiagnosticWriteAt = 0L
  private var lastDiagnosticStage = ""

  private var candidateDir: String? = null
  private var candidateStrategy: String? = null
  private var candidateChannelKey557 = ""
  private var candidateCount = 0
  private var candidateLastAt = 0L
  private var candidateFrame611 = -1L
  private var candidateCapturedAt611 = 0L
  private var candidateLastSeenAt = 0L
  private var candidateStartedAt = 0L
  private var lockedDir: String? = null
  private var lockedUntil = 0L
  private var lockedAt = 0L
  private var lockedPair610 = ""
  private var lockedEpoch610 = -1L
  @Volatile private var selectedTimeframe = "M10"
  @Volatile private var tfAutomatic = true
  @Volatile private var tfVerified = false
  @Volatile private var confirmedTfAt = 0L
  @Volatile private var lastOcrAttemptAt = 0L
  @Volatile private var lastTfStatusAt = 0L
  @Volatile private var ocrBusy = false
  private var pendingTf: String? = null
  private var pendingTfCount = 0
  private var pendingTfAt = 0L
  private var manualTfMismatchCount = 0
  private var manualTfMismatchAt = 0L
  @Volatile private var manualTfConflict = false
  private val ocrRecognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
  // A separate recognizer for tiny M5/M10/M15 labels on the right chart axis.
  // The fallback only reads visible pixels; it never guesses a timeframe.
  private val tfCropOcrRecognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
  // 403: separate enlarged OCR for the visible broker instrument selector.
  private val pairCropOcrRecognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
  @Volatile private var pairCropBusy = false
  private var lastPairCropAttemptAt = 0L
  @Volatile private var tfCropBusy = false
  private var lastTfCropAttemptAt = 0L
  @Volatile private var lastTfOcrSource = "NECONFIRMAT"
  @Volatile private var chartZone = 1
  // SA710: sound is independent of every analysis/order gate.
  private enum class AudioMode710(val label: String, val icon: String) {
    SILENT("Silențios • mod noapte", "🔕"),
    BIP("Bip clasic", "🔔"),
    ALINA("Voce Alina", "🔔"),
    CLAUDIA("Voce Claudia", "🔔")
  }
  @Volatile private var audioMode710 = AudioMode710.BIP
  private val bellEnabled: Boolean get() = audioMode710 != AudioMode710.SILENT
  private val bellPrefsName = "scalp_atlas_327"
  private val bellPrefsKey = "bell_enabled"
  private val audioModeKey710 = "audio_mode_710"
  private var bellControl: TextView? = null
  private var audioOptions710: LinearLayout? = null
  private val audioOptionViews710 = mutableMapOf<AudioMode710, TextView>()
  // All player/queue access is serialized on the main looper. Epoch invalidates
  // pending playback across any change of mode, including a fast mute/unmute.
  @Volatile private var audioEpoch710 = 0L
  private data class AudioRequest710(val resource: Int, val vibrate: Boolean)
  private val audioQueue710 = java.util.ArrayDeque<AudioRequest710>()
  private var audioPlayer710: MediaPlayer? = null
  private var tfControl: TextView? = null
  private var chartControl: TextView? = null

  /**
   * Reset unfinished analysis when the screen or OCR is temporarily unavailable.
   *
   * IMPORTANT: Never cancel an already-confirmed alert here. Android OCR can
   * temporarily lose the M5 label, and a frozen/occluded region can recover.
   * Clearing the lock used to produce SELL then AȘTEAPTĂ BUY seconds later.
   * Only handleResult() may expire the confirmed lock after lockedUntil.
   */
  private fun resetSignalState() {
    clearEntryColor578()
    previousCrossing701 = null
    clearStaircase574()
    resetChannelScan558()
    candidateChannelKey557 = ""
    // Temporary OCR reset invalidates signals, not the last visual levels.
    observedShockPercent = 0
    observedShockAt = 0L
    observedShockDurationMs = 0L
    observedTrendDirection = "NONE"
    observedTrendMeasured = false
    observedTrendHistoryCount = 0
    observedTrendStrengthPercent = 0
    observedTrendPoints = floatArrayOf()
    observedTrendAt = 0L
    observedWickPercent = 0
    observedWickAt = 0L
    shockBlocker = "AȘTEAPTĂ DATE"
    scalpBlocker = "AȘTEAPTĂ DATE"
    observedCandleDirection = "NONE"
    observedOpticalQuality = 0
    observedCandleAt = 0L
    observedBodyPx = 24
    observedUpperWickPx = 8
    observedLowerWickPx = 8
    candidateDir = null
    candidateStrategy = null
    candidateCount = 0
    candidateLastAt = 0L
    candidateLastSeenAt = 0L
    candidateStartedAt = 0L
    analysisBusy = false
    activeFrameId = -1L
  }

  /**
   * A new pair must not inherit unfinished candidates, optical samples, or
   * trend readings. A confirmed 5-minute alert lock stays GLOBAL on the phone:
   * changing instruments must not start a second concurrent DEMO trade.
   */
  private fun clearOnInstrumentChange() {
    marketLabelAmbiguous = false
    resetSignalState()
    // Never clear lockedDir/lockedUntil when the observed broker pair changes.
    // They expire inside handleResult(), not from instrument switching.
    resetVisualBaseline()
    marketEpoch += 1L
    if(cfCollect720){cfM5At713=0L;cfM5First713=0L;cfSentBuy713=-1;cfSentAt713=0L;cfPriceOnlyRetry719=false;cfCore713.invalidate("IDENTITATE SCHIMBATĂ")}
    clearChannelMarker555()
  }

  private fun currentPair(now: Long): String =
    if (marketVerified && !marketLabelAmbiguous && !fxRotationNavigating &&
        now - latestMarketAt in 0L..MARKET_STALE_MS)
      latestMarket else "NEIDENTIFICAT"

  private fun pairReady(now: Long): Boolean =
    marketVerified && !marketLabelAmbiguous && !fxRotationNavigating &&
      now - latestMarketAt in 0L..MARKET_STALE_MS &&
      now - marketStableAt >= MARKET_SETTLE_MS

  private fun resetVisualBaseline() {
    previousVisualSample = null
    lastVisualChangeAt = 0L
  }

  private val mainHandler = Handler(Looper.getMainLooper())
  @Volatile private var shuttingDown = false
  private var atlas70ObservationText588 = "AȘTEAPTĂ DATE"
  private var atlas70ObservationPair588 = ""
  private var atlas70ObservationAt588 = 0L
  private var fibObservationView592: TextView? = null
  private var fibObservationText592 = "FIB OBS —"
  private var fibObservationDetail592 = "DATE OPTICE NECONFIRMATE"
  private var fibObservationPair592 = ""
  private var fibObservationEpoch592 = -1L
  private var fibObservationFrame592 = -1L
  private var fibObservationAt592 = 0L
  // SA596: isolate the existing staircase continuation path, BUY and SELL.
  // Keep research code available for rollback, but do not observe or execute it.
  private val continuationOnly596 = true
  private var reversalObservation594 = ""
  private var reversalPair594 = ""
  private var reversalEpoch594 = -1L
  private var reversalFrame594 = -1L
  private var reversalAt594 = 0L

  // Visual research only. Never consulted by the order executor.
  private fun freshReversal594(now: Long): Boolean =
    !continuationOnly596 && !shuttingDown && !fxRotationNavigating && !historyPageVisible433 &&
      !realAccountSafetyStop517 && !accountRecheckPending &&
      selectedTimeframe == "M5" && reversalPair594 == currentPair(now) &&
      reversalEpoch594 == marketEpoch && reversalFrame594 == frameCount &&
      reversalAt594 > 0L && now-reversalAt594 in 0L..2500L

  // Diagnostic display only. Never used by scan, entry, order or stake logic.
  private fun freshFibObservation592(now: Long): Boolean =
    !continuationOnly596 && !shuttingDown && !fxRotationNavigating && !historyPageVisible433 &&
      !realAccountSafetyStop517 && !accountRecheckPending &&
      selectedTimeframe == "M5" && fibObservationPair592 == currentPair(now) &&
      fibObservationEpoch592 == marketEpoch && fibObservationFrame592 == frameCount &&
      fibObservationAt592 > 0L && now-fibObservationAt592 in 0L..2500L
  private var lastRobotConnectionDiagnostic: String? = null

  override fun onCreate() {
    super.onCreate()
    activeOverlayService = this
    windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    journal = SignalJournal(this)
    liveTest = LiveTestMonitor(this)
    val soundPrefs710 = getSharedPreferences(bellPrefsName, Context.MODE_PRIVATE)
    val savedAudio710 = soundPrefs710.getString(audioModeKey710, null)
    // SA756: simple BIP only; retain explicitly muted night mode.
    audioMode710 = if(savedAudio710=="SILENT" || !soundPrefs710.getBoolean(bellPrefsKey,true))
      AudioMode710.SILENT else AudioMode710.BIP
    createNotificationChannel()
    createOverlay()
    createAnalyzer()
  }

  // Experimental shutdown: immediately disarm and detach before slow teardown.
  // Never clear the persisted broker order ledger or assume an in-flight order
  // has been cancelled by closing the overlay.
  private fun disarmAndDetach588() {
    shuttingDown = true
    stopAudio710()
    robotArmedContinuously513 = false
    autoDemoSessionRequested = false
    autoDemoSessionConsumed = true
    autoDemoArmed = false
    demoClickTestPending = false
    activeFrameId = -1L
    analysisBusy = false
    try { clearChannelMarker555() } catch (_: Throwable) {}
    val root = overlayView
    if (root != null) {
      // GONE is an independent fallback if WindowManager detachment throws.
      try { root.visibility = View.GONE } catch (_: Throwable) {}
      try { windowManager.removeViewImmediate(root) } catch (_: Throwable) {}
    }
  }

  private fun requestOverlayStop588() {
    if(cfCollect720)maybeCfCheckpoint716(true)
    try { disarmAndDetach588() } finally { stopSelf() }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (shuttingDown) {
      stopSelf()
      return START_NOT_STICKY
    }
    when (intent?.action) {
      ACTION_STOP -> {
        requestOverlayStop588()
        return START_NOT_STICKY
      }
      ACTION_CF_CSV_716 -> {
        // Only a user tap on the existing LIVE notification requests sharing.
        if (cfCollect720 && mediaProjection != null) saveCfCsv713()
        else stopSelf()
        return START_NOT_STICKY
      }
      ACTION_START -> {
        startForegroundCompat(buildNotification())
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val data = if (Build.VERSION.SDK_INT >= 33) {
          intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
          intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != 0 && data != null) {
          // 400: Starting authorized LIVE capture automatically arms SHOCK-only
          // on a strictly verified QT DEMO. It never arms QT REAL.
          // One gesture maximum per capture because a broker close receipt
          // cannot yet be read reliably. Unknown order state blocks all repeats.
          // A service restart must never bypass an unconfirmed previous
          // broker trade. This guard survives process death and app updates.
          val priorAutoShockAttempt = getSharedPreferences(
            autoShockAttemptPrefs, Context.MODE_PRIVATE
          ).getBoolean("attempted", false)
          // 405: a SELL gesture verified on the chart in v404 must not be
          // forgotten when the APK is upgraded or Android restarts.
          val priorSell404Attempt = getSharedPreferences(
            sell404TestPrefs, Context.MODE_PRIVATE
          ).getBoolean("attempted", false)
          lastShockOrderStatus = null
          demoDiagConfirmedShocks546 = 0
          demoDiagConfirmedTrends547 = 0
          demoDiagConfirmedSimple553 = 0
          demoDiagMaxObservedDepth548 = 0
          lastFxRotationMismatch548 = "AȘTEPT CONFIRMAREA PERECHII"
          chartDwellStartedAt549 = 0L
          currentDwellPair549 = ""
          pairAnalysisFrames549 = 0
          lastShockReject549 = "AȘTEAPTĂ DATE"
          lastTrendReject549 = "AȘTEAPTĂ DATE"
          lastCompletedPair549 = "FĂRĂ PERECHE ANALIZATĂ"
          demoDiagPreflightEverReady546 = false
          demoDiagGestureChecks546 = 0
          demoDiagLastGesture546 = "FĂRĂ VERIFICARE GEST"
          manualDemoTapStatus552 = null
          manualDemoDiagnosticActive552 = false
          liveDemoEnabled724 = false // arm only after LIVE and verified QT Demo
          liveDemoAutoPending726 = (!manualOnly784 && pressureVirtual722)
          liveDemoStatus724="PORNIRE AUTOMATĂ • AȘTEPT QT DEMO"
          robotArmedContinuously513 = !cfResearch713 && !pressureVirtual722
          autoDemoSessionRequested = !pressureVirtual722 && !cfResearch713 && !priorAutoShockAttempt && !priorSell404Attempt
          autoDemoSessionConsumed = priorAutoShockAttempt || priorSell404Attempt
          // SA750: restore the unresolved persistent attempt into the in-memory
          // gate after process death. READY previously made direct-zero recovery
          // unreachable even when the broker explicitly showed no positions.
          if (autoDemoSessionConsumed && tradePositionGate.state()==TradePositionGate.State.READY &&
              tradePositionGate.beginAttempt()) tradePositionGate.uncertainResult()
          autoDemoEntryCycleStartedAt = if (autoDemoSessionRequested)
            System.currentTimeMillis() else 0L
          autoDemoArmed = false
          autoDemoLastPreflightReason =
            if (autoDemoSessionConsumed)
              "TRANZACȚIE ANTERIOARĂ • ÎNCHIDERE NEVERIFICATĂ"
            else "AȘTEAPTĂ VERIFICAREA"
          demoClickTestPending = false
          demoClickTestLastCheck = 0L
          mainHandler.post {
            touchProbeStatus?.text = if (autoDemoSessionConsumed)
              "🤖 TRANZACȚIE DEMO ANTERIOARĂ • VERIFIC ÎNCHIDEREA"
            else "🤖 LIVE • PORNIRE AUTOMATĂ • QT DEMO EXCLUSIV"
          }
          // Stay eligible while the Android-authorized LIVE screen capture
          // exists. Only a user stop, OS capture revocation, or service death
          // ends it. Never create an unattended new capture permission.
          autoDemoSessionEndAt = Long.MAX_VALUE
          autoDemoLastPreflightAt = 0L
          autoDemoLockedAt = lockedAt // never trade from a preexisting signal
          // The single automated session uses the same audible confirmed SHOCK alert.
          // This is session-local; no user bell preference is overwritten.
          // Keep the user's persisted mute preference on LIVE restart.
          startProjection(resultCode, data)
          if (!cfResearch713) { retryDemoRotationAfterLiveRestart?.invoke(); startBrokerAccountMonitor() }
        } else {
          updateOverlay("AȘTEAPTĂ", "LIVE • Captură indisponibilă", "Deschide din nou modul SUPRAPUNERE")
        }
      }
    }
    return START_NOT_STICKY
  }

  // Android / Motorola can remove the MAIN activity task while the user
  // switches to Pocket Option. The foreground LIVE screen-capture session
  // is independent of that task and was explicitly started by the user.
  // Keep the already-authorized, one-shot QT Demo session ONLY while the
  // MediaProjection and overlay are still active. No restart / reauthorization
  // happens silently, and the Android "Oprește LIVE" notification always stops it.
  override fun onTaskRemoved(rootIntent: Intent?) {
    val liveCaptureActive = mediaProjection != null &&
      overlayView != null && !shuttingDown
    if (!liveCaptureActive) {
      robotArmedContinuously513 = false
      demoClickTestPending = false
      autoDemoSessionRequested = false
      autoDemoSessionConsumed = true
      autoDemoArmed = false
      autoDemoMarket = null
      autoDemoExpiry = 0L
      mainHandler.post {
        touchProbeStatus?.text = "CAPTURĂ OPRITĂ • ROBOT BLOCAT"
      }
    } else {
      // Do not reset autoDemoSessionRequested, expiry, current pair or
      // the at-most-one-order guard when the user opens the broker.
      mainHandler.post {
        touchProbeStatus?.text = when {
          autoDemoSessionConsumed -> "🤖 ARMAT • ORDIN ANTERIOR NECONFIRMAT"
          autoDemoArmed -> "🤖 ARMAT • QT DEMO • AȘTEAPTĂ ȘOC"
          robotArmedContinuously513 -> "🤖 ARMAT • SCANEZ / VERIFIC PERECHEA"
          brokerAccountMonitorRunning -> "🤖 SCANARE CONT • FĂRĂ ORDINE"
          else -> "🤖 ROBOT BLOCAT • FĂRĂ SESIUNE"
        }
      }
    }
    super.onTaskRemoved(rootIntent)
  }

  /**
   * Test build only. Check QT Demo accessibility independently of frames,
   * candle trend and SHOCK. Exactly one BUY attempt, max 5 minutes.
   * The attempt is persisted before any broker click. Never touches QT Real,
   * unknown applications, non-1-USD amounts or unverified payout.
   * A visible reason is shown if any permission/target validation fails.
   */
  /**
   * 397: One SELL demo test, not BUY-then-SELL. The user initiates the Android
   * LIVE capture, which permits one attempt within 5 minutes. Every check is
   * read-only until the final physical gesture; persistent consumption first.
   */
  /**
   * 399: The overlay follows any broker chart, while the REAL / DEMO status
   * is read-only and visible. No order gesture is reachable from this monitor.
   * Android MediaProjection authorization and the X / STOP control remain
   * the only way to start and end the foreground screen-reading session.
   */
  /**
   * 424: Connect the verified-loss recovery QUOTE to Pocket Option's actual
   * DEMO amount field, using Android Accessibility ACTION_SET_TEXT and a fresh
   * broker UI read-back. It does NOT submit orders, does NOT read a WIN/LOSS,
   * and never alters the current 1 USD broker order path.
   *
   * Without a uniquely matched broker CLOSED receipt, the ledger has no
   * verified loss and this code MUST do nothing.
   */
  // 429: The next DEMO stake is calculated from the audited ledger and
  // the actual current payout. The initial 1 USD read can use the existing
  // verified broker buttons; dynamic stakes require the editable field.
  private fun desiredVerifiedDemoStake429(pair: String): Long? {
    if (pair.isBlank() || pair == "NEIDENTIFICAT") return null
    val payout = TouchTestService.readVerifiedDemoPayoutForPair(pair)
      ?: TouchTestService.readVerifiedDemoPayoutForStake429(pair, 100L)
      ?: return null
    return demoRecoveryLedger.quote(payout).stakeCents
  }

  private fun maybePrepareAutomaticDemoRecoveryStake(nowTick: Long) {
    if (lastAutoDemoStakeEditAt > 0L &&
        nowTick - lastAutoDemoStakeEditAt in 0L..7_000L) return
    val now = System.currentTimeMillis()
    if (!autoDemoSessionRequested || autoDemoSessionConsumed ||
        !TouchTestService.ready() || closedHistoryInspectionInProgress ||
        tradePositionGate.state() != TradePositionGate.State.READY ||
        mediaProjection == null || !analyzerReady ||
        lastCapturedImageAt <= 0L ||
        now - lastCapturedImageAt !in 0L..3500L ||
        lastAnalysisResultAt <= 0L ||
        now - lastAnalysisResultAt !in 0L..5000L ||
        (lockedAt > 0L && now - lockedAt in 0L..5000L) ||
        !lastBrokerAccountStatus.startsWith("QT DEMO IDENTIFICAT")) return
    if (!pairReady(now)) return
    val pair = currentPair(now)
    if (pair == "NEIDENTIFICAT") return

    // In 424, the only source of a recovery loss is a verified broker
    // opening receipt followed by its corresponding closed receipt. There
    // is no manual/optical/timeout shortcut to change the amount.
    val verifiedPayout = TouchTestService.readVerifiedDemoPayoutForPair(pair)
      ?: return
    // A finished recovery blocks new orders until the actual broker
    // displays 1 USD again. This reset is allowed even while quote() is
    // intentionally blocked by pendingBaseStakeReset.
    val resetToBase = demoRecoveryLedger.needsBaseStakeReset()
    val next = demoRecoveryLedger.quote(verifiedPayout)
    val stake = if (resetToBase) DemoRecoveryLedger.BASE_STAKE_CENTS
      else next.stakeCents ?: return
    if (!resetToBase && (next.lossCents <= 0L || stake <= 100L)) return
    lastAutoDemoStakeEditAt = nowTick
    val result = try {
      TouchTestService.setVerifiedDemoRecoveryStakeOnBroker(pair, stake)
    } catch (error: Exception) {
      android.util.Log.e("ScalpAtlas426", "DEMO stake update blocked", error)
      "BLOCAT: MODIFICARE SUMĂ ANDROID"
    }
    lastAutoDemoStakeEditResult = result.take(100)
    lastAutoDemoStakeEditResultAt = nowTick
    // Record completed reset only AFTER a broker read-back exactly 1.00.
    val baseResetAcknowledged = resetToBase &&
      demoRecoveryLedger.acknowledgeVerifiedBaseStakeReset(
        result.startsWith("SUMĂ QT DEMO CONFIRMATĂ 1.00 USD")
      )
    // The existing order executor is still strictly 1 USD and must NOT
    // place progressively larger orders until a verified receipt bridge and
    // full dynamic order preflight are implemented and tested on DEMO.
    touchProbeStatus?.text = when {
      baseResetAcknowledged ->
        "RECUPERARE ÎNCHEIATĂ • SUMA DEMO RESTABILITĂ LA 1 USD"
      resetToBase -> "RESET 1 USD NECONFIRMAT • " + result.take(76)
      result.startsWith("SUMĂ QT DEMO CONFIRMATĂ") ->
        "SUMĂ MODIFICATĂ ÎN DEMO • TRADE RECUPERARE NEACTIVAT"
      else -> result
    }
  }

  /**
   * Match OPEN time written by the broker against the physical gesture's
   * original Android monotonic timestamp. A process restart cannot make
   * another day's same-pair/order row a valid match. A device reboot
   * invalidates the elapsed-time proof, so the app fails closed.
   */
  private fun brokerOpenTimeMatchesAttempt437(
    openedSecondsOfDay: Int,
    attemptedElapsed: Long
  ): Boolean {
    val nowElapsed = android.os.SystemClock.elapsedRealtime()
    val sinceGesture = nowElapsed - attemptedElapsed
    val expectedExpiry = attemptExpiry703(getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE))
    if (attemptedElapsed <= 0L || sinceGesture !in expectedExpiry..86_400_000L)
      return false
    val gestureWallTime = System.currentTimeMillis() - sinceGesture
    // Pocket Option's displayed trade-history clock in the G24 QT DEMO
    // screen is UTC+3, while the device can be UTC+2 in winter.
    // Comparing against the phone-local zone caused false ID mismatches.
    val calendar = java.util.Calendar.getInstance(
      java.util.TimeZone.getTimeZone("GMT+03:00")
    ).apply {
      timeInMillis = gestureWallTime
    }
    val expectedSeconds = calendar.get(java.util.Calendar.HOUR_OF_DAY) * 3600 +
      calendar.get(java.util.Calendar.MINUTE) * 60 +
      calendar.get(java.util.Calendar.SECOND)
    val distance = kotlin.math.abs(expectedSeconds - openedSecondsOfDay)
    return minOf(distance, 86400 - distance) <= 150
  }

  // History navigation is a read-only recovery step for a POSSIBLE prior
  // broker order. A touch being accepted by Android cannot be counted as a
  // page transition or authorization for a new broker gesture.
  private fun recordBrokerHistoryBottomLabelOcr432(
    result: com.google.mlkit.vision.text.Text,
    image: Bitmap,
    observedAt: Long
  ) {
    // OCR is only an auxiliary navigation sensor, never authorization for
    // a financial order or for clearing a previous uncertain trade.
    val chartVerified = lastBrokerAccountStatus.startsWith("QT DEMO IDENTIFICAT") &&
      !lastBrokerAccountStatus.contains("QT REAL") &&
      autoDemoSessionConsumed && mediaProjection != null
    val pkg = if (chartVerified)
      TouchTestService.activeDemoExecutorPackageForReview() else null
    if (!chartVerified || pkg == null ||
        pkg != verifiedDemoAccountPackage ||
        android.os.SystemClock.elapsedRealtime() - verifiedDemoAccountAt !in 0L..90_000L) {
      historyNavOcrSamples432 = 0
      historyNavOcrPackage432 = null
      return
    }
    val possible = result.textBlocks.flatMap { it.lines }.mapNotNull { line ->
      val rect = line.boundingBox ?: return@mapNotNull null
      val text = line.text.trim().replace(Regex("""\s+"""), " ")
      if (!Regex("""(?i)^(?:Tranzacții|Tranzactii|Transactions|Trades)$""").matches(text))
        return@mapNotNull null
      val x = rect.centerX().toFloat() / image.width
      val y = rect.centerY().toFloat() / image.height
      val rw = rect.width().toFloat() / image.width
      val rh = rect.height().toFloat() / image.height
      if (x !in 0.02f..0.35f || y !in 0.84f..0.975f ||
          rw <= 0f || rw > 0.27f || rh <= 0f || rh > 0.055f)
        return@mapNotNull null
      Pair(x, y)
    }
    if (possible.size != 1) {
      historyNavOcrSamples432 = 0
      historyNavOcrPackage432 = null
      return
    }
    val loc = possible.single()
    if (historyNavOcrPackage432 == pkg &&
        observedAt - historyNavOcrAt432 in 1_000L..6_500L &&
        kotlin.math.abs(loc.first - historyNavOcrX432) <= 0.028f &&
        kotlin.math.abs(loc.second - historyNavOcrY432) <= 0.018f) {
      historyNavOcrSamples432 = (historyNavOcrSamples432 + 1).coerceAtMost(3)
    } else {
      historyNavOcrSamples432 = 1
    }
    historyNavOcrX432 = loc.first
    historyNavOcrY432 = loc.second
    historyNavOcrAt432 = observedAt
    historyNavOcrPackage432 = pkg
  }

  private fun attemptBrokerOpenTabWithVisualProof455(
    verifiedDemoReview: Boolean,
    brokerPackage: String?,
    nowElapsed: Long
  ): String {
    // Read-only broker identity + two OCR reads of the REAL, visible tab;
    // only this precisely bounded, non-order tab may be physically touched.
    if (!verifiedDemoReview || brokerPackage == null ||
        brokerPackage != verifiedDemoAccountPackage ||
        !TouchTestService.confirmedDemoHistoryPageReadOnly431(verifiedDemoReview))
      return "🔒 FILA DESCHIS • ISTORIC/CONT NECONFIRMAT • FĂRĂ ORDIN"
    val openSelected455 = historyPageVisible433 &&
      historyPageTab433 == "DESCHIS" &&
      lastOpenTabVisualPackage429 == brokerPackage &&
      openTabVisualConsecutive429 >= 2 &&
      System.currentTimeMillis() - lastOpenTabVisualAt429 in 0L..5_000L
    if (openSelected455) {
      openTabNavigationAttempts455 = 0
      lastOpenTabNavigationAt455 = 0L
      return "✅ FILA DESCHIS SELECTATĂ 2/2 • VERIFIC 0 POZIȚII"
    }
    if (openTabNavigationAttempts455 >= 3)
      return "🔒 FILA DESCHIS NU SE ACTIVEAZĂ • 3 ÎNCERCĂRI • FĂRĂ ALTE APĂSĂRI"
    if (lastOpenTabNavigationAt455 > 0L &&
        nowElapsed - lastOpenTabNavigationAt455 in 0L..12_000L)
      return "🔎 FILA DESCHIS • VERIFIC VIZUAL SCHIMBAREA • NU REPET"
    val ocrConfirmed455 = historyPageVisible433 &&
      System.currentTimeMillis() - historyPageLastSeen433 in 0L..5_000L &&
      historyOpenOcrCount435 >= 2 &&
      System.currentTimeMillis() - historyOpenOcrAt435 in 0L..6_000L &&
      historyOpenOcrX435 in 0.08f..0.48f &&
      historyOpenOcrY435 in 0.15f..0.31f
    if (!ocrConfirmed455) {
      // 459: On Motorola G24 Pocket Option may draw the visible "Deschis"
      // tab as an accessible labelled control while OCR cannot stabilize
      // its bounds for two frames. Use the EXACT accessibility label and
      // its physical on-screen bounds; never tap a guessed coordinate.
      // The history screen and QT DEMO identity were verified above.
      // This is navigation ONLY. The 2/2 SELECTED OPEN visual proof and
      // independent 0-positions proof remain mandatory.
      val labelNavigation459 =
        TouchTestService.advanceDemoHistoryReviewNavigation(
          cachedDemoVerifiedOnChart = verifiedDemoReview
        )
      if (labelNavigation459.contains("FILA DESCHIS") &&
          labelNavigation459.contains("GEST TRIMIS")) {
        lastOpenTabNavigationAt455 = nowElapsed
        openTabNavigationAttempts455++
        return "🔎 FILA DESCHIS • ATINGERE FIZICĂ ETICHETĂ " +
          openTabNavigationAttempts455 + "/3 • VERIFIC PAGINA"
      }
      return "🔒 FILA DESCHIS • OCR 2/2 ȘI ETICHETĂ INDISPONIBILE • FĂRĂ APĂSARE"
    }
    lastOpenTabNavigationAt455 = nowElapsed
    openTabNavigationAttempts455++
    val touchSent455 = TouchTestService.tapVerifiedDemoOpenTabOcr435(
      brokerPackage, historyOpenOcrX435, historyOpenOcrY435,
      cachedDemoVerifiedOnChart = verifiedDemoReview
    )
    // A successfully DISPATCHED gesture is NOT evidence that Pocket Option
    // switched tabs. The next frames must confirm visually selected OPEN.
    return if (touchSent455)
      "🔎 FILA DESCHIS • ATINGERE TRIMISĂ " +
        openTabNavigationAttempts455 + "/3 • AȘTEPT ECRANUL"
    else "🔒 FILA DESCHIS • ATINGERE RESPINSĂ " +
      openTabNavigationAttempts455 + "/3 • FĂRĂ ORDIN"
  }

  /** 458: On a verified history page prefer its OCR-confirmed broker
   * "Perspective" footer over Android GLOBAL_BACK. A navigation gesture
   * never proves settlement or changes any persisted order flags. */
  private fun returnToChartAfterReview458(
    cachedDemoVerifiedOnChart: Boolean,
    ocrVerifiedHistoryPage: Boolean
  ): String {
    val pkg = TouchTestService.activeDemoExecutorPackageForReview()
    val freshHistory = historyPageVisible433 &&
      System.currentTimeMillis() - historyPageLastSeen433 in 0L..5_000L
    val freshPerspective = cachedDemoVerifiedOnChart &&
      ocrVerifiedHistoryPage && freshHistory && pkg != null &&
      perspectiveOcrPackage457 == pkg &&
      perspectiveOcrSamples457 >= 2 &&
      System.currentTimeMillis() - perspectiveOcrAt457 in 0L..6_000L
    if (freshPerspective && pkg != null) {
      val sent = TouchTestService.tapVerifiedDemoPerspectiveFooter457(
        pkg, perspectiveOcrX457, perspectiveOcrY457,
        cachedDemoVerifiedOnChart = true,
        ocrConfirmedHistoryPage = true
      )
      perspectiveOcrSamples457 = 0
      if (sent) {
        historyReturnPauseUntil457 =
          android.os.SystemClock.elapsedRealtime() + 180_000L
        return "PERSPECTIVE • GEST TRIMIS • VERIFIC GRAFIC • FĂRĂ ORDIN NOU"
      }
    }
    // Only a broker-verified HISTORY page permits the legacy Back fallback.
    return TouchTestService.returnToDemoChartAfterVerifiedEmptyReview(
      cachedDemoVerifiedOnChart, ocrVerifiedHistoryPage && freshHistory
    )
  }

  private fun navigateVerifiedDemoHistory431(
    verifiedDemoReview: Boolean,
    nowElapsed: Long
  ): String {
    // 457: After a bounded CLOSED review, leave the price chart visible
    // instead of endlessly reopening Transactions. This pauses navigation
    // only; it never resets "attempted", broker IDs, MG, or position locks.
    if (historyReturnPauseUntil457 > nowElapsed)
      return "ISTORIC DEMO • PAUZĂ NAVIGARE • GRAFIC • ORDIN VECHI BLOCAT"
    // 435: A visually selected OPEN tab verified twice by independent
    // MediaProjection frames proves that the history page IS open even
    // when broker WebView accessibility exposes no page-title nodes.
    val brokerNow435 = TouchTestService.activeDemoExecutorPackageForReview()
    // 449: Version 447 docked the overlay only AFTER the history title was
    // OCR-confirmed. On G24 the overlay itself can cover the QT Demo header
    // before navigation, preventing the verification needed to open history.
    // Dock at the START of a pending, broker-only review; this never changes
    // the order gate, ledger, result or real-account restrictions.
    if (autoDemoSessionConsumed && brokerNow435 != null)
      dockOverlayForBrokerHistory447()
    val openPageSeen435 = verifiedDemoReview && historyPageVisible433 &&
      historyPageTab433 == "DESCHIS" && brokerNow435 != null &&
      brokerNow435 == lastOpenTabVisualPackage429 &&
      openTabVisualConsecutive429 >= 2 &&
      System.currentTimeMillis() - lastOpenTabVisualAt429 in 0L..5000L &&
      System.currentTimeMillis() - historyPageLastSeen433 in 0L..5000L
    if (openPageSeen435) {
      historyNavPending431 = false
      historyNavPendingAt431 = 0L
      historyNavFailed431 = 0
      historyNavStalled431 = false
      lastAutoDemoHistoryNavStatus =
        "ISTORIC DESCHIS OCR 2/2 • VERIFIC POZIȚII DEMO"
      lastAutoDemoHistoryNavStatusAt = nowElapsed
      return lastAutoDemoHistoryNavStatus
    }
    // 439: Merely seeing the DESCHIS label is NOT evidence that the OPEN
    // tab is selected. A CLOSED page shows both labels too. Require fresh
    // MediaProjection proof that OPEN is actually selected before treating
    // an Accessibility-visible label as an opened page. This is navigation
    // only; zero-OPEN still requires its own independent two-frame proof.
    val selectedOpenPage439 = verifiedDemoReview &&
      historyPageVisible433 && historyPageTab433 == "DESCHIS" &&
      System.currentTimeMillis() - historyPageLastSeen433 in 0L..5_000L &&
      lastOpenTabVisualPackage429 == brokerNow435 &&
      System.currentTimeMillis() - lastOpenTabVisualAt429 in 0L..5_000L
    if (selectedOpenPage439 &&
        TouchTestService.confirmedDemoHistoryPageReadOnly431(verifiedDemoReview)) {
      historyNavPending431 = false
      historyNavPendingAt431 = 0L
      historyNavFailed431 = 0
      historyNavStalled431 = false
      return "ISTORIC DESCHIS CONFIRMAT • VERIFIC TRANZACȚII DEMO"
    }
    // 455: On the user's G24 screenshot the broker remains on the blue
    // "Închis" tab even after Android reports a successful ACTION_CLICK on
    // "Deschis". Stop re-clicking WebView text and use ONLY the two-frame
    // OCR physical tap followed by a visual selected-tab proof.
    val historyScreen455 = verifiedDemoReview && brokerNow435 != null &&
      brokerNow435 == verifiedDemoAccountPackage &&
      TouchTestService.confirmedDemoHistoryPageReadOnly431(verifiedDemoReview)
    if (historyScreen455) {
      val openNavigation455 = attemptBrokerOpenTabWithVisualProof455(
        verifiedDemoReview, brokerNow435, nowElapsed
      )
      lastAutoDemoHistoryNavStatus = openNavigation455
      lastAutoDemoHistoryNavStatusAt = nowElapsed
      return openNavigation455
    }
    // 442: After a CLOSED-history read we must not oscillate back to the
    // broker history on every monitor tick. Let the chart remain visible
    // during the bounded review pause. A verified new CLOSED detail is not
    // blocked from completing its OPEN-tab reconciliation.
    val old442 = getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE)
    val pendingKey442 = listOf(
      old442.getString("expectedPackage429", "").orEmpty(),
      old442.getString("expectedPair429", "").orEmpty(),
      old442.getLong("attemptedAt429", -1L).toString()
    ).joinToString("|")
    if (!historyPageVisible433 && verifiedClosedDetail437 == null &&
        old442.getBoolean("attempted", false) &&
        lastClosedHistoryScanKey442 == pendingKey442 &&
        lastClosedHistoryScanAt442 > 0L &&
        nowElapsed - lastClosedHistoryScanAt442 in 0L until closedHistoryScanPauseMs442) {
      return "ISTORIC DEMO • PAUZĂ REVERIFICARE • FĂRĂ ORDIN"
    }
    if (historyNavPending431 &&
        nowElapsed - historyNavPendingAt431 >= 7_000L) {
      historyNavPending431 = false
      historyNavFailed431++
    }
    if (historyNavFailed431 >= 3 && !historyNavStalled431) {
      historyNavStalled431 = true
      historyNavStallSince441 = nowElapsed
    }
    if (historyNavStalled431) {
      // The 431 hard latch never retried after three navigation failures,
      // even many hours later. A timed pause allows READ-ONLY re-navigation,
      // while the pending broker-order safety marker remains untouched.
      val age441 = nowElapsed - historyNavStallSince441
      if (age441 !in 0L..29_999L) {
        historyNavStalled431 = false
        historyNavFailed431 = 0
        historyNavPending431 = false
        lastAutoDemoHistoryNavAt = 0L
      } else {
        // 449: Give a readable failure reason rather than a permanent,
        // context-free padlock. This is diagnostic ONLY.
        val stalled = "BLOCAT: ISTORICUL NU SE DESCHIDE • " +
          TouchTestService.brokerWindowDiagnostic446() + " • FĂRĂ ORDIN"
        lastAutoDemoHistoryNavStatus = stalled
        lastAutoDemoHistoryNavStatusAt = nowElapsed
        return stalled
      }
    }
    if (lastAutoDemoHistoryNavAt > 0L &&
        nowElapsed - lastAutoDemoHistoryNavAt in 0L..9_999L)
      return lastAutoDemoHistoryNavStatus
    lastAutoDemoHistoryNavAt = nowElapsed
    val brokerPkg432 = TouchTestService.activeDemoExecutorPackageForReview()
    val ocrReady432 = lastBrokerAccountStatus.startsWith("QT DEMO IDENTIFICAT") &&
      brokerPkg432 != null && brokerPkg432 == verifiedDemoAccountPackage &&
      brokerPkg432 == historyNavOcrPackage432 &&
      historyNavOcrSamples432 >= 2 &&
      System.currentTimeMillis() - historyNavOcrAt432 in 0L..6_000L &&
      historyNavOcrX432 in 0.02f..0.35f &&
      historyNavOcrY432 in 0.84f..0.975f
    val navigation = if (ocrReady432) {
      val wasSent432 = TouchTestService.tapVerifiedDemoHistoryOcr432(
        brokerPkg432!!, historyNavOcrX432, historyNavOcrY432,
        cachedDemoVerifiedOnChart = verifiedDemoReview
      )
      // The OCR result is one-shot per location and may not be reused.
      historyNavOcrSamples432 = 0
      if (wasSent432) "ISTORIC AUTO • DESCHID TRANZACȚII • OCR 432"
      else "ISTORIC AUTO • CONTROL NECONFIRMAT • OCR 432"
    } else TouchTestService.advanceDemoHistoryReviewNavigation(
      cachedDemoVerifiedOnChart = verifiedDemoReview
    )
    if (navigation.startsWith("ISTORIC AUTO • DESCHID TRANZACȚII")) {
      historyNavPending431 = true
      historyNavPendingAt431 = nowElapsed
    } else if (navigation.contains("CONTROL NECONFIRMAT") ||
               navigation.contains("BLOCAT")) {
      historyNavFailed431++
    }
    if (historyNavFailed431 >= 3 && !historyNavStalled431) {
      historyNavStalled431 = true
      historyNavStallSince441 = nowElapsed
    }
    lastAutoDemoHistoryNavStatus = if (historyNavStalled431)
      "BLOCAT: ISTORICUL NU SE DESCHIDE • " +
        TouchTestService.brokerWindowDiagnostic446() + " • FĂRĂ ORDIN"
    else navigation.take(105)
    lastAutoDemoHistoryNavStatusAt = nowElapsed
    return lastAutoDemoHistoryNavStatus
  }

  /**
   * 463: Passive-only reconciliation. The robot NEVER clicks "Deschis" or
   * "Închis". If the user happens to show the exact closed detail and then
   * the explicit empty Open tab, OCR and Accessibility can verify both.
   * Nothing about chart movement, time, a gesture or account balance settles
   * a trade. This is not a substitute for a broker-supported order-status API.
   */
  private var demoEmptyReviewFirstOcr728=0L
  // SA734: one bounded, navigation-only reconciliation requested by the user.
  // Never send a broker order during this review. SA735 keeps a compact,
  // non-touchable status visible above the Transactions footer.
  @Volatile private var reviewUntil734=0L
  private var reviewPackage734:String?=null
  private var reviewRestoreAuto734=false
  private var reviewAutoAttemptWall734=-1L
  private var reviewChildren735:List<View>?=null
  private var reviewIndicator735:TextView?=null
  private fun beginDemoReview734(restoreAuto:Boolean):Boolean {
    if(pressureVirtual722)return false // SA746: exclusively the broker chart
    val now=android.os.SystemClock.elapsedRealtime()
    if(reviewUntil734>now)return true
    if(reviewChildren735!=null)return false
    if(shuttingDown || mediaProjection==null || !TouchTestService.ready() ||
       !TouchTestService.demoFxAccountInForeground() || TouchTestService.realFxAccountVisible() ||
       realAccountSafetyStop517 || accountRecheckPending)return false
    val prefs=getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE)
    if(!prefs.getBoolean("attempted",false) ||
       getSharedPreferences(sell404TestPrefs,Context.MODE_PRIVATE).getBoolean("attempted",false))return false
    val priorWall734=prefs.getLong("attemptedWallAt454",-1L)
    if(priorWall734<=0L || System.currentTimeMillis()-priorWall734<attemptExpiry703(prefs)+SETTLE_MARGIN_MS_703 ||
       !TouchTestService.priorDemoGestureCooldownComplete())return false
    val pkg=TouchTestService.activeDemoExecutorPackageForReview() ?: return false
    if(prefs.getString("expectedPackage429",null)!=pkg)return false
    val view=overlayView as? LinearLayout ?: return false
    if(view.visibility!=View.VISIBLE)return false
    val params=overlayWindowParams ?: return false
    reviewPackage734=pkg
    reviewRestoreAuto734=restoreAuto
    reviewAutoAttemptWall734=priorWall734
    reviewUntil734=now+45000L
    verifiedDemoAccountAt=now
    verifiedDemoAccountPackage=pkg
    diagnosticArm732=null
    liveDemoEnabled724=false
    liveDemoAutoPending726=false
    demoEmptyReviewReads=0
    demoEmptyReviewFirstAt=0L
    demoEmptyReviewFirstOcr728=0L
    lastEmptyOpenOcrAt=0L
    emptyOpenOcrConsecutive=0
    openTabVisualConsecutive429=0
    lastOpenTabVisualAt429=0L
    historyNavPending431=false
    historyNavPendingAt431=0L
    historyNavFailed431=0
    historyNavStalled431=false
    historyReturnPauseUntil457=0L
    lastAutoDemoHistoryNavAt=0L
    liveDemoStatus724="VERIFIC TRANZACȚII DEMO • FĂRĂ ORDINE"
    // Keep a visible status, without covering the broker footer. Keep the
    // original child views and their listeners/state; restore them unchanged.
    val children=(0 until view.childCount).map { view.getChildAt(it) }
    reviewChildren735=children
    val indicator=TextView(this).apply {
      text="SA756 • DEMO\nVERIFIC GRAFIC"
      textSize=11f
      setTextColor(Color.rgb(48,57,79))
      gravity=Gravity.CENTER
      importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    reviewIndicator735=indicator
    view.removeAllViews()
    view.addView(indicator,LinearLayout.LayoutParams(-1,dp(34)))
    params.width=dp(122)
    params.gravity=Gravity.BOTTOM or Gravity.START
    params.x=dp(5)
    params.y=dp(72)
    params.flags=params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    try {windowManager.updateViewLayout(view,params)}catch(_:Throwable){
      finishDemoReview734(false,"VERIFICARE NEPORNITĂ");return false
    }
    val deadline735=reviewUntil734
    mainHandler.postDelayed({
      if(reviewUntil734==deadline735 && !shuttingDown)
        finishDemoReview734(false,"REARMARE NECONFIRMATĂ • REVINO LA GRAFIC")
    },45000L)
    cfDiagnostic717(currentPair(System.currentTimeMillis()),System.currentTimeMillis(),now,"LIVE_DEMO_REVIEW_START")
    return true
  }
  private fun finishDemoReview734(verified:Boolean,message:String) {
    // On a failed bounded review, return only from an independently verified Demo history page.
    if(!verified && reviewPackage734!=null && reviewPackage734==TouchTestService.activeDemoExecutorPackageForReview() &&
        reviewPackage734==verifiedDemoAccountPackage && !realAccountSafetyStop517 && !accountRecheckPending &&
        !TouchTestService.realFxAccountVisible() && historyPageVisible433 &&
        TouchTestService.confirmedDemoHistoryPageReadOnly431(true)) {
      try{returnToChartAfterReview458(true,true)}catch(_:Throwable){}
    }
    val restore=reviewRestoreAuto734
    reviewUntil734=0L
    reviewPackage734=null
    reviewRestoreAuto734=false
    diagnosticStatus733=message
    diagnosticStatusUntil733=android.os.SystemClock.elapsedRealtime()+15000L
    liveDemoStatus724=message
    // Allow any verified navigation gesture to finish before restoring the dock.
    mainHandler.postDelayed({
      val view=overlayView as? LinearLayout
      val params=overlayWindowParams
      if(view!=null && params!=null && reviewUntil734==0L && !shuttingDown) {
        reviewIndicator735?.let { view.removeView(it) }
        reviewChildren735?.forEach { view.addView(it) }
        reviewIndicator735=null
        reviewChildren735=null
        params.flags=params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        positionSavedCorner498()
        try {windowManager.updateViewLayout(view,params)}catch(_:Throwable){}
      }
      if(verified && restore && !shuttingDown && !realAccountSafetyStop517 &&
         !accountRecheckPending && reviewUntil734==0L)liveDemoAutoPending726=(!manualOnly784 && true)
      updateOverlay("AȘTEAPTĂ",cfStatus713,liveDemoStatus724)
    },500L)
  }
  private fun inspectPassiveDemoProof463(
    nowElapsed: Long,
    reviewPackage: String?,
    cachedDemoVerifiedOnChart: Boolean
  ): String? {
    val prefs = getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE)
    if (!prefs.getBoolean("attempted", false)) return null
    if (getSharedPreferences(sell404TestPrefs, Context.MODE_PRIVATE)
        .getBoolean("attempted", false))
      return "463 • TEST SELL VECHI NECONFIRMAT • FĂRĂ ORDIN"
    if (!cachedDemoVerifiedOnChart ||
        reviewPackage == null || reviewPackage != verifiedDemoAccountPackage ||
        verifiedDemoAccountAt <= 0L ||
        nowElapsed - verifiedDemoAccountAt !in 0L..90_000L ||
        !historyPageVisible433 ||
        System.currentTimeMillis() - historyPageLastSeen433 !in 0L..6_000L)
      return null

    val expectedPackage = prefs.getString("expectedPackage429", null)
    val expectedPair = prefs.getString("expectedPair429", null)
    val stake = prefs.getLong("expectedStakeCents429", -1L)
    val payout = prefs.getInt("expectedPayout429", -1)
    val attemptedAt = prefs.getLong("attemptedAt429", -1L)
    if (expectedPackage != reviewPackage || expectedPair.isNullOrBlank() ||
        stake <= 0L ||
        payout !in 92..100 || attemptedAt <= 0L)
      return "463 • DETALII ORDIN VECHI INCOMPLETE • BLOCAT"

    if (historyPageTab433 != "DESCHIS") {
      val proof = verifiedClosedDetail437
      return if (proof != null &&
          System.currentTimeMillis() - verifiedClosedDetailAt437 in 0L..90_000L &&
          proof.brokerPackage == expectedPackage &&
          proof.pair == expectedPair)
        "463 • DETALIU ÎNCHIS CITIT 2/2 • LIPSEȘTE DOVADA 0 DESCHISE"
      else "463 • ISTORIC CITIT PASIV • ORDIN ÎNCĂ NEVERIFICAT"
    }

    val freshOcr = lastEmptyOpenOcrPackage == reviewPackage &&
      emptyOpenOcrConsecutive >= 2 &&
      System.currentTimeMillis() - lastEmptyOpenOcrAt in 0L..4_500L
    val selectedOpen = lastOpenTabVisualPackage429 == reviewPackage &&
      openTabVisualConsecutive429 >= 2 &&
      System.currentTimeMillis() - lastOpenTabVisualAt429 in 0L..5_000L
    // In chart-only mode, read the OPEN receipt when the user displays the
    // broker history. A badge alone is never an OPEN ID or permission to rearm.
    if(prefs.getBoolean("liveDemo724",false) && selectedOpen &&
        nowElapsed-attemptedAt in 0L..110000L && demoRecoveryLedger.verifiedOpenPositionId429()==null &&
        !TouchTestService.realFxAccountVisible()) {
      val receipt737=TouchTestService.readDoubleVerifiedDemoReceipt429(expectedPair,true,false,true)
      if(receipt737!=null && receipt737.brokerPackage==expectedPackage && receipt737.stakeCents==stake &&
          receipt737.netProfitCents==null && demoRecoveryLedger.onVerifiedDemoOpened(
            brokerAccountKey="QT_DEMO:"+expectedPackage,positionId=receipt737.positionId,
            stakeCents=stake,payoutPercent=payout,receiptIndependentlyVerified=true)) {
        try { playConfirmedEntry741(prefs.getString("expectedSide437",null),prefs.getLong("attemptedWallAt454",-1L)) } catch(_:Throwable) {}
        cfDiagnostic717(expectedPair,System.currentTimeMillis(),nowElapsed,"LIVE_DEMO_BROKER_OPEN_ID_VERIFIED_2_OF_2")
        liveDemoStatus724="ORDIN DESCHIS DEMO • ID VERIFICAT 2/2"
        diagnosticStatus733=liveDemoStatus724
        diagnosticStatusUntil733=nowElapsed+15000L
        return liveDemoStatus724
      }
    }
    if (!freshOcr || !selectedOpen) return "463 • AȘTEPT 0 DESCHISE OCR 2/2"
    val emptyRead = try {
      TouchTestService.inspectExplicitEmptyOpenDemoTabReadOnly(
        cachedDemoVerifiedOnChart = true,
        ocrVerifiedEmptyOpenTab = true
      )
    } catch (_: Throwable) { false }
    if (!emptyRead) return "463 • ZERO POZIȚII NECONFIRMAT"
    if (demoEmptyReviewReads == 0 ||
        nowElapsed - demoEmptyReviewFirstAt !in 0L..20_000L) {
      demoEmptyReviewReads = 1
      demoEmptyReviewFirstAt = nowElapsed
      demoEmptyReviewFirstOcr728=lastEmptyOpenOcrAt
      return "463 • ZERO DESCHISE 1/2 • CITIRE PASIVĂ"
    }
    if (nowElapsed - demoEmptyReviewFirstAt < 2_000L ||
        lastEmptyOpenOcrAt<=demoEmptyReviewFirstOcr728)
      return "463 • AȘTEPT A DOUA CITIRE INDEPENDENTĂ"
    demoEmptyReviewReads = 0
    demoEmptyReviewFirstAt = 0L

    // A matching closed receipt is still mandatory for settlement of any known ID.
    val closed = verifiedClosedDetail437
    // SA728: the broker explicitly confirms NO open Demo positions twice.
    // If an older gesture has no verified OPEN ID, release ONLY the slot,
    // after its configured expiry + margin and the persistent cooldown.
    // No settlement, no WIN/LOSS, no change to the stake or ledger.
    if(closed==null && pressureVirtual722) {
      val state=tradePositionGate.state()
      val priorWall=prefs.getLong("attemptedWallAt454",-1L)
      val wallAge=System.currentTimeMillis()-priorWall
      val elapsedAge=nowElapsed-attemptedAt
      val minAge=attemptExpiry703(prefs)+SETTLE_MARGIN_MS_703
      // After Android restart the old monotonic clock cannot be compared.
      // Keep at least a full conservative cooldown AFTER boot plus old wall
      // age, persistent cooldown, and independent explicit empty proof.
      val waitedAfterRestart734=nowElapsed>=max(305000L,minAge) && priorWall>0L && wallAge>=minAge
      if(demoRecoveryLedger.verifiedOpenPositionId429()!=null ||
          state==TradePositionGate.State.OPEN || state==TradePositionGate.State.SUBMITTING ||
          demoRecoveryLedger.isRecovering429() || realAccountSafetyStop517 ||
          accountRecheckPending || TouchTestService.realFxAccountVisible() ||
          priorWall<=0L || wallAge<minAge ||
          ((elapsedAge<minAge || kotlin.math.abs(wallAge-elapsedAge)>10_000L) && !waitedAfterRestart734) ||
          !TouchTestService.priorDemoGestureCooldownComplete())
        return "SA728 • ZERO DESCHISE • ORDIN VECHI ÎNCĂ BLOCAT"
      if(!tradePositionGate.brokerVerifiedEmptyDemoReview(true))
        return "SA728 • GARDĂ POZIȚIE ACTIVĂ"
      if(!prefs.edit().putBoolean("attempted",false).remove("liveDemo724")
          .remove("expectedPair429").remove("expectedPackage429")
          .remove("expectedStakeCents429").remove("expectedPayout429")
          .remove("brokerStake476").remove("expectedSide437").remove("attemptedAt429")
          .remove("expectedWallAt454").remove("attemptedWallAt454").remove("expectedExpiryMs703").commit())
        return "SA728 • BLOCAREA NU S-A SALVAT"
      autoDemoSessionConsumed=false
      autoDemoSessionRequested=false
      autoDemoArmed=false
      liveDemoStatus724="DEMO • ZERO DESCHISE CONFIRMAT • REVINO LA GRAFIC"
      cfCore713.invalidate("ZERO DESCHISE 2/2;REZULTAT NECUNOSCUT")
      return liveDemoStatus724
    }
    if(closed==null)return "463 • ZERO DESCHISE 2/2 • LIPSEȘTE ID ÎNCHIS"
    if (System.currentTimeMillis() - verifiedClosedDetailAt437 !in 0L..90_000L ||
        closed.brokerPackage != expectedPackage ||
        closed.pair != expectedPair ||
        closed.stakeCents != stake ||
        closed.payoutPercent != payout ||
        (prefs.getString("expectedSide437", null) != null &&
          prefs.getString("expectedSide437", null) != closed.side) ||
        !brokerOpenTimeMatchesAttempt437(closed.openedSecondsOfDay, attemptedAt))
      return "463 • DOVADA ÎNCHIDERII NU SE POTRIVEȘTE • BLOCAT"

    val openId = demoRecoveryLedger.verifiedOpenPositionId429()
    if (openId != null && openId != closed.positionId)
      return "463 • ID OPEN / ÎNCHIS DIFERIT • BLOCAT"
    val ledgerKey = "QT_DEMO:" + expectedPackage
    val alreadySettled = demoRecoveryLedger.alreadySettledClosedReceipt444(
      ledgerKey, closed.positionId
    )
    val manualStake = prefs.getBoolean("brokerStake476", false)
    val ledgerUpdated = if (alreadySettled) true
      else if (manualStake && openId == null) true
      else if (openId != null)
        demoRecoveryLedger.onVerifiedDemoClosed(
          ledgerKey, openId, openId + ":CLOSED", closed.netProfitCents, true
        )
      else
        demoRecoveryLedger.reconcileSettledDemoWithMissingOpen437(
          ledgerKey, closed.positionId, closed.stakeCents,
          closed.payoutPercent, closed.netProfitCents,
          uniqueClosedDetailReadTwice = true,
          zeroOpenReadTwice = true,
          exactPriorGestureTimeMatched = true
        )
    if (!ledgerUpdated) return "463 • REGISTRU DEMO NU ACCEPTĂ DOVADA • BLOCAT"

    // Exact proof and ledger are durable before clearing the gesture flag.
    val audioAttemptWall711 = prefs.getLong("attemptedWallAt454", -1L)
    val cleared = prefs.edit().putBoolean("attempted", false).remove("liveDemo724")
      .remove("expectedPair429").remove("expectedPackage429")
      .remove("expectedStakeCents429").remove("expectedPayout429")
      .remove("brokerStake476").remove("expectedSide437").remove("attemptedAt429")
      .remove("attemptedWallAt454").commit()
    if (!cleared)
      return "463 • REZULTAT CITIT, DAR BLOCAREA NU S-A SALVAT"
    if (!alreadySettled) playResultForAttempt711(closed.netProfitCents, audioAttemptWall711)

    val gateReady = when (tradePositionGate.state()) {
      TradePositionGate.State.OPEN ->
        tradePositionGate.brokerConfirmedClosed(closed.positionId, true)
      TradePositionGate.State.UNKNOWN, TradePositionGate.State.READY ->
        tradePositionGate.brokerVerifiedEmptyDemoReview(true)
      TradePositionGate.State.SUBMITTING -> false
    }
    verifiedClosedDetail437 = null
    verifiedClosedDetailAt437 = 0L
    // A verified LOSS changes the ledger, but CHART-ONLY must never run a
    // Martingale progression or submit an untested larger stake automatically.
    val canRearmBase = gateReady && (manualStake || (!demoRecoveryLedger.isRecovering429() &&
      demoRecoveryLedger.quote(payout).stakeCents == 100L))
    autoDemoSessionRequested = canRearmBase
    autoDemoSessionConsumed = !canRearmBase
    if(pressureVirtual722)liveDemoStatus724=if(canRearmBase)"ÎNCHIDERE CONFIRMATĂ • AȘTEPT SEMNAL NOU" else "ORDINE BLOCATE • FĂRĂ MG"
    autoDemoArmed = false
    autoDemoMarket = null
    autoDemoLastPreflightAt = 0L
    autoDemoLockedAt = lockedAt
    autoDemoEntryCycleStartedAt = if (canRearmBase)
      System.currentTimeMillis() else 0L
    return if (canRearmBase)
      "476 • ORDIN ÎNCHIS VERIFICAT • DEMO REACTIVAT"
    else "463 • REZULTAT VERIFICAT • NOI ORDINE BLOCATE (FĂRĂ MG)"
  }

  /**
   * 465: Unlimited count of individually preflighted $1 QT DEMO pilot attempts
   * after the persisted configured expiry and Android's gesture cooldown.
   * There is NO extra seven-minute pause and NO three-trade counter. Without
   * a broker order API the elapsed expiry is NOT proof of settlement, so
   * results remain UNKNOWN, no Martingale and no known OPEN-ID override.
   * Reject changed/unknown expiry, QT Real and mismatched account, amount,
   * pair or payout. This is ONLY an experimental DEMO simulator workflow.
   */
  // Direct chart settlement for a strictly matched single Demo gesture. This
  // releases ONLY an UNKNOWN pilot slot, never a known OPEN ID or the ledger.
  private fun tryChartCompletion742(nowElapsed:Long,pkg:String?):String? {
    val prefs=getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE)
    val attempt=prefs.getLong("attemptedWallAt454",-1L)
    val pair=prefs.getString("expectedPair429",null) ?: return null
    if(!prefs.getBoolean("attempted",false) || !prefs.getBoolean("liveDemo724",false) ||
       attempt<=0L || chartEntryWall742!=attempt || chartEntryEpoch742!=marketEpoch ||
       pkg==null || pkg!=prefs.getString("expectedPackage429",null) ||
       historyPageVisible433 || fxRotationNavigating || shuttingDown || mediaProjection==null ||
       realAccountSafetyStop517 || accountRecheckPending || closedHistoryInspectionInProgress ||
       !TouchTestService.demoFxAccountInForeground() || TouchTestService.realFxAccountVisible() ||
       TouchTestService.activeDemoExecutorPackageForReview()!=pkg || TouchTestService.readVisibleDemoPair()!=pair)
      return null
    // Any additional visible open position permanently disqualifies this attempt.
    val count=readDemoBadgeForEffect512()
    if(count!=null && count>1) {chartMultipleAttempt745=attempt;chartSingleOpenAttempt742=-1L;chartResultProof743=null}
    val proof=chartResultProof743 ?: return null
    val wall=System.currentTimeMillis();val age=wall-attempt
    val elapsedAge=nowElapsed-prefs.getLong("attemptedAt429",-1L)
    val minAge=TREND_EXPIRY_MS_703+SETTLE_MARGIN_MS_703
    val stake=prefs.getLong("expectedStakeCents429",-1L);val payout=prefs.getInt("expectedPayout429",-1)
    if(proof.attempt!=attempt || proof.pair!=pair || proof.pkg!=pkg || proof.epoch!=marketEpoch ||
       chartSingleOpenAttempt742!=attempt || chartMultipleAttempt745==attempt || prefs.getLong("expectedExpiryMs703",0L)!=TREND_EXPIRY_MS_703 ||
       wall-proof.capturedAt !in 0L..30_000L || stake !in 1L..9_999_999_999L || payout !in 92..100 ||
       (if(proof.loss) proof.gross!=0L else proof.gross<=stake || kotlin.math.abs(proof.gross-(stake*(100+payout)+50L)/100L)>1L) ||
       age !in minAge..240_000L || elapsedAge !in minAge..240_000L || kotlin.math.abs(age-elapsedAge)>10_000L ||
       !TouchTestService.priorDemoGestureCooldownComplete() ||
       demoRecoveryLedger.verifiedOpenPositionId429()!=null || demoRecoveryLedger.isRecovering429() ||
       getSharedPreferences(sell404TestPrefs,Context.MODE_PRIVATE).getBoolean("attempted",false) ||
       tradePositionGate.state()!=TradePositionGate.State.UNKNOWN) return null
    val resultLabel=if(proof.loss)"LOSS" else "WIN"
    // Footer absence alone is NEVER a result: require the matching fresh result
    // plus the prior 1/2+2/2 open count and two clear footer observations.
    if(count!=0) {chartClearAttempt742=-1L;return "$resultLabel CITIT • AȘTEPT INDICATOR LIBER"}
    if(chartClearAttempt742!=attempt || nowElapsed-chartClearRead742 !in 0L..8_000L) {
      chartClearAttempt742=attempt;chartClearRead742=nowElapsed
      return "$resultLabel CITIT • INDICATOR LIBER 1/2"
    }
    if(nowElapsed-chartClearRead742<2_000L)return "$resultLabel CITIT • AȘTEPT CITIREA 2/2"
    if(!tradePositionGate.releaseChartResultDemo742(true,true,true))return null
    if(!prefs.edit().putBoolean("attempted",false).remove("liveDemo724")
       .remove("expectedPair429").remove("expectedPackage429").remove("expectedStakeCents429")
       .remove("expectedPayout429").remove("brokerStake476").remove("expectedSide437")
       .remove("attemptedAt429").remove("attemptedWallAt454").remove("expectedExpiryMs703").commit())
      return "$resultLabel CITIT • BLOCAREA NU S-A SALVAT"
    autoDemoSessionConsumed=false;autoDemoSessionRequested=false;autoDemoArmed=false
    chartResultProof743=null;chartClearAttempt742=-1L;chartSingleOpenAttempt742=-1L
    cfCore713.invalidate("LIVE_DEMO_CHART_"+resultLabel+"_COMPLETE743")
    cfDiagnostic717(pair,wall,nowElapsed,"LIVE_DEMO_CHART_"+resultLabel+"_REARM_2_OF_2")
    liveDemoStatus724="$resultLabel PE GRAFIC • DEMO PREGĂTIT"
    diagnosticStatus733=liveDemoStatus724;diagnosticStatusUntil733=nowElapsed+15000L
    return liveDemoStatus724
  }
  // SA746: direct broker chart only. Explicit ZERO is distinct from
  // a missing marker, timeout or unknown count. Release only UNKNOWN slots.
  @Volatile private var chartFooterProbe753=false
  private var chartFooterProbeNext753=0L
  private var chartFooterProbeToken753=0L
  private var chartFooterOldFlags753=0
  private var chartFooterOldAlpha783=1f
  private fun revealChartFooter753(now:Long,pkg:String?) {
    if(directChartProof790 || !pressureVirtual722 || chartFooterProbe753 || now<chartFooterProbeNext753 ||
        shuttingDown || mediaProjection==null || fxRotationNavigating || historyPageVisible433 ||
        realAccountSafetyStop517 || accountRecheckPending || reviewChildren735!=null ||
        pkg==null || !TouchTestService.demoFxAccountInForeground() ||
        TouchTestService.realFxAccountVisible() || TouchTestService.fxListVisible(false) ||
        TouchTestService.readVisibleDemoPair()==null)return
    val prefs=getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE)
    if(!prefs.getBoolean("attempted",false) || !prefs.getBoolean("liveDemo724",false) ||
        prefs.getString("expectedPackage429",null)!=pkg)return
    val view=overlayView as? LinearLayout ?:return
    val params=overlayWindowParams?:return
    chartFooterProbe753=true
    chartFooterProbeNext753=now+18000L
    val token=++chartFooterProbeToken753
    chartFooterOldFlags753=params.flags
    reviewChildren735=(0 until view.childCount).map { view.getChildAt(it) }
    // SA783: reveal the broker footer in place, without shifting the fixed dock.
    if(simplePanel783!=null) {
      chartFooterOldAlpha783=params.alpha
      params.alpha=0f
      params.flags=params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
      simpleDockFits783=false
      try {windowManager.updateViewLayout(view,params)}catch(_:Throwable){
        restoreChartFooter753(token);return
      }
      cfDiagnostic717(currentPair(System.currentTimeMillis()),System.currentTimeMillis(),now,"LIVE_DEMO_CHART_FOOTER_REVEAL753")
      mainHandler.postDelayed({restoreChartFooter753(token)},8000L)
      return
    }
    val message=TextView(this).apply {
      text="SA791 • DEMO\nCITESC POZIȚII"
      textSize=11f;gravity=Gravity.CENTER
      setTextColor(Color.rgb(48,57,79))
      importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    reviewIndicator735=message
    view.removeAllViews()
    view.addView(message,LinearLayout.LayoutParams(-1,dp(34)))
    params.width=dp(122)
    params.gravity=Gravity.CENTER_VERTICAL or Gravity.START
    params.x=dp(5);params.y=0
    params.flags=params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
    try {windowManager.updateViewLayout(view,params)}catch(_:Throwable){
      restoreChartFooter753(token);return
    }
    cfDiagnostic717(currentPair(System.currentTimeMillis()),System.currentTimeMillis(),now,"LIVE_DEMO_CHART_FOOTER_REVEAL753")
    mainHandler.postDelayed({restoreChartFooter753(token)},8000L)
  }
  private fun restoreChartFooter753(token:Long) {
    if(!chartFooterProbe753 || token!=chartFooterProbeToken753)return
    chartFooterProbe753=false
    val view=overlayView as? LinearLayout
    val params=overlayWindowParams
    if(view!=null && params!=null && !shuttingDown) {
      if(simplePanel783!=null) {
        params.flags=chartFooterOldFlags753
        params.alpha=chartFooterOldAlpha783
        reviewIndicator735=null;reviewChildren735=null
        try{windowManager.updateViewLayout(view,params)}catch(_:Throwable){}
        view.post{refreshSimpleDock783()}
        return
      }
      reviewIndicator735?.let { view.removeView(it) }
      reviewChildren735?.forEach { view.addView(it) }
      params.flags=chartFooterOldFlags753
      reviewIndicator735=null;reviewChildren735=null
      positionSavedCorner498()
      try{windowManager.updateViewLayout(view,params)}catch(_:Throwable){}
    } else {reviewIndicator735=null;reviewChildren735=null}
  }

  private var directZeroAttempt746=-1L
  private var directZeroReadAt746=0L
  private var directZeroPair749:String?=null
  private var directZeroEpoch749=-1L
  private var directZeroDiagnostic751=""
  private fun zeroStatus751(pair:String,tick:Long,reason:String) {
    if(directZeroDiagnostic751==reason)return
    directZeroDiagnostic751=reason
    cfDiagnostic717(pair,System.currentTimeMillis(),tick,"LIVE_DEMO_RECOVERY_"+reason)
  }
  // SA795: timeout ends the chart observation pause, not the order lock.
  // Never infer that a missing broker badge means the order did not execute.
  private var navigationReleasedAttempt795=-1L
  private fun unconfirmedNavigation795(tick:Long):Boolean {
    val prefs=getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE)
    val attempt=prefs.getLong("attemptedWallAt454",-1L)
    val started=prefs.getLong("attemptedAt429",-1L)
    val elapsedAge=tick-started
    val wallAge=System.currentTimeMillis()-attempt
    if(!pressureVirtual722 || !prefs.getBoolean("attempted",false) ||
       !prefs.getBoolean("liveDemo724",false) || attempt<=0L || started<=0L ||
       chartEntryWall742!=attempt || elapsedAge<60_000L || wallAge<60_000L ||
       kotlin.math.abs(wallAge-elapsedAge)>10_000L ||
       chartSingleOpenAttempt742==attempt || chartMultipleAttempt745==attempt ||
       chartResultProof743?.attempt==attempt ||
       tradePositionGate.state()!=TradePositionGate.State.UNKNOWN ||
       demoRecoveryLedger.verifiedOpenPositionId429()!=null ||
       realAccountSafetyStop517 || accountRecheckPending || shuttingDown ||
       mediaProjection==null || !TouchTestService.demoFxAccountInForeground() ||
       TouchTestService.realFxAccountVisible() ||
       TouchTestService.activeDemoExecutorPackageForReview()!=prefs.getString("expectedPackage429",null))return false
    // Keep permission only through the already-authorized currency selector.
    // On every actual chart, recheck the broker indicator independently.
    if(TouchTestService.fxListVisible(false))return navigationReleasedAttempt795==attempt
    val raw=TouchTestService.inspectVisibleDemoOpenBadgeReadOnly()
    val allowed=raw=="QT DEMO • NR. TRANZACȚII NEVERIFICAT • NU DUBLEZ" ||
      TouchTestService.inspectVisibleDemoOpenBadgeReadOnly(requireExplicitZero746=true)=="QT DEMO • ZERO POZIȚII EXPLICIT PE GRAFIC"
    if(allowed && navigationReleasedAttempt795!=attempt) {
      navigationReleasedAttempt795=attempt
      cfDiagnostic717(prefs.getString("expectedPair429",null)?:"NEIDENTIFICAT",
        System.currentTimeMillis(),tick,"LIVE_ROTATION_60S_UNCONFIRMED795_ORDER_LOCK_RETAINED")
    }
    return allowed
  }

  private fun recoverExplicitChartZero746(nowElapsed:Long,pkg:String?):String? {
    val prefs=getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE)
    val attempt=prefs.getLong("attemptedWallAt454",-1L)
    val pair=prefs.getString("expectedPair429",null)?:return null
    val age=System.currentTimeMillis()-attempt
    val minAge=attemptExpiry703(prefs)+60_000L
    val storedTick=prefs.getLong("attemptedAt429",-1L)
    val elapsedAge=nowElapsed-storedTick
    val rebootWait749=storedTick>0L && nowElapsed>=max(305000L,minAge) &&
      (elapsedAge<0L || elapsedAge>=minAge)
    val visiblePair749=TouchTestService.readVisibleDemoPair()
    val stableClock749=storedTick>0L && elapsedAge>=minAge && kotlin.math.abs(age-elapsedAge)<=10000L
    if(!pressureVirtual722 || !prefs.getBoolean("attempted",false) || !prefs.getBoolean("liveDemo724",false) ||
        attempt<=0L || age<minAge || (!stableClock749 && !rebootWait749) ||
        pkg==null || pkg!=prefs.getString("expectedPackage429",null) ||
        historyPageVisible433 || fxRotationNavigating || shuttingDown || mediaProjection==null ||
        realAccountSafetyStop517 || accountRecheckPending || closedHistoryInspectionInProgress ||
        !TouchTestService.demoFxAccountInForeground() || TouchTestService.realFxAccountVisible() ||
        TouchTestService.activeDemoExecutorPackageForReview()!=pkg || visiblePair749==null ||
        !TouchTestService.isPreferredFxPair517(visiblePair749) ||
        !TouchTestService.priorDemoGestureCooldownComplete() ||
        demoRecoveryLedger.verifiedOpenPositionId429()!=null || demoRecoveryLedger.isRecovering429() ||
        getSharedPreferences(sell404TestPrefs,Context.MODE_PRIVATE).getBoolean("attempted",false) ||
        tradePositionGate.state()!=TradePositionGate.State.UNKNOWN) {
      directZeroAttempt746=-1L
      zeroStatus751(pair,nowElapsed,"WAIT_SAFE_CONTEXT")
      return null
    }
    if(TouchTestService.inspectVisibleDemoOpenBadgeReadOnly(requireExplicitZero746=true)!="QT DEMO • ZERO POZIȚII EXPLICIT PE GRAFIC") {
      directZeroAttempt746=-1L
      zeroStatus751(pair,nowElapsed,"WAIT_EXPLICIT_ZERO")
      return null
    }
    // The explicit open-position footer is account-wide. Require two reads on the same verified current chart.
    if(directZeroAttempt746!=attempt || directZeroPair749!=visiblePair749 || directZeroEpoch749!=marketEpoch || nowElapsed-directZeroReadAt746 !in 0L..8000L) {
      directZeroAttempt746=attempt;directZeroReadAt746=nowElapsed;directZeroPair749=visiblePair749;directZeroEpoch749=marketEpoch
      zeroStatus751(pair,nowElapsed,"EXPLICIT_ZERO_1_OF_2")
      return "ZERO POZIȚII PE GRAFIC • 1/2"
    }
    if(nowElapsed-directZeroReadAt746<2000L)return "ZERO POZIȚII PE GRAFIC • AȘTEPT 2/2"
    // This does not classify WIN or LOSS; it only releases an unknown slot.
    if(!tradePositionGate.brokerVerifiedEmptyDemoReview(true))return null
    if(!prefs.edit().putBoolean("attempted",false).remove("liveDemo724")
        .remove("expectedPair429").remove("expectedPackage429").remove("expectedStakeCents429")
        .remove("expectedPayout429").remove("brokerStake476").remove("expectedSide437")
        .remove("attemptedAt429").remove("attemptedWallAt454").remove("expectedExpiryMs703").commit())
      return "ZERO CITIT • BLOCAREA NU S-A SALVAT"
    directZeroAttempt746=-1L
    zeroStatus751(pair,nowElapsed,"EXPLICIT_ZERO_2_OF_2")
    autoDemoSessionConsumed=false;autoDemoSessionRequested=false;autoDemoArmed=false
    cfCore713.invalidate("LIVE_DEMO_EXPLICIT_CHART_ZERO_746")
    cfDiagnostic717(pair,System.currentTimeMillis(),nowElapsed,"LIVE_DEMO_EXPLICIT_CHART_ZERO_2_OF_2_UNKNOWN_RESULT746")
    liveDemoStatus724="ZERO POZIȚII CONFIRMAT PE GRAFIC • REZULTAT NECUNOSCUT"
    return liveDemoStatus724
  }

  // SA757: a timed DEMO-only release of a persisted unknown gesture, NOT a WIN/LOSS
  // or broker receipt. Never releases a known OPEN ID, positive badge, or ambiguous account.
  private var simpleClearKey757=""
  private var simpleClearTick757=0L
  private fun recoverSimpleExpiredDemo757(tick:Long,pkg:String?):String? {
    val prefs=getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE)
    val wall=prefs.getLong("attemptedWallAt454",-1L)
    val start=prefs.getLong("attemptedAt429",-1L)
    val age=System.currentTimeMillis()-wall
    val elapsed=tick-start
    val pair=TouchTestService.readVisibleDemoPair()
    fun waitForSafety():String? { simpleClearKey757="";simpleClearTick757=0L;return null }
    if(!pressureVirtual722 || !prefs.getBoolean("attempted",false) || !prefs.getBoolean("liveDemo724",false) ||
       prefs.getLong("expectedExpiryMs703",0L)!=TREND_EXPIRY_MS_703 || wall<=0L || start<=0L ||
       age<190_000L || !((elapsed>=190_000L && kotlin.math.abs(age-elapsed)<=10_000L) ||
          (tick>=240_000L && elapsed<0L && age>=240_000L)) ||
       pkg==null || pkg!=prefs.getString("expectedPackage429",null) ||
       pair==null || historyPageVisible433 || fxRotationNavigating || shuttingDown || mediaProjection==null ||
       realAccountSafetyStop517 || accountRecheckPending || closedHistoryInspectionInProgress ||
       !TouchTestService.demoFxAccountInForeground() || TouchTestService.realFxAccountVisible() ||
       TouchTestService.activeDemoExecutorPackageForReview()!=pkg || TouchTestService.fxListVisible(false) ||
       !TouchTestService.priorDemoGestureCooldownComplete() ||
       demoRecoveryLedger.verifiedOpenPositionId429()!=null || demoRecoveryLedger.isRecovering429() ||
       getSharedPreferences(sell404TestPrefs,Context.MODE_PRIVATE).getBoolean("attempted",false) ||
       tradePositionGate.state()!=TradePositionGate.State.UNKNOWN ||
       TouchTestService.inspectVisibleDemoOpenBadgeReadOnly(requireClearFooter757=true)!="QT DEMO • FOOTER LIBER 757")return waitForSafety()
    val key="$pkg|$wall|$pair|$marketEpoch"
    if(simpleClearKey757!=key || tick-simpleClearTick757 !in 0L..8000L) {
      simpleClearKey757=key;simpleClearTick757=tick;return "AȘTEPT A DOUA CITIRE DEMO"
    }
    if(tick-simpleClearTick757<2000L)return "AȘTEPT A DOUA CITIRE DEMO"
    if(!tradePositionGate.releaseUnknownGestureForExpiredDemoPilot464(true,true,true))return waitForSafety()
    if(!prefs.edit().putBoolean("attempted",false).remove("liveDemo724")
       .remove("expectedPair429").remove("expectedPackage429").remove("expectedStakeCents429")
       .remove("expectedPayout429").remove("brokerStake476").remove("expectedSide437")
       .remove("attemptedAt429").remove("attemptedWallAt454").remove("expectedExpiryMs703").commit()) {
      if(tradePositionGate.beginAttempt())tradePositionGate.uncertainResult()
      return waitForSafety()
    }
    simpleClearKey757="";simpleClearTick757=0L
    autoDemoSessionConsumed=false;autoDemoSessionRequested=false;autoDemoArmed=false
    cfCore713.invalidate("LIVE_DEMO_TIMED_REARM757")
    cfDiagnostic717(pair,System.currentTimeMillis(),tick,"LIVE_DEMO_TIMED_REARM757_UNKNOWN_RESULT")
    liveDemoStatus724="DEMO • PREGĂTIT • REZULTAT ANTERIOR NECUNOSCUT"
    return liveDemoStatus724
  }

  private fun maybeRearmExpiredDemoPilot464(
    nowElapsed: Long,
    visiblePackage: String?,
    chartDemoVerified: Boolean
  ): String? {
    val prefs = getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE)
    if (!autoDemoSessionConsumed) return null
    if (getSharedPreferences(sell404TestPrefs, Context.MODE_PRIVATE)
        .getBoolean("attempted", false))
      return "464 • TEST SELL VECHI NECONFIRMAT"
    if (!TouchTestService.ready())
      return "464 • ACCESIBILITATE DECONECTATĂ"
    if (historyPageVisible433 &&
        System.currentTimeMillis() - historyPageLastSeen433 in 0L..6_000L)
      return "464 • VERIFICĂ FILA DESCHIS • REVINO LA GRAFIC"
    if (!chartDemoVerified || visiblePackage == null ||
        visiblePackage != verifiedDemoAccountPackage ||
        verifiedDemoAccountAt <= 0L ||
        nowElapsed - verifiedDemoAccountAt !in 0L..90_000L ||
        !lastBrokerAccountStatus.startsWith("QT DEMO IDENTIFICAT"))
      return "464 • QT DEMO NECONFIRMAT PE GRAFIC"

    if (pressureVirtual722 && prefs.getBoolean("attempted",false)) {
      val age742=System.currentTimeMillis()-prefs.getLong("attemptedWallAt454",-1L)
      if(unconfirmedNavigation795(nowElapsed))return "GEST NECONFIRMAT • SCANEZ • ORDINE BLOCATE"
      return if(age742 in 0L..192_000L) "AȘTEPT REZULTAT BROKER PE GRAFIC"
        else "REZULTAT NECONFIRMAT • AȘTEPT DOVADĂ PE GRAFIC"
    }
    if (!prefs.getBoolean("attempted", false)) {
      if (!robotArmedContinuously513 || mediaProjection == null || shuttingDown ||
          realAccountSafetyStop517 || accountRecheckPending ||
          fxRotationNavigating || closedHistoryInspectionInProgress ||
          fxRotationTradePaused516 ||
          nowElapsed >= autoDemoSessionEndAt ||
          tradePositionGate.state() != TradePositionGate.State.READY ||
          demoRecoveryLedger.verifiedOpenPositionId429() != null)
        return "464 • SESIUNE ÎN PAUZĂ • AȘTEPT QT DEMO PREGĂTIT"

      autoDemoSessionRequested = true
      autoDemoSessionConsumed = false
      autoDemoArmed = false
      autoDemoMarket = null
      autoDemoExpiry = 0L
      autoDemoLastPreflightAt = 0L
      autoDemoLockedAt = lockedAt
      autoDemoEntryCycleStartedAt = System.currentTimeMillis()
      return "464 • LIVE REARMAT • AȘTEPT ȘOC NOU"
    }

    val expectedPackage = prefs.getString("expectedPackage429", null)
    val expectedPair = prefs.getString("expectedPair429", null)
    val expectedSide = prefs.getString("expectedSide437", null)
    val expectedStake = prefs.getLong("expectedStakeCents429", -1L)
    val expectedPayout = prefs.getInt("expectedPayout429", -1)
    val priorWall = prefs.getLong("attemptedWallAt454", -1L)
    if (expectedPackage != visiblePackage || expectedPair.isNullOrBlank() ||
        expectedSide !in listOf("BUY", "SELL") ||
        expectedStake <= 0L || expectedPayout !in 92..100 ||
        priorWall <= 0L)
      return "464 • ORDIN VECHI INCOMPLET • NECESITĂ DOVADĂ BROKER"

    val wallAge = System.currentTimeMillis() - priorWall
    val expiry = attemptExpiry703(prefs)
    val minAge = expiry + if (expiry == TREND_EXPIRY_MS_703) SETTLE_MARGIN_MS_703 else 0L
    val priorElapsed = prefs.getLong("attemptedAt429", -1L)
    val elapsedAge = nowElapsed - priorElapsed
    // A restart, missing clock or large clock jump cannot clear an uncertain order.
    if (priorElapsed <= 0L || wallAge !in 0L..86_400_000L ||
        elapsedAge !in 0L..86_400_000L ||
        kotlin.math.abs(wallAge - elapsedAge) > 10_000L)
      return "703 • TIMP ORDIN NECUNOSCUT • NECESITĂ DOVADĂ"
    if (wallAge < minAge || elapsedAge < minAge)
      return "703 • AȘTEPT EXPIRAREA DEMO ${expiry / 1000L} S • FĂRĂ ORDIN"
    if (!TouchTestService.priorDemoGestureCooldownComplete())
      return "465 • TRADE ÎNCĂ ÎN COOLDOWN ANDROID • FĂRĂ ORDIN"
    if (!TouchTestService.confirmedThreeMinuteDemoExpiry651())
      return "465 • EXPIRARE 00:03:00 NECONFIRMATĂ • FĂRĂ ORDIN"

    // A real broker OPEN UUID, a previous verified LOSS, or an active MG
    // cycle from an older build requires broker proof before timed rearm.
    if (demoRecoveryLedger.verifiedOpenPositionId429() != null ||
        (!prefs.getBoolean("brokerStake476", false) &&
          (demoRecoveryLedger.isRecovering429() ||
            demoRecoveryLedger.needsBaseStakeReset() ||
            demoRecoveryLedger.quote(expectedPayout).stakeCents != 100L)))
      return "464 • REGISTRU ORDIN/MG ACTIV • NECESITĂ DOVADĂ BROKER"

    val gateState = tradePositionGate.state()
    if (gateState != TradePositionGate.State.UNKNOWN &&
        gateState != TradePositionGate.State.READY)
      return "464 • POZIȚIE POSIBIL DESCHISĂ • FĂRĂ ORDIN"

    val nowWall = System.currentTimeMillis()
    val visiblePair = TouchTestService.readVisibleDemoPair()
      ?: return "464 • PERECHEA NU POATE FI CITITĂ PE GRAFIC"
    if (!pairReady(nowWall) || currentPair(nowWall) != visiblePair)
      return "464 • PERECHE LIVE NECONFIRMATĂ • FĂRĂ ORDIN"
    // 496: The former generic "AȘTEPT CONFIRMAREA MIZEI" hid the real
    // reason (account banner, balance, expiry, pair, amount or BUY/SELL).
    // Use the SAME read-only preflight as the order path; a failure does
    // not clear the old attempt marker or release the position gate.
    val preflight = try {
      TouchTestService.inspectBrokerDemoOrder488(
        visiblePair, currentOverlayBounds488()
      )
    } catch (error: Exception) {
      "BLOCAT: PRECHECK ANDROID " + error.javaClass.simpleName.take(22)
    }
    if (!preflight.startsWith("PREGĂTIT AUTO DEMO"))
      return "497 • " + preflight.take(84) + " • FĂRĂ ORDIN"
    if (TouchTestService.activeDemoExecutorPackageForReview() != visiblePackage)
      return "464 • FEREASTRĂ DEMO SCHIMBATĂ • FĂRĂ ORDIN"

    // The existing chart-only DEMO pilot has no broker receipt API.
    // Two fresh chart reads without a positive open-position hint are
    // required for timed rearm; neither absence nor time proves settlement.
    // Known OPEN IDs remain blocked by the earlier gate.
    val badgeKey703 = "$visiblePackage|$priorWall"
    if (readDemoBadgeForEffect512() != 0) {
      rearmBadgeKey703 = ""
      rearmBadgeReadAt703 = 0L
      return "703 • INDICATOR POZIȚII ACTIV SAU NECITIT • FĂRĂ ORDIN"
    }
    val badgeAge703 = nowElapsed - rearmBadgeReadAt703
    if (rearmBadgeKey703 != badgeKey703 || badgeAge703 !in 0L..8_000L) {
      rearmBadgeKey703 = badgeKey703
      rearmBadgeReadAt703 = nowElapsed
      return "703 • VERIFIC INDICATOR DEMO 1/2 • FĂRĂ ORDIN"
    }
    if (badgeAge703 < 2_000L)
      return "703 • AȘTEPT A DOUA CITIRE • FĂRĂ ORDIN"
    rearmBadgeKey703 = ""
    rearmBadgeReadAt703 = 0L
    // This state change is only a timed DEMO pilot release of UNKNOWN.
    // It is NOT a brokerVerifiedEmptyDemoReview and books NO P/L.
    if (!tradePositionGate.releaseUnknownGestureForExpiredDemoPilot464(
        elapsedWindowVerified = true,
        freshDemoPreflightVerified = true,
        limitedPilotCapacityAvailable = true))
      return "464 • STARE ORDIN INCERTĂ • FĂRĂ REPETARE"

    val stored = prefs.edit()
      // 465: no "3 probes" counter; older 464 count is intentionally ignored.
      .putLong("lastUnknownProbeWall464", priorWall)
      .putString("lastUnknownProbePair464", expectedPair)
      .putBoolean("attempted", false)
      .remove("expectedPackage429")
      .remove("expectedPair429")
      .remove("expectedStakeCents429")
      .remove("brokerStake476")
      .remove("expectedPayout429")
      .remove("expectedSide437")
      .remove("attemptedAt429")
      .remove("attemptedWallAt454")
      .commit()
    if (!stored) {
      tradePositionGate.uncertainResult()
      return "464 • NU POT SALVA PAUZA • FĂRĂ REPETARE"
    }

    autoDemoSessionRequested = true
    autoDemoSessionConsumed = false
    autoDemoArmed = false
    autoDemoMarket = null
    autoDemoExpiry = 0L
    autoDemoLastPreflightAt = 0L
    autoDemoLockedAt = lockedAt
    autoDemoEntryCycleStartedAt = System.currentTimeMillis()
    autoDemoLastPreflightReason = "QT DEMO • MIZĂ DIN BROKER • REZULTAT PRECEDENT NECUNOSCUT"
    return "476 • DEMO REACTIVAT • FĂRĂ LIMITĂ NUMERICĂ / FĂRĂ MG"
  }

  private fun demoOrderVerificationStatus(): String {
    val reason = demoOrderVerificationReason
    return if (reason.isNullOrBlank()) "ARMAT · VERIFIC ORDINUL"
    else "ORDINE ÎN PAUZĂ · " + reason
      .replaceFirst(Regex("^\\d+ • "), "")
      .removeSuffix(" • FĂRĂ ORDIN")
      .take(84)
  }

  private fun startBrokerAccountMonitor() {
    if (brokerAccountMonitorRunning) return
    brokerAccountMonitorRunning = true
    mainHandler.post(object : Runnable {
      override fun run() {
        if (shuttingDown || mediaProjection == null || overlayView == null) {
          brokerAccountMonitorRunning = false
          return
        }
        // 496: On Moto G24 the movable pill can sit over QT Demo/balance
        // in the upper-right corner. Uncover this safety-critical header
        // before any read-only account/preflight check. No broker gesture,
        // account inference or position-state change is performed here.
        uncoverDemoHeader496()
        val diagnostic = try {
          TouchTestService.inspectBrokerAccountReadOnly()
        } catch (error: Exception) {
          android.util.Log.e("ScalpAtlas399", "Read-only account check failed", error)
          "CONT NECONFIRMAT • FĂRĂ ORDINE"
        }
        // SA748: a Real option (even alongside Demo) latches OFF immediately.
        // SA771: only a transient chooser can recover automatically. Actual
        // Real remains latched until deliberate restart on verified Demo.
        // A service latch can arrive before the overlay has recorded its stop.
        // Recover either way, but only through the two fresh Demo proofs.
        TouchTestService.observeHardDemoReturn793()
        if (TouchTestService.recoverDemoAfterChooser771()) {
          realAccountSafetyStop517 = false
          accountRecheckPending = false
          chartIdentityGeneration560 += 1L
          cfM5At713=0L;cfM5First713=0L;tfVerified=false;confirmedTfAt=0L
          manualTfProof786=null
          cfCore713.invalidate("DEMO REVERIFICAT • CADRE NOI")
          val resumeAuto781=resumeAfterChooser771 || liveDemoEnabled724 || liveDemoAutoPending726
          liveDemoEnabled724=false
          liveDemoAutoPending726=(!manualOnly784 && resumeAuto781)
          resumeAfterChooser771=false
          liveDemoStatus724="QT DEMO REVERIFICAT • AȘTEPT M5"
          resetRotationAfterDemo793?.invoke()
          resumeVerifiedRotation772?.invoke()
        }
        if (TouchTestService.realFxAccountVisible()) {
          if (!realAccountSafetyStop517) {
            manualTfProof786=null
            chartIdentityGeneration560 += 1L
            cfM5At713=0L;cfM5First713=0L;tfVerified=false;confirmedTfAt=0L
            cfCore713.invalidate("CONT NECONFIRMAT • CADRE NOI")
          }
          resumeAfterChooser771 = resumeAfterChooser771 || liveDemoEnabled724 || liveDemoAutoPending726
          realAccountSafetyStop517 = true
          accountRecheckPending = false
          liveDemoEnabled724 = false
          liveDemoAutoPending726 = false
          autoDemoArmed = false
          autoDemoSessionRequested = false
          liveDemoStatus724 = if(TouchTestService.demoIdentityDiagnostic755()=="REAL_LATCH")
            "REAL BLOCAT • REVINO QT DEMO / REIA AUTO" else "AUTO OFF • QT REAL / MENIU CONT BLOCAT"
        }
        if(pressureVirtual722)refreshSimpleDock783()
        if (diagnostic != lastBrokerAccountStatus) {
          lastBrokerAccountStatus = diagnostic
          touchProbeStatus?.text = "🤖 " + diagnostic.take(115)
        }
        // Amount edits depend on broker-verified settled trade receipts;
        // the existing 424 build has no automatic receipt reader, so this
        // event cannot be produced by Android gesture callbacks or SHOCK.
        // 463: In CHART-ONLY, do not silently edit the stake field for
        // Martingale. Keep any recovery amount disabled until a separately
        // validated broker settlement and an explicitly tested risk policy.
        if (!CHART_ONLY_DEMO_462)
          maybePrepareAutomaticDemoRecoveryStake(android.os.SystemClock.elapsedRealtime())
        // 462 CHART-ONLY DEMO: do not open, press, or scroll either the
        // CLOSED or OPEN transaction tabs automatically. A single valid
        // user-authorized DEMO SHOCK can still submit one broker order,
        // subject to the unchanged preflight and persistent "attempted"
        // guard. Without a broker-verified settlement, NO second order and
        // NO Martingale are permitted; elapsed time is not settlement proof.
        // Keep only the READ-ONLY broker identity monitor on the live chart.
        if (CHART_ONLY_DEMO_462) {
          // Restore the <=90-second chart DEMO identity proof which v462
          // accidentally skipped before its early return. We may then read
          // a manually displayed broker receipt, WITHOUT touching the UI.
          val proofNow463 = android.os.SystemClock.elapsedRealtime()
          val proofPackage463 =
            TouchTestService.activeDemoExecutorPackageForReview()
          val demoChart463 = diagnostic.contains("QT DEMO IDENTIFICAT")
          if (demoChart463 && proofPackage463 != null) {
            verifiedDemoAccountAt = proofNow463
            verifiedDemoAccountPackage = proofPackage463
          } else if (diagnostic.contains("QT REAL IDENTIFICAT") ||
              (proofPackage463 != null &&
                proofPackage463 != verifiedDemoAccountPackage)) {
            verifiedDemoAccountAt = 0L
            verifiedDemoAccountPackage = null
          }
          val chartCache463 = proofPackage463 != null &&
            proofPackage463 == verifiedDemoAccountPackage &&
            verifiedDemoAccountAt > 0L &&
            proofNow463 - verifiedDemoAccountAt in 0L..90_000L &&
            !diagnostic.contains("QT REAL IDENTIFICAT")
          val passiveStatus463 = if(pressureVirtual722) null else inspectPassiveDemoProof463(
            proofNow463, proofPackage463, chartCache463
          )
          // SA734 uses ONLY the existing verified history-navigation functions.
          // No clearing for a positive/unknown count, lost account, or timeout.
          if(!pressureVirtual722 && reviewUntil734>0L) {
            val sameDemo734=chartCache463 && proofPackage463==reviewPackage734 &&
              !TouchTestService.realFxAccountVisible() && !realAccountSafetyStop517 &&
              !accountRecheckPending
            if(!sameDemo734 || proofNow463>=reviewUntil734) {
              finishDemoReview734(false,passiveStatus463 ?: "REARMARE NECONFIRMATĂ • REVINO LA GRAFIC")
            } else if(!getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE).getBoolean("attempted",false) &&
                !autoDemoSessionConsumed && tradePositionGate.state()==TradePositionGate.State.READY) {
              if(historyPageVisible433 && historyPageTab433=="DESCHIS")
                returnToChartAfterReview458(true,true)
              finishDemoReview734(true,"ZERO DESCHISE CONFIRMAT • TEST DISPONIBIL")
            } else {
              val reviewStatus734=navigateVerifiedDemoHistory431(true,proofNow463)
              if(passiveStatus463!=null)liveDemoStatus724=passiveStatus463
              else liveDemoStatus724=reviewStatus734
            }
            mainHandler.postDelayed(this,2500L)
            return
          }
          // SA753: uncover the actual broker footer during pending Demo orders,
          // without opening history, mutating the account or clearing a lock.
          // SA768: reveal only if our panel actually obscures the broker footer.
          val footerScreen768=resources.displayMetrics
          val footerBounds768=Rect(0,(footerScreen768.heightPixels*.83f).toInt(),
            (footerScreen768.widthPixels*.36f).toInt(),footerScreen768.heightPixels)
          if(!directChartProof790 && pressureVirtual722 && chartCache463 && demoChart463 && autoDemoSessionConsumed &&
              Rect.intersects(currentOverlayBounds488(),footerBounds768))
            revealChartFooter753(proofNow463,proofPackage463)
          if(chartFooterProbe753 && (!demoChart463 || TouchTestService.realFxAccountVisible() ||
              realAccountSafetyStop517 || accountRecheckPending))restoreChartFooter753(chartFooterProbeToken753)
          // SA782: watchdog restarts stopped read-only rotation only on freshly
          // verified Demo, never during a manual diagnostic or Real latch.
          if(pressureVirtual722 && chartCache463 && demoChart463 &&
              !realAccountSafetyStop517 && !accountRecheckPending && !chartFooterProbe753 &&
              diagnosticPanel775?.visibility!=View.VISIBLE && !diagnosticDispatch775 &&
              diagnosticArm732==null && !manualDemoDiagnosticActive552)
            resumeVerifiedRotation772?.invoke()
          // SA742: never navigate to history automatically. Read the current chart.
          if(pressureVirtual722 && chartCache463 && demoChart463 && autoDemoSessionConsumed)
            observeOpenForChart745(proofNow463,proofPackage463)
          val pilotStatus464 = if (passiveStatus463 == null && autoDemoSessionConsumed)
            (if(pressureVirtual722 && chartCache463 && demoChart463) tryChartCompletion742(proofNow463,proofPackage463) else null)
              ?: maybeRearmExpiredDemoPilot464(proofNow463, proofPackage463, chartCache463)
          else null
          if(!chartCache463 || !demoChart463) { simpleClearKey757="";simpleClearTick757=0L }
          val directZero746=if(pressureVirtual722 && chartCache463 && demoChart463 && getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE).getBoolean("attempted",false))
            recoverExplicitChartZero746(proofNow463,proofPackage463)
              ?: recoverSimpleExpiredDemo757(proofNow463,proofPackage463) else null
          val effectiveStatus464 = passiveStatus463 ?: directZero746 ?: pilotStatus464
          demoOrderVerificationReason = effectiveStatus464.takeIf { autoDemoSessionConsumed }
          if (effectiveStatus464 != null) {
            lastAutoDemoHistoryNavStatus = effectiveStatus464
            lastAutoDemoHistoryNavStatusAt = proofNow463
          }
          if (autoDemoSessionConsumed) {
            if(pressureVirtual722 && (!directChartProof790 || chartSingleOpenAttempt742!=getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE).getLong("attemptedWallAt454",-1L)))liveDemoStatus724=demoOrderVerificationStatus()
            touchProbeStatus?.text = demoOrderVerificationStatus()
          } else if (pilotStatus464 != null) {
            touchProbeStatus?.text = "ARMAT"
          }
          mainHandler.postDelayed(this, 2500L)
          return
        }
        // 410: On the broker's Transactions page the account header is
        // sometimes absent, even though QT Demo was confirmed on the chart.
        // Carry that proof for <=90s ONLY in the SAME broker package, and ONLY
        // for a read-only explicit empty-Open-tab review, never for an order.
        val nowReview = android.os.SystemClock.elapsedRealtime()
        val reviewPackage = TouchTestService.activeDemoExecutorPackageForReview()
        val demoVisibleNow = diagnostic.contains("QT DEMO IDENTIFICAT")
        if (demoVisibleNow && reviewPackage != null) {
          verifiedDemoAccountAt = nowReview
          verifiedDemoAccountPackage = reviewPackage
        } else if (diagnostic.contains("QT REAL IDENTIFICAT") ||
            (reviewPackage != null && reviewPackage != verifiedDemoAccountPackage)) {
          // 411: a transient SystemUI focus must not erase the prior verified
          // demo identity; the <=90s expiry and SAME-package check still
          // strictly control whether a read-only review can be accepted.
          verifiedDemoAccountAt = 0L
          verifiedDemoAccountPackage = null
        }
        val cachedDemoReview = !demoVisibleNow &&
          !diagnostic.contains("QT REAL IDENTIFICAT") &&
          reviewPackage != null && reviewPackage == verifiedDemoAccountPackage &&
          verifiedDemoAccountAt > 0L &&
          nowReview - verifiedDemoAccountAt in 0L..90_000L
        // A missing transaction badge is NEVER proof that an order closed.
        // Only a broker page explicitly stating zero OPEN transactions counts.
        if (demoVisibleNow || cachedDemoReview) {
          lastDemoTradeStatus = if (demoVisibleNow) try {
            TouchTestService.inspectVisibleDemoOpenBadgeReadOnly()
          } catch (_: Exception) {
            "POZIȚIE NECUNOSCUTĂ • FĂRĂ REARMARE"
          } else "VERIFICARE QT DEMO • TRANZACȚII DESCHISE"
          val oldSellAttempt = getSharedPreferences(
            sell404TestPrefs, Context.MODE_PRIVATE
          ).getBoolean("attempted", false)
          val oldShockAttempt = getSharedPreferences(
            autoShockAttemptPrefs, Context.MODE_PRIVATE
          ).getBoolean("attempted", false)
          val eligibleForBrokerEmptyReview = (oldSellAttempt || oldShockAttempt) &&
            autoDemoSessionConsumed && !autoDemoArmed &&
            !demoClickTestPending &&
            TouchTestService.priorDemoGestureCooldownComplete()
          // 416: Qt Demo is often VISIBLE on Transactions > Open. The
          // 414 OCR fallback erroneously required a CACHED identity only,
          // so it could never count OCR evidence on a page with visible Qt
          // Demo. A fresh on-screen QT Demo proof is strictly better than
          // a same-package cached proof. Both are READ-ONLY; order dispatch
          // still requires the full independent broker preflight on chart.
          val verifiedDemoReview = demoVisibleNow || cachedDemoReview
          // 429: After a possibly accepted physical DEMO gesture, inspect
          // the selected OPEN tab promptly. Waiting for a five-minute
          // cooldown would miss the only window to capture a live order ID.
          // A failed/ambiguous OPEN receipt never becomes a LOSS guess.
          val pendingPrefs429 = getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE)
          val expectedPair429 = pendingPrefs429.getString("expectedPair429", null)
          val expectedPackage429 = pendingPrefs429.getString("expectedPackage429", null)
          val expectedStake429 = pendingPrefs429.getLong("expectedStakeCents429", -1L)
          val expectedPayout429 = pendingPrefs429.getInt("expectedPayout429", -1)
          val attemptedAt429 = pendingPrefs429.getLong("attemptedAt429", -1L)
          var pendingReceipt429 = oldShockAttempt && !expectedPair429.isNullOrBlank() &&
            expectedPackage429 == reviewPackage &&
            expectedStake429 in 100L..DemoRecoveryLedger.MAX_SINGLE_STAKE_CENTS &&
            expectedPayout429 in 92..100
          val openReceiptMissing429 = pendingReceipt429 &&
            demoRecoveryLedger.verifiedOpenPositionId429() == null
          // 441: AFTER the 110-second OPEN receipt window expires, the
          // old code stopped navigating to history entirely. That left
          // CLOSED receipt reconciliation impossible for an hours-old
          // transaction. Navigate read-only regardless of receipt age;
          // attempt to CAPTURE a live OPEN ID only inside the short window.
          if (openReceiptMissing429 &&
              historyPageTab433 != "ÎNCHIS" &&
              historyPageTab433 != "DETALIU ÎNCHIS") {
            val openReceiptWindow441 = attemptedAt429 > 0L &&
              nowReview - attemptedAt429 in 0L..110_000L
            val selectedOpenVisual429 =
              lastOpenTabVisualPackage429 == reviewPackage &&
              openTabVisualConsecutive429 >= 2 &&
              System.currentTimeMillis() - lastOpenTabVisualAt429 in 0L..5000L
            val openReceipt429 = if (openReceiptWindow441)
              TouchTestService.readDoubleVerifiedDemoReceipt429(
                expectedPair = expectedPair429!!,
                cachedDemoVerifiedOnChart = verifiedDemoReview,
                closed = false,
                selectedTabVerifiedVisually = selectedOpenVisual429
              )
            else null
            if (openReceipt429 != null &&
                openReceipt429.brokerPackage == expectedPackage429 &&
                openReceipt429.stakeCents == expectedStake429 &&
                openReceipt429.netProfitCents == null) {
              val stored = demoRecoveryLedger.onVerifiedDemoOpened(
                brokerAccountKey = "QT_DEMO:" + expectedPackage429,
                positionId = openReceipt429.positionId,
                stakeCents = expectedStake429,
                payoutPercent = expectedPayout429,
                receiptIndependentlyVerified = true
              )
              if (stored) {
                playExecuted710(pendingPrefs429.getString("expectedSide437", null))
                // An OPEN receipt is not profit; no celebration.
                touchProbeStatus?.text = "✅ ORDIN DESCHIS DEMO • ID VERIFICAT 2/2"
                returnToChartAfterReview458(
                                  true,
                                  historyPageVisible433 &&
                                    System.currentTimeMillis() - historyPageLastSeen433 in
                                      0L..5_000L
                                )
              } else {
                touchProbeStatus?.text =
                  "BLOCAT: ID OPEN VERIFICAT, DAR REGISTRUL NU ÎL ACCEPTĂ"
              }
            } else {
              val navigation431 = navigateVerifiedDemoHistory431(
                verifiedDemoReview, nowReview
              )
              if (navigation431.contains("BLOCAT: ISTORICUL"))
                touchProbeStatus?.text = navigation431
              else
                touchProbeStatus?.text = if (openReceiptWindow441)
                  "🔎 DESCHIS DEMO • " +
                    TouchTestService.receiptStatus429().take(65)
                else "🔎 ISTORIC DEMO • CAUT TRANZACȚIA ÎNCHISĂ"
            }
          } else if (openReceiptMissing429) {
            // A five-minute trade can no longer have an OPEN receipt.
            // Continue strict CLOSED history reconciliation instead of
            // describing an old OPEN as the only possible evidence.
            touchProbeStatus?.text =
              "🔎 DEMO • CAUT ID ÎN ISTORICUL ÎNCHIS • FĂRĂ ORDIN"
          }
          // A CLOSED list row is only a navigation target; the full UUID,
          // opened time, side, payout and signed result must still be checked
          // twice inside its detail sheet before a prior lock can be cleared.
          // 445: A broker-verified OPEN ID must NOT suppress selection of
          // its CLOSED history row. Previously only MISSING-OPEN attempts
          // could open a CLOSED detail, so normal trades could never settle.
          // Row OCR is navigation-only; full UUID + outcome still need 2/2.
          val closedList438 = pendingReceipt429 &&
            verifiedDemoReview && historyPageTab433 == "ÎNCHIS" &&
            historyPageVisible433 && verifiedClosedDetail437 == null &&
            reviewPackage != null && reviewPackage == expectedPackage429
          if (closedList438) {
            if (closedListFirstObservedAt454 == 0L)
              closedListFirstObservedAt454 = nowReview
          } else closedListFirstObservedAt454 = 0L
          val closedAttemptKey458 = listOf(expectedPackage429.orEmpty(),
            expectedPair429.orEmpty(), attemptedAt429.toString()).joinToString("|")
          if (closedList438 && historyReturnPauseUntil457 <= nowReview &&
              closedRowProbeKey458 != closedAttemptKey458 &&
              closedRowSamples438 >= 2 &&
              System.currentTimeMillis() - closedRowAt438 in 0L..6_000L &&
              nowReview - lastClosedRowTapAt438 > 20_000L) {
            // Mark before dispatch. Even a rejected/cancelled gesture cannot
            // cause endless clicks on a completed-trade row.
            closedRowProbeKey458 = closedAttemptKey458
            lastClosedRowTapAt438 = nowReview
            val sent438 = TouchTestService.tapVerifiedDemoClosedRowOcr438(
              reviewPackage!!, closedRowX438, closedRowY438
            )
            closedRowSamples438 = 0
            touchProbeStatus?.text = if (sent438)
              "🔎 ÎNCHIS DEMO • DESCHID DETALIU • VERIFIC ID 2/2"
            else "🔒 ÎNCHIS DEMO • RÂND NECONFIRMAT • FĂRĂ ORDIN"
          }
          // 458: The missing step in 457: from the selected CLOSED tab,
          // first attempt "Deschis" (OPEN). Only that tab can provide
          // the independently verified EMPTY OPEN 2/2 evidence which permits
          // a safe new base-$1 DEMO cycle. Never assume CLOSED list = empty.
          // The 455 helper caps attempts at 3 with >=12 seconds between taps.
          val closedAge458 = if (closedList438)
            nowReview - closedListFirstObservedAt454 else 0L
          val rowProbeSettled458 = closedRowProbeKey458 != closedAttemptKey458 ||
            nowReview - lastClosedRowTapAt438 >= 8_000L
          if (closedList438 && closedAge458 >= 10_000L &&
              rowProbeSettled458 && historyReturnPauseUntil457 <= nowReview &&
              !closedHistoryInspectionInProgress) {
            val openNav458 = attemptBrokerOpenTabWithVisualProof455(
              verifiedDemoReview, expectedPackage429, nowReview
            )
            if (openNav458.isNotBlank())
              touchProbeStatus?.text = "🔎 458 • " + openNav458.take(92)
          }
          // 457: The screen shown by the user is the CLOSED trade list.
          // After a bounded review, navigate to broker "Perspective" from
          // two fresh independent OCR detections, not back to "Tranzacții".
          // Preserve ALL old-order locks. No WIN/LOSS, stake or AUTO reset.
          // 458: Allow at least one strict OPEN-tab verification window
          // before escaping. If none of the 3 bounded taps is visually
          // acknowledged, return to Perspective with the old lock intact.
          val timedOutClosedList457 = closedList438 &&
            closedListFirstObservedAt454 > 0L &&
            (nowReview - closedListFirstObservedAt454 >= 65_000L ||
              (openTabNavigationAttempts455 >= 3 &&
                nowReview - closedListFirstObservedAt454 >= 45_000L))
          if (timedOutClosedList457 && !closedHistoryInspectionInProgress &&
              nowReview - lastPerspectiveReturnAttempt457 >= 30_000L &&
              historyReturnPauseUntil457 <= nowReview) {
            val freshPerspective457 = perspectiveOcrSamples457 >= 2 &&
              perspectiveOcrPackage457 == expectedPackage429 &&
              System.currentTimeMillis() - perspectiveOcrAt457 in 0L..6_000L &&
              perspectiveOcrX457 in 0.20f..0.63f &&
              perspectiveOcrY457 in 0.84f..0.985f &&
              historyPageVisible433 &&
              System.currentTimeMillis() - historyPageLastSeen433 in 0L..5_000L
            if (freshPerspective457) {
              lastPerspectiveReturnAttempt457 = nowReview
              val sent457 = TouchTestService.tapVerifiedDemoPerspectiveFooter457(
                expectedPackage429!!, perspectiveOcrX457, perspectiveOcrY457,
                cachedDemoVerifiedOnChart = verifiedDemoReview,
                ocrConfirmedHistoryPage = true
              )
              perspectiveOcrSamples457 = 0
              if (sent457) {
                // Page transition itself still requires a NEW chart frame.
                historyReturnPauseUntil457 = nowReview + 180_000L
                lastClosedHistoryScanKey442 = listOf(
                  expectedPackage429.orEmpty(), expectedPair429.orEmpty(),
                  attemptedAt429.toString()
                ).joinToString("|")
                lastClosedHistoryScanAt442 = nowReview
              }
              touchProbeStatus?.text = if (sent457)
                "🔎 PERSPECTIVE • REVENIRE TRIMISĂ • VERIFIC GRAFIC • MG BLOCAT"
              else "🔒 PERSPECTIVE • GEST RESPINS • FĂRĂ ORDIN"
            } else {
              touchProbeStatus?.text =
                "🔎 PERSPECTIVE • AȘTEPT ETICHETA OCR 2/2 • FĂRĂ ORDIN"
            }
          }
          val closedDetail438 = verifiedClosedDetail437
          if (closedDetail438 != null && pendingReceipt429 &&
              historyPageTab433 == "DETALIU ÎNCHIS" &&
              closedDetail438.brokerPackage == expectedPackage429 &&
              lastVerifiedDetailBackId438 != closedDetail438.positionId &&
              System.currentTimeMillis() - verifiedClosedDetailAt437 in 0L..20_000L) {
            // The proof stays in memory; navigate to the OPEN list to obtain
            // two independent zero-position reads before reconciliation.
            val openNav455 = attemptBrokerOpenTabWithVisualProof455(
              verifiedDemoReview, expectedPackage429, nowReview
            )
            if (openNav455.contains("ATINGERE TRIMISĂ") ||
                openNav455.contains("SELECTATĂ 2/2")) {
              lastVerifiedDetailBackId438 = closedDetail438.positionId
            }
            touchProbeStatus?.text = openNav455
          }
          // 458: A broker OPEN tab with no explicit zero-position message
          // must not hold the screen forever. Do not clear any order marker.
          val openReview458 = pendingReceipt429 && verifiedDemoReview &&
            historyPageVisible433 && historyPageTab433 == "DESCHIS" &&
            reviewPackage != null && reviewPackage == expectedPackage429
          if (openReview458) {
            if (openTabFirstObservedAt458 == 0L)
              openTabFirstObservedAt458 = nowReview
          } else openTabFirstObservedAt458 = 0L
          val ocrCurrent = verifiedDemoReview &&
            lastEmptyOpenOcrPackage == reviewPackage &&
            emptyOpenOcrConsecutive >= 2 &&
            System.currentTimeMillis() - lastEmptyOpenOcrAt in 0L..4500L
          val explicitZero = eligibleForBrokerEmptyReview && try {
            TouchTestService.inspectExplicitEmptyOpenDemoTabReadOnly(
              cachedDemoVerifiedOnChart = verifiedDemoReview,
              ocrVerifiedEmptyOpenTab = ocrCurrent
            )
          } catch (_: Throwable) { false }
          if (explicitZero) {
            val tick = android.os.SystemClock.elapsedRealtime()
            // Count two POSITIVE reads at least 2 seconds apart, within a
            // 60-second window. Transient unreadable accessibility frames
            // are NOT a negative/empty-trade proof; neither reset a verified
            // first sample nor count as a second one. Any real account
            // change resets the sample below.
            if (demoEmptyReviewReads == 0 || tick - demoEmptyReviewFirstAt > 20_000L) {
              demoEmptyReviewReads = 1
              demoEmptyReviewFirstAt = tick
              touchProbeStatus?.text =
                "VERIFICARE QT DEMO 0 POZIȚII • CONFIRM 1/2"
            } else if (tick - demoEmptyReviewFirstAt >= 2_000L) {
              demoEmptyReviewReads++
              if (demoEmptyReviewReads >= 2 &&
                  tradePositionGate.brokerVerifiedEmptyDemoReview(true)) {
                // 437: An order whose OPEN ID was not observed in time
                // can be reconciled ONLY against a unique, twice-read CLOSED
                // detail, the original persisted gesture time, same DEMO
                // account/pair/stake/payout, plus two explicit EMPTY Open
                // reads. A balance change or historical list entry never
                // provides sufficient evidence for rearming or LOSS.
                val closedProof437 = verifiedClosedDetail437
                val closedProofFresh437 = closedProof437 != null &&
                  System.currentTimeMillis() - verifiedClosedDetailAt437 in 0L..90_000L
                // 445: Reconcile BOTH possible paths:
                // A) OPEN receipt was missed -> strict recovered CLOSED ID.
                // B) OPEN receipt already has an exact broker UUID -> CLOSED
                //    UUID must be IDENTICAL before the ledger may settle it.
                // Both paths require a twice-read CLOSED detail, the original
                // persisted gesture's time, and two separate zero-OPEN reads.
                val verifiedOpenId445 =
                  demoRecoveryLedger.verifiedOpenPositionId429()
                val matchingAttempt437 = pendingReceipt429 &&
                  closedProofFresh437 && closedProof437 != null &&
                  closedProof437.brokerPackage == expectedPackage429 &&
                  closedProof437.pair == expectedPair429 &&
                  closedProof437.stakeCents == expectedStake429 &&
                  closedProof437.payoutPercent == expectedPayout429 &&
                  (pendingPrefs429.getString("expectedSide437", null) == null ||
                    pendingPrefs429.getString("expectedSide437", null) ==
                      closedProof437.side) &&
                  (verifiedOpenId445 == null ||
                    verifiedOpenId445 == closedProof437.positionId) &&
                  brokerOpenTimeMatchesAttempt437(
                    closedProof437.openedSecondsOfDay, attemptedAt429
                  )
                // 444: If the CLOSED settlement was already atomically
                // saved in the ledger, but Android-attempt clearing failed
                // or the app died before the second preferences commit,
                // recognize the exact SAME broker-verified UUID WITHOUT
                // booking its P/L a second time. This runs ONLY after the
                // full 437 match incl. original gesture time and 0 OPEN 2/2.
                val alreadySettled444 = matchingAttempt437 &&
                  closedProof437 != null &&
                  demoRecoveryLedger.alreadySettledClosedReceipt444(
                    brokerAccountKey = "QT_DEMO:" + expectedPackage429,
                    positionId = closedProof437.positionId
                  )
                val reconciled437 = if (alreadySettled444) true
                else if (matchingAttempt437 && closedProof437 != null) {
                  if (verifiedOpenId445 != null) {
                    // 445: The OPEN receipt's UUID must exactly match the
                    // independently confirmed CLOSED UUID. No loss estimate
                    // or time-only settlement is allowed here.
                    demoRecoveryLedger.onVerifiedDemoClosed(
                      brokerAccountKey = "QT_DEMO:" + expectedPackage429,
                      positionId = verifiedOpenId445,
                      closedReceiptId = verifiedOpenId445 + ":CLOSED",
                      netProfitCents = closedProof437.netProfitCents,
                      receiptIndependentlyVerified = true
                    )
                  } else {
                    demoRecoveryLedger.reconcileSettledDemoWithMissingOpen437(
                      brokerAccountKey = "QT_DEMO:" + expectedPackage429,
                      positionId = closedProof437.positionId,
                      stakeCents = closedProof437.stakeCents,
                      payoutPercent = closedProof437.payoutPercent,
                      netProfitCents = closedProof437.netProfitCents,
                      uniqueClosedDetailReadTwice = true,
                      zeroOpenReadTwice = true,
                      exactPriorGestureTimeMatched = true
                    )
                  }
                } else false
                val savedReconciled437 = reconciled437 &&
                  pendingPrefs429.edit().putBoolean("attempted", false)
                    .remove("expectedPair429").remove("expectedPackage429")
                    .remove("expectedStakeCents429").remove("expectedPayout429")
                    .remove("expectedSide437").remove("attemptedAt429").commit()
                if (savedReconciled437) {
                  if (!alreadySettled444 && closedProof437 != null) playResult710(closedProof437.netProfitCents)
                  pendingReceipt429 = false
                  verifiedClosedDetail437 = null
                  verifiedClosedDetailAt437 = 0L
                }
                // Both writes must succeed. An uncertain broker gesture is
                // never cleared from persistent storage based on a chart-only
                // guess, page change, screenshot OCR or elapsed time alone.
                // 448: A screenshot showing ZERO open trades is NOT proof
                // that the historical Android gesture succeeded or failed.
                // Never erase a legacy SELL 404 attempt merely because the
                // OPEN tab is empty. It has no authenticated CLOSED receipt
                // in this flow; a genuine receipt-review must resolve it.
                // 454: The old unknown order must not block DEMO forever
                // after TWO explicit broker-confirmed zero-OPEN reads. When
                // the historical UUID cannot be recovered, permit a NEW
                // DEMO base-$1 cycle, but NEVER infer WIN/LOSS or apply MG.
                // A previously verified OPEN UUID, a recovery cycle, two
                // concurrent legacy markers, a non-base stake, or an
                // unverified DEMO account always keeps the lock intact.
                // This fallback does NOT call onVerifiedDemoClosed and
                // does NOT modify the recovery ledger.
                val unknownBaseEligible454 = !savedReconciled437 &&
                  verifiedClosedDetail437 == null &&
                  (oldShockAttempt || oldSellAttempt) &&
                  demoRecoveryLedger.verifiedOpenPositionId429() == null &&
                  !demoRecoveryLedger.isRecovering429() &&
                  demoRecoveryLedger.quote(92).stakeCents == 100L &&
                  (!oldShockAttempt || expectedStake429 == 100L) &&
                  reviewPackage != null && reviewPackage == verifiedDemoAccountPackage &&
                  TouchTestService.priorDemoGestureCooldownComplete()
                val unknownBaseCleared454 = if (unknownBaseEligible454) {
                  // Older builds may have left BOTH the SELL-404 and
                  // SHOCK-400 markers. After independently proven 0 OPEN 2/2,
                  // clear each persisted lock with durable commits; never
                  // rearm on a partial write, and never infer a P/L.
                  val shockCleared454 = if (oldShockAttempt)
                    pendingPrefs429.edit()
                      .putBoolean("attempted", false)
                      .remove("expectedPair429")
                      .remove("expectedPackage429")
                      .remove("expectedStakeCents429")
                      .remove("expectedPayout429")
                      .remove("expectedSide437")
                      .remove("attemptedAt429")
                      .remove("attemptedWallAt454")
                      .commit()
                  else true
                  val sellCleared454 = if (shockCleared454 && oldSellAttempt)
                    getSharedPreferences(sell404TestPrefs, Context.MODE_PRIVATE)
                      .edit().putBoolean("attempted", false).commit()
                  else !oldSellAttempt
                  shockCleared454 && sellCleared454
                } else false
                if (unknownBaseCleared454) pendingReceipt429 = false
                val savedOldSell = !oldSellAttempt || unknownBaseCleared454
                // 448: The older code cleared an incomplete/stale prior
                // SHOCK attempt whenever pendingReceipt429 was false (for
                // example, a missing expected pair or payout). That could
                // trigger a SECOND order without a verified WIN/LOSS.
                // Keep that attempt locked until the exact matching CLOSED
                // receipt is confirmed twice and persisted by the ledger.
                val savedOldShock = when {
                  unknownBaseCleared454 -> true
                  pendingReceipt429 -> true
                  oldShockAttempt && !savedReconciled437 -> false
                  oldShockAttempt -> getSharedPreferences(
                    autoShockAttemptPrefs, Context.MODE_PRIVATE
                  ).edit().putBoolean("attempted", false)
                    .remove("expectedPair429").remove("expectedPackage429")
                    .remove("expectedStakeCents429").remove("expectedPayout429")
                    .remove("expectedSide437").remove("attemptedAt429").commit()
                  else -> true
                }
                if (savedOldSell && savedOldShock) {
                  autoDemoSessionRequested = !pendingReceipt429
                  autoDemoSessionConsumed = pendingReceipt429
                  autoDemoEntryCycleStartedAt = if (!pendingReceipt429)
                    System.currentTimeMillis() else 0L
                  autoDemoArmed = false
                  autoDemoMarket = null
                  autoDemoExpiry = 0L
                  autoDemoLastPreflightAt = 0L
                  autoDemoLockedAt = lockedAt
                  sell404Diagnostic = null
                  autoDemoLastPreflightReason =
                    "0 POZIȚII DEMO CONFIRMATE • REVIN LA GRAFIC"
                  touchProbeStatus?.text = when {
                    unknownBaseCleared454 ->
                      "✅ 0 DESCHISE 2/2 • DEMO 1 USD REACTIVAT • FĂRĂ MG RETROACTIV"
                    savedReconciled437 && alreadySettled444 ->
                      "✅ ID ÎNCHIS REVERIFICAT • FĂRĂ DUBLU WIN/LOSS • DEMO REACTIVAT"
                    savedReconciled437 ->
                      "✅ ORDIN ÎNCHIS VERIFICAT 2/2 • DEMO REACTIVAT"
                    pendingReceipt429 ->
                      "🔒 0 POZIȚII DESCHISE • ID ANTERIOR NECONFIRMAT"
                    else -> "✅ QT DEMO 0 POZIȚII • VERIFICARE FINALIZATĂ"
                  }
                  lastDemoTradeStatus =
                    "QT DEMO • LISTĂ DESCHIS GOALĂ VERIFICATĂ 2/2"
                  lastAutoDemoHistoryNavStatus = ""
                  lastAutoDemoHistoryNavStatusAt = 0L
                  historyNavPending431 = false
                  historyNavPendingAt431 = 0L
                  historyNavFailed431 = 0
                  historyNavStalled431 = false
                  // 425: After independently proving ZERO Open positions,
                  // inspect the actual CLOSED tab before returning to chart.
                  // It is diagnostic ONLY: an empty Open tab cannot identify a
                  // matching WIN/LOSS or authorize any stake increase.
                  val provenPackage = reviewPackage
                  // 442: Do not click the CLOSED tab repeatedly for the
                  // same unresolved DEMO gesture. OCR and full-ID checks
                  // remain mandatory; this only reduces UI oscillation.
                  val pendingKey442 = listOf(
                    expectedPackage429.orEmpty(), expectedPair429.orEmpty(),
                    attemptedAt429.toString()
                  ).joinToString("|")
                  val scanRecently442 = pendingReceipt429 &&
                    lastClosedHistoryScanKey442 == pendingKey442 &&
                    lastClosedHistoryScanAt442 > 0L &&
                    tick - lastClosedHistoryScanAt442 in
                      0L until closedHistoryScanPauseMs442
                  // 454: Once two broker-proven ZERO-OPEN samples safely
                  // rearmed an unknown base-$1 DEMO cycle, do NOT re-open
                  // the same old CLOSED history. Return to the live chart.
                  closedHistoryInspectionInProgress =
                    !scanRecently442 && !unknownBaseCleared454
                  val navigation = if (unknownBaseCleared454)
                    "✅ QT DEMO 0 DESCHISE • REVIN LA GRAFIC • AUTO 1 USD"
                  else if (scanRecently442)
                    "ISTORIC DEMO • PAUZĂ REVERIFICARE • FĂRĂ ORDIN"
                  else TouchTestService.advanceDemoClosedHistoryNavigation(
                    cachedDemoVerifiedOnChart = verifiedDemoReview
                  )
                  if (pendingReceipt429 &&
                      navigation.startsWith("ISTORIC DEMO • DESCHID FILA ÎNCHIS")) {
                    lastClosedHistoryScanAt442 = tick
                    lastClosedHistoryScanKey442 = pendingKey442
                  }
                  lastAutoDemoHistoryNavStatus = navigation.take(105)
                  lastAutoDemoHistoryNavStatusAt = tick
                  if (navigation.startsWith("ISTORIC DEMO • DESCHID FILA ÎNCHIS")) {
                    mainHandler.postDelayed({
                      val verifiedSameDemo = !shuttingDown && mediaProjection != null &&
                        ((autoDemoSessionRequested && !autoDemoSessionConsumed) ||
                          pendingReceipt429) &&
                        provenPackage != null &&
                        TouchTestService.activeDemoExecutorPackageForReview() == provenPackage
                      if (verifiedSameDemo) {
                        val closedEvidenceFresh =
                          lastClosedTabVisualPackage == provenPackage &&
                          closedTabVisualConsecutive >= 2 &&
                          System.currentTimeMillis() - lastClosedTabVisualAt in 0L..5000L
                        val inspection = TouchTestService.inspectDemoClosedTradeEvidenceReadOnly(
                          cachedDemoVerifiedOnChart = true,
                          visuallySelectedClosedTab = closedEvidenceFresh
                        )
                        lastClosedInspectionDiagnostic = inspection.take(105)
                        lastClosedInspectionAt = android.os.SystemClock.elapsedRealtime()
                        // Save counts only, not broker IDs or account balances.
                        getSharedPreferences("scalp_atlas_live_diagnostics", Context.MODE_PRIVATE)
                          .edit().putString("closedHistoryInspection425",
                            lastClosedInspectionDiagnostic).apply()
                        touchProbeStatus?.text = "🔎 " + lastClosedInspectionDiagnostic
                        if (pendingReceipt429 && expectedPair429 != null)
                          TouchTestService.readDoubleVerifiedDemoReceipt429(
                            expectedPair = expectedPair429,
                            cachedDemoVerifiedOnChart = true,
                            closed = true,
                            selectedTabVerifiedVisually = closedEvidenceFresh
                          )
                        // 427: A second independent read of the SAME selected
                        // CLOSED tab must agree before P/L can be described as
                        // observed twice. Neither read authorizes a DEMO
                        // recovery order without a matching verified OPEN ID.
                        mainHandler.postDelayed({
                          if (!shuttingDown && mediaProjection != null &&
                              provenPackage != null &&
                              TouchTestService.activeDemoExecutorPackageForReview() == provenPackage) {
                            val secondFresh =
                              lastClosedTabVisualPackage == provenPackage &&
                              closedTabVisualConsecutive >= 2 &&
                              System.currentTimeMillis() - lastClosedTabVisualAt in 0L..5000L
                            val second = TouchTestService.inspectDemoClosedTradeEvidenceReadOnly(
                              cachedDemoVerifiedOnChart = true,
                              visuallySelectedClosedTab = secondFresh
                            )
                            lastClosedInspectionDiagnostic = second.take(105)
                            lastClosedInspectionAt = android.os.SystemClock.elapsedRealtime()
                            getSharedPreferences("scalp_atlas_live_diagnostics", Context.MODE_PRIVATE)
                              .edit().putString("closedHistoryInspection427",
                                lastClosedInspectionDiagnostic).apply()
                            touchProbeStatus?.text = "🔎 " + lastClosedInspectionDiagnostic
                            if (pendingReceipt429 && expectedPair429 != null &&
                                expectedPackage429 == provenPackage) {
                              val closedReceipt429 =
                                TouchTestService.readDoubleVerifiedDemoReceipt429(
                                  expectedPair = expectedPair429,
                                  cachedDemoVerifiedOnChart = true,
                                  closed = true,
                                  selectedTabVerifiedVisually = secondFresh
                                )
                              val closedNet429 = closedReceipt429?.netProfitCents
                              val sameVerifiedOpen429 =
                                closedReceipt429 != null && closedNet429 != null &&
                                closedReceipt429.brokerPackage == expectedPackage429 &&
                                closedReceipt429.positionId ==
                                  demoRecoveryLedger.verifiedOpenPositionId429() &&
                                closedReceipt429.stakeCents ==
                                  demoRecoveryLedger.verifiedOpenStakeCents429() &&
                                closedReceipt429.stakeCents == expectedStake429
                              val ledgerUpdated429 = if (sameVerifiedOpen429)
                                demoRecoveryLedger.onVerifiedDemoClosed(
                                  brokerAccountKey = "QT_DEMO:" + expectedPackage429,
                                  positionId = closedReceipt429!!.positionId,
                                  closedReceiptId = closedReceipt429!!.positionId + ":CLOSED",
                                  netProfitCents = closedNet429!!,
                                  receiptIndependentlyVerified = true
                                )
                              else false
                              if (ledgerUpdated429) {
                                // Persist exactly once; a restart must never
                                // replay the last physical Android order.
                                val cleared429 = pendingPrefs429.edit()
                                  .putBoolean("attempted", false)
                                  .remove("expectedPair429")
                                  .remove("expectedPackage429")
                                  .remove("expectedStakeCents429")
                                  .remove("expectedPayout429")
                                  .remove("attemptedAt429")
                                  .commit()
                                if (cleared429) {
                                  playResult710(closedNet429!!)
                                  autoDemoSessionRequested = true
                                  autoDemoSessionConsumed = false
                                  autoDemoEntryCycleStartedAt = System.currentTimeMillis()
                                  autoDemoArmed = false
                                  autoDemoMarket = null
                                  autoDemoLastPreflightAt = 0L
                                  autoDemoLockedAt = lockedAt
                                  touchProbeStatus?.text = if (closedNet429!! < 0L)
                                    "✅ LOSS DEMO VERIFICAT • CALCULEZ MIZA URMĂTOARE"
                                  else "✅ WIN DEMO VERIFICAT • ACTUALIZEZ RECUPERAREA"
                                } else {
                                  autoDemoSessionRequested = false
                                  autoDemoSessionConsumed = true
                                  touchProbeStatus?.text =
                                    "BLOCAT: REZULTAT VERIFICAT, DAR BLOCAREA NU S-A SALVAT"
                                }
                              } else {
                                autoDemoSessionRequested = false
                                autoDemoSessionConsumed = true
                                touchProbeStatus?.text =
                                  "BLOCAT: ID OPEN/CLOSED SAU P/L NECONFIRMATE"
                              }
                            }
                            mainHandler.postDelayed({
                              if (!shuttingDown && mediaProjection != null &&
                                  TouchTestService.activeDemoExecutorPackageForReview() == provenPackage) {
                                // 442: Return to the chart after a CLOSED
                                // history review even when the old order is
                                // unresolved. Back is navigation only; the
                                // persistent unknown-ID lock stays intact.
                                returnToChartAfterReview458(
                                  true,
                                  historyPageVisible433 &&
                                    System.currentTimeMillis() - historyPageLastSeen433 in
                                      0L..5_000L
                                )
                              }
                              closedHistoryInspectionInProgress = false
                            }, 800L)
                          } else {
                            closedHistoryInspectionInProgress = false
                          }
                        }, 1800L)
                      } else {
                        closedHistoryInspectionInProgress = false
                      }
                    }, 7000L)
                  } else {
                    mainHandler.postDelayed({
                      if (!shuttingDown && mediaProjection != null &&
                          provenPackage != null &&
                          TouchTestService.activeDemoExecutorPackageForReview() == provenPackage) {
                        // 442: A failed or throttled CLOSED review must
                        // not keep the broker trapped in its history pane.
                        returnToChartAfterReview458(
                                  true,
                                  historyPageVisible433 &&
                                    System.currentTimeMillis() - historyPageLastSeen433 in
                                      0L..5_000L
                                )
                      }
                      closedHistoryInspectionInProgress = false
                    }, 750L)
                  }
                } else {
                  // 448: Only an authenticated, persisted settlement permits
                  // the NEXT independent SHOCK to submit another QT Demo
                  // order. Any legacy/incomplete prior attempt stays locked.
                  autoDemoSessionRequested = false
                  autoDemoSessionConsumed = true
                  autoDemoArmed = false
                  touchProbeStatus?.text = when {
                    oldSellAttempt -> "🔒 TEST SELL VECHI NECONFIRMAT • FĂRĂ ORDIN"
                    oldShockAttempt && !savedReconciled437 ->
                      "🔒 ID VECHI NECONFIRMAT • FĂRĂ ORDIN NOU"
                    else -> "BLOCAT: MEMORARE VERIFICARE INCOMPLETĂ"
                  }
                }
                demoEmptyReviewReads = 0
                demoEmptyReviewFirstAt = 0L
              }
            }
          } else {
            // 458: If the OPEN list remains unreadable for 45 seconds, leave
            // the history page. Never use an absent empty-list message to
            // infer zero active positions, close an order, or unlock MG.
            if (openReview458 && openTabFirstObservedAt458 > 0L &&
                nowReview - openTabFirstObservedAt458 >= 45_000L &&
                historyReturnPauseUntil457 <= nowReview &&
                nowReview - lastPerspectiveReturnAttempt457 >= 30_000L) {
              lastPerspectiveReturnAttempt457 = nowReview
              touchProbeStatus?.text = "🔒 ZERO DESCHISE NECONFIRMAT • " +
                returnToChartAfterReview458(
                  verifiedDemoReview, historyPageVisible433 &&
                    System.currentTimeMillis() - historyPageLastSeen433 in 0L..5_000L
                )
            }
            // 416: a temporarily unreadable frame is not a second proof;
            // preserve the first independent positive sample for <=20 sec.
            // An expired sample must never permit recovery.
            val tick = android.os.SystemClock.elapsedRealtime()
            if (demoEmptyReviewReads > 0 &&
                tick - demoEmptyReviewFirstAt > 20_000L) {
              demoEmptyReviewReads = 0
              demoEmptyReviewFirstAt = 0L
            }
            // 417: the user already explicitly enabled this one-shot
            // autonomous QT Demo session. Do not require them to navigate
            // Transactions > Deschis over and over: navigate ONLY to safe,
            // exact text-labelled history controls (never BUY/SELL).
            // Rate limit to avoid oscillation/reloading a first OCR sample.
            if (eligibleForBrokerEmptyReview && demoEmptyReviewReads == 0 &&
                !(pendingReceipt429 && historyPageTab433 == "ÎNCHIS" &&
                  verifiedClosedDetail437 == null) &&
                !(pendingReceipt429 && historyPageTab433 == "DETALIU ÎNCHIS")) {
              val navResult431 = navigateVerifiedDemoHistory431(
                verifiedDemoReview, tick
              )
              if (navResult431.isNotBlank())
                touchProbeStatus?.text = "🤖 " + navResult431.take(105)
            }
          }
        } else {
          // Never carry one broker/account's evidence to another.
          demoEmptyReviewReads = 0
          demoEmptyReviewFirstAt = 0L
          lastDemoTradeStatus = "BROKER/CONT SCHIMBAT • FĂRĂ REARMARE"
          lastAutoDemoHistoryNavStatus = ""
          lastAutoDemoHistoryNavStatusAt = 0L
          if (autoDemoArmed) {
            autoDemoArmed = false
            autoDemoMarket = null
            autoDemoExpiry = 0L
            // Scanning stays active; user switching back to verified Demo
            // will pass fresh independent preflight before any signal order.
          }
        }
        mainHandler.postDelayed(this, 2500L)
      }
    })
  }

  private fun startDemoClickMonitor() {
    if(cfResearch713 || pressureVirtual722) return
    if (demoClickMonitorRunning || !demoClickTestPending) return
    demoClickMonitorRunning = true
    mainHandler.post(object : Runnable {
      override fun run() {
        if (shuttingDown || !demoClickTestPending || mediaProjection == null ||
            overlayView == null) {
          if (demoClickTestPending && mediaProjection == null)
            touchProbeStatus?.text = "TEST DEMO: CAPTURĂ LIVE INDISPONIBILĂ"
          demoClickTestPending = false
          demoClickMonitorRunning = false
          return
        }
        val tick = android.os.SystemClock.elapsedRealtime()
        if (tick >= demoClickTestUntil) {
          demoClickTestPending = false
          demoClickMonitorRunning = false
          touchProbeStatus?.text = "TEST SELL: 5 MINUTE EXPIRATE • FĂRĂ ORDIN"
          return
        }
        val diagnostic = try {
          when {
            !TouchTestService.ready() ->
              TouchTestService.accessDiagnostic(this@ScalpOverlayService)
            else -> {
              val result = TouchTestService.preflightAnyPairDemoSell()
              if (!result.startsWith("GATA TEST SELL QT DEMO")) {
                result
              } else if (!tradePositionGate.beginAttempt()) {
                "BLOCAT: POZIȚIE NECONFIRMATĂ • FĂRĂ ORDIN"
              } else {
                demoClickTestPending = false
                autoDemoSessionConsumed = true
                // The test is permanently consumed before the broker is touched.
                val persisted = getSharedPreferences(
                  demoClickTestPrefs, Context.MODE_PRIVATE
                ).edit().putBoolean("attempted", true).commit()
                if (!persisted) {
                  tradePositionGate.uncertainResult()
                  "BLOCAT: NU POT MEMORA TESTUL • FĂRĂ CLIC"
                } else {
                  TouchTestService.pressAnyPairDemoSellOnce { callbackText ->
                    // Android accepted gesture != broker confirmed trade.
                    tradePositionGate.uncertainResult()
                    if (!shuttingDown) mainHandler.post {
                      touchProbeStatus?.text = "TEST SELL DEMO: " + callbackText.take(110)
                    }
                  }
                }
              }
            }
          }
        } catch (error: Exception) {
          android.util.Log.e("ScalpAtlasDemo398", "SELL DEMO verification failed", error)
          "BLOCAT: EROARE ANDROID " + error.javaClass.simpleName.take(24)
        }
        if (!shuttingDown) {
          touchProbeStatus?.text = "TEST SELL DEMO: " + diagnostic.take(114)
        }
        if (demoClickTestPending && !shuttingDown) {
          mainHandler.postDelayed(this, 1500L)
        } else {
          demoClickMonitorRunning = false
        }
      }
    })
  }

  /**
   * 396: READ-ONLY debit confirmation after the first one-shot DEMO BUY.
   *
   * Android can finish dispatchGesture while the Pocket Option WebView has
   * not yet exposed its refreshed USD balance to Accessibility. 395 performed
   * ONE read after 10 seconds and aborted SELL even when the next screenshot
   * showed exactly -$1. This polling does not touch the broker and never
   * re-issues BUY. It times out after 70 seconds or on any pair change.
   *
   * SELL remains a separate once-only guarded action strictly after the
   * configured 5-minute expiry + a 35-second margin. A balance debit is
   * supporting evidence, NOT proof of an opened or closed broker trade.
   */
  private fun verifyBuyDebitThenQueueSell(
    startingBalance: Double, expectedPair: String, buyGestureDoneAt: Long
  ) {
    val timeoutAt = buyGestureDoneAt + 70_000L
    mainHandler.postDelayed(object : Runnable {
      override fun run() {
        if (shuttingDown || mediaProjection == null ||
            overlayView == null || !TouchTestService.ready()) {
          touchProbeStatus?.text = "SELL BLOCAT: LIVE/ANDROID OPRIT"
          return
        }
        if (TouchTestService.readVisibleDemoPair() != expectedPair) {
          touchProbeStatus?.text = "SELL BLOCAT: PERECHEA DEMO S-A SCHIMBAT"
          return
        }
        val afterBuy = TouchTestService.readVerifiedDemoBalance()
        val diff = afterBuy?.let { startingBalance - it }
        if (afterBuy != null && diff != null && kotlin.math.abs(diff - 1.0) <= 0.03) {
          touchProbeStatus?.text =
            "DEBIT BUY 1 USD OBSERVAT • VERIFICĂ TRANZACȚII → DESCHIS"
          // Schedule against the original gesture, not the final balance
          // polling iteration: no early SELL and no repeated orders.
          val elapsed = android.os.SystemClock.elapsedRealtime() - buyGestureDoneAt
          val untilSell = (340_000L - elapsed).coerceAtLeast(0L)
          mainHandler.postDelayed({
            if (shuttingDown || mediaProjection == null ||
                overlayView == null || !TouchTestService.ready()) {
              touchProbeStatus?.text = "SELL BLOCAT: LIVE/ANDROID OPRIT"
            } else {
              val prefs = getSharedPreferences(
                demoClickTestPrefs, Context.MODE_PRIVATE
              )
              if (prefs.getBoolean("sell_attempted", false)) {
                touchProbeStatus?.text = "SELL DEJA ÎNCERCAT • FĂRĂ REPETARE"
              } else if (!prefs.edit()
                  .putBoolean("sell_attempted", true).commit()) {
                touchProbeStatus?.text =
                  "SELL BLOCAT: NU POT SALVA LIMITA ORDINULUI"
              } else {
                val result = try {
                  TouchTestService.pressVerifiedFollowupDemoSell(
                    startingBalance, afterBuy, expectedPair
                  ) { callback ->
                    if (!shuttingDown) mainHandler.post {
                      touchProbeStatus?.text =
                        "TEST SELL DEMO: " + callback.take(108)
                    }
                  }
                } catch (error: Exception) {
                  android.util.Log.e(
                    "ScalpAtlasDemo396", "SELL after expiry blocked", error
                  )
                  "SELL BLOCAT: EROARE ANDROID • FĂRĂ REPETARE"
                }
                touchProbeStatus?.text = "TEST SELL DEMO: " + result.take(108)
              }
            }
          }, untilSell)
          return
        }
        val now = android.os.SystemClock.elapsedRealtime()
        if (now < timeoutAt) {
          val observed = afterBuy?.toString() ?: "NECITIT"
          touchProbeStatus?.text =
            "VERIFIC BUY • SOLD INIȚIAL " + startingBalance +
              " • ACUM " + observed + " • FĂRĂ ALT CLIC"
          mainHandler.postDelayed(this, 5_000L)
        } else {
          touchProbeStatus?.text =
            "SELL BLOCAT: BUY NEVALIDAT DUPĂ 70 SEC • FĂRĂ REPETARE"
        }
      }
    }, 7_000L)
  }

  override fun onBind(intent: Intent?): IBinder? = null

  private fun startForegroundCompat(notification: Notification) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      startForeground(
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(
        CHANNEL_ID,
        "Scalp Atlas suprapunere",
        NotificationManager.IMPORTANCE_LOW
      )
      channel.description = "Citire grafic live peste aplicația selectată"
      getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
  }

  private fun buildNotification(): Notification {
    val stopIntent = Intent(this, ScalpOverlayService::class.java).apply {
      action = ACTION_STOP
    }
    val stopPendingIntent = PendingIntent.getService(
      this, 4827, stopIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val builder=NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_menu_view)
      .setContentTitle("SCALP ATLAS • LIVE")
      .setContentText(if(cfCollect720) "QT Demo • trend + CF CSV • Oprește LIVE pentru a închide" else
        "Captură activă • apasă Oprește LIVE pentru a închide suprapunerea")
      .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Oprește LIVE", stopPendingIntent)
      .setOngoing(true)
      .setPriority(NotificationCompat.PRIORITY_LOW)
    if(cfCollect720){
      val exportIntent=Intent(this,ScalpOverlayService::class.java).apply{action=ACTION_CF_CSV_716}
      val export=PendingIntent.getService(this,7160,exportIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
      builder.addAction(android.R.drawable.ic_menu_share,"Trimite CSV",export)
    }
    return builder.build()
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density).roundToInt()

  private fun rounded(color: Int, strokeColor: Int): GradientDrawable =
    GradientDrawable().apply {
      setColor(color)
      cornerRadius = dp(14).toFloat()
      setStroke(dp(1), strokeColor)
    }

  /** A violet halo with a magenta nebula and starlight traveling along the rim. */
  private class TravelingNeonEdge434(private val density: Float) :
    android.graphics.drawable.Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = Color.rgb(249, 250, 250)
    }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }
    private val starPosition = FloatArray(2)
    var progress = 0f
      set(value) {
        field = value
        invalidateSelf()
      }

    override fun draw(canvas: Canvas) {
      if (bounds.width() < 12 || bounds.height() < 12) return
      val outer = RectF(bounds)
      val radius = 18f * density
      canvas.drawRoundRect(outer, radius, radius, fill)
      // Glow is inset, so Android never clips the luminous border outside
      // the real 176dp overlay window or shifts the user's drag target.
      val inset = 4f * density
      val inner = RectF(outer).apply { inset(inset, inset) }
      val corner = (radius - inset).coerceAtLeast(3f * density)
      stroke.strokeWidth = 7f * density
      stroke.color = Color.argb(72, 138, 55, 255)
      canvas.drawRoundRect(inner, corner, corner, stroke)
      stroke.strokeWidth = 1.8f * density
      stroke.color = Color.rgb(125, 56, 207)
      canvas.drawRoundRect(inner, corner, corner, stroke)

      val perimeter = Path().apply {
        addRoundRect(inner, corner, corner, Path.Direction.CW)
      }
      val measure = PathMeasure(perimeter, true)
      val total = measure.length
      if (total <= 0f) return
      // The moving glow blends from violet to magenta and pale lavender.
      val tail = total * 0.28f
      val head = ((progress % 1f) + 1f) % 1f * total
      val steps = 16
      for (i in 0 until steps) {
        val from = ((head - tail + (i.toFloat() / steps) * tail) % total +
          total) % total
        val next = from + tail / steps + 0.35f * density
        val segment = Path()
        if (next <= total) {
          measure.getSegment(from, next, segment, true)
        } else {
          measure.getSegment(from, total, segment, true)
          measure.getSegment(0f, next - total, segment, true)
        }
        val t = i.toFloat() / (steps - 1)
        stroke.color = Color.argb((35 + 115 * t).toInt(), 164, 55, 255)
        stroke.strokeWidth = 7.5f * density
        canvas.drawPath(segment, stroke)
        stroke.color = Color.argb((90 + 165 * t).toInt(), (167 + 88 * t).toInt(), 68, 230)
        stroke.strokeWidth = 3.5f * density
        canvas.drawPath(segment, stroke)
        stroke.color = Color.argb((130 + 125 * t).toInt(), (202 + 53 * t).toInt(), (112 + 120 * t).toInt(), 255)
        stroke.strokeWidth = 1.7f * density
        canvas.drawPath(segment, stroke)
      }
      stroke.strokeWidth = 1.5f * density
      for (i in 0 until 4) {
        val distance = (head + total - tail * i * 0.19f) % total
        measure.getPosTan(distance, starPosition, null)
        stroke.color = Color.argb(255 - 42 * i, 255, 235, 255)
        canvas.drawPoint(starPosition[0], starPosition[1], stroke)
      }
    }

    override fun setAlpha(alpha: Int) {
      fill.alpha = alpha
      invalidateSelf()
    }
    override fun setColorFilter(colorFilter: ColorFilter?) {
      fill.colorFilter = colorFilter
      stroke.colorFilter = colorFilter
      invalidateSelf()
    }
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
  }

  private var neonEdgeDrawable434: TravelingNeonEdge434? = null
  private var neonEdgeAnimator434: ValueAnimator? = null

  private fun startNeonEdge434() {
    neonEdgeAnimator434?.cancel()
    neonEdgeAnimator434 = ValueAnimator.ofFloat(0f, 1f).apply {
      duration = 3200L
      repeatCount = ValueAnimator.INFINITE
      interpolator = LinearInterpolator()
      addUpdateListener { frame ->
        neonEdgeDrawable434?.progress = frame.animatedValue as Float
      }
      start()
    }
  }

  private fun stopNeonEdge434() {
    neonEdgeAnimator434?.cancel()
    neonEdgeAnimator434 = null
    neonEdgeDrawable434 = null
  }

  /**
   * Compact white floating overlay approved from the 3.2.7 reference image.
   * Percentage is measured SHOCK RETRACEMENT of the forming candle,
   * NEVER optical detection quality or estimated WIN probability.
   * There are no legacy TF, journal or test rows in the visible overlay.
   */
  // 553: Decorative positive-settlement effect only. Never submits or unlocks orders.
  // CHANNEL experiment: read-only geometry, never a quote, order, or WIN.
  private class ChannelMarker555(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val loc = IntArray(2)
    private val density = resources.displayMetrics.density
    private var chart = Rect()
    private var points = FloatArray(10)
    private var label = ""
    private var entryMarker = false
    private var stairPoints575: FloatArray? = null
    private var breakoutZones601: List<FloatArray>? = null
    private var breakoutSide602 = "NONE"
    private var diagonal702: FloatArray? = null
    private var trend702 = "NONE"
    private var stale702 = false
    private var near705 = false
    private var contextOnly706 = false
    private var pullbackZone708: FloatArray? = null
    fun showContext706(rect: Rect, zone: FloatArray, trend: String) {
      chart=Rect(rect)
      breakoutZones601=listOf(zone.copyOf())
      diagonal702=null
      trend702=trend
      breakoutSide602="NONE"
      stale702=false
      near705=false
      contextOnly706=true
      pullbackZone708=null
      invalidate()
    }
    fun showTrend702(rect: Rect, zone: FloatArray, diagonal: FloatArray, trend: String, entry: String, stale: Boolean = false, near: Boolean = false, displayZone708: FloatArray? = null) {
      chart=Rect(rect)
      breakoutZones601=listOf(zone.copyOf())
      diagonal702=diagonal.copyOf()
      trend702=trend
      breakoutSide602=entry
      stale702=stale
      near705=near
      contextOnly706=false
      pullbackZone708=displayZone708?.copyOf()
      invalidate()
    }
    fun setBreakoutEntry615(side: String) {
      breakoutSide602 = if (side in listOf("BUY","SELL")) side else "NONE"
      invalidate()
    }
    fun clearBreakoutEntry615() {
      if (breakoutSide602 != "NONE") { breakoutSide602 = "NONE"; invalidate() }
    }
    fun showBreakout(rect: Rect, zones: List<FloatArray>, side: String) {
      contextOnly706=false
      pullbackZone708=null
      breakoutSide602=side
      chart=Rect(rect)
      breakoutZones601=zones.take(1).map { it.copyOf() }
      invalidate()
    }
    fun showGeometry(rect: Rect, geometry: FloatArray, caption: String, isEntry: Boolean, stairs: FloatArray? = null) {
      contextOnly706=false
      pullbackZone708=null
      breakoutZones601=null
      chart = Rect(rect)
      points = geometry.copyOf()
      label = caption
      entryMarker = isEntry
      stairPoints575 = stairs?.copyOf()
      invalidate()
    }
    override fun onDraw(canvas: Canvas) {
      super.onDraw(canvas)
      getLocationOnScreen(loc)
      val left = (chart.left-loc[0]).toFloat()
      val top = (chart.top-loc[1]).toFloat()
      val w = chart.width().toFloat()
      val h = chart.height().toFloat()
      if (w <= 0f || h <= 0f) return
      fun x(i: Int) = left+points[i]*w
      fun y(i: Int) = top+points[i]*h
      canvas.save()
      canvas.clipRect(left,top,left+w,top+h)
      breakoutZones601?.let { zones ->
        paint.style=Paint.Style.STROKE
        paint.pathEffect=null
        // SA708: a specific pullback box, not the old inflated level band.
        // Pastel green/red remain outside the candle-colour classifier, even
        // on the dark broker chart. No fill, no thick dashed rectangle.
        val zoneColor708=if(trend702=="UP") Color.rgb(190,255,192) else Color.rgb(255,190,190)
        if (!stale702 && !contextOnly706) {
          for(z in zones) {
            val lineY=top+((z[1]+z[3])/2f)*h // original exact reference
            val box708=pullbackZone708
            paint.color=zoneColor708
            paint.alpha=255
            paint.strokeWidth=1.5f*density
            if(box708!=null) {
              val zoneLeft=left+box708[0]*w
              val zoneRight=left+box708[2]*w
              canvas.drawRect(zoneLeft,top+box708[1]*h,zoneRight,top+box708[3]*h,paint)
            }
            paint.color=Color.WHITE
            paint.alpha=210
            paint.strokeWidth=1f*density
            paint.pathEffect=android.graphics.DashPathEffect(floatArrayOf(6f*density,4f*density),0f)
            canvas.drawLine(left+(box708?.get(0)?:z[0])*w,lineY,left+(box708?.get(2)?:z[2])*w,lineY,paint)
            paint.pathEffect=null
            if (breakoutSide602 in listOf("BUY","SELL")) {
              paint.color=Color.rgb(255,232,122)
              paint.alpha=210
              paint.strokeWidth=1.5f*density
              canvas.drawCircle(left+z[2]*w,lineY,9f*density,paint)
            }
          }
        }
        // Context-only movement is not a measured pullback: show its status
        // but do not draw a misleading rectangle or a fabricated entry line.
        paint.color=zoneColor708
        paint.alpha=255
        paint.style=Paint.Style.FILL
        paint.textSize=14f*density
        paint.isFakeBoldText=true
        paint.textAlign=Paint.Align.LEFT
        val direction=if(trend702=="UP") "BUY" else "SELL"
        val caption=when {
          stale702 -> "$breakoutSide602 • ISTORIC"
          breakoutSide602 in listOf("BUY","SELL") -> "$breakoutSide602 • SEMNAL ANTERIOR"
          contextOnly706 -> "$direction • OBS. FĂRĂ INTRARE"
          pullbackZone708==null -> "$direction • NIVEL OBSERVAT"
          near705 -> "$direction • ZONĂ APROAPE"
          else -> "$direction • ZONĂ OBSERVATĂ"
        }
        // Label the actual zone, not a detached header. Keep it inside the chart.
        val z=pullbackZone708?:zones.firstOrNull()
        val tx=if(stale702 || z==null) left+12f*density else
          (left+z[0]*w-7f*density).coerceIn(left+5f*density,
            maxOf(left+5f*density,left+w-paint.measureText(caption)-5f*density))
        val yLevel=if(z==null) top else top+(z[1]+z[3])*h/2f
        val halfHeight=if(z==null) 0f else (z[3]-z[1])*h/2f
        val above=yLevel-halfHeight-6f*density
        val ty=if(stale702 || z==null) top+20f*density else
          (if(above>=top+18f*density) above else yLevel+halfHeight+20f*density)
            .coerceIn(top+18f*density,maxOf(top+18f*density,top+h-5f*density))
        canvas.drawText(caption,tx,ty,paint)
        paint.isFakeBoldText=false
        canvas.restore()
        return
      }
      // 579: bright neutral white guide. Window alpha remains below the
      // Android obscured-touch limit; white can still mask overlapping candles.
      paint.color = Color.WHITE
      paint.style = Paint.Style.STROKE
      paint.strokeWidth = 1.5f*density
      paint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(10f*density,5f*density),0f)
      val stairs = stairPoints575
      if (stairs != null && stairs.size == 16) {
        for (offset in listOf(0,8)) {
          val path = android.graphics.Path()
          path.moveTo(left+stairs[offset]*w,top+stairs[offset+1]*h)
          for (i in 2..6 step 2)
            path.lineTo(left+stairs[offset+i]*w,top+stairs[offset+i+1]*h)
          canvas.drawPath(path,paint)
        }
      } else {
        canvas.drawLine(x(0),y(1),x(2),y(3),paint)
        canvas.drawLine(x(4),y(5),x(6),y(7),paint)
      }
      paint.pathEffect = null
      paint.strokeWidth = 1.8f*density
      if (entryMarker) canvas.drawCircle(x(8),y(9),15f*density,paint)
      paint.color = Color.WHITE
      paint.style = Paint.Style.FILL
      paint.textSize = 13f*density
      paint.textAlign = Paint.Align.RIGHT
      canvas.drawText(label,(x(8)-19f*density).coerceAtLeast(left+110f*density),
        (y(9)-19f*density).coerceAtLeast(top+18f*density),paint)
      canvas.restore()
    }
  }

  private var channelMarker555: ChannelMarker555? = null
  private var channelMarkerExpiry555 = 0L
  private var channelCandidateKey555 = ""
  private var channelCandidateSince555 = 0L
  @Volatile private var channelFrameRect555 = Rect()
  @Volatile private var channelFrameId555 = -1L
  private var markerPair609 = ""
  private var markerFreshAt615 = 0L
  private var markerEpoch615 = -1L
  private data class Line624(val center: Double, val radius: Double, val rect: Rect) {
    fun matches(other: Line624): Boolean =
      rect == other.rect && kotlin.math.abs(center-other.center) <= minOf(radius,other.radius)*0.5
  }
  private var markerFrame624 = -1L
  private var markerLine624: Line624? = null
  // SA705: a display-only zone is not the entry reference.
  private var markerPreviewLine705: Line624? = null
  // Local movement context is a separate, non-executable display mode.
  private var markerContextFrame706 = -1L
  private data class ContextZone706(val zone: FloatArray, val trend: String)
  private fun contextZone706(e: JSONObject?): ContextZone706? {
    if(e==null || e.optString("mode")!="LOCAL_TREND_OBSERVATION_706" ||
        !e.optBoolean("observationOnly",false) || e.optInt("completedCount",0) !in listOf(4,6)) return null
    val trend=e.optString("trend")
    val arr=e.optJSONArray("zone") ?: return null
    if(arr.length()!=4 || trend !in listOf("UP","DOWN")) return null
    val z=FloatArray(4){i->arr.optDouble(i,Double.NaN).toFloat()}
    if(z.any{!it.isFinite() || it !in 0f..1f} || z[0]>=z[2] || z[1]>=z[3])return null
    return ContextZone706(z,trend)
  }
  // Display history is independent of the order gate. Maintain a signal for 3 min,
  // but never draw a fabricated price level after unverified scroll or autoscaling.
  private data class TrendMarker702(val rect: Rect, val zone: FloatArray, val diagonal: FloatArray,
    val trend: String, val bars: List<FloatArray>, val side: String = "NONE",
    val displayZone708: FloatArray? = null)
  private var trendMarker702: TrendMarker702? = null
  private var signalMarkerUntil702 = 0L
  private fun history702(evidence: JSONObject?): List<FloatArray>? {
    val rows=evidence?.optJSONArray("history702") ?: return null
    if(rows.length()<8 || rows.length()>12) return null
    val result=mutableListOf<FloatArray>()
    for(i in 0 until rows.length()) {
      val row=rows.optJSONArray(i) ?: return null
      if(row.length()!=5) return null
      val v=FloatArray(5){j->row.optDouble(j,Double.NaN).toFloat()}
      if(v.any{!it.isFinite() || it !in 0f..1f} || (result.isNotEmpty() && v[0]<=result.last()[0])) return null
      result.add(v)
    }
    return result
  }
  private fun trendGeometry702(evidence: JSONObject?, rect: Rect): TrendMarker702? {
    if(evidence==null || !evidence.optBoolean("trend702",false) || rect.isEmpty ||
      evidence.optInt("closedCount702",0)<20) return null
    val trend=evidence.optString("trend")
    if(trend !in listOf("UP","DOWN")) return null
    val level=evidence.optJSONObject("level") ?: return null
    val zone=FloatArray(4){i->level.optDouble(listOf("left","top","right","bottom")[i],Double.NaN).toFloat()}
    val d=evidence.optJSONArray("diagonal702") ?: return null
    if(d.length()!=4) return null
    val diagonal=FloatArray(4){i->d.optDouble(i,Double.NaN).toFloat()}
    if((zone+diagonal).any{!it.isFinite()||it !in 0f..1f} || zone[0]>=zone[2] || zone[1]>=zone[3])return null
    val history=history702(evidence)?:return null
    return TrendMarker702(Rect(rect),zone,diagonal,trend,history,displayZone708=pullbackBox708(zone,history,trend,rect))
  }
  // Strict analyzer output is unchanged. Derive only display geometry from
  // its measured completed-candle history and its original horizontal level.
  // If the recent pivot is missing/ambiguous, do not invent a rectangle.
  private fun pullbackBox708(level: FloatArray, history: List<FloatArray>, trend: String, rect: Rect): FloatArray? {
    val reference=(level[1]+level[3])/2f
    val xTolerance=1.5f/rect.width().coerceAtLeast(1)
    val yTolerance=1.5f/rect.height().coerceAtLeast(1)
    val pivot=history.indices.filter{i->
      kotlin.math.abs(history[i][0]-level[0])<=xTolerance &&
        kotlin.math.abs(history[i][if(trend=="UP") 3 else 4]-reference)<=yTolerance
    }.singleOrNull()?:return null
    val pullback=history.drop(pivot+1)
    if(pullback.size !in 2..6)return null
    val halfSpacing=(pullback[0][0]-history[pivot][0])/2f
    if(halfSpacing<=0f)return null
    val x1=(pullback[0][0]-halfSpacing).coerceIn(0f,1f)
    val x2=(level[2]+halfSpacing).coerceIn(0f,1f)
    val y1=if(trend=="UP") reference else pullback.minOf{it[3]}
    val y2=if(trend=="UP") pullback.maxOf{it[4]} else reference
    if(x2<=x1 || y2<=y1)return null
    return floatArrayOf(x1,y1,x2,y2)
  }
  // Match a unique eight-candle historical sequence, allowing a changed x/y scale.
  // The original geometry is never replaced by a newly selected trading level.
  private fun reprojectTrend702(old: TrendMarker702, fresh: List<FloatArray>, rect: Rect): TrendMarker702? {
    if(rect.isEmpty || old.bars.size<8 || fresh.size<8) return null
    val a=old.bars.takeLast(8)
    val matches=mutableListOf<TrendMarker702>()
    for(start in 0..fresh.size-8) {
      val b=fresh.subList(start,start+8)
      val ax=a.last()[0]-a.first()[0];val bx=b.last()[0]-b.first()[0]
      val amin=a.minOf{it[3]};val amax=a.maxOf{it[4]}
      val bmin=b.minOf{it[3]};val bmax=b.maxOf{it[4]}
      if(ax<=0f || amax-amin<=.005f || bmax-bmin<=.005f)continue
      val sx=bx/ax;val sy=(bmax-bmin)/(amax-amin)
      if(sx !in .45f..2.2f || sy !in .45f..2.2f)continue
      fun x(v:Float)=b.first()[0]+(v-a.first()[0])*sx
      fun y(v:Float)=bmin+(v-amin)*sy
      val ex=2.5f/rect.width().coerceAtLeast(1);val ey=3f/rect.height().coerceAtLeast(1)
      if(!a.indices.all{i->kotlin.math.abs(x(a[i][0])-b[i][0])<=ex &&
        (1..4).all{j->kotlin.math.abs(y(a[i][j])-b[i][j])<=ey}})continue
      val z=old.zone; val d=old.diagonal
      val zone=floatArrayOf(x(z[0]),y(z[1]),x(z[2]),y(z[3]))
      val diagonal=floatArrayOf(x(d[0]),y(d[1]),x(d[2]),y(d[3]))
      if((zone+diagonal).any{!it.isFinite()||it !in 0f..1f})continue
      val box708=old.displayZone708?.let{q->
        floatArrayOf(x(q[0]),y(q[1]),x(q[2]),y(q[3])).takeIf{v->v.all{it.isFinite()&&it in 0f..1f}}
      }
      matches.add(TrendMarker702(Rect(rect),zone,diagonal,old.trend,old.bars,old.side,box708))
    }
    return matches.singleOrNull()
  }
  // SA701: one fresh optical sample on the approach side, consumed by the first
  // valid crossing. A chart already beyond its reference never creates an entry.
  private data class CrossingSample701(
    val line: Line624, val frame: Long, val capturedAt: Long,
    val pair: String, val epoch: Long, val side: String,
    val open: Double, val x: Double, val departure: Double,
    val minDeparture: Double, val approaching: Boolean
  ) {
    fun crossesFrom(previous: CrossingSample701): Boolean =
      previous.approaching && previous.departure <= 0.0 &&
      departure >= minDeparture && previous.side == side &&
      previous.pair == pair && previous.epoch == epoch &&
      frame == previous.frame + 1L &&
      capturedAt - previous.capturedAt in 1L..2500L &&
      line.matches(previous.line) &&
      kotlin.math.abs(open - previous.open) <= 1.0 / line.rect.height().coerceAtLeast(1) &&
      kotlin.math.abs(x - previous.x) <= 2.0 / line.rect.width().coerceAtLeast(1)
  }
  private var previousCrossing701: CrossingSample701? = null
  private var patternWatchFrame709 = -1L
  private var patternWatchPair709 = ""
  private var patternWatchEpoch709 = -1L
  private val lastPatternSignal709 = mutableMapOf<String,Long>()
  private var lockedLine624: Line624? = null
  private var entryLine624: Line624? = null
  private fun opticalLine624(level: JSONObject?, rect: Rect): Line624? {
    if (level == null || rect.width() <= 0 || rect.height() <= 0) return null
    val top = level.optDouble("top",Double.NaN)
    val bottom = level.optDouble("bottom",Double.NaN)
    if (!top.isFinite() || !bottom.isFinite() || top < 0.0 || bottom > 1.0 || top >= bottom) return null
    return Line624(rect.top + (top+bottom)*0.5*rect.height(),
      (bottom-top)*0.5*rect.height(), Rect(rect))
  }
  private val channelWatch555 = object : Runnable {
    override fun run() {
      val marker=channelMarker555 ?: return
      val now=System.currentTimeMillis()
      val pair=currentPair(now)
      if (fxRotationNavigating || historyPageVisible433 || shuttingDown || mediaProjection == null ||
          overlayView?.visibility != View.VISIBLE || selectedTimeframe!="M5" || manualTfConflict ||
          TouchTestService.realFxAccountVisible() || markerEpoch615 != marketEpoch ||
          (pair!="NEIDENTIFICAT" && pair!=markerPair609)) { clearChannelMarker555();return }
      if(signalMarkerUntil702>0L) {
        if(android.os.SystemClock.elapsedRealtime()>=signalMarkerUntil702){clearChannelMarker555();return}
        if(now-markerFreshAt615 !in 0L..2500L || !pairReady(now) ||
          (tfAutomatic && (!tfVerified || now-confirmedTfAt !in 0L..TF_STALE_MS))) {
          trendMarker702?.let{marker.showTrend702(it.rect,it.zone,it.diagonal,it.trend,it.side,true,displayZone708=it.displayZone708)}
        }
      } else if(now-markerFreshAt615 !in 0L..2500L || !pairReady(now)) {
        clearChannelMarker555();return
      }
      mainHandler.postDelayed(this,250L)
    }
  }

  // 564: chart observation uses the same read-only, two-button payout
  // reader as rotation. The legacy stake-editor inspection also required
  // an editable amount widget and parseable balance; neither is necessary
  // to observe a chart. Order execution still uses the full broker preflight.
  private fun channelChartReject564(): String? {
    if (shuttingDown || mediaProjection == null) return "CAPTURĂ INACTIVĂ"
    if (historyPageVisible433 || fxRotationNavigating) return "GRAFIC ÎN SCHIMBARE"
    if (realAccountSafetyStop517 || accountRecheckPending ||
        TouchTestService.realFxAccountVisible() ||
        !TouchTestService.demoFxAccountInForeground()) return "CONT DEMO NECONFIRMAT"
    if (moneyBurstView512 != null) return "ANIMAȚIE WIN"
    if (selectedTimeframe != "M5") return "M5 NECONFIRMAT"
    if (overlayView?.visibility != View.VISIBLE) return "MACHETĂ ASCUNSĂ"
    val now = System.currentTimeMillis()
    val pair = currentPair(now)
    if (!pairReady(now) || pair == "NEIDENTIFICAT" ||
        TouchTestService.readVisibleDemoPair() != pair) return "PERECHE OCR NECONFIRMATĂ"
    val payout = TouchTestService.readFxChartPayout(pair, false)
    if (payout == null) return "PAYOUT NECITIT"
    if (payout != 92) return "PAYOUT $payout% • RESPINS"
    return null
  }

  private fun channelDisplayAllowed555(): Boolean =
    channelChartReject564() == null

  private fun clearChannelMarker555() {
    if (Looper.myLooper() != Looper.getMainLooper()) {
      mainHandler.post { clearChannelMarker555() }
      return
    }
    mainHandler.removeCallbacks(channelWatch555)
    channelMarker555?.let { try { windowManager.removeView(it) } catch (_: Throwable) {} }
    channelMarker555 = null
    markerPair609 = ""
    markerFrame624 = -1L
    markerLine624 = null
    markerPreviewLine705 = null
    markerContextFrame706 = -1L
    trendMarker702 = null
    signalMarkerUntil702 = 0L
    channelCandidateKey555 = ""
    channelCandidateSince555 = 0L
  }

  // 582: only a strictly read contiguous staircase with real pivot geometry.
  private fun dominantTrendOpposes587(stair: JSONObject?): Boolean {
    val broad = stair?.optString("dominantDirection587") ?: ""
    val local = stair?.optString("direction") ?: ""
    return broad in listOf("BUY","SELL") && local in listOf("BUY","SELL") && broad != local
  }
  private fun validStaircase582(stair: JSONObject?): Boolean {
    if (stair == null || !stair.optBoolean("observationOnly",false) ||
        stair.optInt("strictCount582",0) < 13 || stair.optInt("steps",0) < 2 ||
        stair.optString("coordinateSpace") != "NORMALIZED_CHART_PIXELS" ||
        stair.optString("status") !in listOf("STRUCTURE","RESUMPTION") ||
        stair.optString("direction") !in listOf("BUY","SELL")) return false
    val coords = stair.optJSONArray("displaySteps") ?: return false
    val marker = stair.optJSONObject("marker") ?: return false
    return coords.length()==16 && (0 until 16).all { i ->
      val v=coords.optDouble(i,Double.NaN)
      v.isFinite() && v in 0.0..1.0
    } && listOf("x","y").all { name ->
      val v=marker.optDouble(name,Double.NaN)
      v.isFinite() && v in 0.0..1.0
    }
  }

  private fun validLiveBody583(result: JSONObject): Boolean {
    val height = result.optInt("observedBodyHeightPx",0)
    val quality = result.optInt("opticalQuality",0)
    return if (result.optBoolean("smallLiveVerified583",false))
      height in 3..4 && quality >= 80
    else height >= 5 && quality >= 75
  }

  private fun updateChannelMarker555(result: JSONObject, now: Long) {
    if (Looper.myLooper()!=Looper.getMainLooper()) return
    val frame=result.optLong("frameId",-1L)
    if(frame!=channelFrameId555 || frame!=frameCount || now-lastFrameAt !in 0L..2500L) return
    if(selectedTimeframe!="M5" || manualTfConflict || fxRotationNavigating || historyPageVisible433 ||
      TouchTestService.realFxAccountVisible() || !TouchTestService.demoFxAccountInForeground()) {
      clearChannelMarker555();return
    }
    val evidence=result.optJSONObject("channelObservation")?.optJSONObject("scaritaV1")
    val rect=Rect(channelFrameRect555)
    val pair=currentPair(now)
    val pinned=trendMarker702?.takeIf{signalMarkerUntil702>android.os.SystemClock.elapsedRealtime() && it.side in listOf("BUY","SELL") && markerPair609==pair && markerEpoch615==marketEpoch}
    if(pinned!=null) {
      val fresh=history702(evidence)
      val aligned=if(fresh!=null)reprojectTrend702(pinned,fresh,rect) else null
      channelMarker555?.let{m->
        val shown=aligned?:pinned
        m.showTrend702(shown.rect,shown.zone,shown.diagonal,shown.trend,shown.side,aligned==null,displayZone708=shown.displayZone708)
      }
      if(aligned!=null)markerFreshAt615=now
      // Historic drawing cannot authorize another entry.
      markerFrame624=-1L;markerLine624=null
      markerPreviewLine705=null
      markerContextFrame706=-1L
      return
    }
    if(signalMarkerUntil702>0L)clearChannelMarker555()
    if(!pairReady(now)||channelChartReject564()!=null) { clearChannelMarker555();return }
    // SA705: render every verified, not-invalidated structural zone before the
    // approach, without allowing its display-only reference to authorize entry.
    val approachOrCross704 = evidence?.optBoolean("approach701",false)==true ||
      evidence?.optString("side","NONE") in listOf("BUY","SELL")
    val strictZone706=evidence?.optBoolean("breakout601",false)==true &&
      evidence.optBoolean("singleLine616",false) && !evidence.optBoolean("late617",false)
    val geometry=if(strictZone706) trendGeometry702(evidence,rect) else null
    val visual=if(geometry!=null) opticalLine624(evidence?.optJSONObject("level"),rect) else null
    val local=if(geometry==null || visual==null)
      contextZone706(result.optJSONObject("channelObservation")?.optJSONObject("preview706")) else null
    if((geometry==null || visual==null) && local==null) { clearChannelMarker555();return }
    var marker=channelMarker555
    if(marker==null) {
      val view=ChannelMarker555(this)
      view.isClickable=false; view.isFocusable=false
      view.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
      val params=WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O)WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT).apply {gravity=Gravity.TOP or Gravity.START;alpha=.75f}
      try{windowManager.addView(view,params)}catch(_:Throwable){return}
      marker=view;channelMarker555=view
    }
    markerPair609=pair;markerEpoch615=marketEpoch;markerFreshAt615=now
    if(geometry!=null && visual!=null) {
      trendMarker702=geometry
      markerFrame624=frame
      markerPreviewLine705=visual
      markerLine624=if(approachOrCross704) visual else null
      markerContextFrame706=-1L
      marker?.showTrend702(rect,geometry.zone,geometry.diagonal,geometry.trend,"NONE",near=watchCandidate707(evidence),displayZone708=geometry.displayZone708)
    } else if(local!=null) {
      // No entry/reference/line history, no trade/watch qualification.
      trendMarker702=null
      markerFrame624=-1L;markerLine624=null
      markerPreviewLine705=null
      markerContextFrame706=frame
      marker?.showContext706(rect,local.zone,local.trend)
    }
    mainHandler.removeCallbacks(channelWatch555);mainHandler.postDelayed(channelWatch555,250L)
  }
  private fun pinTrendSignal702(side:String) {
    val old=trendMarker702 ?: return
    if(side !in listOf("BUY","SELL") || (old.trend=="UP")!=(side=="BUY"))return
    val signal=old.copy(side=side)
    trendMarker702=signal;signalMarkerUntil702=android.os.SystemClock.elapsedRealtime()+180_000L
    channelMarker555?.showTrend702(signal.rect,signal.zone,signal.diagonal,signal.trend,side,displayZone708=signal.displayZone708)
  }

  private class TradeMoneyBurst512(context: Context, private val source: Rect) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val d = resources.displayMetrics.density
    private val screen = IntArray(2)
    private val cyan = Color.rgb(65, 224, 255)
    private val violet = Color.rgb(221, 88, 255)
    private val gold = Color.rgb(255, 202, 63)
    var progress: Float = 0f
      set(value) { field = value; invalidate() }
    init {
      isClickable = false
      isFocusable = false
      importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
      android.util.Log.i("ScalpAtlasWIN", "GALACTIC_WIN_554_RENDERER")
    }

    private fun tint(color: Int, alpha: Int) =
      Color.argb(alpha.coerceIn(0,255),Color.red(color),Color.green(color),Color.blue(color))

    private fun glow(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int, opacity: Int) {
      if (radius <= 0f || opacity <= 0) return
      paint.style = Paint.Style.FILL
      paint.color = Color.WHITE
      paint.shader = android.graphics.RadialGradient(x,y,radius,
        intArrayOf(tint(color,opacity),tint(color,opacity/3),tint(color,0)),
        floatArrayOf(0f,.42f,1f),android.graphics.Shader.TileMode.CLAMP)
      canvas.drawCircle(x,y,radius,paint)
      paint.shader = null
    }

    private fun star(canvas: Canvas, x: Float, y: Float, r: Float, color: Int, opacity: Int) {
      paint.style = Paint.Style.FILL
      paint.color = tint(color,opacity)
      val path = android.graphics.Path()
      path.moveTo(x,y-r)
      path.lineTo(x+r*.16f,y-r*.16f)
      path.lineTo(x+r*.72f,y)
      path.lineTo(x+r*.16f,y+r*.16f)
      path.lineTo(x,y+r)
      path.lineTo(x-r*.16f,y+r*.16f)
      path.lineTo(x-r*.72f,y)
      path.lineTo(x-r*.16f,y-r*.16f)
      path.close()
      canvas.drawPath(path,paint)
    }

    private fun note(canvas: Canvas, size: Float, euro: Boolean, opacity: Int) {
      val w = size*1.72f
      val h = size*.86f
      val edge = if(euro) Color.rgb(255,188,47) else Color.rgb(71,255,158)
      val dark = if(euro) Color.rgb(116,51,3) else Color.rgb(4,77,43)
      val light = if(euro) Color.rgb(255,241,175) else Color.rgb(207,255,219)
      glow(canvas,0f,0f,w*.82f,edge,opacity/2)
      paint.style = Paint.Style.FILL
      paint.shader = android.graphics.LinearGradient(-w/2,-h/2,w/2,h/2,
        intArrayOf(tint(light,opacity),tint(edge,opacity),tint(light,opacity)),
        floatArrayOf(0f,.55f,1f),android.graphics.Shader.TileMode.CLAMP)
      canvas.drawRoundRect(-w/2,-h/2,w/2,h/2,h*.10f,h*.10f,paint)
      paint.shader = null
      paint.style = Paint.Style.STROKE
      paint.strokeWidth = maxOf(1f, h*.035f)
      paint.color = tint(dark,opacity)
      canvas.drawRoundRect(-w*.44f,-h*.39f,w*.44f,h*.39f,h*.07f,h*.07f,paint)
      paint.color = tint(light,opacity)
      canvas.drawRoundRect(-w*.48f,-h*.47f,w*.48f,h*.47f,h*.08f,h*.08f,paint)
      paint.style = Paint.Style.FILL
      paint.color = tint(dark,opacity)
      canvas.drawCircle(-w*.35f,0f,h*.07f,paint)
      canvas.drawCircle(w*.35f,0f,h*.07f,paint)
      paint.textAlign = Paint.Align.CENTER
      paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
      paint.textSize = h*.80f
      canvas.drawText(if(euro) "€" else "$",0f,h*.28f,paint)
    }

    private fun coin(canvas: Canvas, size: Float, symbol: String, opacity: Int) {
      val r = size*.48f
      glow(canvas,0f,0f,r*2.15f,gold,opacity/2)
      paint.style = Paint.Style.FILL
      paint.color = tint(Color.rgb(149,79,6),opacity)
      canvas.drawCircle(0f,0f,r,paint)
      paint.shader = android.graphics.LinearGradient(-r,-r,r,r,
        intArrayOf(tint(Color.rgb(255,250,184),opacity),tint(gold,opacity),
          tint(Color.rgb(199,109,8),opacity),tint(Color.rgb(255,234,119),opacity)),
        floatArrayOf(0f,.35f,.72f,1f),android.graphics.Shader.TileMode.CLAMP)
      canvas.drawCircle(0f,0f,r*.91f,paint)
      paint.shader = null
      paint.style = Paint.Style.STROKE
      paint.strokeWidth = maxOf(1f,r*.055f)
      paint.color = tint(Color.rgb(255,250,183),opacity)
      canvas.drawCircle(0f,0f,r*.83f,paint)
      paint.color = tint(Color.rgb(143,76,8),opacity)
      canvas.drawCircle(0f,0f,r*.72f,paint)
      paint.style = Paint.Style.FILL
      paint.textAlign = Paint.Align.CENTER
      paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
      paint.textSize = r*1.15f
      canvas.drawText(symbol,0f,r*.40f,paint)
      star(canvas,-r*.62f,-r*.62f,r*.30f,Color.WHITE,opacity)
    }

    override fun onDraw(canvas: Canvas) {
      super.onDraw(canvas)
      if (progress <= 0f || progress >= 1f || width <= 0 || height <= 0) return
      getLocationOnScreen(screen)
      val originX = source.exactCenterX()-screen[0]
      val originY = (source.top-screen[1]).toFloat()
      val top = maxOf(24f*d,height*.075f)
      val travel = (originY-top).coerceAtLeast(1f)
      val fade = minOf(1f,progress/.10f,(1f-progress)/.17f)
      val amplitude = width*.19f

      // Thin, translucent two-colour galaxy ribbons, no opaque background.
      // Keep Android's window opacity and touch-through flags unchanged.
      for (strand in 0..1) {
        val color = if(strand==0) cyan else violet
        val path = android.graphics.Path()
        val limit = minOf(1f,progress*3.1f)
        for (j in 0..48) {
          val p = limit*j/48f
          val phase = p*12.56637f + strand*3.141593f + progress*2.3f
          val x = originX + kotlin.math.sin(phase)*amplitude*p
          val y = originY-travel*p
          if(j==0) path.moveTo(x,y) else path.lineTo(x,y)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 6f*d
        paint.color = tint(color,(35*fade).toInt())
        canvas.drawPath(path,paint)
        paint.strokeWidth = 1.5f*d
        paint.color = tint(color,(135*fade).toInt())
        canvas.drawPath(path,paint)
      }
      paint.style = Paint.Style.FILL
      glow(canvas,originX,originY,width*.17f,gold,(100*fade).toInt())
      glow(canvas,originX,originY,width*.09f,violet,(110*fade).toInt())

      // Small moving star-dust particles; deterministic motion, no flashing.
      for(i in 0 until 36) {
        val p = (progress*1.5f + i*.061f)%1f
        val angle = p*12.56637f+i*2.399963f
        val spread = amplitude*(.25f+p*.75f)
        val x = originX + kotlin.math.sin(angle)*spread
        val y = originY-travel*p
        val opacity = (190f*fade*minOf(1f,p/.12f,(1f-p)/.18f)).toInt()
        val color = when(i%3) { 0 -> cyan; 1 -> violet; else -> gold }
        if(i%4==0) star(canvas,x,y,(2f+p*3f)*d,color,opacity)
        else {
          paint.color = tint(color,opacity)
          canvas.drawCircle(x,y,(.7f+p*1.2f)*d,paint)
        }
      }

      // Each currency rises from the panel, grows gradually, then fades.
      for(i in 0 until 14) {
        val delay = i*.024f
        val p = (progress-delay)/.68f
        if(p<=0f || p>=1f) continue
        val opacity = (255f*minOf(1f,p/.07f,(1f-p)/.15f,fade)).toInt()
        val phase = p*9.424778f+i*1.9f
        val x = (originX + kotlin.math.sin(phase)*amplitude*p)
          .coerceIn(28f*d,(width-28f*d).coerceAtLeast(28f*d))
        val y = originY-travel*p
        val size = (9f+38f*p)*d
        canvas.save()
        canvas.translate(x,y)
        canvas.rotate(kotlin.math.sin(phase)*19f)
        when(i%5) {
          0 -> note(canvas,size,false,opacity)
          1 -> note(canvas,size,true,opacity)
          2 -> coin(canvas,size,"₿",opacity)
          3 -> coin(canvas,size,"$",opacity)
          else -> coin(canvas,size,"€",opacity)
        }
        canvas.restore()
      }
      paint.shader = null
      paint.style = Paint.Style.FILL
      // Distinct visual edition marker, displayed only during the approved effect.
      paint.textAlign = Paint.Align.CENTER
      paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
      paint.textSize = 12f*d
      paint.color = tint(Color.rgb(205,245,255),(255f*fade).toInt())
      canvas.drawText("GALACTIC WIN",originX,originY-10f*d,paint)
    }
  }

  private var moneyBurstView512: View? = null
  private var moneyBurstAnimator512: ValueAnimator? = null

  private fun clearMoneyBurst512() {
    moneyBurstAnimator512?.removeAllListeners()
    moneyBurstAnimator512?.cancel()
    moneyBurstAnimator512 = null
    moneyBurstView512?.let {
      try { windowManager.removeView(it) } catch (_: Throwable) {}
    }
    moneyBurstView512 = null
  }

  private fun findChartResultBadge743(pixels: IntArray, w: Int, h: Int, loss:Boolean): IntArray? {
    if (w < 200 || h < 300 || pixels.size != w*h) return null
    fun red(c: Int) = (c ushr 16) and 255
    fun green(c: Int) = (c ushr 8) and 255
    fun blue(c: Int) = c and 255
    fun isResultColor(c: Int): Boolean {
      val r=red(c);val g=green(c);val b=blue(c)
      return if(loss) r>100 && r*10>g*14 && r*10>b*13
        else g>65 && g*10>r*12 && g*100>b*110
    }
    fun isDark(c: Int) = maxOf(red(c),green(c),blue(c)) < 75
    fun isWhite(c: Int): Boolean {
      val lo = minOf(red(c),green(c),blue(c))
      val hi = maxOf(red(c),green(c),blue(c))
      return lo > 150 && hi-lo < 70
    }
    fun fraction(l: Int,t: Int,r: Int,b: Int,match: (Int)->Boolean): Double {
      var count = 0
      var hit = 0
      for (y in t until b) for (x in l until r) {
        count++
        if (match(pixels[y*w+x])) hit++
      }
      return if (count == 0) 0.0 else hit.toDouble()/count
    }
    val start = (.12*h).toInt() // SA742: upper chart result badge (25849)
    val end = (.735*h).toInt()
    val minW = maxOf(20,(.08*w).toInt())
    val maxW = (.4*w).toInt()
    val minH = maxOf(6,(.023*w).toInt())
    val maxH = (.075*w).toInt()
    val maxGap = maxOf(2,(.015*w).toInt())
    val runs = Array(h) { mutableListOf<IntArray>() }
    for (y in start until end) {
      var x = 0
      while (x < w) {
        if (!isResultColor(pixels[y*w+x])) { x++; continue }
        val l = x
        var lastGreen = x
        var greenCount = 0
        while (x < w && x-lastGreen <= maxGap+1) {
          if (isResultColor(pixels[y*w+x])) { lastGreen = x; greenCount++ }
          x++
        }
        val r = lastGreen+1
        if (r-l in minW..maxW && greenCount.toDouble()/(r-l) >= .65)
          runs[y].add(intArrayOf(l,r))
      }
    }
    for (y in start until end) for (run in runs[y]) {
      val l = run[0]
      val r = run[1]
      val width = r-l
      val tol = maxOf(4,(.16*width).toInt())
      for (by in y+minH until minOf(y+maxH+1,end)) for (bottom in runs[by]) {
        if (kotlin.math.abs(l-bottom[0]) > tol || kotlin.math.abs(r-bottom[1]) > tol) continue
        val ht = by-y
        if (width.toDouble()/ht !in 2.0..8.0) continue
        val x = l+(.78*width).toInt()
        val t = y+(.2*ht).toInt()
        val b = by-(.2*ht).toInt()
        val right = minOf(w,r+(.08*width).toInt())
        if (fraction(l,t,x,b,::isDark) < .45 ||
            fraction(l,t,x,b,::isWhite) < .035 ||
            fraction(x,t,right,b,::isResultColor) < .28 ||
            fraction(x,t,right,b,::isWhite) < .025) continue
        return intArrayOf(l,y,r,by)
      }
    }
    return null
  }

  // SA711: an explicit +$ payout in the green chart result marker, never net P/L.
  private fun chartPositiveBadgeAmount553(text: String): Long? {
    val normalized = text.replace(Regex("""\s+"""), "")
    val m = Regex("""^\+[S$]?(\d{1,8})[.,](\d{2})$""").matchEntire(normalized) ?: return null
    val amount = (m.groupValues[1].toLongOrNull() ?: return null)*100L +
      (m.groupValues[2].toLongOrNull() ?: return null)
    return amount.takeIf { it > 0L }
  }

  // LOSS is the red broker completion badge with explicit zero gross payout.
  // Bare zero, a missing badge or an arbitrary negative quote are never LOSS.
  private fun chartZeroBadgeAmount743(text:String):Long? {
    val normalized=text.replace(Regex("""\s+"""),"")
    return if(Regex("""^[S$]0(?:[.,]00)?$""").matches(normalized)) 0L else null
  }
  @Volatile private var winBadgeOcrBusy553 = false
  @Volatile private var confirmedAudioAttemptWall711 = 0L
  private data class ChartResultProof743(val attempt:Long,val pair:String,val pkg:String,val gross:Long,val capturedAt:Long,val epoch:Long,val loss:Boolean)
  @Volatile private var chartResultProof743:ChartResultProof743?=null
  private var chartEntryWall742=-1L
  private var chartEntryEpoch742=-1L
  @Volatile private var chartSingleOpenAttempt742=-1L
  private var chartMultipleAttempt745=-1L
  private var chartOpenReadAttempt745=-1L
  private var chartOpenReadAt745=0L
  private fun observeOpenForChart745(tick:Long,pkg:String?) {
    val prefs=getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE)
    val attempt=prefs.getLong("attemptedWallAt454",-1L)
    val pair=prefs.getString("expectedPair429",null)?:return
    if(!prefs.getBoolean("attempted",false) || !prefs.getBoolean("liveDemo724",false) ||
        attempt<=0L || chartEntryWall742!=attempt || chartEntryEpoch742!=marketEpoch ||
        pkg==null || pkg!=prefs.getString("expectedPackage429",null) ||
        fxRotationNavigating || historyPageVisible433 || realAccountSafetyStop517 ||
        accountRecheckPending || TouchTestService.realFxAccountVisible() ||
        !TouchTestService.demoFxAccountInForeground() || TouchTestService.readVisibleDemoPair()!=pair)return
    val count=readDemoBadgeForEffect512()
    if(count!=null && count>1) {
      chartMultipleAttempt745=attempt;chartSingleOpenAttempt742=-1L;chartResultProof743=null
    }
    if(chartMultipleAttempt745==attempt || chartSingleOpenAttempt742==attempt ||
      (directChartProof790 && androidAcceptedAttempt787!=attempt))return
    if(System.currentTimeMillis()-attempt !in 0L..(TREND_EXPIRY_MS_703-15000L) || count!=1) {
      chartOpenReadAttempt745=-1L;return
    }
    if(chartOpenReadAttempt745!=attempt || tick-chartOpenReadAt745 !in 1000L..8000L) {
      chartOpenReadAttempt745=attempt;chartOpenReadAt745=tick;return
    }
    chartSingleOpenAttempt742=attempt
    confirmedAudioAttemptWall711=attempt
    cfDiagnostic717(pair,System.currentTimeMillis(),tick,"LIVE_DEMO_LATE_BROKER_OPEN_2_OF_2_745")
    liveDemoStatus724="POZIȚIE DEMO VIZIBILĂ 2/2 • ID NECITIT"
    diagnosticStatus733=liveDemoStatus724;diagnosticStatusUntil733=tick+15000L
    playConfirmedEntry741(prefs.getString("expectedSide437",null),attempt)
  }
  @Volatile private var androidAcceptedAttempt787=-1L
  private var chartFooterOcrAttempt787=-1L
  private var chartFooterOcrAt787=0L
  private fun observeChartFooter787(labels:List<Pair<String,Rect>>,w:Int,h:Int,capturedAt:Long,generation:Long) {
    if(!directChartProof790 || shuttingDown || mediaProjection==null || historyPageVisible433 ||
        fxRotationNavigating || rotationConfirmPending774 || accountRecheckPending ||
        realAccountSafetyStop517 || TouchTestService.realFxAccountVisible() ||
        !TouchTestService.demoFxAccountInForeground() || TouchTestService.fxListVisible(false) ||
        generation!=chartIdentityGeneration560 || System.currentTimeMillis()-capturedAt !in 0L..3000L)return
    val prefs=getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE)
    val attempt=prefs.getLong("attemptedWallAt454",-1L)
    val pair=prefs.getString("expectedPair429",null)?:return
    val pkg=prefs.getString("expectedPackage429",null)?:return
    if(!prefs.getBoolean("attempted",false) || !prefs.getBoolean("liveDemo724",false) ||
       chartEntryWall742!=attempt || chartEntryEpoch742!=marketEpoch || androidAcceptedAttempt787!=attempt ||
       capturedAt-attempt !in 1000L..(TREND_EXPIRY_MS_703-15000L) ||
       chartSingleOpenAttempt742==attempt || chartMultipleAttempt745==attempt ||
       TouchTestService.activeDemoExecutorPackageForReview()!=pkg ||
       TouchTestService.readVisibleDemoPair()!=pair)return
    val overlay=currentOverlayBounds488()
    val footer=labels.filter { (_,r)->r.centerX()<w*.36f && r.centerY()>h*.83f &&
      r.centerY()<h*.99f && r.height()<h*.085f && !Rect.intersects(r,overlay) }
    val combined=Regex("""(?i)^(?:Tranzacții|Tranzactii|Transactions|Trades)\s*[:·,]?\s*\(?([1-9][0-9]*)\)?$""")
    val named788=Regex("""(?i)^(?:Tranzacții|Tranzactii|Transactions|Trades)$""")
    val tabs788=footer.filter{(label,_)->named788.matches(label.trim())}
    val split788=footer.filter{(label,r)->label.trim().matches(Regex("""^[1-9]$""")) &&
      r.width()<w*.08f && r.height()<h*.045f && tabs788.any{(_,tab)->
        kotlin.math.abs(r.centerX()-tab.centerX())<w*.10f &&
        r.centerY()>=tab.centerY()-h*.045f && r.centerY()<=tab.centerY()+h*.012f &&
        !Rect.intersects(r,tab)}}
      .mapNotNull{(label,_)->label.trim().toIntOrNull()}
    val namedOpen789=Regex("""(?i)^(?:([1-9][0-9]*)\s+(?:open|active)\s+(?:trades?|positions?)|(?:(?:open|active)\s+(?:trades?|positions?)|(?:tranzacții|tranzactii|poziții|pozitii)\s+deschise)\s*[:=]?\s*\(?\s*([1-9][0-9]*)\s*\)?)$""")
    val chartOpen789=labels.filter { (_,r)->r.centerY()>h*.16f && r.centerY()<h*.99f &&
      r.height()<h*.09f && r.width()<w*.75f && !Rect.intersects(r,overlay) }
      .mapNotNull{(label,_)-> namedOpen789.matchEntire(label.trim())
        ?.groupValues?.let{it[1].ifEmpty{it[2]} }?.toIntOrNull()}
    val counts=(footer.mapNotNull { (label,_)->combined.matchEntire(label.trim())
      ?.groupValues?.getOrNull(1)?.toIntOrNull() }+split788+chartOpen789).distinct()
    if(counts.any{it>1}){chartMultipleAttempt745=attempt;chartFooterOcrAttempt787=-1L;return}
    val count=counts.singleOrNull()
    // Never use arbitrary isolated numbers, payout, amount, or absence as proof.
    if(count!=1){chartFooterOcrAttempt787=-1L;return}
    val semantic=TouchTestService.inspectVisibleDemoOpenBadgeReadOnly()
    if(TouchTestService.inspectVisibleDemoOpenBadgeReadOnly(requireExplicitZero746=true)=="QT DEMO • ZERO POZIȚII EXPLICIT PE GRAFIC" ||
       semantic!="QT DEMO • NR. TRANZACȚII NEVERIFICAT • NU DUBLEZ" &&
       !semantic.startsWith("QT DEMO • INDICATOR 1 ")) {
      chartFooterOcrAttempt787=-1L;return
    }
    if(chartFooterOcrAttempt787==attempt && capturedAt-chartFooterOcrAt787 in 0L..999L)return
    if(chartFooterOcrAttempt787!=attempt || capturedAt-chartFooterOcrAt787 !in 1000L..9000L) {
      chartFooterOcrAttempt787=attempt;chartFooterOcrAt787=capturedAt
      return
    }
    chartSingleOpenAttempt742=attempt
    confirmedAudioAttemptWall711=attempt
    liveDemoStatus724="POZIȚIE DEMO VIZIBILĂ OCR 2/2 • ID NECITIT"
    diagnosticStatus733=liveDemoStatus724
    diagnosticStatusUntil733=android.os.SystemClock.elapsedRealtime()+15000L
    cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_DEMO_CHART_FOOTER_OCR_2_OF_2_787")
    playConfirmedEntry741(prefs.getString("expectedSide437",null),attempt)
  }

  private var chartClearAttempt742=-1L
  private var chartClearRead742=0L
  @Volatile private var winBadgeLastScan553 = 0L
  private var winObservedAttempt711 = 0L
  private var winBaselineClear711 = false
  // ML Kit callbacks run on main. The capture thread only records the absence baseline.
  private var winOcrAttempt711 = 0L
  private var winOcrAmount711 = 0L
  private var winOcrCapturedAt711 = 0L
  private val winBadgeOcr553 by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

  private fun winVisualHold553(): Boolean = false

  // SA711 notification only. No order-state mutations, gestures, auto rearm,
  // history navigation, P/L accounting, timer resets or visual WIN animation.
  private fun observeChartWinVisual553(frame: Bitmap, capturedAt: Long) {
    if (!CHART_ONLY_DEMO_462 || shuttingDown || mediaProjection == null || historyPageVisible433 ||
        fxRotationNavigating || realAccountSafetyStop517 || winBadgeOcrBusy553) return
    val prefs = getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE)
    val attempt = prefs.getLong("attemptedWallAt454", -1L)
    val age = capturedAt-attempt
    val stake = prefs.getLong("expectedStakeCents429", -1L)
    val payout = prefs.getInt("expectedPayout429", -1)
    val pair = prefs.getString("expectedPair429", null) ?: return
    val pkg = prefs.getString("expectedPackage429", null) ?: return
    if (!prefs.getBoolean("attempted", false) || attempt <= 0L ||
        confirmedAudioAttemptWall711 != attempt ||
        prefs.getLong("expectedExpiryMs703", 0L) != TREND_EXPIRY_MS_703 ||
        age !in (TREND_EXPIRY_MS_703-25_000L)..(TREND_EXPIRY_MS_703+25_000L) ||
        stake !in 1L..9_999_999_999L || payout !in 92..100 ||
        TouchTestService.realFxAccountVisible() || !TouchTestService.demoFxAccountInForeground() ||
        TouchTestService.activeDemoExecutorPackageForReview() != pkg ||
        TouchTestService.readVisibleDemoPair() != pair) return
    val now = android.os.SystemClock.elapsedRealtime()
    if (now-winBadgeLastScan553 < 500L) return
    winBadgeLastScan553 = now
    if (winObservedAttempt711 != attempt) {
      winObservedAttempt711 = attempt
      winBaselineClear711 = false
    }
    val pixels = IntArray(frame.width*frame.height)
    frame.getPixels(pixels,0,frame.width,0,0,frame.width,frame.height)
    val winBadge=findChartResultBadge743(pixels,frame.width,frame.height,false)
    val lossBadge=findChartResultBadge743(pixels,frame.width,frame.height,true)
    val isLoss=lossBadge!=null
    val badge=if(winBadge!=null && lossBadge!=null)null else winBadge ?: lossBadge
    // Observe a clean chart BEFORE expiry; ambiguous red + green never qualifies.
    if (age < TREND_EXPIRY_MS_703-5_000L) {
      winBaselineClear711 = winBadge == null && lossBadge == null
      return
    }
    if (!winBaselineClear711 || badge == null) return
    val expectedGross = (stake*(100+payout)+50L)/100L
    val l = badge[0]
    val t = badge[1]
    val w = badge[2]-l
    val h = badge[3]-t
    // Remove colored border and right check icon to isolate the currency text.
    val left = (l+maxOf(1,(.03*w).toInt())).coerceAtLeast(0)
    val top = (t+maxOf(3,(.14*h).toInt())).coerceAtLeast(0)
    val right = (l+((if(isLoss) .69 else .74)*w).toInt()).coerceAtMost(frame.width)
    val bottom = (t+h-maxOf(2,(.1*h).toInt())).coerceAtMost(frame.height)
    if (right <= left || bottom <= top) return
    val crop = Bitmap.createBitmap(frame,left,top,right-left,bottom-top)
    val enlarged = Bitmap.createScaledBitmap(crop,crop.width*3,crop.height*3,true)
    if (enlarged !== crop) crop.recycle()
    winBadgeOcrBusy553 = true
    try {
      winBadgeOcr553.process(InputImage.fromBitmap(enlarged,0))
        .addOnSuccessListener { result ->
          if (shuttingDown || mediaProjection == null || historyPageVisible433 ||
              fxRotationNavigating || realAccountSafetyStop517 ||
              System.currentTimeMillis()-capturedAt !in 0L..4_000L ||
              !prefs.getBoolean("attempted", false) ||
              prefs.getLong("attemptedWallAt454", -1L) != attempt ||
              confirmedAudioAttemptWall711 != attempt ||
              TouchTestService.realFxAccountVisible() || !TouchTestService.demoFxAccountInForeground() ||
              TouchTestService.activeDemoExecutorPackageForReview() != pkg ||
              TouchTestService.readVisibleDemoPair() != pair) return@addOnSuccessListener
          val amounts = (result.textBlocks.flatMap { it.lines }.map { it.text } +
            result.text).mapNotNull { if(isLoss)chartZeroBadgeAmount743(it) else chartPositiveBadgeAmount553(it) }.distinct()
          val amount = amounts.singleOrNull() ?: return@addOnSuccessListener
          // Compare gross payout, NOT balance; allow one cent of broker rounding.
          if(isLoss) { if(amount!=0L)return@addOnSuccessListener }
          else if (amount <= stake || kotlin.math.abs(amount-expectedGross) > 1L) return@addOnSuccessListener
          val spacing = capturedAt-winOcrCapturedAt711
          if (winOcrAttempt711 == attempt && winOcrAmount711 == amount && spacing in 500L..5_000L) {
            if(prefs.getBoolean("liveDemo724",false) && chartEntryWall742==attempt && chartEntryEpoch742==marketEpoch && chartSingleOpenAttempt742==attempt && chartMultipleAttempt745!=attempt && chartResultProof743==null) {
              chartResultProof743=ChartResultProof743(attempt,pair,pkg,amount,capturedAt,marketEpoch,isLoss)
              cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),
                "LIVE_DEMO_CHART_"+(if(isLoss)"LOSS" else "WIN")+"_GROSS_CENTS_"+amount)
            }
            playResultForAttempt711(amount-stake, attempt)
            android.util.Log.i("ScalpAtlasResult", "Two fresh matching chart result badges")
          } else {
            winOcrAttempt711 = attempt
            winOcrAmount711 = amount
            winOcrCapturedAt711 = capturedAt
          }
        }
        .addOnCompleteListener {
          enlarged.recycle()
          winBadgeOcrBusy553 = false
        }
    } catch (_: Throwable) {
      enlarged.recycle()
      winBadgeOcrBusy553 = false
    }
  }

  // Do not defer to a different chart: this cue is for the current badge only.
  private fun queueVerifiedWinVisual553(positionId: String, positiveAmountCents: Long) {
    if (positiveAmountCents <= 0L || positionId.isBlank()) return
    if (shuttingDown || mediaProjection == null || historyPageVisible433 ||
        fxRotationNavigating || TouchTestService.realFxAccountVisible() ||
        !TouchTestService.demoFxAccountInForeground()) return
    showMoneyBurstOnVerifiedDemoWin553(positionId, positiveAmountCents)
  }

  private fun showMoneyBurstOnVerifiedDemoWin553(positionId: String, positiveAmountCents: Long) {
    if (true) return // SA607: WIN animation disabled
    if (Looper.myLooper() != Looper.getMainLooper()) {
      mainHandler.post { showMoneyBurstOnVerifiedDemoWin553(positionId, positiveAmountCents) }
      return
    }
    if (positiveAmountCents <= 0L || positionId.isBlank() || shuttingDown || mediaProjection == null ||
        TouchTestService.realFxAccountVisible() || !TouchTestService.demoFxAccountInForeground()) return
    val panel = overlayView ?: return
    if (!panel.isAttachedToWindow || panel.width <= 0 || panel.height <= 0) return
    // Exactly once per fresh visual event ID, including across restarts.
    val prefs = getSharedPreferences("scalp_atlas_win_visual553", Context.MODE_PRIVATE)
    if (prefs.getBoolean("win:" + positionId, false)) return
    val loc = IntArray(2)
    panel.getLocationOnScreen(loc)
    val rect = Rect(loc[0], loc[1], loc[0] + panel.width, loc[1] + panel.height)
    clearMoneyBurst512()
    clearChannelMarker555()
    val overlay = TradeMoneyBurst512(this, rect)
    val params = WindowManager.LayoutParams(
      WindowManager.LayoutParams.MATCH_PARENT,
      WindowManager.LayoutParams.MATCH_PARENT,
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      else WindowManager.LayoutParams.TYPE_PHONE,
      WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
      PixelFormat.TRANSLUCENT
    ).apply {
      gravity = Gravity.TOP or Gravity.START
      // Android 12+ obscured-touch protection limits non-touchable overlays
      // from a different app; keep total alpha below 0.8, including the
      // solid center of any drawn note. Never intercept broker gestures.
      alpha = .65f
    }
    try {
      windowManager.addView(overlay, params)
    } catch (_: Throwable) {
      return
    }
    moneyBurstView512 = overlay
    prefs.edit().putBoolean("win:" + positionId, true).apply()
    moneyBurstAnimator512 = ValueAnimator.ofFloat(0f, 1f).apply {
      duration = 10_000L
      interpolator = LinearInterpolator()
      addUpdateListener { animator ->
        if (moneyBurstView512 === overlay) overlay.progress = animator.animatedValue as Float
      }
      addListener(object : android.animation.AnimatorListenerAdapter() {
        override fun onAnimationEnd(animation: android.animation.Animator) {
          if (moneyBurstView512 === overlay) clearMoneyBurst512()
        }
      })
      start()
    }
  }

  // 512: QT Demo's bottom-navigation number is VISUAL evidence only,
  // not a position UUID and NEVER enough for rearming, booking P/L or MG.
  // The missing badge is treated as a visual baseline of zero ONLY for
  // comparing a possible new counter after a fresh Android gesture.
  private fun readDemoBadgeForEffect512(): Int? {
    val read = TouchTestService.inspectVisibleDemoOpenBadgeReadOnly()
    val found = Regex("""^QT DEMO • INDICATOR ([1-9][0-9]*) LÂNGĂ TRANZACȚII""").find(read)
    if (found != null) return found.groupValues[1].toIntOrNull()
    return if (read == "QT DEMO • NR. TRANZACȚII NEVERIFICAT • NU DUBLEZ" &&
      (!directChartProof790 || TouchTestService.inspectVisibleDemoOpenBadgeReadOnly(requireClearFooter757=true)=="QT DEMO • FOOTER LIBER 757" ||
        TouchTestService.inspectVisibleDemoOpenBadgeReadOnly(requireExplicitZero746=true)=="QT DEMO • ZERO POZIȚII EXPLICIT PE GRAFIC")) 0 else null
  }

  private fun verifyNewVisualDemoBadge512(
    expectedPair: String, attemptedWall: Long, beforeCount: Int?
  ) {
    if (beforeCount == null || attemptedWall <= 0L) return
    val prefs = getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE)
    val expectedPackage = prefs.getString("expectedPackage429", null) ?: return
    mainHandler.postDelayed(object : Runnable {
      var checks = 0
      var consecutive = 0
      var singleConsecutive742 = 0
      var firstPositive793 = 0L
      var lastObserved784: String? = null
      override fun run() {
        if(directChartProof790 && chartSingleOpenAttempt742==attemptedWall)return
        if (checks >= 30 && (!directChartProof790 || checks >= 180)) {
          if(!shuttingDown && prefs.getBoolean("attempted",false) && prefs.getLong("attemptedWallAt454",-1L)==attemptedWall && prefs.getBoolean("liveDemo724",false)) {
            cfDiagnostic717(expectedPair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_DEMO_BROKER_BADGE_TIMEOUT_NO_OPEN_ID")
            liveDemoStatus724="GEST FINALIZAT • FĂRĂ CONFIRMARE BROKER PE GRAFIC"
            diagnosticStatus733=liveDemoStatus724
            diagnosticStatusUntil733=android.os.SystemClock.elapsedRealtime()+15000L
          }
          return
        }
        checks++
        if (shuttingDown || mediaProjection == null ||
            realAccountSafetyStop517 || TouchTestService.realFxAccountVisible() ||
            !prefs.getBoolean("attempted", false) ||
            prefs.getLong("attemptedWallAt454", -1L) != attemptedWall ||
            prefs.getString("expectedPair429", null) != expectedPair)
          return
        // SA782: an uncovered footer or a transient foreground gap can take
        // several frames. Retry only the READ, never the order or navigation.
        if (accountRecheckPending || !TouchTestService.demoFxAccountInForeground() ||
            TouchTestService.activeDemoExecutorPackageForReview() != expectedPackage ||
            TouchTestService.fxListVisible(false)) {
          consecutive=0;singleConsecutive742=0;firstPositive793=0L
          mainHandler.postDelayed(this,700L)
          return
        }
        val newPair = TouchTestService.readVisibleDemoPair()
        val rawBadge784=TouchTestService.inspectVisibleDemoOpenBadgeReadOnly()
        if(directChartProof790 && rawBadge784!=lastObserved784) {
          lastObserved784=rawBadge784
          cfDiagnostic717(expectedPair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"TEST784_BROKER_READ_"+rawBadge784)
        }
        val currentBadge = if(directChartProof790) Regex("""^QT DEMO • INDICATOR ([1-9][0-9]*) LÂNGĂ TRANZACȚII""")
          .find(rawBadge784)?.groupValues?.getOrNull(1)?.toIntOrNull() else readDemoBadgeForEffect512()
        consecutive = if (newPair == expectedPair &&
            currentBadge != null && currentBadge > beforeCount &&
            (!directChartProof790 || (androidAcceptedAttempt787==attemptedWall &&
              currentBadge==1 && chartMultipleAttempt745!=attemptedWall)))
          consecutive + 1 else 0
        singleConsecutive742=if(newPair==expectedPair && currentBadge==1 && beforeCount==0) singleConsecutive742+1 else 0
        if(currentBadge!=null && currentBadge>1 && chartEntryWall742==attemptedWall)chartMultipleAttempt745=attemptedWall
        val observedTick793=android.os.SystemClock.elapsedRealtime()
        if(consecutive==0)firstPositive793=0L
        else if(firstPositive793==0L)firstPositive793=observedTick793
        if (consecutive >= 2 && observedTick793-firstPositive793>=1000L) {
          if(directChartProof790 && chartSingleOpenAttempt742==attemptedWall)return
          if(singleConsecutive742>=2 && chartEntryWall742==attemptedWall && chartEntryEpoch742==marketEpoch && chartMultipleAttempt745!=attemptedWall)
            chartSingleOpenAttempt742=attemptedWall
          // An observed increase in open orders confirms submission, NOT P/L.
          confirmedAudioAttemptWall711 = attemptedWall
          if(prefs.getBoolean("liveDemo724",false))
            playConfirmedEntry741(prefs.getString("expectedSide437",null),attemptedWall)
          else playExecuted710(prefs.getString("expectedSide437", null))
          if(prefs.getBoolean("liveDemo724",false)) {
            cfDiagnostic717(expectedPair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_DEMO_BROKER_BADGE_2_OF_2_NOT_OPEN_ID")
            liveDemoStatus724="ORDIN DEMO VIZIBIL 2/2 • ID NECITIT"
            diagnosticStatus733=liveDemoStatus724
            diagnosticStatusUntil733=android.os.SystemClock.elapsedRealtime()+15000L
          }
        } else {
          mainHandler.postDelayed(this, 700L)
        }
      }
    }, 750L)
  }

  private class ShockCandleView(context: Context) : View(context) {
    var direction: String = "NONE"
      set(value) {
        if (field != value) {
          field = value
          invalidate()
        }
      }
    // The miniature stays in place, but candle body/wicks react to NEW
    // captured pixels. Never animate prices without incoming frames.
    var bodyPx: Int = 24
    var topWickPx: Int = 8
    var bottomWickPx: Int = 8
    fun updateObserved(body: Int, upper: Int, lower: Int) {
      bodyPx = body.coerceIn(5, 200)
      topWickPx = upper.coerceIn(0, 150)
      bottomWickPx = lower.coerceIn(0, 150)
      invalidate()
    }

    override fun onDraw(canvas: Canvas) {
      super.onDraw(canvas)
      val tone = when (direction) {
        "BUY" -> Color.rgb(33, 211, 125)
        "SELL" -> Color.rgb(226, 72, 85)
        else -> Color.rgb(171, 182, 193)
      }
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tone
        style = Paint.Style.STROKE
        strokeWidth = width * 0.055f
        strokeCap = Paint.Cap.ROUND
      }
      val cx = width * 0.5f
      val scale = height * 0.65f / max(70f, (bodyPx + topWickPx + bottomWickPx).toFloat())
      val bodyHeight = (bodyPx * scale).coerceIn(height * 0.13f, height * 0.58f)
      val topWick = (topWickPx * scale).coerceIn(0f, height * 0.16f)
      val bottomWick = (bottomWickPx * scale).coerceIn(0f, height * 0.16f)
      val bodyTop = height * 0.5f - bodyHeight * 0.5f
      val bodyBottom = bodyTop + bodyHeight
      canvas.drawLine(cx, bodyTop - topWick, cx, bodyBottom + bottomWick, p)
      p.style = Paint.Style.FILL
      canvas.drawRoundRect(
        width * 0.29f, bodyTop, width * 0.71f, bodyBottom,
        width * 0.05f, width * 0.05f, p
      )
    }
  }


  /**
   * Pulse only the circle, never the text. 500 ms brighter + 500 ms dimmer.
   * This is a VISUAL confirmation only; no signals or BIPs are emitted here.
   */
  private class ShockPulseDrawable(private val strokePx: Float) : android.graphics.drawable.Drawable() {
    var direction: String = "NONE"
      set(value) { if (field != value) { field = value; invalidateSelf() } }
    var intensity: Float = 0.35f
      set(value) { field = value.coerceIn(0f, 1f); invalidateSelf() }
    override fun draw(canvas: Canvas) {
      val cx = bounds.exactCenterX()
      val cy = bounds.exactCenterY()
      val radius = (min(bounds.width(), bounds.height()) * 0.5f - strokePx * 1.6f).coerceAtLeast(1f)
      val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
      }
      val tone = when(direction) {
        "BUY" -> Color.rgb(0, 204, 102)
        "SELL" -> Color.rgb(235, 52, 72)
        else -> Color.rgb(221, 233, 229)
      }
      paint.color = tone
      if (direction == "NONE") {
        paint.strokeWidth = strokePx
        paint.alpha = 255
        canvas.drawCircle(cx, cy, radius, paint)
      } else {
        // Subtle outer colored halo, never obscures the broker's candles.
        paint.strokeWidth = strokePx * 2.5f
        paint.alpha = (20f + 35f * intensity).roundToInt().coerceIn(0, 255)
        canvas.drawCircle(cx, cy, radius, paint)
        paint.strokeWidth = strokePx
        paint.alpha = (89f + 166f * intensity).roundToInt().coerceIn(0, 255)
        canvas.drawCircle(cx, cy, radius, paint)
      }
    }
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
  }

  private var pulseRingDrawable: ShockPulseDrawable? = null
  private var pulseRingAnimator: ValueAnimator? = null
  private var pulseRingDirection = "NONE"

  private fun stopPulseRing() {
    pulseRingAnimator?.cancel()
    pulseRingAnimator = null
    pulseRingDirection = "NONE"
    pulseRingDrawable?.apply { direction = "NONE"; intensity = 0.35f }
  }

  private fun setPulseRing(direction: String) {
    val next = if (direction == "BUY" || direction == "SELL") direction else "NONE"
    if (pulseRingDirection == next) return
    stopPulseRing()
    if (next == "NONE") return
    pulseRingDirection = next
    pulseRingDrawable?.direction = next
    pulseRingAnimator = ValueAnimator.ofFloat(0.35f, 1f, 0.35f).apply {
      duration = 1000L
      repeatCount = ValueAnimator.INFINITE
      interpolator = LinearInterpolator()
      addUpdateListener { animation ->
        val now = System.currentTimeMillis()
        // Strict stop on signal expiry, market change, absent/late capture, or TF loss.
        val safe = pulseRingDirection == next && lockedDir == next &&
          now < lockedUntil && analyzerReady &&
          lastCapturedImageAt > 0L && now - lastCapturedImageAt in 0L..3500L &&
          pairReady(now) && !manualTfConflict &&
          (!tfAutomatic || (tfVerified && now - confirmedTfAt in 0L..TF_STALE_MS))
        if (!safe) stopPulseRing()
        else pulseRingDrawable?.intensity = animation.animatedValue as Float
      }
      start()
    }
  }

  // Variant 3 mini trend: plot observed three CLOSED candle closes.
  // Without data the graph does NOT simulate a rising/falling direction.
  private class MiniTrendView(context: Context) : View(context) {
    private var points = floatArrayOf()
    private var direction = "NONE"
    fun showData(values: FloatArray, trend: String) {
      points = values.copyOf()
      direction = trend
      invalidate()
    }
    override fun onDraw(canvas: Canvas) {
      super.onDraw(canvas)
      val w = width.toFloat()
      val h = height.toFloat()
      val guide = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(75, 94, 120)
        strokeWidth = 1.2f
      }
      canvas.drawLine(w * .06f, h * .70f, w * .94f, h * .70f, guide)
      if (points.size < 3) return
      val tone = when(direction) {
        "BUY" -> Color.rgb(35, 212, 116)
        "SELL" -> Color.rgb(242, 84, 91)
        else -> Color.rgb(156, 171, 189)
      }
      val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tone
        style = Paint.Style.STROKE
        strokeWidth = 2.7f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
      }
      val plot = Path()
      points.forEachIndexed { i, v ->
        val x = w * (.08f + .84f * i / (points.size - 1))
        val y = h * (.12f + .75f * v.coerceIn(0f,100f) / 100f)
        if (i==0) plot.moveTo(x,y) else plot.lineTo(x,y)
      }
      canvas.drawPath(plot,line)
      // Finishes with an arrow aligned to the observed last segment.
      val last=points.last().coerceIn(0f,100f)
      val penult=points[points.size-2].coerceIn(0f,100f)
      val endX=w*.92f
      val endY=h*(.12f+.75f*last/100f)
      val dx=w*.84f/(points.size-1)
      val dy=h*.75f*(last-penult)/100f
      val len=kotlin.math.sqrt(dx*dx+dy*dy).coerceAtLeast(1f)
      val ux=dx/len
      val uy=dy/len
      val wing=6f
      val arrow=Path().apply {
        moveTo(endX-ux*wing-uy*wing*.7f,endY-uy*wing+ux*wing*.7f)
        lineTo(endX,endY)
        lineTo(endX-ux*wing+uy*wing*.7f,endY-uy*wing-ux*wing*.7f)
      }
      canvas.drawPath(arrow,line)
    }
  }

  private var trendMiniView: MiniTrendView? = null
  private var trendPercentLabel: TextView? = null
  private var trendDirectionLabel: TextView? = null
  private var candleGraphic: ShockCandleView? = null
  private var qualityText: TextView? = null
  private var shockDurationText: TextView? = null
  private var shockReasonText: TextView? = null
  private var signalGateNote: TextView? = null
  // 451: compact, read-only Martingale state; never triggers a broker gesture.
  private var martingaleStatusText: TextView? = null
  private var wickText: TextView? = null
  private var signalBlinkAnimator: ValueAnimator? = null
  private var signalBlinkDirection = "NONE"
  private fun stopSignalBlink() {
    signalBlinkAnimator?.cancel()
    signalBlinkAnimator = null
    signalBlinkDirection = "NONE"
    signalText?.alpha = 1f
  }
  private fun setSignalBlink(direction: String) {
    val next = if (direction == "BUY" || direction == "SELL") direction else "NONE"
    if (next == signalBlinkDirection) return
    stopSignalBlink()
    if (next == "NONE") return
    signalBlinkDirection = next
    // Full visible -> dim -> visible cycle = 1500ms.
    signalBlinkAnimator = ValueAnimator.ofFloat(1f, 0.08f, 1f).apply {
      duration = 1500L
      repeatCount = ValueAnimator.INFINITE
      interpolator = LinearInterpolator()
      addUpdateListener { animator ->
        val now = System.currentTimeMillis()
        val safe = signalBlinkDirection == next && lockedDir == next &&
          now < lockedUntil && analyzerReady &&
          lastCapturedImageAt > 0L && now-lastCapturedImageAt in 0L..3500L &&
          pairReady(now) && !manualTfConflict &&
          (!tfAutomatic || (tfVerified && now-confirmedTfAt in 0L..TF_STALE_MS))
        if (!safe) stopSignalBlink()
        else signalText?.alpha = animator.animatedValue as Float
      }
      start()
    }
  }
  private var captureStatusText: TextView? = null
  private var liveCameraDot: View? = null
  private var liveCameraAnimator: ValueAnimator? = null
  private var liveCameraDotActive = false
  private var signalRing: LinearLayout? = null

  // Purple camera-live LED: subtle soft halo + one pulse per second.
  // Only recent captured/analyzed frames enable this visual indicator.
  private fun stopLiveCameraDot() {
    liveCameraDotActive = false
    liveCameraAnimator?.cancel()
    liveCameraAnimator = null
    liveCameraDot?.alpha = 1f
    liveCameraDot?.scaleX = 1f
    liveCameraDot?.scaleY = 1f
    liveCameraDot?.visibility = View.GONE
  }

  private fun setLiveCameraDotActive(active: Boolean) {
    if (!active) {
      if (liveCameraDotActive) stopLiveCameraDot()
      return
    }
    if (liveCameraDotActive) return
    liveCameraDotActive = true
    liveCameraDot?.apply {
      visibility = View.VISIBLE
      alpha = 0.55f
      scaleX = 0.90f
      scaleY = 0.90f
    }
    liveCameraAnimator = ValueAnimator.ofFloat(0.55f, 1f, 0.55f).apply {
      duration = 1000L  // one full pulse per second
      repeatCount = ValueAnimator.INFINITE
      interpolator = LinearInterpolator()
      addUpdateListener { animator ->
        val now = System.currentTimeMillis()
        // No purple LIVE glow over an old/frozen capture.
        val streamFresh = analyzerReady && lastCapturedImageAt > 0L &&
          now - lastCapturedImageAt in 0L..3500L &&
          lastAnalysisResultAt > 0L && now - lastAnalysisResultAt in 0L..5000L
        if (!streamFresh) stopLiveCameraDot()
        else {
          val bright = animator.animatedValue as Float
          liveCameraDot?.alpha = bright
          // Gentle breathing glow, not a directional trading alert.
          val size = 0.90f + (bright - 0.55f) / 0.45f * 0.22f
          liveCameraDot?.scaleX = size
          liveCameraDot?.scaleY = size
        }
      }
      start()
    }
  }

  private fun createOverlay() {
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      // 499: narrow lightweight pill while preserving the original full layout.
      setPadding(dp(5), dp(3), dp(5), dp(4))
      // 434: border LED stays on in compact and expanded modes.
      // It replaces only the white CARD drawable, not the broker overlay UI.
      neonEdgeDrawable434 = null
      background = rounded(Color.rgb(250,252,255), Color.rgb(93,117,146))
      elevation = dp(3).toFloat()
    }

    // No ScalpAtlas title. A visible close button ensures LIVE is never trapped
    // over the broker. The bell is the ONLY sound control.
    val header = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
    }
    val close = TextView(this).apply {
      text = "×"
      textSize = 21f
      setTextColor(Color.rgb(95, 108, 113))
      gravity = Gravity.CENTER
      contentDescription = "Închide suprapunerea și oprește LIVE"
      setOnClickListener { requestOverlayStop588() }
    }
    close.visibility = View.VISIBLE // Small X immediately ends LIVE, capture and any robot arm.
    header.addView(close, LinearLayout.LayoutParams(dp(22), dp(32)))
    // 467: User-approved miniature brain (transparent blue glow and tiny stars).
    // Visual-only: the animation cannot arm, signal, or place broker orders.
    val rotatingBrain467 = ImageView(this).apply {
      setImageResource(R.drawable.scalp_brain)
      scaleType = ImageView.ScaleType.FIT_CENTER
      contentDescription = "Creier Scalp Atlas luminos, rotire continuă"
      cameraDistance = dp(1000).toFloat()
      isClickable = false
      importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    val brainEclipse = android.widget.FrameLayout(this).apply {
      val corona = View(this@ScalpOverlayService).apply {
        background = GradientDrawable().apply {
          shape = GradientDrawable.OVAL
          gradientType = GradientDrawable.RADIAL_GRADIENT
          gradientRadius = dp(14).toFloat()
          colors = intArrayOf(Color.rgb(14, 15, 37), Color.rgb(25, 24, 53), Color.rgb(185, 85, 24))
          setStroke(dp(1), Color.rgb(255, 193, 75))
        }
      }
      addView(corona, android.widget.FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER))
      addView(rotatingBrain467, android.widget.FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
    }
    header.addView(brainEclipse, LinearLayout.LayoutParams(dp(27), dp(28)))
    // 499: the brain can also be tapped to cycle corners, or dragged.
    brainEclipse.isClickable = true
    brainEclipse.contentDescription = "Creier Scalp Atlas. Panou fix jos."
    rotatingBrainAnimator467?.cancel()
    rotatingBrainAnimator467 = android.animation.ObjectAnimator.ofFloat(
      rotatingBrain467, "rotationY", 0f, 360f
    ).apply {
      duration = 6200L
      repeatCount = ValueAnimator.INFINITE
      repeatMode = ValueAnimator.RESTART
      interpolator = LinearInterpolator()
      start()
    }
    val headerGap = View(this)
    header.addView(headerGap, LinearLayout.LayoutParams(0, dp(1), 1f))
    val compactStatus = TextView(this).apply {
      text = "SA791 • SCAN"
      textSize = 12f
      gravity = Gravity.CENTER
      setTextColor(Color.rgb(74, 93, 106))
      setTypeface(typeface, android.graphics.Typeface.BOLD)
      maxLines = 1
      contentDescription = "Stare ȘOC live. Panou fix jos."
    }
    compactStatusText = compactStatus
    val compactCenter = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER
    }
    compactCenter.addView(compactStatus, LinearLayout.LayoutParams(-1, dp(16)))
    val staircaseScoreView576 = TextView(this).apply {
      text = "BREAKOUT —/100"
      textSize = 10f
      gravity = Gravity.CENTER
      setTextColor(Color.rgb(74, 93, 106))
      setTypeface(typeface, android.graphics.Typeface.BOLD)
      maxLines = 1
      contentDescription = "Scor experimental al structurii scăriței, nu probabilitate de câștig"
      importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    staircaseScoreText576 = staircaseScoreView576
    compactCenter.addView(staircaseScoreView576, LinearLayout.LayoutParams(-1, dp(15)))
    // 593: keep the internal score but remove the numeric row from the fixed dock.
    staircaseScoreView576.visibility = View.GONE
    val fibView592 = TextView(this).apply {
      text = "FIB OBS —"
      textSize = 9f
      gravity = Gravity.CENTER
      maxLines = 1
      setTextColor(Color.rgb(74, 93, 106))
      contentDescription = "Retragere Fibonacci optică experimentală, nu semnal de intrare"
      importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    fibObservationView592 = fibView592
    compactCenter.addView(fibView592, LinearLayout.LayoutParams(-1, dp(14)))
    fibView592.visibility = View.GONE
    header.addView(compactCenter, LinearLayout.LayoutParams(0, dp(34), 1f))
    bellControl = TextView(this).apply {
      text = audioMode710.icon
      textSize = 23f
      gravity = Gravity.CENTER
      contentDescription = "Notificări sonore: " + audioMode710.label
      setOnClickListener {
        val options = audioOptions710 ?: return@setOnClickListener
        options.visibility = if (options.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        root.post { positionSavedCorner498() }
      }
    }
    val testBipControl = TextView(this).apply {
      text = "TEST BIP"
      textSize = 10f
      gravity = Gravity.CENTER
      setTextColor(Color.rgb(53, 97, 120))
      setTypeface(typeface, android.graphics.Typeface.BOLD)
      contentDescription = "Test audio original ScalpAtlas; NU este semnal de tranzacționare"
      setOnClickListener {
        // Audible diagnostics only: no journal entry, direction change,
        // signal confirmation or trading action.
        playTestBip()
      }
    }
    // Optional broker-screen OVERLAY TEST controls, disabled by default.
    // These buttons update this overlay only; they never tap or interact
    // with Pocket Option's underlying buttons or send broker orders.
    // The broker's currency selector must remain visible above the test card.
    // In PROBĂ mode hide the live visualization and show only essential
    // controls; keep risky or seldom-used tests inside MAI MULT.
    var probeModeActive = false
    var extraTestControlsVisible = false
    var moreTestsToggle: TextView? = null
    var hiddenBody: View? = null
    var hiddenTrend: View? = null
    var hiddenNote: View? = null
    var moreTestsRow: View? = null
    val touchProbeToggle = TextView(this).apply {
      text = "PROBĂ"
      textSize = 9f
      gravity = Gravity.CENTER
      setTextColor(Color.rgb(68, 99, 126))
      contentDescription = "Arată sau ascunde testul BUY SELL pe suprapunere"
      setOnClickListener {
        val visible = touchProbeRow?.visibility != View.VISIBLE
        probeModeActive = visible
        extraTestControlsVisible = false
        moreTestsToggle?.text = "MAI MULT ▸"
        touchProbeRow?.visibility = if (visible) View.VISIBLE else View.GONE
        touchProbeCommandRow?.visibility = if (visible) View.VISIBLE else View.GONE
        touchProbeStatus?.visibility = if (visible) View.VISIBLE else View.GONE
        onePairEvalRow?.visibility = if (visible) View.VISIBLE else View.GONE
        // Keep the one pilot control visible when the diagnostic screen
        // is toggled, instead of silently cancelling the robot.
        autoDemoRow?.visibility = View.VISIBLE
        demoBrokerInspectionRow?.visibility = if (visible) View.VISIBLE else View.GONE
        moreTestsRow?.visibility = if (visible) View.VISIBLE else View.GONE
        calculatorTestRow?.visibility = View.GONE
        demoBrokerOrderRow?.visibility = View.GONE
        demoAmountCheckRow?.visibility = View.GONE
        // Hide the large candle/trend panel WHILE testing, instead of
        // covering the pair selector or underlying broker chart.
        hiddenBody?.visibility = if (visible) View.GONE else View.VISIBLE
        hiddenTrend?.visibility = if (visible) View.GONE else View.VISIBLE
        hiddenNote?.visibility = if (visible) View.GONE else View.VISIBLE
        if (!visible) {
          onePairEvalEnabled = false
          onePairEvalPair = null
          onePairEvalButton?.text = "AUTO SIM OFF"
          // Closing old PROBĂ controls is not the AUTO DEMO OFF action.
        }
        lastRobotConnectionDiagnostic = if (visible)
          TouchTestService.accessDiagnostic(this@ScalpOverlayService) else null
        touchProbeStatus?.text = lastRobotConnectionDiagnostic ?: ""
        if (visible) {
          // Shift the card upward if its expanded test controls would go
          // below the screen edge. This prevents tap-through at the edge.
          // 498: expanding diagnostics does not override the chosen corner.
          root.post { positionSavedCorner498() }
        }
      }
    }
    header.addView(touchProbeToggle, LinearLayout.LayoutParams(dp(42), dp(28)))
    header.addView(testBipControl, LinearLayout.LayoutParams(dp(55), dp(28)))
    bellControl?.visibility = View.VISIBLE // Audio only; never arms or disarms orders.
    diagnosticRecButton566 = TextView(this).apply {
      text = "REC"
      textSize = 10f
      gravity = Gravity.CENTER
      setTextColor(Color.rgb(185,35,45))
      setTypeface(typeface, android.graphics.Typeface.BOLD)
      contentDescription = "REC manual 3 minute. REC automat la gest DEMO: 3 minute. Atinge pentru salvare."
      setOnClickListener { toggleDiagnosticRec566() }
    }
    header.addView(diagnosticRecButton566, LinearLayout.LayoutParams(dp(30), dp(32)))
    diagnosticRecButton566?.visibility=View.VISIBLE
    diagnosticRecButton566?.let { bindDirectTouch733(it) }
    val testToggle775=TextView(this).apply {
      text="TEST"
      textSize=11f
      setTypeface(typeface,android.graphics.Typeface.BOLD)
      setTextColor(Color.rgb(54,92,121))
      gravity=Gravity.CENTER
      contentDescription="Arată testul manual BUY / SELL QT Demo"
      setOnClickListener {
        val panel=diagnosticPanel775 ?: return@setOnClickListener
        if(diagnosticDispatch775)return@setOnClickListener
        if(panel.visibility==View.VISIBLE){diagnosticArm732=null;panel.visibility=View.GONE}
        else {
          audioOptions710?.visibility=View.GONE
          liveDemoEnabled724=false;liveDemoAutoPending726=false
          liveDemoStatus724="AUTO OFF • TEST DEMO • REIA AUTO DIN MENIU"
          panel.visibility=View.VISIBLE
          diagnosticStatus733="ALEGE BUY SAU SELL • DEMO"
          diagnosticStatusUntil733=android.os.SystemClock.elapsedRealtime()+15000L
        }
        updateOverlay("AȘTEAPTĂ",cfStatus713,liveDemoStatus724)
      }
    }
    bindDirectTouch733(testToggle775)
    header.addView(testToggle775,LinearLayout.LayoutParams(dp(43),dp(32)))
    header.addView(bellControl, LinearLayout.LayoutParams(dp(28), dp(32)))
    val minimizeToggle = TextView(this).apply {
      text = "+"
      textSize = 22f
      gravity = Gravity.CENTER
      setTextColor(Color.rgb(54, 92, 121))
      contentDescription = "Extinde Scalp Atlas"
    }
    header.addView(minimizeToggle, LinearLayout.LayoutParams(dp(23), dp(32)))
    root.addView(header)

    // Inline menu inside the existing overlay window, never a new activity or
    // broker click. It is hidden by default and collapses after selection.
    audioOptionViews710.clear()
    val audioMenu710 = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      visibility = View.GONE
      setPadding(dp(6), dp(3), dp(6), dp(5))
      background = GradientDrawable().apply {
        setColor(Color.rgb(245, 249, 253))
        cornerRadius = dp(7).toFloat()
        setStroke(dp(1), Color.rgb(170, 192, 210))
      }
    }
    audioOptions710 = audioMenu710
    listOf(AudioMode710.BIP,AudioMode710.SILENT).forEach { mode ->
      val choice = TextView(this).apply {
        textSize = 13f
        setTextColor(Color.rgb(27, 55, 75))
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), 0, dp(12), 0)
        setOnClickListener {
          selectAudioMode710(mode)
          audioMenu710.visibility = View.GONE
          root.post { positionSavedCorner498() }
        }
      }
      audioOptionViews710[mode] = choice
      audioMenu710.addView(choice, LinearLayout.LayoutParams(-1, dp(37)))
    }
    val audioTest710 = TextView(this).apply {
      text = "▶  Test audio"
      textSize = 12f
      setTextColor(Color.rgb(32, 92, 155))
      gravity = Gravity.CENTER
      contentDescription = "Testează audio-ul selectat, fără tranzacții"
      setOnClickListener { playTestBip() }
    }
    audioMenu710.addView(audioTest710, LinearLayout.LayoutParams(-1, dp(34)))
    if(cfCollect720) {
      val export719=TextView(this).apply {
        text="Salvează / trimite CF CSV"
        textSize=13f
        gravity=Gravity.CENTER_VERTICAL
        setPadding(dp(12),0,dp(12),0)
        setTextColor(Color.rgb(27,55,75))
        contentDescription="Salvează și partajează CSV; exportul nu execută ordine"
        setOnClickListener {
          audioMenu710.visibility=View.GONE
          root.post { positionSavedCorner498() }
          saveCfCsv713()
        }
      }
      audioMenu710.addView(export719,LinearLayout.LayoutParams(-1,dp(37)))
      val lastRec740=TextView(this).apply {
        text="Deschide ultima filmare Demo"
        textSize=13f; gravity=Gravity.CENTER_VERTICAL
        setPadding(dp(12),0,dp(12),0); setTextColor(Color.rgb(27,55,75))
        setOnClickListener {
          audioMenu710.visibility=View.GONE
          root.post { positionSavedCorner498() }
          val saved=getSharedPreferences("scalpatlas_rec740",Context.MODE_PRIVATE).getString("lastUri",null)
          if(saved==null) Toast.makeText(this@ScalpOverlayService,"Nicio filmare salvată încă • Galerie / ScalpAtlas",Toast.LENGTH_LONG).show()
          else try {
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(android.net.Uri.parse(saved),"video/mp4")
              .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION))
          } catch(_:Throwable) { Toast.makeText(this@ScalpOverlayService,"Deschide Galerie / ScalpAtlas",Toast.LENGTH_LONG).show() }
        }
      }
      audioMenu710.addView(lastRec740,LinearLayout.LayoutParams(-1,dp(37)))
      val rec775=TextView(this).apply {
        text="REC manual 3 minute"
        textSize=13f; gravity=Gravity.CENTER_VERTICAL;setPadding(dp(12),0,dp(12),0)
        setTextColor(Color.rgb(27,55,75))
        setOnClickListener { audioMenu710.visibility=View.GONE;toggleDiagnosticRec566() }
      }
      audioMenu710.addView(rec775,LinearLayout.LayoutParams(-1,dp(37)))
      // SA732: deliberate two-step diagnostic, isolated from the strategy.
      for (side732 in listOf("BUY","SELL")) {
        val test732=TextView(this).apply {
          text="TEST $side732 • QT DEMO"
          textSize=13f
          gravity=Gravity.CENTER_VERTICAL
          setPadding(dp(12),0,dp(12),0)
          setTextColor(Color.rgb(27,55,75))
          contentDescription="Test diagnostic $side732 exclusiv QT Demo; o singură apăsare și zero poziții deschise"
          setOnClickListener {
            audioMenu710.visibility=View.GONE
            root.post { positionSavedCorner498() }
            diagnosticPanel775?.visibility=View.VISIBLE
            requestDemoDiagnostic732(side732)
          }
        }
        if(pressureVirtual722)test732.visibility=View.GONE
        audioMenu710.addView(test732,LinearLayout.LayoutParams(-1,dp(37)))
      }
      val resume732=TextView(this).apply {
        text="Reia AUTO • QT DEMO"
        textSize=13f
        gravity=Gravity.CENTER_VERTICAL
        setPadding(dp(12),0,dp(12),0)
        setTextColor(Color.rgb(27,55,75))
        setOnClickListener {
          diagnosticArm732=null
          diagnosticPanel775?.visibility=View.GONE
          diagnosticStatus733=null
          diagnosticStatusUntil733=0L
          audioMenu710.visibility=View.GONE
          root.post { positionSavedCorner498() }
          // SA771: explicit menu restart after leaving the broker account chooser.
          // Revalidate on the foreground chart; retain any persisted order lock.
          mainHandler.postDelayed({
            if(shuttingDown || mediaProjection==null)return@postDelayed
            if((realAccountSafetyStop517 || TouchTestService.realFxAccountVisible()) &&
                TouchTestService.restartVerifiedDemo754()) {
              resumeAfterChooser771=false
              realAccountSafetyStop517=false
              accountRecheckPending=false
              chartIdentityGeneration560 += 1L
              cfM5At713=0L;cfM5First713=0L;tfVerified=false;confirmedTfAt=0L
              manualTfProof786=null
              cfCore713.invalidate("DEMO REVERIFICAT • CADRE NOI")
              // Local rotation controller is declared later; invoke its existing UI restart handler.
              resumeVerifiedRotation772?.invoke()
            }
            if(!realAccountSafetyStop517 && !accountRecheckPending &&
                TouchTestService.demoFxAccountInForeground() && !TouchTestService.realFxAccountVisible()) {
              liveDemoAutoPending726=(!manualOnly784 && true)
              resumeVerifiedRotation772?.invoke()
              liveDemoStatus724="AUTO • AȘTEPT DATE QT DEMO / M5"
            } else liveDemoStatus724="BLOCAT: "+TouchTestService.demoIdentityDiagnostic755()
            updateOverlay("AȘTEAPTĂ",cfStatus713,liveDemoStatus724)
          },350L)
        }
      }
      audioMenu710.addView(resume732,LinearLayout.LayoutParams(-1,dp(37)))
      minimizeToggle.setOnClickListener {
        audioMenu710.visibility=if(audioMenu710.visibility==View.VISIBLE)View.GONE else View.VISIBLE
        root.post { positionSavedCorner498() }
      }
      bindDirectTouch733(minimizeToggle)
      for(i in 0 until audioMenu710.childCount)bindDirectTouch733(audioMenu710.getChildAt(i))
    }
    root.addView(audioMenu710, LinearLayout.LayoutParams(-1, -2))
    refreshAudioMode710()

    val body = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      setPadding(0, dp(3), 0, dp(2))
    }
    val candleColumn = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER
    }
    candleGraphic = ShockCandleView(this).also {
      candleColumn.addView(it, LinearLayout.LayoutParams(dp(53), dp(72)))
    }
    captureStatusText = TextView(this).apply {
      text = "PAUZĂ"
      setTextColor(Color.rgb(91, 108, 116))
      textSize = 12f
      gravity = Gravity.CENTER
      setTypeface(typeface, android.graphics.Typeface.BOLD)
      setPadding(0, dp(3), 0, 0)
    }
    val liveStatusRow = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      setPadding(0, dp(3), 0, 0)
    }
    liveCameraDot = View(this).apply {
      background = GradientDrawable(
        GradientDrawable.Orientation.TL_BR,
        intArrayOf(Color.rgb(213, 177, 255), Color.rgb(141, 73, 214))
      ).apply {
        shape = GradientDrawable.OVAL
        setStroke(dp(2), Color.rgb(206, 178, 244))
      }
      visibility = View.GONE
      contentDescription = "Lumină purpurie pulsatorie pentru captură LIVE"
    }
    liveStatusRow.addView(liveCameraDot, LinearLayout.LayoutParams(dp(13), dp(13)).apply {
      marginEnd = dp(4)
    })
    captureStatusText?.setPadding(0, 0, 0, 0)
    captureStatusText?.let { liveStatusRow.addView(it) }
    candleColumn.addView(liveStatusRow)
    body.addView(candleColumn, LinearLayout.LayoutParams(dp(79), dp(106)))
    val spacing = View(this)
    body.addView(spacing, LinearLayout.LayoutParams(dp(7), dp(1)))

    pulseRingDrawable = ShockPulseDrawable(dp(4).toFloat())
    signalRing = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER
      background = pulseRingDrawable
    }
    val shockHeader = TextView(this).apply {
      text = "ȘOC"
      textSize = 10f
      gravity = Gravity.CENTER
      setTextColor(Color.rgb(108, 121, 131))
      setTypeface(typeface, android.graphics.Typeface.BOLD)
    }
    qualityText = TextView(this).apply {
      text = "—%"
      setTextColor(Color.rgb(105, 120, 126))
      textSize = 23f
      gravity = Gravity.CENTER
      includeFontPadding = false
      setTypeface(typeface, android.graphics.Typeface.BOLD)
    }
    shockDurationText = TextView(this).apply {
      text = "— s"
      setTextColor(Color.rgb(90, 104, 114))
      textSize = 12f
      gravity = Gravity.CENTER
      includeFontPadding = false
      setTypeface(typeface, android.graphics.Typeface.BOLD)
      maxLines = 1
    }
    signalText = TextView(this).apply {
      text = "AȘTEAPTĂ"
      setTextColor(Color.rgb(105, 120, 126))
      textSize = 11f
      gravity = Gravity.CENTER
      includeFontPadding = false
      setTypeface(typeface, android.graphics.Typeface.BOLD)
      setPadding(0, 0, 0, 0)
      maxLines = 1
    }
    wickText = TextView(this).apply {
      text = "FITIL —%"
      setTextColor(Color.rgb(105, 120, 126))
      textSize = 10f
      gravity = Gravity.CENTER
      maxLines = 1
    }
    shockReasonText = TextView(this).apply {
      text = "URMĂRESC"
      textSize = 9f
      maxLines = 1
      gravity = Gravity.CENTER
      setTextColor(Color.rgb(105, 120, 126))
    }
    strategyHeaderText = shockHeader
    signalRing?.addView(shockHeader)
    signalRing?.addView(qualityText)
    // Put the direction at the visual CENTER, never along the bottom rim.
    signalRing?.addView(signalText)
    signalRing?.addView(shockDurationText)
    // FITIL and SUB-threshold labels stay in diagnostic logic,
    // never clutter the small circle.
    body.addView(signalRing, LinearLayout.LayoutParams(dp(109), dp(109)))
    root.addView(body)
    hiddenBody = body

    val trendRow = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
      setPadding(dp(5), dp(2), dp(5), dp(2))
      background = rounded(Color.rgb(17, 31, 52), Color.rgb(50, 73, 99))
    }
    trendMiniView = MiniTrendView(this).also {
      trendRow.addView(it, LinearLayout.LayoutParams(dp(95), dp(42)))
    }
    val trendColumn = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER_VERTICAL
      setPadding(dp(4), 0, 0, 0)
    }
    trendColumn.addView(TextView(this).apply {
      text = "PANTĂ TREND"
      textSize = 9f
      setTextColor(Color.rgb(190, 206, 225))
      setTypeface(typeface, android.graphics.Typeface.BOLD)
      maxLines = 1
    })
    trendPercentLabel = TextView(this).apply {
      text = "—%"
      textSize = 17f
      setTextColor(Color.rgb(190, 206, 225))
      setTypeface(typeface, android.graphics.Typeface.BOLD)
      maxLines = 1
    }.also {trendColumn.addView(it)}
    trendDirectionLabel = TextView(this).apply {
      text = "NECONFIRMAT"
      textSize = 9f
      setTextColor(Color.rgb(190, 206, 225))
      maxLines = 1
    }.also {trendColumn.addView(it)}
    trendRow.addView(trendColumn, LinearLayout.LayoutParams(0, dp(48), 1f))
    root.addView(trendRow)
    hiddenTrend = trendRow

    val note = TextView(this).apply {
      text = "ȘOC = RETRAGERE LUMÂNARE • NU WIN"
      setTextColor(Color.rgb(105, 111, 117))
      textSize = 8f
      gravity = Gravity.CENTER
      maxLines = 1
      setPadding(0, dp(4), 0, 0)
    }
    root.addView(note)
    hiddenNote = note
    signalGateNote = note

    // Android 350: opt-in virtual gestures sent exclusively to Scalp Atlas's
    // own visible overlay test targets. No broker-button coordinates, no
    // signal-driven execution, and no trade order transmission.
    val probeRow = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      visibility = View.GONE
      setPadding(0, dp(4), 0, 0)
    }
    val commandRow = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      visibility = View.GONE
      setPadding(0, dp(5), 0, 0)
    }
    val probeStatus = TextView(this).apply {
      text = "ROBOT OPRIT • TEST EXCLUSIV QT DEMO"
      textSize = 10f
      gravity = Gravity.CENTER
      visibility = View.GONE
      setTextColor(Color.rgb(97, 110, 117))
      maxLines = 3
      setPadding(dp(4), dp(4), dp(4), dp(3))
    }
    var pendingVirtualSide: String? = null
    var touchDownObserved = false
    fun localButton(label: String, color: Int): TextView =
      TextView(this).apply {
        text = label
        textSize = 10f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        background = rounded(color, color)
        contentDescription = "Zonă Scalp Atlas " + label + " de probă, fără ordine în broker"
      }
    val targetBuy = localButton("ZONĂ BUY", Color.rgb(17, 129, 76))
    val targetSell = localButton("ZONĂ SELL", Color.rgb(182, 48, 66))
    fun receivedProbeClick(side: String) {
      val virtual = pendingVirtualSide == side
      val automatic = onePairEvalAutoPending
      pendingVirtualSide = null
      onePairEvalAutoPending = false
      probeStatus.text = if (virtual)
        (if (automatic) "AUTO SIM " + side + " CONFIRMAT • FĂRĂ ORDIN"
        else "SUCCES: ATINGERE VIRTUALĂ " + side + " • FĂRĂ ORDIN")
      else "TEST MANUAL " + side + " • FĂRĂ ORDIN"
    }
    targetBuy.setOnTouchListener { _, event ->
      if (event.actionMasked == MotionEvent.ACTION_DOWN && pendingVirtualSide == "BUY") {
        touchDownObserved = true
        probeStatus.text = "BUY: GESTUL A AJUNS LA ZONĂ"
      }
      false
    }
    targetSell.setOnTouchListener { _, event ->
      if (event.actionMasked == MotionEvent.ACTION_DOWN && pendingVirtualSide == "SELL") {
        touchDownObserved = true
        probeStatus.text = "SELL: GESTUL A AJUNS LA ZONĂ"
      }
      false
    }
    targetBuy.setOnClickListener { receivedProbeClick("BUY") }
    targetSell.setOnClickListener { receivedProbeClick("SELL") }
    probeRow.addView(targetBuy,
      LinearLayout.LayoutParams(0, dp(31), 1f).apply { marginEnd = dp(5) })
    probeRow.addView(targetSell, LinearLayout.LayoutParams(0, dp(31), 1f))

    fun testVirtualTouch(side: String, target: TextView, automatic: Boolean = false) {
      val rootWindow = overlayView
      if (pendingVirtualSide != null) {
        probeStatus.text = "TEST ÎN CURS • NU DUBLA COMANDA"
        return
      }
      if (!TouchTestService.ready()) {
        probeStatus.text = TouchTestService.accessDiagnostic(this)
        lastRobotConnectionDiagnostic = probeStatus.text.toString()
        return
      }
      if (rootWindow == null || touchProbeRow?.visibility != View.VISIBLE) {
        probeStatus.text = "DESCHIDE PROBĂ PENTRU TESTUL ROBOTULUI"
        return
      }
      val diagnostic = TouchTestService.checkOverlayTarget(rootWindow, target)
      if (!diagnostic.ready) {
        probeStatus.text = diagnostic.reason
        return
      }
      pendingVirtualSide = side
      onePairEvalAutoPending = automatic
      touchDownObserved = false
      probeStatus.text = (if (automatic) "AUTO SIM " else "SIM ") +
        side + ": COMANDĂ PRIMITĂ"
      val accepted = TouchTestService.tapVisibleOwnOverlayTarget(rootWindow, target) { completed ->
        // dispatchGesture.onCompleted proves delivery to the touch layer,
        // NOT that the intended View received an onClick event. Allow
        // the UI event loop to process the click before declaring failure.
        if (!completed) {
          if (pendingVirtualSide == side) {
            pendingVirtualSide = null
            onePairEvalAutoPending = false
            probeStatus.text = "GEST ANULAT • REPETĂ TESTUL"
          }
        } else {
          mainHandler.postDelayed({
            if (pendingVirtualSide == side) {
              pendingVirtualSide = null
              onePairEvalAutoPending = false
              probeStatus.text = if (touchDownObserved)
                "GEST AJUNS LA " + side + ", DAR FĂRĂ CLICK"
              else "GEST TRIMIS, DAR FĂRĂ ATINGERE " + side
            }
          }, 500L)
        }
      }
      if (!accepted) {
        pendingVirtualSide = null
        onePairEvalAutoPending = false
        probeStatus.text = "GEST REFUZAT DE ANDROID • FĂRĂ ORDIN"
      }
    }
    fun testCommand(label: String, side: String, target: TextView, color: Int): TextView =
      localButton(label, color).apply {
        contentDescription = "Trimite un gest Android către zona de probă " + side + " Scalp Atlas"
        setOnClickListener { testVirtualTouch(side, target) }
      }
    commandRow.addView(testCommand("SIM BUY", "BUY", targetBuy, Color.rgb(19, 92, 66)),
      LinearLayout.LayoutParams(0, dp(31), 1f).apply { marginEnd = dp(5) })
    commandRow.addView(testCommand("SIM SELL", "SELL", targetSell, Color.rgb(122, 44, 61)),
      LinearLayout.LayoutParams(0, dp(31), 1f))
    root.addView(commandRow)
    root.addView(probeRow)
    // Explicit opt-in. Lock exactly one verified pair for automated SELF test.
    // Every confirmed new BIP is translated to one gesture on ZONĂ BUY/SELL.
    // No screen coordinates, broker buttons, or transaction APIs are used.
    val evaluationRow = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      visibility = View.GONE
      setPadding(0, dp(5), 0, 0)
    }
    val evaluationButton = localButton("AUTO SIM OFF", Color.rgb(63, 88, 109)).apply {
      textSize = 10f
      contentDescription = "Activează sau dezactivează testul automat pe o singură pereche fără ordine"
      setOnClickListener {
        if (onePairEvalEnabled) {
          onePairEvalEnabled = false
          onePairEvalPair = null
          text = "AUTO SIM OFF"
          probeStatus.text = "AUTO SIM OPRIT • FĂRĂ ORDINE"
        } else {
          val now = System.currentTimeMillis()
          val market = currentPair(now)
          when {
            autoDemoArmed ->
              probeStatus.text = "OPREȘTE AUTO DEMO ÎNAINTE DE AUTO SIM"
            !TouchTestService.ready() ->
              probeStatus.text = TouchTestService.accessDiagnostic(this@ScalpOverlayService)
            !pairReady(now) || market == "NEIDENTIFICAT" ->
              probeStatus.text = "AȘTEAPTĂ IDENTIFICAREA UNEI PERECHI STABILE"
            else -> {
              onePairEvalPair = market
              onePairEvalLastLockAt = lockedAt // do not replay earlier alerts
              onePairEvalEnabled = true
              text = "AUTO SIM ON"
              probeStatus.text = "TEST 1 PERECHE: " + market + " • FĂRĂ ORDINE"
            }
          }
        }
      }
    }
    evaluationRow.addView(evaluationButton, LinearLayout.LayoutParams(-1, dp(31)))
    root.addView(evaluationRow)
    onePairEvalButton = evaluationButton
    onePairEvalRow = evaluationRow
    onePairEvalTouch = { side ->
      testVirtualTouch(side, if (side == "BUY") targetBuy else targetSell, true)
    }

    // Read-only broker screen capability probe. Even if QT DEMO is detected,
    // this button cannot execute a broker order. No automatic broker taps.
    val brokerInspectionRow = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      visibility = View.GONE
      setPadding(0, dp(4), 0, 0)
    }
    val brokerInspectionButton = localButton(
      "VERIFICĂ QT DEMO", Color.rgb(66, 86, 120)
    ).apply {
      contentDescription = "Identifică doar contul demo și butoanele, fără atingere broker"
      setOnClickListener {
        probeStatus.text = TouchTestService.inspectDemoBrokerReadOnly()
      }
    }
    brokerInspectionRow.addView(brokerInspectionButton, LinearLayout.LayoutParams(-1, dp(31)))
    root.addView(brokerInspectionRow)
    demoBrokerInspectionRow = brokerInspectionRow

    // Secondary diagnostics stay folded so the currency selector and chart
    // are readable with PROBĂ open. This is NOT an automatic order switch.
    val moreRow = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      visibility = View.GONE
      setPadding(0, dp(4), 0, 0)
    }
    val moreTests = localButton("MAI MULT ▸", Color.rgb(84, 103, 120)).apply {
      contentDescription = "Arată sau ascunde teste avansate fără a atinge brokerul"
      setOnClickListener {
        extraTestControlsVisible = !extraTestControlsVisible
        text = if (extraTestControlsVisible) "MAI PUȚIN ▴" else "MAI MULT ▸"
        demoAmountCheckRow?.visibility =
          if (extraTestControlsVisible) View.VISIBLE else View.GONE
        demoBrokerOrderRow?.visibility =
          if (extraTestControlsVisible) View.VISIBLE else View.GONE
        // The robot button is independent of the legacy MORE submenu.
        autoDemoRow?.visibility = View.VISIBLE
        calculatorTestRow?.visibility =
          if (extraTestControlsVisible) View.VISIBLE else View.GONE
        // Any pending order confirmation times out after 8 seconds.
        // Folding detail rows never performs an order.
        // 498: details do not drag the user-selected position into the chart.
        root.post { positionSavedCorner498() }
      }
    }
    moreRow.addView(moreTests, LinearLayout.LayoutParams(-1, dp(30)))
    root.addView(moreRow)
    moreTestsRow = moreRow
    moreTestsToggle = moreTests

    // Manual two-step DEMO order probe. This is NOT connected to strategy
    // signals or AUTO SIM. Android refuses any order unless QT Demo, exactly
    // 1 USD, adequate demo balance, and a unique clickable trade button exist.
    // Verify account and exactly 1 USD without starting a transaction.
    // The current fail-closed error is shown verbatim to diagnose WebView nodes.
    val fxButton = localButton("ROTAȚIE • PAYOUT MINIM 92%", Color.rgb(71, 88, 118))
    fxRotationStatusButton513 = fxButton
    // 502: the robot is continuous; the large draggable status bar must NOT
    // silently turn FX rotation off on an accidental tap or tiny drag.
    fxButton.contentDescription = "Rotație Demo: scanare 5s, două lumânări închise de aceeași culoare, monitorizare 2–5 min"
    val fxRotation = object {
      val visited = mutableSetOf<String>()
      // 505: cycle-wide proof of distinct accessible FX list pages; never
      // mistake reopening the same short viewport for a complete sweep.
      val scannedEligiblePairs = mutableSetOf<String>()
      val eligibleSeen505 = mutableSetOf<String>()
      val viewportsSeen505 = mutableSetOf<List<String>>()
      // 506: one targeted selector search per previously unseen pair.
      // No unbounded "LISTĂ INCOMPLETĂ • CAUT RESTUL" spin.
      val searchTried506 = mutableSetOf<String>()
      var pendingSearch506: String? = null
      var searchChecks506 = 0
      // 507: do not turn a temporary inaccessible QT Demo selector into
      // a permanently stopped 30s rotation. Keep visited pairs intact.
      var selectorRecovery507 = 0
      var selectorStarted707 = 0L
      var selectorBackAt759 = -30_000L
      var running = false
      var realAccount = false
      var forward = true
      var task: Runnable? = null
      val rejectedPairs = mutableSetOf<String>()
      val scrollHistory = mutableSetOf<List<String>>()
      var reversed = false
      var newPass = false
      // One extra two-way sweep before recycling the accessible pair set.
      var extraSweep704 = false
      var clearSearchNext704 = false
      var lastChartPair: String? = null
      var recoveryAttempts = 0
      var originalOverlayY: Int? = null
      var dockedOverlayY: Int? = null
      var tradePauseStart516 = 0L
      var tradeBadgePositiveReads516 = 0
      var tradeBadgeMissingReads516 = 0
      var tradeBadgeBurstShown516 = false
      var payoutCheckAt559 = 0L
      var payoutMissingSince559 = 0L
      var lowPayoutPair738: String? = null
      var lowPayoutReads738 = 0
      var scanPair744: String? = null
      var scanGeneration744 = -1L
      var scanEpoch744 = -1L
      var scanStarted744 = 0L
      var holdUntil744 = 0L
      var holdRun744 = 0
      var rotationPermitPair744: String? = null
      var selectorRetryPair750: String? = null
      var selectorRetryAt750 = 0L
      var selectorAlternate752=false
      var manualSelectorWait754:String?=null
      var visualScanPair764:String?=null
      var visualScanStarted764=0L
      var visualRetryAt764=0L
      var lastVisualRetryPair766:String?=null
      var pendingPair774:String?=null
      var pendingPrevious774:String?=null
      var pendingSince774=0L
      var semanticPair777:String?=null
      var semanticFirst777=0L
      var semanticLast777=0L
      var semanticReads777=0
      fun resetSemantic777() {
        semanticPair777=null;semanticFirst777=0L;semanticLast777=0L;semanticReads777=0
      }
      fun manualPause777():Boolean = pressureVirtual722 &&
        (diagnosticPanel775?.visibility==View.VISIBLE || diagnosticArm732!=null || diagnosticDispatch775)
      // Read-only recovery; never assigns market identity or authorizes an order.
      fun semanticChart777(actual:String?,tick:Long,since:Long):Boolean {
        val rawOptical=visualFxProof764
        if(actual==null || tick-since<3000L || historyPageVisible433 ||
            TouchTestService.fxListVisible(false) || !TouchTestService.demoFxAccountInForeground() ||
            TouchTestService.realFxAccountVisible() || !TouchTestService.isPreferredFxPair517(actual) ||
            (rawOptical!=null && rawOptical.generation==chartIdentityGeneration560 &&
             rawOptical.lastTick>=since && tick-rawOptical.lastTick in 0L..6500L && rawOptical.pair!=actual) ||
            TouchTestService.readFxChartPayout(actual,false)==null ||
            TouchTestService.readVisibleDemoPair()!=actual) {
          resetSemantic777();return false
        }
        if(semanticPair777!=actual || tick-semanticLast777>4500L) {
          resetSemantic777();semanticPair777=actual;semanticFirst777=tick;semanticLast777=tick
          semanticReads777=1;return false
        }
        if(tick-semanticLast777>=750L) { semanticLast777=tick;semanticReads777++ }
        return semanticReads777>=3 && tick-semanticFirst777>=1500L
      }
      fun resetScan744() {
        scanPair744=null;scanGeneration744=-1L;scanEpoch744=-1L
        scanStarted744=0L;holdUntil744=0L;holdRun744=0
        rotationTarget744=null
        rotationEvidence744=null
      }
      // SA747: moving to another currency is navigation, never an order.
      // A stale UNKNOWN slot continues to block every BUY/SELL but must not
      // freeze read-only rotation after the chart result observation window.
      fun rotationBlocked744(): Boolean {
        val state=tradePositionGate.state()
        if(chartFooterProbe753)return true
        if(state==TradePositionGate.State.OPEN || state==TradePositionGate.State.SUBMITTING ||
            demoRecoveryLedger.verifiedOpenPositionId429()!=null ||
            getSharedPreferences(sell404TestPrefs,Context.MODE_PRIVATE).getBoolean("attempted",false) ||
            (readDemoBadgeForEffect512() ?: 0)>0 || reviewUntil734>0L || reviewChildren735!=null ||
            (diagnosticArm732!=null || diagnosticDispatch775) || diagnosticPanel775?.visibility==View.VISIBLE || closedHistoryInspectionInProgress)return true
        val prefs=getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE)
        if(!prefs.getBoolean("attempted",false))
          return state!=TradePositionGate.State.READY && state!=TradePositionGate.State.UNKNOWN
        // Keep the entire 180s order and result proof window on its chart.
        // Missing badge is only a navigation hint, NEVER closure evidence.
        val elapsed=android.os.SystemClock.elapsedRealtime()
        val attemptWall=prefs.getLong("attemptedWallAt454",-1L)
        val attemptTick=prefs.getLong("attemptedAt429",-1L)
        val minAge=attemptExpiry703(prefs)+60_000L
        val wallAge=System.currentTimeMillis()-attemptWall
        val elapsedAge=elapsed-attemptTick
        if(unconfirmedNavigation795(elapsed))return false // read-only; persisted attempt remains locked
        if(attemptWall<=0L || wallAge<minAge)return true
        // Allow the independent direct-chart recovery to finish its second read.
        if(directZeroAttempt746==attemptWall && elapsed-directZeroReadAt746 in 0L..8000L)return true
        val sameClock=attemptTick>0L && elapsedAge>=minAge &&
          kotlin.math.abs(wallAge-elapsedAge)<=10_000L
        // A reboot may reset elapsedRealtime; wait a full result window on
        // the new clock before allowing navigation only, not any new order.
        if(!sameClock && elapsed<minAge)return true
        val proof=chartResultProof743
        if(proof!=null && proof.attempt==attemptWall &&
            System.currentTimeMillis()-proof.capturedAt in 0L..30_000L)return true
        return false
      }
      fun leavePair744(pair:String,reason:String,low:Boolean) {
        if(rotationBlocked744() || !TouchTestService.demoFxAccountInForeground() ||
            TouchTestService.realFxAccountVisible() || TouchTestService.readVisibleDemoPair()!=pair) {
          after(1000L){seekChart()};return
        }
        cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),reason)
        // SA773: a failed selector does not reset the minute for the same chart.
        rotationTarget744=null;rotationEvidence744=null
        rotationPermitPair744=pair
        lastChartPair=pair
        visited.add(pair)
        if(low)rejectedPairs.add(pair)
        // SA768: attempt the verified selector synchronously BEFORE retiring
        // chart identity. A rejected request leaves the current chart intact.
        openList(pair,false)
      }
      // One explicitly bounded CF sample per five minutes; normal scans stay 10 s.
      var cfSampleUntil721 = 0L
      var cfNextSampleAt721 = 0L

      // 516: The 30-second FX rotation pauses while a QT Demo trade is
      // visibly active (small bottom-nav counter) or a newly dispatched
      // automated 5-minute order has not yet reached its expiry window.
      // A badge is ONLY a navigation hint, never a WIN/LOSS or CLOSED proof.
      // Its maximum hold is bounded to prevent another multi-hour stall.
      fun pauseForTrade516(): Boolean {
        if (realAccount || TouchTestService.realFxAccountVisible()) {
          fxRotationTradePaused516 = false
          tradePauseStart516 = 0L
          return false
        }
        val elapsed = android.os.SystemClock.elapsedRealtime()
        val prefs = getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE)
        val attemptedAt = prefs.getLong("attemptedAt429", 0L)
        val expectedExpiry = attemptExpiry703(prefs)
        val pendingOrder = prefs.getBoolean("attempted", false) &&
          attemptedAt > 0L &&
          elapsed - attemptedAt in 0L..(expectedExpiry + SETTLE_MARGIN_MS_703) && !unconfirmedNavigation795(elapsed)
        val badge = readDemoBadgeForEffect512()
        if (badge != null && badge > 0) {
          tradeBadgePositiveReads516 = (tradeBadgePositiveReads516 + 1).coerceAtMost(3)
          tradeBadgeMissingReads516 = 0
          if (tradeBadgePositiveReads516 >= 2 && !tradeBadgeBurstShown516) {
            // Visual-only event. Positive badge is not authenticated OPEN ID.
            val pairForBurst = TouchTestService.readVisibleFxPair(false)
            if (!pairForBurst.isNullOrBlank()) {
              tradeBadgeBurstShown516 = true
              // A positive badge is not profit; no celebration.
            }
          }
        } else {
          tradeBadgePositiveReads516 = 0
          if (badge == 0) {
            tradeBadgeMissingReads516 = (tradeBadgeMissingReads516 + 1).coerceAtMost(3)
            if (tradeBadgeMissingReads516 >= 2) tradeBadgeBurstShown516 = false
          } else tradeBadgeMissingReads516 = 0
        }
        val visuallyActive = tradeBadgePositiveReads516 > 0
        val verifiedOpen = demoRecoveryLedger.verifiedOpenPositionId429() != null ||
          tradePositionGate.state() == TradePositionGate.State.OPEN
        val orderMayBeActive = pendingOrder || visuallyActive || verifiedOpen
        if (orderMayBeActive && tradePauseStart516 == 0L)
          tradePauseStart516 = elapsed
        val insideBound = tradePauseStart516 > 0L &&
          elapsed - tradePauseStart516 in 0L..(expectedExpiry + 45_000L)
        if (orderMayBeActive && (insideBound || visuallyActive || verifiedOpen)) {
          if(!fxRotationTradePaused516)cfDiagnostic717(TouchTestService.readVisibleDemoPair()?:"NEIDENTIFICAT",
            System.currentTimeMillis(),elapsed,"LIVE_ROTATION_PAUSED_ORDER787")
          fxRotationTradePaused516 = true
          fxRotationNavigating = false
          fxButton.text = "🤖 ARMAT • TRADE DEMO ÎN CURS • ROTAȚIE PAUZĂ"
          after(1_000L) { seekChart() }
          return true
        }
        // A visible WIN cue may hold navigation only, never order state.
        if (winVisualHold553()) {
          after(250L) { seekChart() }
          return true
        }
        val wasPaused = fxRotationTradePaused516
        fxRotationTradePaused516 = false
        // Keep the expired pause anchored while the same active hint persists.
        if (!orderMayBeActive) tradePauseStart516 = 0L
        // A timed-out or unverified order is NEVER marked CLOSED. Its
        // original persisted safety lock still prevents ANY new broker tap.
        if (wasPaused) {
          cfDiagnostic717(TouchTestService.readVisibleDemoPair()?:"NEIDENTIFICAT",System.currentTimeMillis(),elapsed,
            "LIVE_ROTATION_RESUMING_AFTER_ORDER787")
          fxButton.text = "ROTAȚIE • VERIFIC PERECHEA DUPĂ TRADE"
          // Leave a bounded observation window for the broker's result capsule.
          after(1_500L) {
            val pair = TouchTestService.readVisibleFxPair(false)
            if (winVisualHold553()) {
              fxRotationTradePaused516 = true
              seekChart()
            } else if (pressureVirtual722) {
              seekChart()
            } else if (pair != null && !TouchTestService.realFxAccountVisible()) {
              beginNavigation()
              openList(pair, false)
            } else seekChart()
          }
          return true
        }
        return false
      }

      fun stopOnReal517(realVisible: Boolean = false): Boolean {
        if (realAccountSafetyStop517) {
          stop("ROBOT OPRIT • VERIFICĂ QT DEMO")
          return true
        }
        if (accountRecheckPending) { if(running)after(1000L){seekChart()};return true }
        if (!realVisible && !TouchTestService.realFxAccountInForeground() &&
            !TouchTestService.realFxAccountVisible()) {
          // Unknown identity never authorizes navigation or orders.
          if (!TouchTestService.demoFxAccountInForeground()) {
            fxButton.text="CONT NECONFIRMAT • FĂRĂ ACȚIUNI"
            if(running)after(1000L){seekChart()}
            return true
          }
          return false
        }
        resumeAfterChooser771 = resumeAfterChooser771 || liveDemoEnabled724 || liveDemoAutoPending726
        realAccountSafetyStop517 = true
        liveDemoEnabled724=false
        liveDemoAutoPending726=false
        autoDemoArmed=false
        autoDemoSessionRequested=false
        liveDemoStatus724="AUTO OFF • QT REAL / MENIU CONT BLOCAT"
        stop("ROBOT OPRIT • REVINO MANUAL LA QT DEMO")
        return true
      }

      fun restoreOverlay() {
        // 498: selection never owns the position of the floating panel.
        // Reassert the user's corner, without modifying order safety.
        originalOverlayY = null
        dockedOverlayY = null
        positionSavedCorner498()
      }

      fun stop(message: String) {
        rotationConfirmPending774=false;pendingPair774=null;pendingSince774=0L
        resetScan744();rotationPermitPair744=null
        cfSampleUntil721=0L
        clearChannelPhase558()
        running = false
        fxRotationNavigating = false
        fxRotationTradePaused516 = false
        tradePauseStart516 = 0L
        task?.let { mainHandler.removeCallbacks(it) }
        task = null
        restoreOverlay()
        fxButton.text = message
      }

      fun tradeBusy(): Boolean {
        if (realAccount) return false
        val state = tradePositionGate.state()
        if (closedHistoryInspectionInProgress || state == TradePositionGate.State.SUBMITTING ||
            state == TradePositionGate.State.OPEN ||
            demoRecoveryLedger.verifiedOpenPositionId429() != null ||
            getSharedPreferences(sell404TestPrefs, Context.MODE_PRIVATE).getBoolean("attempted", false))
          return true
        val prefs = getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE)
        if (!prefs.getBoolean("attempted", false)) return state != TradePositionGate.State.READY
        val attemptedAt = prefs.getLong("attemptedAt429", -1L)
        val attemptedWall = prefs.getLong("attemptedWallAt454", -1L)
        val elapsedAge = android.os.SystemClock.elapsedRealtime() - attemptedAt
        val wallAge = System.currentTimeMillis() - attemptedWall
        // Navigation can continue after the known DEMO window. The persisted
        // attempt and order gate still block execution until normal reconciliation.
        val expectedExpiry = attemptExpiry703(prefs)
        return attemptedAt <= 0L || attemptedWall <= 0L ||
          elapsedAge < expectedExpiry || wallAge < expectedExpiry ||
          kotlin.math.abs(wallAge - elapsedAge) > 60_000L
      }

      fun after(delay: Long, work: () -> Unit) {
        val callback = Runnable {
          task = null
          if (!running || overlayView !== root || shuttingDown || mediaProjection == null)
            stop("ROTAȚIE OPRITĂ • LIVE INDISPONIBIL")
          else try {
            // A TEST opened between scheduled selector callbacks cancels
            // further navigation gestures. Existing confirmation stays read-only.
            if(manualPause777()) seekChart() else work()
          } catch (_: Exception) {
            recoverNavigation(lastChartPair, "SELECTOR NECONFIRMAT")
          }
        }
        task?.let { mainHandler.removeCallbacks(it) }
        task = callback
        mainHandler.postDelayed(callback, delay)
      }

      // 495: Never abandon continuous rotation because the broker WebView
      // briefly exposes no accessible pair while Android changes focus.
      // Wait read-only and retry; only independently verified QT Demo controls
      // may be navigated. An old/active order still blocks ALL new trades.
      fun seekChart() {
        if (!running || stopOnReal517()) return
        if(manualPause777()) {
          if(TouchTestService.fxListVisible(false)) {
            resetSemantic777()
            fxButton.text="TEST • ÎNCHIDE SELECTORUL"
            after(1000L){seekChart()};return
          }
          if(rotationConfirmPending774 && pendingPair774!=null) {
            confirmSelection(checkNotNull(pendingPair774),pendingPrevious774,false,pendingSince774);return
          }
          if(fxRotationNavigating) {
            val actual=TouchTestService.readVisibleDemoPair()
            if(actual!=null) confirmSelection(actual,lastChartPair,false)
            else after(1000L){seekChart()}
            return
          }
          fxButton.text="TEST • ROTAȚIE PAUZĂ"
          after(1000L){seekChart()};return
        }
        if(rotationConfirmPending774 && pendingPair774!=null) {
          confirmSelection(checkNotNull(pendingPair774),pendingPrevious774,false,pendingSince774);return
        }
        if (!TouchTestService.ready()) {
          fxButton.text = "ROTAȚIE • AȘTEPT ACCESIBILITATE"
          after(3_000L) { seekChart() }
          return
        }
        realAccount = TouchTestService.realFxAccountInForeground()
        if (realAccount && stopOnReal517(realVisible = true)) return
        val pair = TouchTestService.readVisibleFxPair(false)
        val listOpen = TouchTestService.fxListVisible(false)
        if (pair == null && !listOpen) {
          // SA773: a closed selector needs only a short read-only observation window.
          // Release only the navigation marker; keep the order/Real gates untouched.
          // No pair, timeframe or order proof is created by this recovery.
          if(pressureVirtual722 && fxRotationNavigating && selectorStarted707>0L &&
              android.os.SystemClock.elapsedRealtime()-selectorStarted707>=3_000L) {
            fxRotationNavigating=false
            selectorStarted707=0L
            rotationPermitPair744=null
            restoreOverlay()
            cfDiagnostic717("NEIDENTIFICAT",System.currentTimeMillis(),
              android.os.SystemClock.elapsedRealtime(),"LIVE_ROTATE_WAIT_PAIR769")
          }
          // SA764: recover scan-only when the real broker chart shows a
          // uniquely verified currency chip but Accessibility lacks its label.
          // No visual proof is ever accepted by the order gate.
          if(pauseForTrade516())return
          val proof=freshVisualFx764()
          val tick=android.os.SystemClock.elapsedRealtime()
          if(proof!=null && !rotationBlocked744() &&
              TouchTestService.demoFxAccountInForeground() && !TouchTestService.realFxAccountVisible()){
            if(scanPair744!=proof.pair){
              resetScan744();scanPair744=proof.pair;scanStarted744=proof.firstTick
            }
            if(visualScanPair764!=proof.pair){
              visualScanPair764=proof.pair;visualRetryAt764=0L
            }
            visualScanStarted764=scanStarted744
            if(tick-visualScanStarted764>=60_000L && tick>=visualRetryAt764){
              if(TouchTestService.openVisualFxList764(proof.pair,proof.bounds,proof.width,proof.height,
                  proof.firstTick,proof.lastTick,overlayBounds())){
                lastChartPair=proof.pair;visited.add(proof.pair)
                beginNavigation();visualFxProof764=null
                cfDiagnostic717(proof.pair,System.currentTimeMillis(),tick,"LIVE_ROTATE_VISUAL_CHIP764")
                after(500L){awaitVisualList764(proof.pair,7)};return
              }
              visualRetryAt764=tick+10_000L
              cfDiagnostic717(proof.pair,System.currentTimeMillis(),tick,"LIVE_ROTATE_VISUAL_CHIP_REJECTED764")
            }
            fxButton.text="SCAN • "+((60_000L-(tick-visualScanStarted764)+999L)/1000L).coerceAtLeast(0L)+" s"
          }else{
            fxButton.text=if(TouchTestService.demoFxAccountInForeground())
              "SCAN • VERIFIC VALUTA" else "ROTAȚIE • AȘTEPT GRAFICUL QT DEMO"
          }
          after(1000L){seekChart()};return
        }
        if(pair!=null){visualScanPair764=null;visualScanStarted764=0L;visualRetryAt764=0L}
        // 514: scanning a different verified QT Demo chart is NOT a trade.
        // Pending/UNKNOWN orders block BUY/SELL through the independent
        // order gate, but must not freeze the 30-second pair rotation.
        if (pauseForTrade516()) return
        if (tradeBusy()) {
          fxButton.text = "🤖 ARMAT • SCANEZ FĂRĂ ORDINE NOI"
        }
        if (pressureVirtual722 && (chartFooterProbe753 || reviewUntil734>0L || reviewChildren735!=null ||
            closedHistoryInspectionInProgress || diagnosticPanel775?.visibility==View.VISIBLE || (diagnosticArm732!=null || diagnosticDispatch775))) {
          after(1000L) { seekChart() }
          return
        }
        // SA744: separate read-only selection from the unchanged entry strategy.
        // Active/result-window orders keep the chart; expired UNKNOWN can scan only.
        if (pressureVirtual722 && !listOpen && pair!=null) {
          if (!TouchTestService.demoFxAccountInForeground() || TouchTestService.realFxAccountVisible() ||
              TouchTestService.readVisibleDemoPair()!=pair) {
            after(1000L) { seekChart() }; return
          }
          fxRotationNavigating=false
          selectorStarted707=0L
          recoveryAttempts=0
          rotationPermitPair744=null
          val payout738=rotationPayout766(pair,TouchTestService.readFxChartPayout(pair,false))
          if(scanPair744!=pair)cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_PAYOUT752_"+(payout738?.toString()?:"UNREADABLE"))
          if(rotationBlocked744()) {
            rotationTarget744=null
            fxButton.text=if(payout738!=null && payout738<92)
              "$pair • $payout738% • AȘTEPT POZIȚIA / REZULTATUL"
              else "$pair • AȘTEPT FINALIZAREA ORDINULUI"
            after(1000L){seekChart()};return
          }
          // Payout is a strict execution gate; rotation is one minute per verified pair.
          if(manualSelectorWait754!=null && manualSelectorWait754!=pair) {
            manualSelectorWait754=null;selectorAlternate752=false
          }
          val retryCooling759=manualSelectorWait754==pair &&
            android.os.SystemClock.elapsedRealtime()<selectorRetryAt750
          if(manualSelectorWait754==pair && !retryCooling759) {
            manualSelectorWait754=null
            val proof766=freshVisualFx764()
            // If the semantic selector did not visibly open, use the existing
            // two-frame isolated visual currency chip, BEFORE invalidating its
            // generation. It is navigation only and retains all Real/position vetoes.
            if(lastVisualRetryPair766!=pair && proof766!=null && proof766.pair==pair && !rotationBlocked744() &&
                TouchTestService.demoFxAccountInForeground() && !TouchTestService.realFxAccountVisible() &&
                TouchTestService.readVisibleDemoPair()==pair &&
                TouchTestService.openVisualFxList764(proof766.pair,proof766.bounds,proof766.width,proof766.height,
                  proof766.firstTick,proof766.lastTick,overlayBounds())){
              lastVisualRetryPair766=pair
              lastChartPair=pair;visited.add(pair)
              if(payout738!=null && payout738<92)rejectedPairs.add(pair)
              beginNavigation();visualFxProof764=null
              cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_ROTATE_SELECTOR_VISUAL_RETRY766")
              after(500L){awaitVisualList764(pair,7)};return
            }
            lastVisualRetryPair766=null // alternate back to the verified semantic path
            leavePair744(pair,"LIVE_ROTATE_SELECTOR_RETRY750",payout738!=null && payout738<92);return
          }
          // During backoff keep the verified chart identity and motor alive.
          // An unanswered selector action is not proof of an order or a new pair.
          // Acknowledged selector action is not a confirmed pair change.
          // Retry the same verified semantic selector after a short cooldown,
          // instead of granting the unchanged chart another 2–5 minute hold.
          if(selectorRetryPair750!=null && selectorRetryPair750!=pair) {
            selectorRetryPair750=null;selectorRetryAt750=0L;selectorAlternate752=false
          }
          if(selectorRetryPair750==pair && android.os.SystemClock.elapsedRealtime()>=selectorRetryAt750) {
            selectorRetryPair750=null;selectorRetryAt750=0L
            leavePair744(pair,"LIVE_ROTATE_SELECTOR_RETRY750",false);return
          }
          recordVisiblePair(pair,System.currentTimeMillis())
          lastChartPair=pair
          val tick=android.os.SystemClock.elapsedRealtime()
          if(scanPair744!=pair) {
            resetScan744()
            scanPair744=pair;scanStarted744=tick
            val pending795=getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE)
            if(unconfirmedNavigation795(tick) && pending795.getString("expectedPair429",null)==pair)
              scanStarted744=pending795.getLong("attemptedAt429",tick)
            cfDiagnostic717(pair,System.currentTimeMillis(),tick,"LIVE_ROTATION_60S_START786")
            lowPayoutPair738=null;lowPayoutReads738=0
          }
          // Identity fluctuations invalidate frames, not the elapsed watch/scan deadline.
          if(scanGeneration744!=chartIdentityGeneration560 || scanEpoch744!=marketEpoch) {
            scanGeneration744=chartIdentityGeneration560;scanEpoch744=marketEpoch
            rotationTarget744=null;rotationEvidence744=null
          }
          rotationTarget744=null;rotationEvidence744=null
          val age=tick-scanStarted744
          // SA758: leave an ineligible chart after two consistent low-payout
          // reads rather than spending the full eligible-pair minute on it.
          if(payout738!=null && payout738<92) {
            lowPayoutReads738=if(lowPayoutPair738==pair) lowPayoutReads738+1 else 1
            lowPayoutPair738=pair
            if(lowPayoutReads738>=2 && age>=3000L && !retryCooling759) {
              leavePair744(pair,"LIVE_ROTATE_LOW_PAYOUT758",true);return
            }
          } else { lowPayoutPair738=null;lowPayoutReads738=0 }
          if(age>=60_000L && !retryCooling759) {
            val proof773=freshVisualFx764()
            if(proof773!=null && proof773.pair==pair && !rotationBlocked744() &&
                TouchTestService.demoFxAccountInForeground() && !TouchTestService.realFxAccountVisible() &&
                TouchTestService.readVisibleDemoPair()==pair &&
                TouchTestService.openVisualFxList764(pair,proof773.bounds,proof773.width,proof773.height,
                  proof773.firstTick,proof773.lastTick,overlayBounds())){
              lastVisualRetryPair766=pair
              lastChartPair=pair;visited.add(pair)
              if(payout738!=null && payout738<92)rejectedPairs.add(pair)
              beginNavigation();visualFxProof764=null
              cfDiagnostic717(pair,System.currentTimeMillis(),tick,"LIVE_ROTATE_60S_VISUAL773")
              after(500L){awaitVisualList764(pair,7)};return
            }
            leavePair744(pair,"LIVE_ROTATE_60S756",payout738!=null && payout738<92);return
          }
          val payoutText756=if(payout738==null) "?" else payout738.toString()+"%"
          fxButton.text=if(retryCooling759)
            "$payoutText756 · SCAN • ${((selectorRetryAt750-tick+999L)/1000L).coerceAtLeast(0L)} s"
          else if(pressureVirtual722) {
            val left=((60_000L-age+999L)/1000L).coerceAtLeast(0L)
            "ROTAȚIE "+String.format(java.util.Locale.US,"%02d:%02d",left/60,left%60)
          } else "$payoutText756 · ${((60_000L-age+999L)/1000L).coerceAtLeast(0L)} s"
          after(1000L){seekChart()}
          return
        }
        if(!listOpen)lastChartPair = pair ?: latestMarket.takeUnless { it == "NEIDENTIFICAT" }
        if (listOpen) {
          // A manually opened, verified Demo currency list can be scanned
          // as well; no action is allowed without the same strict Real veto.
          if(pressureVirtual722 && (!TouchTestService.demoFxAccountInForeground() ||
              TouchTestService.realFxAccountVisible())) { after(1000L){seekChart()};return }
          if(pressureVirtual722 && rotationBlocked744()) { after(1000L){seekChart()};return }
          manualSelectorWait754=null
          beginNavigation()
          val current = lastChartPair ?: pair ?: latestMarket.takeUnless { it == "NEIDENTIFICAT" }
          current?.let { visited.add(it) }
          after(if (dockForSelector()) 350L else 0L) { select(current) }
        } else {
          fxButton.text = "ROTAȚIE • VERIFIC M5"
          verifyChart(checkNotNull(pair), 4)
        }
      }

      fun start() {
        rotationConfirmPending774=false;pendingPair774=null;pendingSince774=0L
        resetScan744();rotationPermitPair744=null;manualSelectorWait754=null;selectorAlternate752=false
        if (manualPairRapid731) { fxButton.text="PERECHE MANUALĂ • FĂRĂ ROTAȚIE"; return }
        cfSampleUntil721=0L
        if (cfResearch713) { stop("CF OBS • ALEGE PERECHE MANUAL"); return }
        if (mediaProjection == null) {
          stop("ROTAȚIE • AȘTEPT LIVE")
          return
        }
        visited.clear()
        scannedEligiblePairs.clear()
        rejectedPairs.clear()
        eligibleSeen505.clear()
        viewportsSeen505.clear()
        searchTried506.clear()
        pendingSearch506 = null
        searchChecks506 = 0
        selectorRecovery507 = 0
        selectorStarted707 = 0L
        extraSweep704 = false
        clearSearchNext704 = false
        scrollHistory.clear()
        recoveryAttempts = 0
        lastChartPair = null
        forward = true
        running = true
        fxRotationTradePaused516 = false
        tradePauseStart516 = 0L
        tradeBadgePositiveReads516 = 0
        tradeBadgeMissingReads516 = 0
        tradeBadgeBurstShown516 = false
        seekChart()
      }

      fun beginNavigation() {
        rotationConfirmPending774=false;pendingPair774=null;pendingSince774=0L
        cfSampleUntil721 = 0L
        if(!fxRotationNavigating || selectorStarted707==0L)
          selectorStarted707=android.os.SystemClock.elapsedRealtime()
        clearChannelMarker555()
        chartIdentityGeneration560 += 1L
        clearChannelPhase558()
        // 505: rejected or already-scanned pairs remain excluded across EVERY
        // chart switch; reset them only after a proven full selector sweep.
        pendingSearch506 = null
        searchChecks506 = 0
        scrollHistory.clear()
        reversed = false
        newPass = false
        fxRotationNavigating = true
        // SA634: retire cached identity before changing instrument.
        marketVerified = false
        latestMarket = "NEIDENTIFICAT"
        latestMarketAt = 0L
        marketStableAt = 0L
        pendingMarket = null
        pendingMarketCount = 0
        pendingMarketAt = 0L
        pendingMarketSince = 0L
        // 511: selector is not a chart. Remove the previous pair's displayed
        // percentage immediately; only a NEW verified candle may refill it.
        observedShockPercent = 0
        observedShockAt = 0L
        qualityText?.text = "—%"
        compactStatusText?.text = "SA791 • ROTAȚIE"
        // 513: suspend ONLY the per-pair execution permit. The persistent
        // robotArmedContinuously513 LIVE arm remains true while navigating.
        autoDemoArmed = false
        autoDemoMarket = null
        autoDemoExpiry = 0L
        autoDemoLastPreflightAt = 0L
        autoDemoLastPreflightReason = "AȘTEPT PERECHEA NOUĂ"
        clearOnInstrumentChange()
      }

      fun verifyChart(pair: String, checks: Int, allowAlternate705: Boolean = true) {
        if (stopOnReal517() || pauseForTrade516()) return
        if (pressureVirtual722 && !TouchTestService.fxListVisible(false)) {
          fxRotationNavigating=false
          after(500L){seekChart()};return
        }
        // 505: never spend another 30-second dwell on a pair already visited
        // in the current round, including after an ambiguous selector tap.
        // This is rotation-only; it cannot authorize a broker order.
        if (fxRotationNavigating && (pair in visited || pair in rejectedPairs)) {
          fxButton.text = "ROTAȚIE • SAR PERECHE DEJA ANALIZATĂ"
          beginNavigation()
          openList(pair, false)
          return
        }
        val now = System.currentTimeMillis()
        val chartPair548 = TouchTestService.readVisibleFxPair(false)
        if (chartPair548 != pair) {
          lastFxRotationMismatch548 = if (chartPair548 == null)
            "AȘTEPT CITIREA PERECHII ÎN BROKER"
          else "CERUT: " + pair.take(18) + " • VĂZUT: " + chartPair548.take(18)
          if (checks > 0) after(750L) { verifyChart(pair, checks - 1, allowAlternate705) }
          else {
            // 585: do not repeatedly select a target that never became the visible chart.
            // Exclude only for this selector round; all order and account guards remain.
            rejectedPairs.add(pair)
            // The wrong target is excluded for this round. If an independently
            // confirmed eligible alternative actually opened, scan THAT chart
            // (never the requested identity); otherwise leave/read-only recover.
            if (chartPair548 != null && TouchTestService.demoFxAccountInForeground() &&
                !TouchTestService.realFxAccountVisible() && !TouchTestService.fxListVisible(false)) {
              if (allowAlternate705 && chartPair548 !in visited && chartPair548 !in rejectedPairs &&
                  TouchTestService.isPreferredFxPair517(chartPair548) &&
                  (TouchTestService.readFxChartPayout(chartPair548,false) ?: -1) in 92..100) {
                beginNavigation()
                verifyChart(chartPair548, 0, false)
              } else {
                visited.add(chartPair548)
                beginNavigation()
                openList(chartPair548,false)
              }
            } else if (TouchTestService.fxListVisible(false)) select(pair)
            else recoverNavigation(pair, "PERECHE NECONFIRMATĂ • SAR")
          }
          return
        }
        // Rotation eligibility is independent of permission to leave a chart.
        val payout = TouchTestService.readFxChartPayout(pair, false)
        if (!TouchTestService.isPreferredFxPair517(pair) ||
            (payout != null && payout !in 92..100)) {
          visited.add(pair)
          rejectedPairs.add(pair)
          beginNavigation()
          fxButton.text = "$pair • ${payout?.let { "$it%" } ?: "NEELIGIBIL"} • SAR PERECHEA"
          openList(pair, false)
          return
        }
        if (payout == null) {
          lastFxRotationMismatch548 = "PAYOUT 92% NECITIT PE " + pair.take(24)
          if (checks > 0) after(750L) { verifyChart(pair, checks - 1, allowAlternate705) }
          else {
            visited.add(pair)
            rejectedPairs.add(pair)
            beginNavigation()
            openList(pair, false)
          }
          return
        }
        lastFxRotationMismatch548 = "PERECHE + PAYOUT 92% CONFIRMATE"
        // Start the scan timer once the chart switch is verified. The order
        // preflight independently checks payout, M5 and fresh candle evidence.
        if (fxRotationNavigating) {
          // 507: beginNavigation() already cleared stale SHOCK evidence once.
          // Clearing it again exactly when the new chart becomes readable
          // discarded the first live optical sample and delayed detection.
          // Retire a display signal belonging to the previous chart only.
          // The persistent order gate and gesture cooldown are independent.
          if (lastChartPair != null && lastChartPair != pair && !tradeBusy()) {
            lockedDir = null
            lockedUntil = 0L
            lockedAt = 0L
            activeStrategy = "NONE"
            lastConfirmedShockPercent = 0
            lastConfirmedScalpPercent = 0
            lastConfirmedSimple553 = false
            lastConfirmedShockDurationMs = 0L
          }
        }
        lastChartPair = pair
        recoveryAttempts = 0
        selectorRecovery507 = 0
        selectorStarted707 = 0L
        fxRotationNavigating = false
        autoDemoEntryCycleStartedAt = now
        // 549: count only analyzer results for this verified, newly selected
        // chart. Do not count selector/OCR frames or fabricate trend signals.
        chartDwellStartedAt549 = android.os.SystemClock.elapsedRealtime()
        currentDwellPair549 = pair
        pairAnalysisFrames549 = 0
        lastShockReject549 = "AȘTEAPTĂ DATE"
        lastTrendReject549 = "AȘTEAPTĂ DATE"
        visited.add(pair)
        // Count only charts that reach the actual analysis phase.
        eligibleSeen505.add(pair)
        // 560: separate identity stabilization from the ten seconds of analysis.
        payoutCheckAt559 = 0L
        payoutMissingSince559 = 0L
        clearChannelPhase558()
        chartIdentityGeneration560 += 1L
        waitForScanIdentity560(pair,android.os.SystemClock.elapsedRealtime()+(if(pressureVirtual722)15_000L else 9_000L))
      }

      fun waitForScanIdentity560(pair: String, identityDeadline: Long) {
        if (stopOnReal517() || pauseForTrade516()) return
        val now = System.currentTimeMillis()
        val elapsed = android.os.SystemClock.elapsedRealtime()
        val visiblePair = TouchTestService.readVisibleFxPair(false)
        val payout = if (visiblePair == pair) TouchTestService.readFxChartPayout(pair,false) else null
        val demo = TouchTestService.demoFxAccountInForeground() &&
          !TouchTestService.realFxAccountVisible() && !TouchTestService.fxListVisible(false)
        if (demo && visiblePair != null) {
          if (visiblePair != pair) {
            beginNavigation()
            visited.remove(visiblePair)
            verifyChart(visiblePair, 4)
            return
          }
          recordVisiblePair(visiblePair, now)
        }
        if (!demo || (visiblePair != null && visiblePair != pair) ||
            (payout != null && payout !in 92..100) || elapsed >= identityDeadline) {
          rejectedPairs.add(pair)
          visited.add(pair)
          autoDemoArmed = false
          beginNavigation()
          fxButton.text = "$pair • OCR/PAYOUT NECONFIRMAT • SAR"
          openList(visiblePair ?: pair,false)
          return
        }
        val tfReady560 = selectedTimeframe == "M5" && !manualTfConflict &&
          (!tfAutomatic || (tfVerified && now-confirmedTfAt in 0L..TF_STALE_MS))
        if (visiblePair == pair && payout != null && payout in 92..100 && pairReady(now) &&
            currentPair(now) == pair && tfReady560 &&
            (!pressureVirtual722 || (cfIdentity713(now,pair) &&
              cfCore713.sampleReady(pair,marketEpoch,elapsed)))) {
          // Keep the existing safety gate and full 10-second structure scan.
          chartDwellStartedAt549 = elapsed
          channelScanReason561 = "AȘTEPT CADRE"
          channelScanFrames561 = 0
          channelWatchDirection561 = ""
          channelScanDeadline558 = android.os.SystemClock.elapsedRealtime()+10_000L
          if(pressureVirtual722)cfDiagnostic717(pair,now,elapsed,"LIVE_SCAN_10S")
          dwell(pair, channelScanDeadline558, 12)
          return
        }
        fxButton.text = "$pair • CONFIRM OCR ${(identityDeadline-elapsed+999L)/1000L} S"
        after(500L) { waitForScanIdentity560(pair,identityDeadline) }
      }

      fun dwell(pair: String, deadline: Long, retries: Int, watch723: Boolean = false) {
        if (stopOnReal517() || pauseForTrade516()) return
        // 559: eligibility is dynamic, not a promise from the selector.
        // Never interrupt an active trade; that guard runs above this check.
        val payoutClock559 = android.os.SystemClock.elapsedRealtime()
        if (payoutCheckAt559 == 0L || payoutClock559-payoutCheckAt559 >= 1_000L) {
          payoutCheckAt559 = payoutClock559
          val livePair559 = TouchTestService.readVisibleFxPair(false)
          if (livePair559 != null && livePair559 != pair &&
              TouchTestService.demoFxAccountInForeground() &&
              !TouchTestService.realFxAccountVisible() && !TouchTestService.fxListVisible(false)) {
            beginNavigation()
            visited.remove(livePair559)
            verifyChart(livePair559, 4)
            return
          }
          if (livePair559 == pair) recordVisiblePair(pair, System.currentTimeMillis())
          val livePayout559 = if (livePair559 == pair)
            TouchTestService.readFxChartPayout(pair,false) else null
          if (livePayout559 != null && livePayout559 in 92..100) payoutMissingSince559 = 0L
          else {
            autoDemoArmed = false
            resetSignalState()
            if (payoutMissingSince559 == 0L) payoutMissingSince559 = payoutClock559
            // 569: a transient unreadable payout must not immediately abandon an
            // established WATCH. No entry is permitted while evidence is missing.
            val sameWatch569 = channelWatchUntil558 > payoutClock559 &&
              currentDwellPair549 == pair && !fxRotationNavigating
            val missingGrace569 = if (sameWatch569) 10_000L else 3_000L
            val knownMismatch569 = livePair559 != null && livePair559 != pair
            if (knownMismatch569 || livePayout559 != null ||
                payoutClock559-payoutMissingSince559 >= missingGrace569) {
              rejectedPairs.add(pair)
              visited.add(pair)
              beginNavigation()
              fxButton.text = if (knownMismatch569) "$pair • PERECHE SCHIMBATĂ • SAR"
              else "$pair • PAYOUT ${livePayout559?.toString()?.plus("%") ?: "NECONFIRMAT"} • SAR"
              // Recovery can only use the independently verified DEMO selector.
              openList(livePair559 ?: pair,false)
              return
            }
          }
        }
        // 514: the little "Tranzacții" badge can remain nonzero for a
        // past order and is NOT proof of an active position. Do not keep
        // rescheduling this same chart forever. Trading remains blocked by
        // persisted attempt markers and TradePositionGate independently.
        val remaining = deadline - android.os.SystemClock.elapsedRealtime()
        if(pressureVirtual722){
          val hold=if(getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE).getBoolean("attempted",false) &&
            payoutMissingSince559==0L && cfIdentity713(System.currentTimeMillis(),pair))
            cfCore713.pressureUntil(pair,marketEpoch,payoutClock559) else 0L
          if(hold>payoutClock559){
            fxButton.text="$pair • DEMO • VERIFICARE ${(hold-payoutClock559+999L)/1000L} S"
            after(500L){dwell(pair,deadline,retries,watch723)}
            return
          }
          // SA723: nominate an early live candle during the normal 10 s scan.
          // Extend once to 60 s TOTAL, never another 60 s on each new frame.
          val watchDeadline723=if(!watch723 && payoutMissingSince559==0L &&
            cfIdentity713(System.currentTimeMillis(),pair))
            cfCore713.liveWatchDeadline(pair,marketEpoch,payoutClock559,deadline) else 0L
          if(watchDeadline723>payoutClock559){
            channelScanDeadline558=watchDeadline723
            cfDiagnostic717(pair,System.currentTimeMillis(),payoutClock559,"LIVE_WATCH_60S")
            fxButton.text="$pair • POTENȚIAL ${(watchDeadline723-payoutClock559+999L)/1000L} S"
            after(500L){dwell(pair,watchDeadline723,retries,true)}
            return
          }
          if(remaining>0L){
            val mode=if(watch723)"POTENȚIAL" else "SCĂRIȚĂ"
            fxButton.text="$pair • $mode ${(remaining+999L)/1000L} S"
            after(minOf(remaining,500L)){dwell(pair,deadline,retries,watch723)}
            return
          }
          channelLastScan561="$pair • SCĂRIȚĂ • SCAN FINAL"
          beginNavigation()
          openList(pair,false)
          return
        }
        val recentCross707=lockedAt>0L && System.currentTimeMillis()-lockedAt in 0L..5000L &&
          lockedPair610==pair && lockedEpoch610==marketEpoch && activeStrategy=="BREAKOUT" &&
          lockedDir in listOf("BUY","SELL") && currentPair(System.currentTimeMillis())==pair
        if (payoutMissingSince559 != 0L && remaining > 0L) {
          fxButton.text = if (channelWatchUntil558 > payoutClock559)
            "PAYOUT? • PAUZĂ ORDINE • ${(remaining+999L)/1000L} S"
            else "$pair • VERIFIC PAYOUT 92%"
          after(minOf(remaining,1_000L)) { dwell(pair,deadline,retries) }
          return
        }
        if (pairAnalysisFrames549>0) scannedEligiblePairs.add(pair)
        if (channelWatchUntil558 == 0L) {
          val elapsed = android.os.SystemClock.elapsedRealtime()
          if (channelScanQualified558 && elapsed <= channelScanDeadline558+250L &&
              elapsed-channelScanLast558 in 0L..2500L &&
              nearWatchLast704 > 0L && elapsed-nearWatchLast704 in 0L..2500L &&
              currentDwellPair549 == pair && currentPair(System.currentTimeMillis()) == pair &&
              patternWatchFrame709==frameCount &&
              patternWatchEpoch709==marketEpoch && patternWatchPair709==pair &&
              channelDisplayAllowed555()) {
            channelWatchUntil558 = elapsed+nearWatchLimit704
            channelWatchDirection561 = when {
              channelScanKey558.endsWith(":BUY") -> "ASC"
              channelScanKey558.endsWith(":SELL") -> "DESC"
              else -> "LOCAL"
            }
            channelLastScan561 = "$pair • " + (if (channelScanKey558.contains(":REVERSAL:")) "REVERSAL " else "BREAKOUT ") + channelWatchDirection561
            resetChannelScan558()
            dwell(pair, channelWatchUntil558, retries)
            return
          }
          if (remaining > 0L) {
            val phase707=if(zoneRecheckUsed707) "VERIFIC RETRAGERE" else "SCAN"
            fxButton.text = "$phase707 ${(remaining+999L)/1000L}S • ${scannedEligiblePairs.size}/${maxOf(scannedEligiblePairs.size,eligibleSeen505.size)} • $channelScanReason561"
            after(minOf(remaining,250L)) { dwell(pair,deadline,retries) }
            return
          }
          // The normal scan must also honor a freshly confirmed crossing;
          // previously only WATCH expiry allowed the preflight to finish.
          if(recentCross707 && remaining > -5_000L) {
            fxButton.text="$pair • CONFIRM RELUARE"
            after(minOf(750L,5_000L+remaining)) { dwell(pair,deadline,retries) }
            return
          }
          // A fresh validated original zone must not vanish just because the
          // 10 s scan ended before enough same-direction samples arrived.
          // Grant ONE recheck only to a fresh, aligned zone,
          // not to generic local-context rectangles or expired signals.
          if (!zoneRecheckUsed707 && strictZoneAt707>0L &&
              elapsed-strictZoneAt707 in 0L..2500L &&
              strictZoneFirst707>0L &&
              patternWatchFrame709==frameCount &&
              patternWatchEpoch709==marketEpoch && patternWatchPair709==pair &&
              currentDwellPair549==pair && currentPair(System.currentTimeMillis())==pair &&
              channelDisplayAllowed555()) {
            zoneRecheckUsed707=true
            channelScanDeadline558=elapsed+zoneRecheckLimit707
            fxButton.text="$pair • RETRAGERE • VERIFIC 8 S"
            dwell(pair,channelScanDeadline558,retries)
            return
          }
          // Research-only extension, not a WATCH or new entry condition.
          // It never bypasses the existing account/payout/trade checks above.
          if (cfCollect720 && !cfResearch713 && payoutMissingSince559==0L &&
              cfIdentity713(System.currentTimeMillis(),pair)) {
            if(cfSampleUntil721==0L && payoutClock559>=cfNextSampleAt721 &&
                cfCore713.sampleReady(pair,marketEpoch,payoutClock559)) {
              cfSampleUntil721=payoutClock559+CandleForceCore.SAMPLE_MS
              cfNextSampleAt721=payoutClock559+CandleForceCore.SAMPLE_INTERVAL_MS
              cfDiagnostic717(pair,System.currentTimeMillis(),payoutClock559,"CF_SAMPLE_START_65S")
            }
            if(cfSampleUntil721>payoutClock559 &&
                cfCore713.sampleAlive(pair,marketEpoch,payoutClock559)) {
              fxButton.text="$pair • CF OBS ${(cfSampleUntil721-payoutClock559+999L)/1000L} S"
              after(500L){dwell(pair,deadline,retries)}
              return
            }
          }
          // No nearby confirmed structure after the bounded scan/recheck: skip.
          if(cfSampleUntil721>0L)cfDiagnostic717(pair,System.currentTimeMillis(),payoutClock559,"CF_SAMPLE_END")
          channelLastScan561 = "$pair • $channelScanReason561 • F$channelScanFrames561"
          beginNavigation()
          openList(pair,false)
          return
        }
        // SA707: leave a stale or distant zone before spending the full 60 s.
        // The active-trade pause above, independently verified position gate
        // and a just-confirmed crossing continue to take precedence.
        val nearWatchAge704 = payoutClock559-nearWatchLast704
        val recentCross704 = recentCross707
        if (remaining > 0L && (nearWatchLast704<=0L || nearWatchAge704 !in 0L..nearWatchGrace704) &&
            !recentCross704 && !tradeBusy() && !winVisualHold553() &&
            currentDwellPair549 == pair && TouchTestService.readVisibleFxPair(false) == pair) {
          channelLastScan561 = "$pair • MODEL NECONFIRMAT • SAR"
          beginNavigation()
          openList(pair,false)
          return
        }
        // 587: leave an invalidated WATCH early on sustained, fresh opposite trend.
        // No order or active-trade guard is relaxed; beginNavigation clears all evidence.
        if (remaining > 0L && contraryStart587 > 0L &&
            payoutClock559-contraryStart587 >= 10_000L &&
            payoutClock559-contraryLast587 in 0L..2500L &&
            !tradeBusy() && !winVisualHold553() &&
            currentDwellPair549 == pair && TouchTestService.readVisibleFxPair(false) == pair &&
            channelDisplayAllowed555()) {
          channelLastScan561 = "$pair • TRENDURI OPUSE • SAR"
          beginNavigation()
          openList(pair,false)
          return
        }
        if (remaining > 0L) {
          val watchSeconds569 = (remaining + 999L) / 1000L
          fxButton.text = "ZONĂ $channelWatchDirection561 • ${watchSeconds569 / 60}:${(watchSeconds569 % 60).toString().padStart(2,'0')} • $pair"
          after(minOf(remaining, 1_000L)) { dwell(pair, deadline, retries) }
          return
        }
        // SA704: no further observation extension. Only a just-confirmed
        // signal gets up to five seconds for its existing preflight.
        if (recentCross707 && remaining > -5_000L) {
          fxButton.text = "$pair • CONFIRM STRĂPUNGERE"
          after(minOf(750L, 5_000L + remaining)) { dwell(pair, deadline, retries) }
          return
        }
        // Visual-only dwell extension. Keep the existing trade/account guards above.
        if (winVisualHold553()) {
          after(250L) { dwell(pair, deadline, retries) }
          return
        }
        // Snapshot the reason before navigation clears the old chart.
        // Captured stats are for the previous pair, never trade permission.
        val studiedSeconds549 = if (chartDwellStartedAt549 > 0L)
          ((android.os.SystemClock.elapsedRealtime() - chartDwellStartedAt549)
            .coerceAtLeast(0L) / 1000L) else 0L
        lastCompletedPair549 = pair.take(17) + " • " +
          pairAnalysisFrames549 + " cadre / " + studiedSeconds549 + "s" +
          " • Ș:" + lastShockReject549.take(28) +
          " • T:" + lastTrendReject549.take(28)
        // The selector independently verifies the foreground account and pair.
        // A missing chart payout must not prevent leaving this chart.
        beginNavigation()
        openList(pair, false)
      }

      fun recoverNavigation(previous: String?, reason: String) {
        // A transient list/chart mismatch must not cancel unattended rotation.
        // Preserve visited pairs, and re-read the foreground broker before any action.
        fxRotationNavigating = true
        val delay = when (recoveryAttempts) {
          0 -> 1_000L
          1 -> 2_000L
          else -> 5_000L
        }
        recoveryAttempts = (recoveryAttempts + 1).coerceAtMost(2)
        fxButton.text = "REÎNCERC ÎN ${delay / 1000} S • $reason"
        after(delay) {
          // 514: navigation recovery is safe read-only/list-only even when
          // a previous order is pending. Unknown trade state MUST prevent
          // execution, never permanently trap the FX scanner.
          if (stopOnReal517() || pauseForTrade516()) return@after
          if (TouchTestService.fxListVisible(realAccount)) {
            scrollHistory.clear()
            reversed = false
            newPass = false
            if (dockForSelector()) after(350L) { select(previous) }
            else select(previous)
          } else if (dockForSelector()) {
            recoverNavigation(previous, "VERIFIC GRAFICUL QT")
          } else {
            val current = TouchTestService.readVisibleFxPair(realAccount)
            // SA767: recover the verified chart before any further selector action.
            if (pressureVirtual722 && current!=null &&
                TouchTestService.demoFxAccountInForeground() &&
                !TouchTestService.realFxAccountVisible() &&
                !TouchTestService.fxListVisible(false) &&
                TouchTestService.readVisibleDemoPair()==current) {
              restoreOverlay()
              fxRotationNavigating=false
              selectorStarted707=0L
              rotationPermitPair744=null
              recoveryAttempts=0
              manualSelectorWait754=current
              selectorRetryPair750=null
              selectorRetryAt750=android.os.SystemClock.elapsedRealtime()+10_000L
              cfDiagnostic717(current,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_ROTATE_RECOVER_CHART767")
              after(1000L){seekChart()}
              return@after
            }
            if (current == null || !TouchTestService.demoFxAccountInForeground()) {
              recoverNavigation(previous, "QT DEMO / PERECHE NECONFIRMATĂ")
            } else if (current != previous && current != lastChartPair && current !in visited) {
              restoreOverlay()
              verifyChart(current, 4)
            } else {
              visited.add(current)
              beginNavigation()
              openList(current, false)
            }
          }
        }
      }

      fun openList(pair: String, physicalOnly: Boolean) {
        if (stopOnReal517() || pauseForTrade516()) return
        if(pressureVirtual722 && chartFooterProbe753) { after(1000L){seekChart()};return }
        if (pressureVirtual722 && !TouchTestService.fxListVisible(false)) {
          if(rotationPermitPair744!=pair || rotationBlocked744() ||
              !TouchTestService.demoFxAccountInForeground() ||
              TouchTestService.realFxAccountVisible() ||
              TouchTestService.readVisibleDemoPair()!=pair) {
            fxRotationNavigating=false;after(1000L){seekChart()};return
          }
        }
        // QT Demo FX selector operations must still be verified by Android
        // accessibility and reject QT Real before any UI navigation.
        // Prior trades block ORDERS, not independent chart scanning.
        if (dockForSelector()) {
          after(350L) { openList(pair, physicalOnly) }
          return
        }
        if (TouchTestService.fxListVisible(realAccount)) {
          if(!fxRotationNavigating)beginNavigation()
          select(pair)
          return
        }
        val visiblePair = TouchTestService.readVisibleFxPair(realAccount)
        // A readable payout is required to study or trade, not to exit.
        // reopenFxList independently checks the exact pair and Demo foreground.
        val chartVisible = visiblePair == pair && !realAccount &&
          TouchTestService.demoFxAccountInForeground()
        if (!chartVisible) {
          val freshHistory = historyPageVisible433 &&
            System.currentTimeMillis() - historyPageLastSeen433 in 0L..5_000L
          if (!pressureVirtual722 && !realAccount && freshHistory && !closedHistoryInspectionInProgress &&
              TouchTestService.demoFxAccountInForeground()) {
            returnToChartAfterReview458(true, true)
          }
          recoverNavigation(pair, "AȘTEPT GRAFICUL QT")
          return
        }
        // SA759: use the freshly verified currency chip, not a hardcoded
        // screen coordinate. Only if the verified touch is rejected, try its
        // exact semantic control. Never retry a successfully sent gesture
        // until the list has been checked and the cooldown has elapsed.
        val physical759=!physicalOnly && !selectorAlternate752 && TouchTestService.reopenFxList(pair,overlayBounds(),false,realAccount,
          verifiedLabelTap635=true)
        val accepted759=physical759 || TouchTestService.reopenFxList(pair,overlayBounds(),physicalOnly,realAccount,
          alternateClickable519=selectorAlternate752)
        if(accepted759) {
          if(!fxRotationNavigating)beginNavigation()
          cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),
            if(physical759) "LIVE_ROTATE_EXACT_LABEL_TAP759" else "LIVE_ROTATE_SELECTOR_ACCEPTED755")
          after(500L){awaitList(pair,7,physicalOnly)}
          return
        }
        selectorAlternate752=!selectorAlternate752
        manualSelectorWait754=pair
        // The minute expired already; a failed selector does not earn another minute.
        // Retry only after a short cooldown with a new verified QT Demo snapshot.
        selectorRetryAt750=android.os.SystemClock.elapsedRealtime()+10_000L
        cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),
          "LIVE_ROTATE_SELECTOR_REJECTED763_"+TouchTestService.fxSelectorReason633)
        fxRotationNavigating=false
        rotationPermitPair744=null
        restoreOverlay()
        fxButton.text="SELECTOR • REÎNCERC"
        after(1000L){seekChart()}
      }

      fun awaitVisualList764(pair:String,checks:Int){
        if(stopOnReal517()||pauseForTrade516())return
        if(TouchTestService.fxListVisible(false)){
          if(rotationBlocked744()){fxRotationNavigating=false;after(1000L){seekChart()};return}
          visualScanPair764=null;visualScanStarted764=0L;visualRetryAt764=0L
          cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_ROTATE_VISUAL_LIST764")
          select(pair);return
        }
        if(checks>0){after(500L){awaitVisualList764(pair,checks-1)};return}
        fxRotationNavigating=false;rotationPermitPair744=null;restoreOverlay()
        visualRetryAt764=android.os.SystemClock.elapsedRealtime()+10_000L
        if(TouchTestService.readVisibleDemoPair()==pair){
          manualSelectorWait754=pair
          selectorRetryAt750=visualRetryAt764
          cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_ROTATE_VISUAL_NO_LIST766")
        }
        fxButton.text="SELECTOR • REÎNCERC"
        after(1000L){seekChart()}
      }

      fun awaitList(pair: String, checks: Int, physicalOnly: Boolean, verifiedTapTried: Boolean = false) {
        if (stopOnReal517() || pauseForTrade516()) return
        if (TouchTestService.fxListVisible(realAccount)) {
          selectorRetryPair750=null;selectorRetryAt750=0L;selectorAlternate752=false
          if(pressureVirtual722)cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_ROTATE_LIST_VISIBLE750")
          select(pair)
          return
        }
        if (checks > 0) {
          after(500L) { awaitList(pair, checks - 1, physicalOnly, verifiedTapTried) }
          return
        }
        // SA748: no alternate or physical header action after failure.
        // If the selector cannot be opened safely, do not remain in a
        // permanent navigation state that silences SHOCK analysis. A verified
        // preferred QT Demo chart may continue receiving analysis; the next
        // rotation attempt can only use the safe accessibility control.
        val current = TouchTestService.readVisibleFxPair(false)
        selectorAlternate752=!selectorAlternate752
        if(current!=null && current!=pair && TouchTestService.demoFxAccountInForeground() &&
            !TouchTestService.realFxAccountVisible()) {
          selectorRetryPair750=null;selectorRetryAt750=0L;selectorAlternate752=false
          restoreOverlay();fxRotationNavigating=false
          cfDiagnostic717(current,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_ROTATE_CHANGED_CHART752")
          after(500L){seekChart()};return
        }
        if (current == pair && TouchTestService.demoFxAccountInForeground() &&
            !TouchTestService.realFxAccountVisible()) {
          restoreOverlay()
          fxRotationNavigating=false
          manualSelectorWait754=pair
          selectorRetryPair750=null
          // A failed selector is NOT a fresh pair. Retry after a bounded
          // ten-second cooldown, even if stale Accessibility still reports 92%.
          selectorRetryAt750=android.os.SystemClock.elapsedRealtime()+10_000L
          cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_ROTATE_SELECTOR_NO_CHANGE750")
          fxButton.text="SELECTOR • REÎNCERC"
          after(1000L){seekChart()}
        } else {
          // Unknown or exotic chart: no order, no blind header tap.
          recoverNavigation(pair, TouchTestService.fxSelectorReason633)
        }
      }

      fun dockForSelector(): Boolean {
        // 498: never move the status panel over BUY/SELL while rotating pairs.
        // A currency row obscured by the panel is safely skipped by the
        // pre-existing gesture/overlayBounds checks, not tapped through it.
        return false
      }

      fun overlayBounds(): Rect {
        val location = IntArray(2)
        root.getLocationOnScreen(location)
        return Rect(location[0], location[1], location[0] + root.width, location[1] + root.height)
      }

      fun confirmSelection(pair: String, previous: String?, retryTap: Boolean,
          closedSince774:Long=0L) {
        if (stopOnReal517() || pauseForTrade516()) return
        if (!TouchTestService.fxListVisible(realAccount)) {
          val tick=android.os.SystemClock.elapsedRealtime()
          val since=if(closedSince774==0L)tick else closedSince774
          pendingPair774=pair;pendingPrevious774=previous;pendingSince774=since
          if(!rotationConfirmPending774) {
            rotationConfirmPending774=true
            resetSemantic777()
            visualFxProof764=null
            fxRotationNavigating=true
          }
          // A dismissed list is not a switch. Wait for two independent fresh
          // images of the chip and the live semantic header to agree. Do not
          // reopen the old selector while the WebView is still updating.
          val actual=TouchTestService.readVisibleDemoPair()
          val optical=freshVisualFx764()
          val verified=optical!=null && optical.firstTick>=since &&
            (actual==optical.pair || actual==null) &&
            TouchTestService.demoFxAccountInForeground() && !TouchTestService.realFxAccountVisible()
          // SA777: missing chip OCR must not hold navigation indefinitely
          // when the closed chart has three fresh, agreeing semantic reads.
          // An explicit optical mismatch still vetoes semantic recovery.
          val semanticReady777=semanticChart777(actual,tick,since)
          val semanticFallback777=semanticReady777 && actual!=null &&
            (actual==pair || tick-since>=15_000L)
          val opticalReady777=verified && optical!=null && (optical.pair==pair || tick-since>=15_000L)
          if(opticalReady777 || semanticFallback777) {
            val observed=if(opticalReady777)checkNotNull(optical).pair else checkNotNull(actual)
            if(observed!=pair)rejectedPairs.add(pair)
            if(previous!=observed){
              resetScan744();scanPair744=observed;scanStarted744=tick
              lastVisualRetryPair766=null
              cfDiagnostic717(observed,System.currentTimeMillis(),tick,"LIVE_ROTATE_CONFIRMED774"+
                (if(!opticalReady777)"_SEMANTIC_RECOVERY777" else if(actual==observed)"_OCR_ACCESSIBILITY" else "_SCAN_ONLY"))
            }
            rotationConfirmPending774=false;pendingPair774=null;pendingSince774=0L
            resetSemantic777()
            selectorStarted707=0L
            restoreOverlay()
            fxRotationNavigating=false
            // No optical-only order permission: the unchanged execution gate
            // still requires the live semantic pair and independently verified M5.
            after(500L){seekChart()};return
          }
          fxButton.text="ROTAȚIE • CONFIRM GRAFICUL"
          if(tick-since>=15_000L && (tick-since)%10_000L<1000L)
            cfDiagnostic717(pair,System.currentTimeMillis(),tick,"LIVE_ROTATE_WAIT_CHIP774")
          after(1000L){confirmSelection(pair,previous,false,since)}
          return
        }
        rotationConfirmPending774=false;pendingPair774=null;pendingSince774=0L
        resetSemantic777()
        if(manualPause777()){after(1000L){seekChart()};return}
        // A row gesture ACK is not a chart switch; honor the list deadline.
        if(selectorStarted707>0L &&
            android.os.SystemClock.elapsedRealtime()-selectorStarted707>=20_000L) {
          select(previous);return
        }
        val retry = if (retryTap) TouchTestService.navigateOpenFxList(
          emptySet(), false, forward, overlayBounds(), pair, realAccount = realAccount,
          alternateRow759=true) else null
        if (retry?.pair == pair) {
          after(850L) { confirmSelection(pair, previous, false) }
        } else {
          rejectedPairs.add(pair)
          fxButton.text = "ROTAȚIE • ÎNCERC ALTĂ PERECHE"
          after(500L) { select(previous) }
        }
      }

      fun closeSelector759(): Boolean {
        val tick=android.os.SystemClock.elapsedRealtime()
        if(rotationBlocked744() || tick-selectorBackAt759<15_000L ||
            !TouchTestService.demoFxAccountInForeground() || TouchTestService.realFxAccountVisible() ||
            !TouchTestService.fxListVisible(false))return false
        selectorBackAt759=tick
        return TouchTestService.closeVisibleFxList506(false)
      }

      fun searchUnvisited506(previous: String?) {
        if (stopOnReal517() || pauseForTrade516()) return
        // 506: a full two-way list pass discovered unvisited pairs but cannot
        // scroll to them. Use the unique QT selector search field for ONE
        // specific exact 92% pair, never a generic tap or broker order.
        val target = eligibleSeen505.firstOrNull {
          it !in visited && it !in rejectedPairs && it !in searchTried506 &&
            TouchTestService.isPreferredFxPair517(it)
        }
        if (target != null) {
          searchTried506.add(target)
          val searchSet = try {
            TouchTestService.searchVisibleFxPair506(target, realAccount)
          } catch (_: Exception) { false }
          if (searchSet) {
            pendingSearch506 = target
            clearSearchNext704 = true
            searchChecks506 = 0
            scrollHistory.clear()
            fxButton.text = "ROTAȚIE • CAUT DIRECT " + target
            after(900L) { select(previous) }
            return
          }
          // A failed exact search is skipped for this round, not forever.
          rejectedPairs.add(target)
          after(500L) { select(previous) }
          return
        }
        // No verified search control or every attempted target failed.
        // Do not spin forever with the broker selector covering the chart.
        // Close only an independently confirmed currency list, then stop
        // navigation with a truthful diagnostic. All DEMO order locks stay.
        val total = eligibleSeen505.size
        val done = visited.size
        try { closeSelector759() }
        catch (_: Exception) {}
        // 507: close only a verified list and retry later from the current
        // broker screen. DO NOT erase visited/eligibleSeen505/rejectedPairs.
        // No broker gesture is permitted before a fresh accessibility,
        // QT Demo, selector and order-gate proof in seekChart/openList.
        // Gradual backoff avoids endlessly hammering a broken WebView.
        val delay = when (selectorRecovery507) {
          0 -> 3_000L
          1 -> 5_000L
          else -> 10_000L
        }
        selectorRecovery507 = (selectorRecovery507 + 1).coerceAtMost(3)
        searchTried506.clear()
        pendingSearch506 = null
        searchChecks506 = 0
        fxRotationNavigating = true
        fxButton.text = "ROTAȚIE • SELECTOR NECONFIRMAT " +
          done + "/" + total + " • REÎNCERC ÎN " + delay / 1000L + " S"
        after(delay) { seekChart() }
      }

      fun select(previous: String?, rowChecks: Int = 5) {
        if (stopOnReal517() || pauseForTrade516()) return
        val selectorNow707=android.os.SystemClock.elapsedRealtime()
        if(selectorStarted707==0L) selectorStarted707=selectorNow707
        // Don't spend a minute clicking an unchanged list. Preserve this
        // round's visited/rejected/discovery sets. After 20 s, close only a
        // verified DEMO list and recheck the actual chart before scanning it.
        if(selectorNow707-selectorStarted707>=20_000L && TouchTestService.fxListVisible(false)) {
          selectorStarted707=0L
          if(pendingSearch506!=null) clearSearchNext704=true
          pendingSearch506=null
          searchChecks506=0
          if(closeSelector759()) {
            fxButton.text="SELECTOR • 20 S • REIA GRAFICUL"
            after(1000L) {
              if(stopOnReal517() || pauseForTrade516()) return@after
              val actual=TouchTestService.readVisibleFxPair(false)
              if(actual!=null && actual !in rejectedPairs &&
                 TouchTestService.demoFxAccountInForeground() &&
                 !TouchTestService.realFxAccountVisible() && !TouchTestService.fxListVisible(false) &&
                 TouchTestService.isPreferredFxPair517(actual) &&
                 (TouchTestService.readFxChartPayout(actual,false) ?: -1) in 92..100) {
                visited.remove(actual)
                restoreOverlay()
                verifyChart(actual,4)
              } else recoverNavigation(previous,"SELECTOR • VERIFIC GRAFICUL")
            }
          } else recoverNavigation(previous,"SELECTOR • ÎNCHIDERE NECONFIRMATĂ")
          return
        }
        val seeking506 = pendingSearch506
        if (seeking506 != null) {
          // An ACTION_SET_TEXT may need 1-2 WebView updates before the
          // filtered row appears. Only the exact previously observed pair
          // may be selected; never treat a search hit as confirmed chart.
          val found506 = TouchTestService.navigateOpenFxList(
            visited + rejectedPairs, false, forward, overlayBounds(),
            onlyPair = seeking506, realAccount = realAccount)
          val selectedPair = found506.pair
          if (selectedPair != null) {
            if(found506.message.startsWith("GEST RÂND 761"))cfDiagnostic717(selectedPair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_ROTATE_ROW_GESTURE761")
            pendingSearch506 = null
            searchChecks506 = 0
            fxButton.text = "ROTAȚIE • VERIFIC " + selectedPair
            after(1_250L) { confirmSelection(selectedPair, previous, true) }
          } else if (searchChecks506++ < 2) {
            after(750L) { select(previous) }
          } else {
            pendingSearch506 = null
            searchChecks506 = 0
            rejectedPairs.add(seeking506)
            if (TouchTestService.clearVisibleFxSearch(realAccount)) {
              scrollHistory.clear()
              reversed = false
              forward = true
              fxButton.text = "ROTAȚIE • REIA LISTA LA 92%"
              after(750L) { select(previous) }
            } else {
              closeSelector759()
              recoverNavigation(previous, "CAUTARE LA 92% NECONFIRMATĂ")
            }
          }
          return
        }
        if (clearSearchNext704) {
          clearSearchNext704 = false
          if (TouchTestService.clearVisibleFxSearch(realAccount)) {
            scrollHistory.clear()
            reversed = false
            forward = true
            after(750L) { select(previous) }
            return
          }
        }
        val result = TouchTestService.navigateOpenFxList(
          visited + rejectedPairs, true, forward, overlayBounds(),
          scrollHistory = scrollHistory, observedEligible = eligibleSeen505,
          observedViewports = viewportsSeen505, realAccount = realAccount)
        val pair = result.pair
        when {
          pair != null -> {
            if(result.message.startsWith("GEST RÂND 761"))cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_ROTATE_ROW_GESTURE761")
            fxButton.text = "ROTAȚIE • VERIFIC $pair"
            after(1_250L) { confirmSelection(pair, previous, true) }
          }
          result.rejectedPair != null -> {
            rejectedPairs.add(result.rejectedPair)
            fxButton.text = "ROTAȚIE • ÎNCERC ALTĂ PERECHE"
            after(500L) { select(previous) }
          }
          result.message == "RÂNDURI VALUTE NECITITE" && rowChecks > 0 ->
            after(500L) { select(previous, rowChecks - 1) }
          result.message == "RÂNDURI VALUTE NECITITE" -> {
            if(closeSelector759()) { selectorStarted707=0L;after(1000L){seekChart()} }
            else recoverNavigation(previous, result.message)
          }
          result.scrolled -> after(750L) { select(previous) }
          result.endOfList && !reversed -> {
            reversed = true
            forward = !forward
            scrollHistory.clear()
            after(0L) { select(previous) }
          }
          result.endOfList && !newPass -> {
            // A fixed pair count is not evidence that the broker list is exhausted.
            // First try all discovered rows, then make one more bounded two-way
            // exploratory pass with all prior pairs still excluded. No promise
            // of total broker inventory: inaccessible rows cannot be guessed.
            val unexplored505 = eligibleSeen505.any {
              it !in visited && it !in rejectedPairs
            }
            if (unexplored505) {
              fxButton.text = "ROTAȚIE • MAI CAUT " +
                scannedEligiblePairs.size + "/" + eligibleSeen505.size
              searchUnvisited506(previous)
            } else if (!extraSweep704) {
              extraSweep704 = true
              reversed = false
              forward = true
              scrollHistory.clear()
              fxButton.text = "ROTAȚIE • VERIFIC RESTUL LISTEI"
              after(500L) { select(previous) }
            } else {
              val accessible704 = eligibleSeen505.size
              val scanned704 = scannedEligiblePairs.size
              newPass = true
              extraSweep704 = false
              reversed = false
              forward = true
              visited.clear()
              scannedEligiblePairs.clear()
              rejectedPairs.clear()
              eligibleSeen505.clear()
              viewportsSeen505.clear()
              searchTried506.clear()
              pendingSearch506 = null
              searchChecks506 = 0
              previous?.let { visited.add(it) }
              scrollHistory.clear()
              fxButton.text = "ROTAȚIE • $scanned704/$accessible704 ACCESIBILE • TUR NOU"
              after(0L) { select(previous) }
            }
          }
          result.endOfList -> {
            // With no eligible alternative, return to the current chart if visible.
            val current = previous?.takeUnless { it in rejectedPairs }?.let {
              TouchTestService.navigateOpenFxList(
                emptySet(), false, forward, overlayBounds(), it, realAccount = realAccount).pair
            }
            if (current == null || current != previous || current in rejectedPairs)
              recoverNavigation(previous, "NICIO ALTĂ PERECHE EXACT 92%")
            else {
              // No alternate currency in this pass. Allow a new observation
              // of the current verified pair rather than bouncing into the list.
              visited.remove(current)
              after(850L) { confirmSelection(current, previous, false) }
            }
          }
          else -> recoverNavigation(previous, result.message)
        }
      }
    }
    fxButton.setOnClickListener {
      if(manualPairRapid731 || cfResearch713)return@setOnClickListener
      // 502: one-way restart, never a hidden stop. The user's requested
      // continuous scanning starts automatically with LIVE; tapping the bar
      // when already running must not turn rotation off during a drag.
      if (realAccountSafetyStop517 || TouchTestService.realFxAccountVisible()) {
        // Explicit user action only; do not make a broker account-selection gesture.
        if(mediaProjection==null || !TouchTestService.restartVerifiedDemo754()) {
          fxButton.text="REVINO QT DEMO • APOI APASĂ ROTAȚIE"
          return@setOnClickListener
        }
        fxRotation.stop("QT DEMO REVERIFICAT")
        realAccountSafetyStop517=false
        accountRecheckPending=false
        resumeAfterChooser771=false
        chartIdentityGeneration560 += 1L
        cfM5At713=0L;cfM5First713=0L;tfVerified=false;confirmedTfAt=0L
        manualTfProof786=null
        cfCore713.invalidate("DEMO REVERIFICAT • CADRE NOI")
        liveDemoAutoPending726=(!manualOnly784 && true)
      }
      if (!fxRotation.running) {
        // A deliberate scan restart exits the isolated manual diagnostic.
        manualDemoDiagnosticActive552 = false
        manualDemoTapStatus552 = null
        try { fxRotation.start() }
        catch (_: Exception) {
          fxRotation.stop("ROTAȚIE • SELECTOR NECONFIRMAT")
        }
      } else if (fxRotationNavigating) {
        fxButton.text = "ROTAȚIE ACTIVĂ • SCHIMB PERECHEA"
      } else {
        fxButton.text = "ROTAȚIE ACTIVĂ • OBSERV GRAFICUL"
      }
    }
    compactCenter.addView(fxButton, LinearLayout.LayoutParams(-1, dp(18)))
    val amountCheckRow = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      visibility = View.GONE
      setPadding(0, dp(4), 0, 0)
    }
    val amountCheck = localButton("PREGĂTEȘTE DEMO 1$", Color.rgb(71, 88, 118)).apply {
      contentDescription = "Verifică QT Demo, perechea, suma 1 USD, soldul și payout-ul fără ordin"
      setOnClickListener {
        val now = System.currentTimeMillis()
        val pair = currentPair(now)
        probeStatus.text = if (!pairReady(now) || pair == "NEIDENTIFICAT")
          "BLOCAT: PERECHEA NU ESTE IDENTIFICATĂ STABIL"
        else TouchTestService.preflightOneDollarDemoOrder(pair)
      }
    }
    amountCheckRow.addView(amountCheck, LinearLayout.LayoutParams(-1, dp(31)))
    root.addView(amountCheckRow)
    demoAmountCheckRow = amountCheckRow

    val demoOrderRow = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      visibility = View.GONE
      setPadding(0, dp(5), 0, 0)
    }
    var armedDemoSide: String? = null
    var armedDemoMarket: String? = null
    var armedDemoAt = 0L
    fun confirmDemoOrder(side: String) {
      if(pressureVirtual722){probeStatus.text="SA724 • TEST MANUAL BLOCAT • AUTO QT DEMO";return}
      if (onePairEvalEnabled || autoDemoArmed) {
        probeStatus.text = "OPREȘTE AUTO SIM/AUTO DEMO ÎNAINTE DE PROBA MANUALĂ"
        return
      }
      val now = android.os.SystemClock.elapsedRealtime()
      if (armedDemoSide == side && now - armedDemoAt in 0L..8000L) {
        val expectedMarket = armedDemoMarket
        armedDemoSide = null
        armedDemoMarket = null
        armedDemoAt = 0L
        val marketNow = currentPair(System.currentTimeMillis())
        probeStatus.text = if (expectedMarket == null ||
            !pairReady(System.currentTimeMillis()) || marketNow != expectedMarket)
          "BLOCAT: PERECHEA S-A SCHIMBAT SAU NU ESTE CONFIRMATĂ"
        else TouchTestService.pressOneDollarDemoOrderOnce(side)
      } else {
        armedDemoSide = null
        armedDemoMarket = null
        armedDemoAt = 0L
        val marketNow = currentPair(System.currentTimeMillis())
        if (!pairReady(System.currentTimeMillis()) || marketNow == "NEIDENTIFICAT") {
          probeStatus.text = "BLOCAT: PERECHEA NU ESTE STABILĂ"
          return
        }
        val inspection = TouchTestService.previewOneDollarDemoOrder(side)
        if (!inspection.startsWith("GATA ")) {
          probeStatus.text = inspection
          return
        }
        armedDemoSide = side
        armedDemoMarket = marketNow
        armedDemoAt = now
        probeStatus.text = "CONFIRMĂ " + side + " " + marketNow + " • DEMO 1 USD"
      }
    }
    val demoBuy = localButton("DEMO BUY 1$", Color.rgb(16, 89, 62)).apply {
      contentDescription = "Două apăsări deliberate pentru ordin BUY de probă de 1 dolar doar în QT Demo"
      setOnClickListener { confirmDemoOrder("BUY") }
    }
    val demoSell = localButton("DEMO SELL 1$", Color.rgb(127, 43, 66)).apply {
      contentDescription = "Două apăsări deliberate pentru ordin SELL de probă de 1 dolar doar în QT Demo"
      setOnClickListener { confirmDemoOrder("SELL") }
    }
    demoOrderRow.addView(demoBuy, LinearLayout.LayoutParams(0, dp(31), 1f).apply { marginEnd = dp(5) })
    demoOrderRow.addView(demoSell, LinearLayout.LayoutParams(0, dp(31), 1f))
    root.addView(demoOrderRow)
    demoBrokerOrderRow = demoOrderRow

    // 552: An isolated physical BUY gesture test. It DOES NOT depend on
    // SHOCK, trend, wick, M5 signal confirmations or the 20s scanner.
    // It is NEVER automatic: the user must tap twice within eight seconds.
    // Keep all broker/exact stake/payout/expiry, QT Real, and persisted
    // one-position guards. No fallback coordinates or repeated gestures.
    var demoTapArmedPair552: String? = null
    var demoTapArmedStake552: Long? = null
    var demoTapArmedAt552 = 0L
    var manualWaitPair560: String? = null
    var manualWaitToken560 = 0L
    fun clearDemoTapArm552() {
      demoTapArmedPair552 = null
      demoTapArmedStake552 = null
      demoTapArmedAt552 = 0L
    }
    val tapTestRow552 = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      visibility = View.VISIBLE
      setPadding(0, dp(2), 0, dp(1))
    }
    val tapTestButton552 = localButton("TEST BUY DEMO", Color.rgb(91, 62, 116)).apply {
      textSize = 9f
      contentDescription = "Test fizic BUY numai QT Demo, două confirmări, o singură tentativă; fără semnal de tranzacționare"
      setOnClickListener {
        val now552 = System.currentTimeMillis()
        val tick552 = android.os.SystemClock.elapsedRealtime()
        val pair552 = currentPair(now552)
        val visiblePair560 = TouchTestService.readVisibleDemoPair()
        val previousAttempt552 =
          getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE)
            .getBoolean("attempted", false) ||
          getSharedPreferences(sell404TestPrefs, Context.MODE_PRIVATE)
            .getBoolean("attempted", false)
        val rejection552 = when {
          mediaProjection == null || shuttingDown || !autoDemoSessionRequested ||
            autoDemoSessionConsumed -> "BLOCAT: SESIUNE DEMO FĂRĂ AUTORIZARE"
          realAccountSafetyStop517 || accountRecheckPending ||
            TouchTestService.realFxAccountVisible() -> "BLOCAT: QT REAL / CONT NESIGUR"
          !TouchTestService.ready() -> "BLOCAT: ACCESIBILITATE ANDROID"
          !TouchTestService.demoFxAccountInForeground() ->
            "BLOCAT: QT DEMO NU ESTE ÎN PRIM-PLAN"
          previousAttempt552 || tradePositionGate.state() != TradePositionGate.State.READY ||
            closedHistoryInspectionInProgress -> "BLOCAT: ORDIN VECHI NEVERIFICAT"
          TouchTestService.fxListVisible(false) || visiblePair560 == null ->
            "BLOCAT: AȘTEAPTĂ GRAFICUL PERECHII"
          TouchTestService.readFxChartPayout(visiblePair560,false) != 92 ->
            "BLOCAT: PAYOUT DIFERIT / NECONFIRMAT 92%"
          !TouchTestService.isPreferredFxPair517(visiblePair560) ->
            "BLOCAT: NU ESTE PERECHE VALUTARĂ CONFIRMATĂ"
          else -> null
        }
        if (rejection552 != null) {
          clearDemoTapArm552()
          text = "TEST BUY DEMO"
          manualDemoTapStatus552 = rejection552
          probeStatus.text = rejection552
          return@setOnClickListener
        }
        // Pause only after an exact live DEMO pair and 92% are verified.
        // Never submit just because OCR becomes ready: a deliberate tap remains required.
        if (!manualDemoDiagnosticActive552 || manualWaitPair560 != visiblePair560) {
          clearDemoTapArm552()
          fxRotation.stop("ROTAȚIE PAUZĂ • TEST DEMO")
          manualWaitPair560 = visiblePair560
          manualDemoDiagnosticActive552 = true
          autoDemoArmed = false
          autoDemoMarket = null
          autoDemoExpiry = 0L
        }
        val waitToken560 = ++manualWaitToken560
        mainHandler.postDelayed({
          if (manualWaitToken560 == waitToken560 && manualDemoDiagnosticActive552 &&
              overlayView === root && !shuttingDown) {
            clearDemoTapArm552()
            manualWaitPair560 = null
            manualDemoDiagnosticActive552 = false
            manualDemoTapStatus552 = null
            tapTestRow552.getChildAt(0).let { (it as? TextView)?.text = "TEST BUY DEMO" }
            // Restart invokes the original account/position checks.
            // A persisted uncertain/active order is NEVER cleared here.
            if (!fxRotation.running) fxRotation.start()
          }
        }, 20_000L)
        if (!pairReady(now552) || pair552 != visiblePair560 || pair552 == "NEIDENTIFICAT") {
          clearDemoTapArm552()
          text = "VERIFIC OCR • REAPASĂ"
          manualDemoTapStatus552 = "ROTAȚIE PAUZĂ • AȘTEPT OCR • FĂRĂ ORDIN"
          probeStatus.text = manualDemoTapStatus552
          return@setOnClickListener
        }
        val quote552 = try {
          TouchTestService.readBrokerDemoOrder476(pair552)
        } catch (_: Exception) { null }
        if (quote552 == null || quote552.second != 92) {
          clearDemoTapArm552()
          text = "TEST BUY DEMO"
          manualDemoTapStatus552 =
            TouchTestService.inspectBrokerDemoOrder488(pair552, currentOverlayBounds488())
          probeStatus.text = manualDemoTapStatus552
          return@setOnClickListener
        }
        val confirmed552 = demoTapArmedPair552 == pair552 &&
          demoTapArmedStake552 == quote552.first &&
          demoTapArmedAt552 > 0L && tick552 - demoTapArmedAt552 in 0L..8_000L
        if (!confirmed552) {
          demoTapArmedPair552 = pair552
          demoTapArmedStake552 = quote552.first
          demoTapArmedAt552 = tick552
          text = "CONFIRMĂ BUY"
          val amount552 = quote552.first.toDouble() / 100.0
          manualDemoTapStatus552 =
            "CONFIRMĂ 1 BUY QT DEMO • " + amount552 + " USD • 92%"
          probeStatus.text = manualDemoTapStatus552
          return@setOnClickListener
        }
        clearDemoTapArm552()
        text = "TEST BUY EFECTUAT"
        // Exactly the same durable one-order lock as automatic execution.
        // Preflight succeeds BEFORE persisting, but the gesture helper
        // independently rechecks the broker again immediately before tap.
        val pkg552 = TouchTestService.activeDemoExecutorPackageForReview()
        if (pkg552 == null || !tradePositionGate.beginAttempt()) {
          text = "TEST BUY DEMO"
          manualDemoTapStatus552 = "BLOCAT: BROKER / POZIȚIE NECONFIRMATĂ"
          probeStatus.text = manualDemoTapStatus552
          return@setOnClickListener
        }
        val saved552 = getSharedPreferences(
          autoShockAttemptPrefs, Context.MODE_PRIVATE
        ).edit()
          .putBoolean("attempted", true)
          .putString("expectedPair429", pair552)
          .putString("expectedPackage429", pkg552)
          .putLong("expectedStakeCents429", quote552.first)
          .putBoolean("brokerStake476", true)
          .putInt("expectedPayout429", quote552.second)
          .putString("expectedSide437", "BUY")
          .remove("expectedExpiryMs703")
          .putLong("attemptedAt429", android.os.SystemClock.elapsedRealtime())
          .putLong("attemptedWallAt454", System.currentTimeMillis())
          .commit()
        if (!saved552) {
          tradePositionGate.cancelBeforeDispatch()
          text = "TEST BUY DEMO"
          manualDemoTapStatus552 = "BLOCAT: BLOCARE ORDIN NESALVATĂ"
          probeStatus.text = manualDemoTapStatus552
          return@setOnClickListener
        }
        autoDemoSessionConsumed = true
        autoDemoArmed = false
        autoDemoMarket = null
        autoDemoExpiry = 0L
        demoDiagGestureChecks546 += 1
        val result552 = try {
          TouchTestService.pressVerifiedDemoStakeOnce429(
            "BUY", pair552, quote552.first, quote552.second
          )
        } catch (e: Exception) {
          "GEST QT DEMO NECONFIRMAT: " + e.javaClass.simpleName.take(24)
        }
        demoDiagLastGesture546 = result552.take(95)
        // PRECHECK_NO_GESTURE is the only proven no-dispatch outcome.
        // Never undo the marker or repeat when dispatch outcome is uncertain.
        if (result552.startsWith("PRECHECK_NO_GESTURE:")) {
          val undone552 = getSharedPreferences(
            autoShockAttemptPrefs, Context.MODE_PRIVATE
          ).edit().putBoolean("attempted", false).commit()
          if (undone552 && tradePositionGate.cancelBeforeDispatch()) {
            autoDemoSessionConsumed = false
          } else {
            tradePositionGate.uncertainResult()
          }
          text = "TEST BUY BLOCAT"
        } else {
          // A manual test returns from the synchronous helper just like AUTO.
          // SUBMITTING is no longer accurate; UNKNOWN still blocks new orders
          // and retains the durable attempted marker. No settlement is inferred.
          tradePositionGate.uncertainResult()
        }
        manualDemoTapStatus552 = result552.take(95)
        probeStatus.text = manualDemoTapStatus552
      }
    }
    tapTestRow552.addView(tapTestButton552,
      LinearLayout.LayoutParams(-1, dp(27)))
    root.addView(tapTestRow552)
    tapTestRow552.visibility = View.VISIBLE
    // 510: LIVE capture requests an ongoing QT Demo auto-arm session; this
    // optional control may recheck readiness but must never toggle it OFF.
    // QT Real and unresolved/duplicate orders remain blocked.
    val brokerAutoRow = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      visibility = View.VISIBLE
      setPadding(0, dp(5), 0, 0)
    }
    val brokerAutoButton = localButton("🤖 PORNEȘTE • ON", Color.rgb(88, 62, 115)).apply {
      textSize = 11f
      contentDescription = "Verifică starea armată automată pe QT Demo; numai X sau oprirea LIVE încheie sesiunea."
      setOnClickListener {
        try {
          if (autoDemoArmed) {
            // 510: a second touch is not an OFF switch. The user's LIVE
            // consent is the session boundary; no new broker gesture here.
            text = "🤖 AUTO ACTIV • QT DEMO"
            probeStatus.text = "🤖 ARMAT • AȘTEAPTĂ ȘOC NOU • NUMAI DEMO"
          } else {
            val wallNow = System.currentTimeMillis()
            val pair = currentPair(wallNow)
            val condition = when {
              mediaProjection == null || !autoDemoSessionRequested ||
                autoDemoSessionConsumed -> "BLOCAT: SESIUNE DEMO / ORDIN ANTERIOR NEVERIFICAT"
              onePairEvalEnabled -> "BLOCAT: OPREȘTE AUTO SIM"
              !TouchTestService.ready() -> TouchTestService.accessDiagnostic(this@ScalpOverlayService)
              !pairReady(wallNow) || pair == "NEIDENTIFICAT" ->
                "BLOCAT: PERECHEA NU ESTE STABILĂ"
              else -> if (CHART_ONLY_DEMO_462) {
                if (TouchTestService.readBrokerDemoOrder476(pair) != null)
                  "PREGĂTIT AUTO DEMO"
                else "BLOCAT: MIZĂ / PAYOUT / TIMP QT DEMO NECONFIRMATE"
              } else TouchTestService.preflightOneDollarDemoOrder(pair)
            }
            if (!condition.startsWith("PREGĂTIT AUTO DEMO")) {
              autoDemoArmed = false
              autoDemoMarket = null
              autoDemoExpiry = 0L
              text = "🤖 PORNEȘTE • ON"
              probeStatus.text = condition
            } else {
              autoDemoArmed = true
              autoDemoMarket = pair
              autoDemoLockedAt = lockedAt // never replay a previous BIP
              autoDemoExpiry = autoDemoSessionEndAt
              text = "🤖 AUTO ACTIV • QT DEMO"
              probeStatus.text = "ON QT DEMO • " + pair +
                " • 1 SINGUR ȘOC NOU • MIZĂ DIN BROKER • PAYOUT EXACT 92%"
            }
          }
        } catch (error: Exception) {
          autoDemoArmed = false
          autoDemoMarket = null
          autoDemoExpiry = 0L
          text = "🤖 PORNEȘTE • ON"
          // User-facing diagnostic contains only exception class, not
          // broker contents, balance, screen text or any account data.
          probeStatus.text = "BLOCAT: ANDROID (" +
            error.javaClass.simpleName.take(24) + ") • FĂRĂ ORDIN"
          android.util.Log.e("ScalpAtlasRobot", "AUTO DEMO one-tap preflight failed safely", error)
        }
      }
    }
    if (cfCollect720) {
      if(pressureVirtual722) {
        brokerAutoButton.isEnabled=true
        brokerAutoButton.text="AUTO OFF • QT DEMO"
        brokerAutoButton.contentDescription="Activează/oprește apăsările automate exclusiv QT Demo, expirare 3 minute"
        brokerAutoButton.setOnClickListener {
          if(liveDemoEnabled724 || liveDemoAutoPending726 || resumeAfterChooser771) {
            resumeAfterChooser771=false
            liveDemoAutoPending726=false
            liveDemoEnabled724=false
            liveDemoStatus724="AUTO OFF • OBSERVARE VIRTUALĂ"
          } else if(mediaProjection!=null && !shuttingDown &&
            TouchTestService.demoFxAccountInForeground() && !TouchTestService.realFxAccountVisible()) {
            liveDemoAutoPending726=false
            liveDemoEnabled724=!manualOnly784
            liveDemoStatus724="AUTO ON • AȘTEPT SEMNAL NOU • QT DEMO"
          } else liveDemoStatus724="BLOCAT: DESCHIDE QT DEMO ȘI LIVE"
          updateOverlay("AȘTEAPTĂ",cfStatus713,liveDemoStatus724)
        }
      } else if(cfResearch713) {
        brokerAutoButton.isEnabled=false
        brokerAutoButton.text="DEMO AUTO • PAUZĂ CF"
      }
      tapTestButton552.text="CF CSV"
      cfCsvButton716=tapTestButton552
      tapTestButton552.contentDescription="Salvează și partajează măsurătorile Candle Force"
      tapTestButton552.isClickable=true
      tapTestButton552.isEnabled=true
      tapTestButton552.setOnClickListener{saveCfCsv713()}
      // Consume a deliberate local touch and call performClick exactly once.
      // No broker coordinates, no click through the transparent overlay.
      tapTestButton552.setOnTouchListener { v,event ->
        when(event.actionMasked){
          MotionEvent.ACTION_DOWN->{v.isPressed=true;true}
          MotionEvent.ACTION_MOVE->{v.isPressed=event.x>=0&&event.x<v.width&&event.y>=0&&event.y<v.height;true}
          MotionEvent.ACTION_UP->{
            val inside=v.isPressed&&event.x>=0&&event.x<v.width&&event.y>=0&&event.y<v.height
            v.isPressed=false
            if(inside)v.performClick()
            true
          }
          MotionEvent.ACTION_CANCEL->{v.isPressed=false;true}
          else->true
        }
      }
      if(cfResearch713 || pressureVirtual722) {
        demoBuy.isEnabled=false; demoSell.isEnabled=false
        amountCheck.isEnabled=false
        evaluationButton.isEnabled=false
        if(!pressureVirtual722)fxButton.text="CF OBS • Alege M5"
      }
      brokerAutoRow.addView(brokerAutoButton, LinearLayout.LayoutParams(-1, dp(31)))
    } else brokerAutoRow.addView(brokerAutoButton, LinearLayout.LayoutParams(-1, dp(31)))
    root.addView(brokerAutoRow)
    autoDemoRow = brokerAutoRow
    autoDemoButton = brokerAutoButton
    // One explicit, broker-independent cross-app test. Never triggered by
    // SHOCK/SCALP signals and never uses underlying Pocket Option coordinates.
    val calcRow = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      visibility = View.GONE
      setPadding(0, dp(4), 0, 0)
    }
    val calcOne = localButton("TEST CALCULATOR · 1", Color.rgb(43, 79, 114)).apply {
      contentDescription = "Testează apăsarea cifrei 1 numai în Calculator, fără ordine"
      setOnClickListener {
        if (pendingVirtualSide != null) {
          probeStatus.text = "FINALIZEAZĂ MAI ÎNTÂI TESTUL BUY/SELL"
        } else {
          probeStatus.text = TouchTestService.clickCalculatorDigitOne()
        }
      }
    }
    calcRow.addView(calcOne, LinearLayout.LayoutParams(-1, dp(31)))
    root.addView(calcRow)
    root.addView(probeStatus)
    // 451: ALWAYS visible even when the overlay is minimized. The number is
    // a preview at 92% payout, not an executed stake and not a broker balance.
    martingaleStatusText = TextView(this).apply {
      text = if (CHART_ONLY_DEMO_462) "MIZĂ SETATĂ ÎN BROKER" else "MIZĂ 1,00 USD • MG DEMO"
      textSize = 9f
      gravity = Gravity.CENTER
      maxLines = 1
      setTextColor(Color.rgb(75, 100, 121))
      setPadding(dp(3), dp(1), dp(3), dp(1))
      contentDescription = "Martingale demo: miză calculată, niciodată ordin confirmat"
    }
    martingaleStatusText?.let { root.addView(it) }
    // 430: The manual "TEST SELL DEMO 1$" control has been removed from
    // the overlay. SHOCK DEMO remains autonomous after the user starts LIVE.
    // Legacy previous-attempt preferences are deliberately retained so an
    // ambiguous earlier broker gesture cannot be retried or bypassed.
    calculatorTestRow = calcRow
    touchProbeCommandRow = commandRow
    touchProbeRow = probeRow
    touchProbeStatus = probeStatus

    // Permanent open low-profile dock. Keep the legacy tall panel hidden.
    // Reparent only the existing manual test and status views; no listeners
    // or broker checks are changed.
    val dockFooter553 = LinearLayout(this).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
    }
    root.removeView(tapTestRow552)
    root.removeView(probeStatus)
    tapTestRow552.setPadding(0, 0, 0, 0)
    tapTestButton552.layoutParams = LinearLayout.LayoutParams(-1, dp(24))
    tapTestButton552.textSize = 9f
    // SA733: test buttons in the permanent footer; no expansion or hidden
    // menu is required. Preserve the existing overall height and CSV control.
    dockFooter553.addView(tapTestRow552, LinearLayout.LayoutParams(dp(if(pressureVirtual722)58 else 88), dp(28)))
    if(pressureVirtual722) {
      tapTestButton552.textSize=8f
      for(side733 in listOf("BUY","SELL")) {
        val color733=if(side733=="BUY")Color.rgb(16,112,71) else Color.rgb(155,43,61)
        val button733=localButton("TEST $side733",color733).apply {
          textSize=9f
          contentDescription="Test $side733 exclusiv QT Demo, o singură apăsare"
          setOnClickListener {
            audioMenu710.visibility=View.GONE
            requestDemoDiagnostic732(side733)
          }
        }
        bindDirectTouch733(button733)
        diagnosticButtons738[side733]=button733
        dockFooter553.addView(button733,LinearLayout.LayoutParams(dp(66),dp(40)).apply {marginEnd=dp(2)})
      }
    }
    dockFooter553.addView(probeStatus, LinearLayout.LayoutParams(0, dp(42), 1f))
    root.addView(dockFooter553, LinearLayout.LayoutParams(-1, dp(44)))
    // SA757: remove all permanent test buttons and diagnostics from the screen.
    dockFooter553.visibility=View.GONE
    diagnosticPanel775=dockFooter553
    val minimized = true
    fun applyCompactMode() {
      body.visibility = if (minimized || probeModeActive) View.GONE else View.VISIBLE
      trendRow.visibility = if (minimized || probeModeActive) View.GONE else View.VISIBLE
      note.visibility = if (minimized || probeModeActive) View.GONE else View.VISIBLE
      // 499: compact without losing DEMO/SHOCK diagnostics, X or the brain.
      // Remove a duplicate stake label (the stake remains visible in broker).
      root.setPadding(
        dp(if (minimized) 5 else 9),
        dp(if (minimized) 3 else 6),
        dp(if (minimized) 5 else 9),
        dp(if (minimized) 4 else 8)
      )
      martingaleStatusText?.visibility =
        if (minimized || CHART_ONLY_DEMO_462) View.GONE else View.VISIBLE
      probeStatus.maxLines = 3
      probeStatus.ellipsize = android.text.TextUtils.TruncateAt.END
      probeStatus.setPadding(dp(2), dp(1), dp(2), dp(1))
      val rotationParams499 = fxButton.layoutParams
      rotationParams499.height = dp(18)
      fxButton.layoutParams = rotationParams499
      fxButton.textSize = 9f
      fxButton.maxLines = 1
      fxButton.ellipsize = android.text.TextUtils.TruncateAt.END
      compactStatus.textSize = 10f
      // 552: one explicit, temporary diagnostic BUY control is visible.
      // Legacy SELL buttons remain hidden. It needs two deliberate taps.
      tapTestRow552.visibility = View.GONE // CSV stays in menu; on-demand test panel contains BUY/SELL and status.
      touchProbeToggle.visibility = View.GONE
      testBipControl.visibility = View.GONE
      brokerAutoRow.visibility = View.GONE // Session auto-arms after Android LIVE consent.
      probeStatus.visibility = View.VISIBLE // Permanent live status.
      probeStatus.textSize = 9f
      compactStatus.visibility = View.VISIBLE
      headerGap.visibility = View.GONE
      if (minimized) {
        // Never leave Android gesture-test buttons exposed when compact.
        probeRow.visibility = View.GONE
        commandRow.visibility = View.GONE
        evaluationRow.visibility = View.GONE
        brokerInspectionRow.visibility = View.GONE
        demoOrderRow.visibility = View.GONE
        amountCheckRow.visibility = View.GONE
        autoDemoRow?.visibility = View.GONE
        moreRow.visibility = View.GONE
        probeModeActive = false
        extraTestControlsVisible = false
        moreTests.text = "MAI MULT ▸"
        armedDemoSide = null
        armedDemoMarket = null
        armedDemoAt = 0L
        calcRow.visibility = View.GONE
        // Status remains visible in the fixed footer.
        probeStatus.visibility = View.VISIBLE
        onePairEvalEnabled = false
        onePairEvalPair = null
        evaluationButton.text = "AUTO SIM OFF"
        // Minimizing never disarms a correctly verified DEMO one-shot.
        // Expiry, user OFF, pair change, lost service or confirmed SHOCK
        // still disarm as before.
      }
      minimizeToggle.text = if (minimized) "+" else "−"
      minimizeToggle.visibility = if(cfCollect720) View.VISIBLE else View.GONE
      if(cfCollect720) {
        minimizeToggle.text="⋮"
        minimizeToggle.contentDescription="Meniu Scalp Atlas: audio, CF CSV și test BUY/SELL Demo"
      } else minimizeToggle.contentDescription = if (minimized)
        "Extinde panoul Scalp Atlas" else "Micșorează panoul Scalp Atlas"
      val window = overlayWindowParams ?: return
      window.width = horizontalOverlayWidth553()
      try { windowManager.updateViewLayout(root, window) } catch (_: Throwable) {}
      root.post { positionSavedCorner498() }
    }
    applyCompactMode()
    // SA783: replace the old visible dock with the approved dark full-width layout.
    // Existing legacy controls stay detached/hidden, while the verified executor,
    // menu, rotation, REC and Android safety checks remain the same.
    if(pressureVirtual722) {
      root.setPadding(dp(6),dp(2),dp(6),dp(2))
      root.background=rounded(Color.rgb(32,44,60),Color.rgb(64,86,111))
      root.elevation=0f
      for(i in 0 until root.childCount)root.getChildAt(i).visibility=View.GONE
      (fxButton.parent as? android.view.ViewGroup)?.removeView(fxButton)
      fxButton.background=null
      fxButton.setTextColor(Color.rgb(163,213,255))
      fxButton.textSize=11f
      fxButton.maxLines=1
      val panel=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL}
      val top=LinearLayout(this).apply {orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
      val eye=object:View(this) {
        private val ink=Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(canvas:Canvas) {
          super.onDraw(canvas)
          val w=width.toFloat();val h=height.toFloat()
          ink.color=Color.rgb(96,165,250);ink.style=Paint.Style.STROKE;ink.strokeWidth=dp(1).toFloat()
          val p=Path().apply {moveTo(w*.08f,h*.5f);quadTo(w*.5f,h*.10f,w*.92f,h*.5f);quadTo(w*.5f,h*.90f,w*.08f,h*.5f);close()}
          canvas.drawPath(p,ink);ink.style=Paint.Style.FILL
          canvas.drawCircle(w*.5f,h*.5f,minOf(w,h)*.15f,ink)
        }
      }
      top.addView(eye,LinearLayout.LayoutParams(dp(26),dp(24)))
      val name=TextView(this).apply {
        text="SCALP ATLAS";textSize=13f;gravity=Gravity.CENTER_VERTICAL
        setTextColor(Color.WHITE);setTypeface(typeface,android.graphics.Typeface.BOLD)
      }
      top.addView(name,LinearLayout.LayoutParams(0,dp(26),1f))
      val badge=TextView(this).apply {
        text="VERIFIC";textSize=10f;gravity=Gravity.CENTER
        setTextColor(Color.WHITE);setTypeface(typeface,android.graphics.Typeface.BOLD)
        background=rounded(Color.rgb(53,70,92),Color.rgb(53,70,92))
      }
      badge.contentDescription="STOP: apasă pentru reverificare exclusiv QT Demo, fără ordin"
      badge.setOnClickListener {
        if(realAccountSafetyStop517 || TouchTestService.realFxAccountVisible() ||
            !TouchTestService.demoFxAccountInForeground())requestExplicitDemoReturn794()
        else Toast.makeText(this,"QT DEMO verificat",Toast.LENGTH_SHORT).show()
      }
      bindDirectTouch733(badge)
      simpleDemoBadge783=badge
      top.addView(badge,LinearLayout.LayoutParams(dp(63),dp(22)))
      // Small utility controls retain explicit STOP and manual rearm/export,
      // without duplicating BUY/SELL TEST controls in the new panel.
      val menu=TextView(this).apply {
        text="⋮";textSize=19f;gravity=Gravity.CENTER;setTextColor(Color.WHITE)
        contentDescription="Meniu Scalp Atlas: reia AUTO, audio și CSV"
        setOnClickListener {
          audioMenu710.visibility=if(audioMenu710.visibility==View.VISIBLE)View.GONE else View.VISIBLE
          // The expanded utility menu is never an order-authorizing layout.
          simpleDockFits783=false
          root.post {positionSavedCorner498()}
        }
      }
      top.addView(menu,LinearLayout.LayoutParams(dp(25),dp(26)))
      val exit=TextView(this).apply {
        text="×";textSize=19f;gravity=Gravity.CENTER;setTextColor(Color.WHITE)
        contentDescription="Oprește LIVE și robotul"
        setOnClickListener{requestOverlayStop588()}
      }
      top.addView(exit,LinearLayout.LayoutParams(dp(25),dp(26)))
      panel.addView(top,LinearLayout.LayoutParams(-1,dp(26)))
      val info=LinearLayout(this).apply {orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
      val spec=TextView(this).apply {
        text="M5 · 92%";textSize=11f;gravity=Gravity.CENTER_VERTICAL;setTextColor(Color.WHITE)
        contentDescription="Configurație cerută: M5, payout minim 92%"
      }
      info.addView(spec,LinearLayout.LayoutParams(dp(75),dp(22)))
      info.addView(fxButton,LinearLayout.LayoutParams(0,dp(22),1f))
      val rec=TextView(this).apply {
        text="REC";textSize=10f;gravity=Gravity.CENTER;setTextColor(Color.rgb(239,68,68))
        contentDescription="Înregistrare video automată pe durata trade-ului"
      }
      val videoIcon=object:android.graphics.drawable.Drawable() {
        private val ink=Paint(Paint.ANTI_ALIAS_FLAG).apply {color=Color.rgb(239,68,68);style=Paint.Style.FILL}
        override fun draw(canvas:Canvas) {
          val r=bounds;val w=r.width().toFloat();val h=r.height().toFloat()
          canvas.drawRoundRect(r.left+w*.05f,r.top+h*.18f,r.left+w*.64f,r.top+h*.82f,w*.08f,w*.08f,ink)
          val lens=Path().apply {moveTo(r.left+w*.60f,r.top+h*.42f);lineTo(r.left+w*.98f,r.top+h*.20f);lineTo(r.left+w*.98f,r.top+h*.80f);lineTo(r.left+w*.60f,r.top+h*.58f);close()}
          canvas.drawPath(lens,ink)
        }
        override fun setAlpha(alpha:Int){ink.alpha=alpha}
        override fun setColorFilter(filter:android.graphics.ColorFilter?){ink.colorFilter=filter}
        @Suppress("DEPRECATION") override fun getOpacity():Int=PixelFormat.TRANSLUCENT
      }.apply {setBounds(0,0,dp(15),dp(15))}
      rec.setCompoundDrawables(videoIcon,null,null,null)
      rec.compoundDrawablePadding=dp(3)
      simpleRec783=rec
      info.addView(rec,LinearLayout.LayoutParams(dp(44),dp(22)))
      panel.addView(info,LinearLayout.LayoutParams(-1,dp(22)))
      val test=TextView(this).apply {
        text="TEST TRADE";textSize=12f;gravity=Gravity.CENTER
        setTypeface(typeface,android.graphics.Typeface.BOLD);setTextColor(Color.WHITE)
        background=rounded(Color.rgb(53,70,92),Color.rgb(53,70,92))
        contentDescription="Un singur ordin manual de test BUY, numai QT Demo"
        setOnClickListener {requestDemoDiagnostic732("BUY",singleTap783=true)}
      }
      bindDirectTouch733(test)
      panel.addView(test,LinearLayout.LayoutParams(-1,dp(30)))
      simplePanel783=panel;simpleHeader783=top;simpleInfo783=info;simpleTest783=test
      simpleDockFits783=false;simpleDockMode783=2
      root.addView(panel,LinearLayout.LayoutParams(-1,-2))
      // Keep options hidden by default. No legacy manual BUY/SELL rows on screen.
      audioMenu710.visibility=View.GONE
    }

    val params = WindowManager.LayoutParams(
      horizontalOverlayWidth553(),
      WindowManager.LayoutParams.WRAP_CONTENT,
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      else WindowManager.LayoutParams.TYPE_PHONE,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
      PixelFormat.TRANSLUCENT
    ).apply {
      // 577: bottom of the Android available window, above system navigation.
      gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
      x = 0
      y = dp(2)
    }

    // 577: fixed full-width dock. Keep the existing rotation click,
    // manual test, REC, bell and close listeners. No drag or corner cycling.
    var downRawY738=0f
    var downInset738=0
    var drag738=false
    val dragListener = View.OnTouchListener { hitView499, event ->
      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          downRawY738=event.rawY;downInset738=overlayWindowParams?.y ?: dp(2);drag738=false;true
        }
        MotionEvent.ACTION_MOVE -> {
          if(hitView499===header || hitView499===compactStatus || hitView499===root) {
            if(kotlin.math.abs(event.rawY-downRawY738)>dp(8))drag738=true
            if(drag738 && reviewChildren735==null) {
              val frame=Rect();root.getWindowVisibleDisplayFrame(frame)
              dockInset738=(downInset738+(downRawY738-event.rawY).toInt()).coerceIn(dp(2),maxOf(dp(2),frame.height()-root.height-dp(2)))
              positionSavedCorner498()
            }
          }
          true
        }
        MotionEvent.ACTION_UP -> {
          if (!drag738 && hitView499 === fxButton) {
            val inside = event.x >= 0f && event.x < fxButton.width &&
              event.y >= 0f && event.y < fxButton.height
            if (inside) fxButton.performClick()
          }
          positionSavedCorner498()
          true
        }
        MotionEvent.ACTION_CANCEL -> true
        else -> false
      }
    }
    if(!pressureVirtual722) {
      root.setOnTouchListener(dragListener)
      header.setOnTouchListener(dragListener)
      brainEclipse.setOnTouchListener(dragListener)
      compactStatus.setOnTouchListener(dragListener)
      probeStatus.setOnTouchListener(dragListener)
      fxButton.setOnTouchListener(dragListener)
    } else bindDirectTouch733(fxButton)
    overlayView = root
    overlayWindowParams = params
    windowManager.addView(root, params)
    // 498: restore the personally selected corner after the window is laid out.
    root.post { positionSavedCorner498();refreshSimpleDock783() }
    if(!pressureVirtual722)startNeonEdge434()
    // SA748: the account safety latch is cleared only by a deliberate user
    // action on a freshly verified Demo chart (or a new LIVE session).
    retryDemoRotationAfterLiveRestart = null
    // Automatic recovery cannot call the manual restart handler or clear hard Real.
    resetRotationAfterDemo793 = {
      // A stopped/latched selector must not retain its old confirmation or
      // scan deadline when the broker has returned to a verified Demo chart.
      // stop() touches only navigation state, not the persisted order gate.
      fxRotation.stop("QT DEMO REVERIFICAT • ROTAȚIE 60 S")
    }
    resumeVerifiedRotation772 = {
      if (!fxRotation.running && !realAccountSafetyStop517 &&
          TouchTestService.demoFxAccountInForeground() && !TouchTestService.realFxAccountVisible()) {
        cfDiagnostic717(TouchTestService.readVisibleDemoPair() ?: "NEIDENTIFICAT",
          System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_ROTATION_RESTART782")
        try { fxRotation.start() }
        catch (_: Exception) { fxRotation.stop("ROTAȚIE • VERIFICĂ ACCESIBILITATE") }
      }
    }
    // 495: The user already authorized LIVE screen capture and requested
    // continuous 30-second QT Demo pair rotation, without a second ON press.
    // Defer until the overlay is attached; seekChart retries transient focus
    // gaps without a broker gesture and never unlocks unresolved orders.
    mainHandler.postDelayed({
      if (!manualPairRapid731 && overlayView === root && !shuttingDown &&
          mediaProjection != null && !realAccountSafetyStop517 && !fxRotation.running) {
        try { fxRotation.start() }
        catch (_: Exception) { fxRotation.stop("ROTAȚIE • VERIFICĂ ACCESIBILITATE") }
      }
    }, 1_200L)
  }

  /**
   * 447: On Pocket Option HISTORY screens, the floating robot previously
   * covered the broker's upper-right "QT Demo" header (see G24 screenshots).
   * The CLOSED detail parser correctly requires that visible header for
   * account proof, so its own overlay made every legitimate receipt unreadable.
   *
   * Dock the compact indicator to the upper LEFT, clear of the account
   * header (right), history title/tabs (beneath) and order controls (bottom).
   * This is only a window layout change; NEVER use it to infer settlement
   * or permit BUY/SELL. The next independent OCR frames must see the
   * uncovered, genuine QT Demo header.
   */
  private fun dockOverlayForBrokerHistory447() {
    // 498: Preserve the user-selected corner even when the history screen
    // is displayed. All four allowed corners stay below the QT Demo header.
    // The existing independent read-only broker receipts and order gate
    // continue to fail closed if any required broker view is obstructed.
    positionSavedCorner498()
  }

  /**
   * Keep the phone display on only while the user-authorized foreground
   * MediaProjection LIVE session is running. The 30-minute journal may end,
   * but the live 24-48h monitoring request should not turn off the screen.
   * This does NOT bypass Android capture consent, battery/thermal restrictions
   * or a manual power-button lock. Service shutdown clears the flag.
   */
  private fun setKeepScreenForTest(enabled: Boolean) {
    if (keepScreenForTest == enabled) return
    keepScreenForTest = enabled
    mainHandler.post {
      val params = overlayWindowParams ?: return@post
      val root = overlayView ?: return@post
      val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
      val newFlags = if (keepScreenForTest) params.flags or flag
        else params.flags and flag.inv()
      if (params.flags == newFlags) return@post
      params.flags = newFlags
      try {
        windowManager.updateViewLayout(root, params)
      } catch (_: Throwable) {
        // Device/OEM can ignore keep-awake; the LIVE journal will record gaps.
      }
    }
  }

  private fun createAnalyzer() {
    mainHandler.post {
      if (shuttingDown) return@post
      analyzerLoadingAt504 = System.currentTimeMillis()
      val web = WebView(this).apply {
        settings.javaScriptEnabled = true
        settings.loadsImagesAutomatically = true
        settings.allowFileAccess = true
        settings.allowContentAccess = true
        settings.domStorageEnabled = false
        setBackgroundColor(Color.TRANSPARENT)
        alpha = 0.01f
        addJavascriptInterface(AnalyzerBridge(), "AndroidBridge")
        webViewClient = object : WebViewClient() {
          override fun onPageFinished(view: WebView?, url: String?) {
            // READY may have arrived before onPageFinished. Do not overwrite it.
            if (analyzerReady) {
              updateOverlay(
                "AȘTEAPTĂ",
                "LIVE • motor ACTIV",
                "Cadre " + frameCount + " • Rez " + resultCount + " • Erori " + errorCount
              )
            } else {
              updateOverlay("AȘTEAPTĂ", "LIVE • HTML încărcat", "Verific motorul...")
              view?.evaluateJavascript(
                "window.ScalpAtlasPing && window.ScalpAtlasPing();",
                null
              )
            }
          }
        }
      }

      // Android WebView executes canvas/image work reliably when it is attached to
      // a window. We keep a 1x1 almost-transparent analyzer inside the overlay.
      (overlayView as? LinearLayout)?.addView(
        web,
        LinearLayout.LayoutParams(1, 1)
      )
      analyzerWebView = web
      web.loadUrl("file:///android_asset/analysis_engine.html")
    }
  }

  private inner class AnalyzerBridge {
    @JavascriptInterface
    fun postMessage(message: String) {
      if (shuttingDown) return
      try {
        val payload = JSONObject(message)
        when (payload.optString("type")) {
          "READY" -> {
            analyzerReady = true
            analyzerLoadingAt504 = System.currentTimeMillis()
            analysisBusy = false
            updateOverlay("AȘTEAPTĂ", "LIVE • motor ACTIV", "Cadre " + frameCount + " • Rez " + resultCount + " • Erori " + errorCount)
          }
          "OBS600" -> {
            val id=payload.optLong("frameId",-1L)
            if(id!=activeFrameId)return
            mainHandler.post {
              if(shuttingDown||id!=activeFrameId)return@post
              try {
                val now=System.currentTimeMillis()
                if(frameMarketEpoch==marketEpoch && frameMarket==currentPair(now) &&
                    now-lastFrameAt in 0L..2500L && !fxRotationNavigating) {
                  lastAnalysisResultAt=now
                  resultCount+=1
                  showScarita600(payload.optJSONObject("evidence"),now,observerOnlyReason611)
                  updateChannelMarker555(JSONObject().put("frameId",id).put("channelObservation",JSONObject().put("scaritaV1",payload.optJSONObject("evidence"))),now)
                }
              } finally {
                if(activeFrameId==id){activeFrameId=-1L;analysisBusy=false}
              }
            }
          }
          "RESULT" -> {
            val result = payload.optJSONObject("result") ?: return
            val resultFrameId = result.optLong("frameId", -1L)
            if (resultFrameId != activeFrameId) return
            mainHandler.post {
              if (shuttingDown || resultFrameId != activeFrameId) return@post
              try {
                resultCount += 1
                lastAnalysisResultAt = System.currentTimeMillis()
                handleResult(result)
              } finally {
                // Keep this frame current until the confirmed-signal entry
                // check has run. A new capture must not invalidate it in the queue.
                if (activeFrameId == resultFrameId) {
                  activeFrameId = -1L
                  analysisBusy = false
                }
              }
            }
          }
          "ERROR" -> {
            val failedId = payload.optLong("frameId", -1L)
            if (failedId != activeFrameId) return
            analysisBusy = false
            activeFrameId = -1L
            errorCount += 1
            updateOverlay(
              "AȘTEAPTĂ",
              "LIVE • cadru respins",
              payload.optString("message", "Analiză indisponibilă") +
                " • Cadre " + frameCount + " • Rez " + resultCount + " • Erori " + errorCount
            )
          }
        }
      } catch (_: Throwable) {
        analysisBusy = false
      }
    }
  }

  /**
   * Broker-neutral basic visual check; analysis engine makes signal decision.
   * Android 14 MediaProjection can capture a selected app window.
   */
  private fun isUsableChartImage(bitmap: Bitmap): Boolean {
    val w = bitmap.width
    val h = bitmap.height
    if (w < 150 || h < 90) return false
    val colors = HashSet<Int>()
    val strideX = max(3, w / 32)
    val strideY = max(3, h / 24)
    for (y in 0 until h step strideY) {
      for (x in 0 until w step strideX) {
        val pixel = bitmap.getPixel(x, y)
        val key = ((Color.red(pixel) / 24) shl 16) or
          ((Color.green(pixel) / 24) shl 8) or (Color.blue(pixel) / 24)
        colors.add(key)
        if (colors.size >= 9) return true
      }
    }
    return false
  }

  /**
   * Track genuine small price/candle changes in the live broker's chart.
   *
   * Older 24x14 sampling skipped thin OTC candle bodies/wicks, incorrectly
   * labelling a working MediaProjection stream as "GRAFIC STATIC".
   * Use a dense sample on the plot's latest-candle side; our own overlay has
   * already been masked from the bitmap at this point.
   *
   * The window is 35s, not 12s: a quiet candle may barely change between
   * samples. If it genuinely stays unchanged, reject trade alerts.
   * These pixels verify chart activity, NOT trade direction or accuracy.
   */
  private fun hasFreshChartMotion(bitmap: Bitmap, now: Long): Boolean {
    val columns = 88
    val rows = 72
    val sampled = IntArray(columns * rows)
    var k = 0
    for (row in 0 until rows) {
      val yFraction = 0.025f + 0.88f * (row + 0.5f) / rows
      val y = (bitmap.height * yFraction).toInt().coerceIn(0, bitmap.height - 1)
      for (col in 0 until columns) {
        val xFraction = 0.31f + 0.62f * (col + 0.5f) / columns
        val x = (bitmap.width * xFraction).toInt().coerceIn(0, bitmap.width - 1)
        sampled[k++] = bitmap.getPixel(x, y)
      }
    }

    val previous = previousVisualSample
    previousVisualSample = sampled
    if (previous == null || previous.size != sampled.size) {
      lastVisualChangeAt = now
      return true
    }

    var changed = 0
    for (i in sampled.indices) {
      val current = sampled[i]
      val old = previous[i]
      if (kotlin.math.abs(Color.red(current) - Color.red(old)) > 8 ||
          kotlin.math.abs(Color.green(current) - Color.green(old)) > 8 ||
          kotlin.math.abs(Color.blue(current) - Color.blue(old)) > 8) {
        changed++
        if (changed >= 2) break
      }
    }
    if (changed >= 2) lastVisualChangeAt = now
    return now - lastVisualChangeAt <= 35_000L
  }

  /**
   * ML Kit reads the broker's visible timeframe caption in a full-size frame.
   * Only recognises a leading, standalone M5/M10/M15 or 5m/10m/15m:
   * avoids '00:05:00' (expiry) and 'TF M10' inside our own floating window.
   * Two consistent reads are required; uncertain OCR means NO SIGNAL.
   */
  /**
   * Two consistent on-screen OCR reads are mandatory even for cropped OCR.
   * An isolated "M5" observation is never enough to unlock analysis or BIP.
   */
  private fun recordVisibleTimeframe(found: String, at: Long, source: String) {
    // 433: No timeframe is identifiable on a broker history screen.
    if (historyPageVisible433) return
    if (pressureVirtual722 && cfCollect720) {
      // Fixed M5 strategy: a genuine other TF immediately invalidates M5.
      // Do not feed the legacy AUTO TF changer, which cleared fresh CF proof.
      if(at<=tfConflictAt772) return
      if(found!="M5") {
        rejectM5Evidence772(at)
        return
      }
      cfTimeframe713(found,at)
      if(cfM5At713>0L) {
        selectedTimeframe="M5"
        tfVerified=true
        confirmedTfAt=cfM5At713
        manualTfConflict=false
        lastTfOcrSource=source+" M5"
        tfControl?.text="TF AUTO M5 ▸"
      }
      return
    }
    if (found != "M5" && found != "M10" && found != "M15") return
    if(cfCollect720) {
      cfTimeframe713(found,at)
      // Conflicting sensors latch the gate. Only two new separated M5
      // readings on the current identity can release that latch.
      if(pressureVirtual722 && found=="M5" && cfM5At713>0L)
        manualTfConflict=false
    }
    lastTfOcrSource = source + " " + found
    if (!tfAutomatic) {
      if (found == selectedTimeframe) {
        manualTfConflict = false
        manualTfMismatchCount = 0
        manualTfMismatchAt = 0L
      } else {
        if (at - manualTfMismatchAt > 9_000L) manualTfMismatchCount = 0
        manualTfMismatchCount += 1
        manualTfMismatchAt = at
        if (manualTfMismatchCount >= 2 && !manualTfConflict) {
          manualTfConflict = true
          clearOnInstrumentChange()
          updateOverlay("AȘTEAPTĂ", "TF diferit pe Pocket Option",
            "Selectat " + selectedTimeframe + " • detectat " + found + " • bip blocat")
        }
      }
      return
    }
    if(pressureVirtual722 && pendingTf==found && at-pendingTfAt<400L)return
    if (pendingTf != found || at - pendingTfAt > 9000L) {
      pendingTf = found
      pendingTfCount = 1
      pendingTfAt = at
      if (tfVerified && found != selectedTimeframe) {
        tfVerified = false
        clearOnInstrumentChange()
        marketStableAt = at
        updateOverlay("AȘTEAPTĂ", "AUTO • verific " + found,
          "Schimbare interval detectată • aștept confirmarea")
      }
    } else {
      pendingTfCount += 1
      pendingTfAt = at
      if (pendingTfCount >= 2 && tfAutomatic) {
        val changed = selectedTimeframe != found
        val recovered = !tfVerified
        selectedTimeframe = found
        tfVerified = true
        confirmedTfAt = at
        tfControl?.text = "TF AUTO " + found + " ▸"
        if (changed) {
          clearOnInstrumentChange()
          marketStableAt = at
          updateOverlay("AȘTEAPTĂ", "AUTO • " + found + " confirmat",
            "Schimbare reală de interval • reiau stabilizarea")
        } else if (recovered) {
          updateOverlay("AȘTEAPTĂ", "AUTO • " + found + " reconfirmat",
            "Păstrez stabilizarea perechii")
        }
      }
    }
  }

  /**
   * Targeted, enlarged OCR fallback for the small M5/M10/M15 caption at the
   * right edge of the broker chart. Only called when full-frame OCR missed TF.
   * No screenshot is stored, and a single read cannot enable a signal.
   */
  private fun scheduleRightAxisTfOcr(frame: Bitmap, now: Long,
      nativeW768:Int=frame.width,nativeH768:Int=frame.height) {
    if (tfCropBusy || now - lastTfCropAttemptAt < 2_700L) return
    val cropPair758=if(pressureVirtual722) TouchTestService.readVisibleDemoPair() else null
    if(pressureVirtual722 && (cropPair758==null || !TouchTestService.demoFxAccountInForeground() ||
        TouchTestService.realFxAccountVisible() || TouchTestService.fxListVisible(false)))return
    if (frame.width < 240 || frame.height < 450) return
    lastTfCropAttemptAt = now
    val identityGeneration612 = chartIdentityGeneration560
    val left = (frame.width * 0.55f).toInt()
    val right = (frame.width * 0.98f).toInt()
    val top = (frame.height * 0.17f).toInt()
    val bottom = (frame.height * 0.72f).toInt()
    if (right <= left + 20 || bottom <= top + 30) return
    val cropScreen768=Rect(left*nativeW768/frame.width,top*nativeH768/frame.height,
      right*nativeW768/frame.width,bottom*nativeH768/frame.height)
    val masked770=Rect(cropScreen768)
    val maskOverlay770=pressureVirtual722 && Rect.intersects(cropScreen768,currentOverlayBounds488()) &&
      masked770.intersect(currentOverlayBounds488())
    val enlarged = try {
      val area = Bitmap.createBitmap(frame, left, top, right - left, bottom - top)
      val scale768=if(pressureVirtual722)3 else 2
      val copy = Bitmap.createScaledBitmap(area, area.width * scale768, area.height * scale768, true)
      if (copy !== area) area.recycle()
      if(maskOverlay770) {
        val editable=copy.copy(Bitmap.Config.ARGB_8888,true)
        copy.recycle()
        val sx=editable.width.toFloat()/cropScreen768.width()
        val sy=editable.height.toFloat()/cropScreen768.height()
        Canvas(editable).drawRect((masked770.left-cropScreen768.left)*sx,
          (masked770.top-cropScreen768.top)*sy,(masked770.right-cropScreen768.left)*sx,
          (masked770.bottom-cropScreen768.top)*sy,Paint().apply { color=Color.BLACK })
        editable
      } else copy
    } catch (_: Throwable) {
      return
    }
    tfCropBusy = true
    tfCropOcrRecognizer.process(InputImage.fromBitmap(enlarged, 0))
      .addOnSuccessListener { result ->
        if (historyPageVisible433 || fxRotationNavigating ||
            identityGeneration612 != chartIdentityGeneration560 ||
            System.currentTimeMillis() - now !in 0L..6000L ||
            (pressureVirtual722 && (!TouchTestService.demoFxAccountInForeground() ||
              TouchTestService.realFxAccountVisible() || TouchTestService.fxListVisible(false) ||
              TouchTestService.readVisibleDemoPair()!=cropPair758))) return@addOnSuccessListener
        // The crop excludes the expiry controls, app header, and broker orders.
        // Require a line beginning with the exact broker TF caption.
        val pattern = Regex("""(?i)^\s*(?:M\s*(1|2|3|4|5|10|15|30|60)|(5|10|15)\s*M)(?:\s*[,·]?\s*\d{1,2}:\d{2})?\s*$""")
        val lines768=result.textBlocks.flatMap { it.lines }
        val tokens768=lines768.map { it.text } +
          (if(pressureVirtual722)lines768.flatMap { line -> line.elements.map { it.text } } else emptyList())
        val observations = tokens768.mapNotNull { token ->
          pattern.matchEntire(token.trim())?.groupValues?.let { "M"+it[1].ifEmpty { it[2] } }
        }.distinct()
        if(pressureVirtual722 && cropPair758!=null) {
          val semantic=TouchTestService.readVisibleDemoTimeframe752(cropPair758)
          val evidence=(observations+listOfNotNull(semantic)).distinct()
          // SA788: feed the independent enlarged-axis OCR to the manual M5 proof too.
          if(directChartProof790 && !accountRecheckPending && !rotationConfirmPending774 &&
             System.currentTimeMillis()-now in 0L..3000L)
            recordManualTf787(cropPair758,identityGeneration612,now,
              if(evidence.size>1) "CONFLICT" else evidence.singleOrNull())
          if(evidence.size>1){
            rejectM5Evidence772(now)
            cfDiagnostic717(cropPair758,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"M5_SENSOR_CONFLICT752")
          } else if(evidence.size==1)recordVisibleTimeframe(evidence[0],now,"AXĂ")
        } else if (observations.size == 1) {
          recordVisibleTimeframe(observations[0], now, "AXĂ")
        }
      }
      .addOnCompleteListener {
        enlarged.recycle()
        tfCropBusy = false
      }
  }

  /**
   * A broker pair is accepted only from its actual visible instrument selector.
   * Full-frame OCR and enlarged header OCR share this SAME two-sample gate.
   * Never reuse the previous selected pair after a switch, and never assume OTC.
   */
  private fun recordVisiblePair(foundPair: String, observedAt: Long) {
    // SA634: the live broker selector, not OCR text or a requested pair,
    // determines the current identity. Require two time-separated reads.
    if (historyPageVisible433 || fxRotationNavigating ||
        !TouchTestService.demoFxAccountInForeground() ||
        TouchTestService.realFxAccountVisible() || TouchTestService.fxListVisible(false) ||
        TouchTestService.readVisibleDemoPair() != foundPair) return
    if (marketVerified && latestMarket != foundPair) {
      marketVerified = false
      latestMarket = "NEIDENTIFICAT"
      latestMarketAt = 0L
      marketStableAt = 0L
      pendingMarket = null
      pendingMarketCount = 0
      pendingMarketAt = 0L
      pendingMarketSince = 0L
      autoDemoArmed = false
      autoDemoMarket = null
      chartIdentityGeneration560 += 1L
      clearOnInstrumentChange()
    }
    if (marketVerified && latestMarket == foundPair) {
      latestMarketAt = observedAt
      marketLabelAmbiguous = false
      return
    }
    if (pendingMarket != foundPair || observedAt - pendingMarketAt !in 0L..9_000L) {
      pendingMarket = foundPair
      pendingMarketCount = 1
      pendingMarketSince = observedAt
      pendingMarketAt = observedAt
    } else if (observedAt - pendingMarketAt >= 400L) {
      pendingMarketCount += 1
      pendingMarketAt = observedAt
    }
    if (pendingMarketCount >= MARKET_OCR_CONFIRMATIONS) {
      latestMarket = foundPair
      marketVerified = true
      marketStableAt = observedAt
      latestMarketAt = observedAt
      clearOnInstrumentChange()
      updateOverlay("AȘTEAPTĂ", "Pereche " + foundPair + " confirmată",
        "Selector broker confirmat • stabilizare")
    }
  }

  /**
   * 403: A separate 3x crop makes small three-letter OTC symbols legible on
   * Motorola G24 when full-screen ML Kit OCR misses "AED/CNY OTC".
   * This scans only the upper-left broker selector, never chart or trade UI.
   * It cannot click or arm anything by itself: recordVisiblePair still
   * requires two consistent independent screenshot observations.
   */
  // Optical header evidence is NAVIGATION ONLY. Orders still require the
  // separately verified accessibility pair in cfIdentityReason725/sendLiveDemo724.
  private data class VisualFxProof764(val pair:String,val bounds:Rect,val width:Int,val height:Int,
      val generation:Long,val firstTick:Long,val lastTick:Long,val reads:Int)
  @Volatile private var visualFxProof764:VisualFxProof764?=null
  private fun rememberVisualFx764(lines:List<Pair<String,Rect>>,w:Int,h:Int,generation:Long,captureTick:Long) {
    val tick=android.os.SystemClock.elapsedRealtime()
    if(!pressureVirtual722 || historyPageVisible433 || (fxRotationNavigating && !rotationConfirmPending774) ||
        generation!=chartIdentityGeneration560 || tick-captureTick !in 0L..2200L ||
        !TouchTestService.demoFxAccountInForeground() || TouchTestService.realFxAccountVisible() ||
        TouchTestService.fxListVisible(false))return
    val pairPattern=Regex("""(?i)^\s*([A-Z]{3})\s*/\s*([A-Z]{3})\s*(?:\(?\s*(O\s*T\s*C)\s*\)?)?\s*[⌄▾▼]?\s*$""")
    val otcPattern=Regex("""(?i)^\s*\(?\s*O\s*T\s*C\s*\)?\s*[⌄▾▼]?\s*$""")
    fun chip(r:Rect)=r.left>=w*.03f && r.right<=w*.48f &&
      r.top>=h*.105f && r.bottom<=h*.23f && r.height()<=h*.075f &&
      !Rect.intersects(r,currentOverlayBounds488())
    val row=lines.filter { (_,r) -> chip(r) }
    val matches=row.mapNotNull { (label,r) ->
      val cleaned=label.trim().replace(Regex("""^[^A-Za-z0-9]+|[^A-Za-z0-9]+$"""),"")
      val m=pairPattern.matchEntire(cleaned)?:return@mapNotNull null
      val nearby=row.filter { (t,z) -> otcPattern.matches(t) &&
        kotlin.math.abs(z.centerY()-r.centerY())<=maxOf(r.height(),z.height(),(h*.015f).toInt()) &&
        z.left>=r.right-w*.015f && z.left<=r.right+w*.075f }
      val suffix=m.groupValues[3].isNotEmpty() || nearby.size==1
      val pair=m.groupValues[1].uppercase(java.util.Locale.ROOT)+"/"+
        m.groupValues[2].uppercase(java.util.Locale.ROOT)+(if(suffix)" OTC" else "")
      if(!TouchTestService.isPreferredFxPair517(pair))return@mapNotNull null
      val box=Rect(r);if(m.groupValues[3].isEmpty()&&nearby.size==1)box.union(nearby.single().second)
      if(!chip(box)||box.width()<w*.05f||box.centerX() !in (w*.10f).toInt()..(w*.39f).toInt() ||
          box.centerY() !in (h*.12f).toInt()..(h*.20f).toInt())return@mapNotNull null
      pair to box
    }.distinct()
    // ML Kit may return the same chip as a line and as an element. Merge
    // only overlapping evidence for the same base, preferring explicit OTC.
    if(matches.isEmpty())return
    val bases=matches.map { it.first.removeSuffix(" OTC") }.distinct()
    if(bases.size!=1){visualFxProof764=null;return}
    val proved=matches.filter { it.first.endsWith(" OTC") }.ifEmpty { matches }
    val distinctPair=proved.map { it.first }.distinct().singleOrNull()?:run{visualFxProof764=null;return}
    val (pair,box)=proved.filter { it.first==distinctPair }.minByOrNull {
      it.second.width().toLong()*it.second.height()
    }?:return
    if(matches.any { !Rect.intersects(it.second,box) }){visualFxProof764=null;return}
    val actual=TouchTestService.readVisibleDemoPair()
    if(actual!=null&&actual!=pair){visualFxProof764=null;return}
    val previous=visualFxProof764
    if(previous!=null&&captureTick<=previous.lastTick)return // one read per captured frame
    val same=previous!=null&&previous.pair==pair&&previous.generation==generation&&
      previous.width==w&&previous.height==h&&captureTick-previous.lastTick in 500L..6500L&&
      kotlin.math.abs(previous.bounds.centerX()-box.centerX())<=w*.012f&&
      kotlin.math.abs(previous.bounds.centerY()-box.centerY())<=h*.012f
    visualFxProof764=VisualFxProof764(pair,box,w,h,generation,
      if(same)previous!!.lastTick else captureTick,captureTick,if(same)2 else 1)
  }

  private fun freshVisualFx764():VisualFxProof764? {
    val proof=visualFxProof764?:return null
    return proof.takeIf { it.reads==2 && it.generation==chartIdentityGeneration560 &&
      android.os.SystemClock.elapsedRealtime()-it.lastTick in 0L..2200L }
  }

  private data class VisualPayout766(val pair:String,val generation:Long,val epoch:Long,
      val percent:Int,val tick:Long,val reads:Int)
  @Volatile private var visualPayout766:VisualPayout766?=null
  private fun rememberVisualPayout766(labels:List<Pair<String,Rect>>,w:Int,h:Int,generation:Long,captureTick:Long,pair:String?) {
    val now=android.os.SystemClock.elapsedRealtime()
    if(pair==null || !pressureVirtual722 || historyPageVisible433 || fxRotationNavigating ||
       generation!=chartIdentityGeneration560 || now-captureTick !in 0L..2200L ||
       TouchTestService.readVisibleDemoPair()!=pair || !TouchTestService.demoFxAccountInForeground() ||
       TouchTestService.realFxAccountVisible() || TouchTestService.fxListVisible(false))return
    val currentPanel=currentOverlayBounds488()
    val zone=labels.filter{(_,r)->r.centerY() in (h*.73f).toInt()..(h*.94f).toInt() &&
      r.height()<=h*.07f && !Rect.intersects(r,currentPanel)}
    val pct=Regex("""^\+?\s*(\d{1,3})\s*%$""")
    fun read(left:Boolean):Int? {
      val side=zone.filter{(_,r)-> if(left)r.centerX()<w*.49f else r.centerX()>w*.51f}
      val action=Regex(if(left)"""(?i)^(BUY|CUMP[ĂA]RA[ȚT]I|CUMP[ĂA]R[ĂA])$""" else """(?i)^(SELL|VINDE[ȚT]I|VINDE)$""")
      val anchors=side.filter{(text,_) ->action.matches(text.trim())}.map{it.second}
      if(anchors.isEmpty())return null
      return side.mapNotNull{(text,r)->
        val n=pct.matchEntire(text.trim())?.groupValues?.get(1)?.toIntOrNull()?:return@mapNotNull null
        n.takeIf{it in 0..100 && anchors.any{a-> kotlin.math.abs(a.centerY()-r.centerY())<=h*.055f}}
      }.distinct().singleOrNull()
    }
    val a=read(true);val b=read(false)
    if(a==null || a!=b){visualPayout766=null;return}
    val previous=visualPayout766
    if(previous!=null && captureTick<=previous.tick)return
    val same=previous!=null && previous.pair==pair && previous.generation==generation &&
      previous.epoch==marketEpoch && previous.percent==a && captureTick-previous.tick in 500L..6500L
    visualPayout766=VisualPayout766(pair,generation,marketEpoch,a,captureTick,if(same)2 else 1)
  }
  private fun freshVisualPayout766(pair:String):Int? =
    visualPayout766?.takeIf{it.pair==pair && it.generation==chartIdentityGeneration560 &&
      it.epoch==marketEpoch && it.reads>=2 &&
      android.os.SystemClock.elapsedRealtime()-it.tick in 0L..6500L}?.percent
  // Visual data may only veto a stale eligible Accessibility reading or
  // allow a scan-only exit on low payout; NEVER authorize an order.
  private fun rotationPayout766(pair:String,native:Int?):Int? {
    val visual=freshVisualPayout766(pair)
    return if(visual!=null && visual<92) minOf(native?:visual,visual) else native
  }
  private fun visualPayoutVeto766(pair:String):Boolean {
    return freshVisualPayout766(pair)?.let{it<92}==true
  }

  private fun schedulePairHeaderOcr(frame: Bitmap, now: Long, nativeW764:Int=frame.width,
      nativeH764:Int=frame.height,captureTick764:Long=android.os.SystemClock.elapsedRealtime()) {
    if (pairCropBusy || now - lastPairCropAttemptAt < OCR_INTERVAL_MS) return
    if (frame.width < 240 || frame.height < 450) return
    lastPairCropAttemptAt = now
    val identityGeneration560 = chartIdentityGeneration560
    val left = (frame.width * 0.035f).toInt()
    val right = (frame.width * 0.57f).toInt()
    val top = (frame.height * 0.125f).toInt()
    val bottom = (frame.height * 0.27f).toInt()
    if (right <= left + 80 || bottom <= top + 35) return
    val enlarged = try {
      val region = Bitmap.createBitmap(frame, left, top, right - left, bottom - top)
      val scaled = Bitmap.createScaledBitmap(
        region, region.width * 3, region.height * 3, true
      )
      if (scaled !== region) region.recycle()
      scaled
    } catch (_: Throwable) { return }
    pairCropBusy = true
    pairCropOcrRecognizer.process(InputImage.fromBitmap(enlarged, 0))
      .addOnSuccessListener { textResult ->
        if (historyPageVisible433 || (fxRotationNavigating && !rotationConfirmPending774) ||
            identityGeneration560 != chartIdentityGeneration560) return@addOnSuccessListener
        val nativeBounds764=textResult.textBlocks.flatMap { it.lines }.flatMap { line ->
          listOf(line.text to line.boundingBox)+line.elements.map{it.text to it.boundingBox}
        }.mapNotNull { (label,bounds) ->
          val r=bounds?:return@mapNotNull null
          label to Rect((left+r.left/3)*nativeW764/frame.width,(top+r.top/3)*nativeH764/frame.height,
            (left+r.right/3)*nativeW764/frame.width,(top+r.bottom/3)*nativeH764/frame.height)
        }
        rememberVisualFx764(nativeBounds764,nativeW764,nativeH764,identityGeneration560,captureTick764)
        if(rotationConfirmPending774)return@addOnSuccessListener
        val labels = textResult.textBlocks.flatMap { it.lines }
          .sortedWith(compareBy({ it.boundingBox?.centerY() ?: 0 },
                              { it.boundingBox?.left ?: 0 }))
          .joinToString(" ") { it.text }
        val pattern = Regex("""(?i)\b([A-Z]{3})\s*/\s*([A-Z]{3})\b""")
        val otcPattern = Regex("""(?i)(?<![A-Z0-9])O\s*T\s*C(?![A-Z0-9])""")
        val instruments = pattern.findAll(labels).map { match ->
          val base = match.groupValues[1].uppercase() + "/" +
            match.groupValues[2].uppercase()
          val after = labels.substring(match.range.last + 1).take(22)
          if (otcPattern.containsMatchIn(after)) "$base OTC" else base
        }.distinct().toList()
        val accessibilityPair = TouchTestService.readVisibleDemoPair()
        if (instruments.size == 1) {
          val cropPair548 = instruments[0]
          val verifiedPair548 = when {
            accessibilityPair == cropPair548 -> cropPair548
            accessibilityPair?.endsWith(" OTC") == true &&
              cropPair548 == accessibilityPair.removeSuffix(" OTC") ->
              accessibilityPair // explicit, same-base OTC evidence
            accessibilityPair == null -> cropPair548
            else -> null // conflict: still no signal or broker order
          }
          if (verifiedPair548 != null)
            recordVisiblePair(verifiedPair548, System.currentTimeMillis())
        }
      }
      .addOnCompleteListener {
        enlarged.recycle()
        pairCropBusy = false
      }
  }

  /**
   * 414: The selected Open tab in Pocket Option's dark theme has a blue
   * filled background; Inchis is blue instead when CLOSED is selected.
   * Sample multiple clean interior pixels, not OCR label text, to avoid
   * confusing "Deschis" (visible tab label) with "Deschis" (selected tab).
   * If the theme/layout differs or contrast is ambiguous, fail closed.
   */
  private fun selectedOpenTabVerifiedOnScreen(frame: Bitmap): Boolean {
    if (frame.width < 300 || frame.height < 600) return false
    fun medianLuminance(xs: FloatArray): Double {
      val values = ArrayList<Double>()
      val ys = floatArrayOf(0.183f, 0.198f, 0.207f)
      for (xRatio in xs) for (yRatio in ys) {
        val px = (frame.width * xRatio).toInt().coerceIn(0, frame.width - 1)
        val py = (frame.height * yRatio).toInt().coerceIn(0, frame.height - 1)
        val c = frame.getPixel(px, py)
        values.add(0.2126 * Color.red(c) +
          0.7152 * Color.green(c) + 0.0722 * Color.blue(c))
      }
      values.sort()
      return values[values.size / 2]
    }
    return try {
      val openFill = medianLuminance(floatArrayOf(0.10f, 0.14f, 0.38f, 0.42f))
      val closedFill = medianLuminance(floatArrayOf(0.58f, 0.62f, 0.87f, 0.91f))
      openFill > 43.0 && openFill - closedFill >= 16.0
    } catch (_: Throwable) { false }
  }

  /**
   * 425: Only read the visibly selected CLOSED history tab, never infer
   * selection from the mere existence of the Închis label.
   */
  private fun selectedClosedTabVerifiedOnScreen(frame: Bitmap): Boolean {
    if (frame.width < 300 || frame.height < 600) return false
    fun median(xs: FloatArray): Double {
      val values = ArrayList<Double>()
      for (x in xs) for (y in floatArrayOf(.183f, .198f, .207f)) {
        val pixel = frame.getPixel(
          (frame.width * x).toInt().coerceIn(0, frame.width - 1),
          (frame.height * y).toInt().coerceIn(0, frame.height - 1)
        )
        values.add(.2126 * Color.red(pixel) +
          .7152 * Color.green(pixel) + .0722 * Color.blue(pixel))
      }
      values.sort()
      return values[values.size / 2]
    }
    return try {
      val openFill = median(floatArrayOf(.10f, .14f, .38f, .42f))
      val closedFill = median(floatArrayOf(.58f, .62f, .87f, .91f))
      closedFill > 43.0 && closedFill - openFill >= 16.0
    } catch (_: Throwable) { false }
  }

  /**
   * 437: CLOSED broker detail OCR, not the ordinary list of past trades.
   * The app never guesses LOSS from a balance, elapsed candle or zero
   * open count. In-memory proof expires quickly and cannot outlive LIVE.
   */
  private fun exactMoneyCents437(source: String): Long? {
    val clean = source.trim().replace(Regex("""(?i)\s|USD|\$"""), "")
      .replace(',', '.')
    val m = Regex("""^([+-]?)([0-9]{1,5})(?:\.([0-9]{1,2}))?$""")
      .matchEntire(clean) ?: return null
    val frac = m.groupValues[3].padEnd(2, '0')
    val cents = (m.groupValues[2].toLongOrNull() ?: return null) * 100L +
      (frac.toLongOrNull() ?: return null)
    return if (m.groupValues[1] == "-") -cents else cents
  }

  private fun recordClosedDetailOcr437(
    result: com.google.mlkit.vision.text.Text,
    frame: Bitmap,
    observedAt: Long
  ) {
    val packageId = TouchTestService.activeDemoExecutorPackageForReview()
      ?: return
    // Real must NEVER become a fallback when the account cannot be read.
    if (packageId != verifiedDemoAccountPackage ||
        verifiedDemoAccountAt <= 0L ||
        android.os.SystemClock.elapsedRealtime() - verifiedDemoAccountAt !in 0L..90_000L)
      return
    // 440: The broker's QT Demo account banner is near y=0.06 of the
    // Motorola screen. The previous y>=0.07 OCR crop silently discarded
    // this REQUIRED identity proof from every individual CLOSED detail.
    // Read the broker account from its own upper-screen region, not from
    // historical row text or our overlay.
    val readable440 = result.textBlocks.flatMap { it.lines }.filter {
      val box = it.boundingBox
      box != null && box.centerY().toFloat() / frame.height in 0.035f..0.94f
    }
    val accountHeader440 = readable440.filter { line ->
      val box = line.boundingBox
      box != null && box.centerY().toFloat() / frame.height in 0.035f..0.135f
    }.joinToString(" ") { it.text.trim() }.replace(Regex("""\s+"""), " ")
    val lines = readable440.map { it.text.trim() }.filter { it.isNotBlank() }
    val content = lines.joinToString(" ").replace(Regex("""\s+"""), " ")
    if (!Regex("""(?i)\bQT\s*Demo\b""").containsMatchIn(accountHeader440) ||
        Regex("""(?i)\bQT\s*Real\b""").containsMatchIn(accountHeader440))
      return
    // Require an individually opened detail sheet with its timestamps and
    // uniquely labelled full UUID. The historical LIST has no such fields.
    val ids = Regex("""(?i)\bOrdin\s*:\s*([0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12})\b""")
      .findAll(content).map { it.groupValues[1].lowercase() }.distinct().toList()
    // 442: The CLOSED detail expands INLINE above older history rows.
    // A full screenshot normally includes OTHER pairs below it. Requiring
    // exactly one pair in the entire screenshot rejects a valid receipt.
    // Anchor the detail to its single UUID line, then choose the nearest
    // instrument row ABOVE that UUID and read payout from that SAME row.
    val uuidPattern442 =
      Regex("""(?i)\b[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}\b""")
    val idLocations442 = readable440.mapNotNull { line ->
      val box = line.boundingBox ?: return@mapNotNull null
      if (!uuidPattern442.containsMatchIn(line.text))
        return@mapNotNull null
      box.centerY().toFloat() / frame.height
    }
    if (ids.size != 1 || idLocations442.size != 1) return
    val idY442 = idLocations442.single()
    val pairsWithGeometry442 = readable440.mapNotNull { line ->
      val box = line.boundingBox ?: return@mapNotNull null
      val y = box.centerY().toFloat() / frame.height
      val x = box.centerX().toFloat() / frame.width
      if (y !in 0.21f..(idY442 - 0.02f) || x !in 0.03f..0.74f)
        return@mapNotNull null
      // 446: OCR may insert spaces around '/' in AUD / CHF OTC.
      // Store a canonical instrument ID for strict later comparison with
      // the independently persisted broker attempt.
      val match = Regex("""(?i)\b([A-Z]{3})\s*/\s*([A-Z]{3})\s+OTC\b""")
        .find(line.text) ?: return@mapNotNull null
      val parsed = match.groupValues[1].uppercase() + "/" +
        match.groupValues[2].uppercase() + " OTC"
      Pair(y, parsed)
    }
    val latestRowY442 = pairsWithGeometry442.maxOfOrNull { it.first }
      ?: return
    if (idY442 - latestRowY442 !in 0.045f..0.30f) return
    val pairs = pairsWithGeometry442
      .filter { kotlin.math.abs(it.first - latestRowY442) <= 0.020f }
      .map { it.second }.distinct()
    if (pairs.size != 1) return
    val pairRowText442 = readable440.mapNotNull { line ->
      val box = line.boundingBox ?: return@mapNotNull null
      if (kotlin.math.abs(box.centerY().toFloat() / frame.height -
          latestRowY442) > 0.027f)
        return@mapNotNull null
      Pair(box.left, line.text)
    }.sortedBy { it.first }.joinToString(" ") { it.second }
      .replace(Regex("""\s+"""), " ")
    val openLabel = Regex("""(?i)Ora\s+deschiderii\s*:\s*(\d{1,2}:\d{2}:\d{2}(?:\.\d{1,3})?)""")
      .find(content)?.groupValues?.getOrNull(1)
    val closeLabel = Regex("""(?i)Ora\s+(?:închiderii|inchiderii)\s*:\s*(\d{1,2}:\d{2}:\d{2}(?:\.\d{1,3})?)""")
      .find(content)?.groupValues?.getOrNull(1)
    val directionLabel437 = Regex("""(?i)\bPrognoza\s+ta\s*:\s*(VINDEȚI|SELL|CUMPĂRAȚI|BUY)""")
      .find(content)?.groupValues?.getOrNull(1) ?: return
    val side437 = if (directionLabel437.uppercase().startsWith("VINDE") ||
        directionLabel437.uppercase() == "SELL") "SELL" else "BUY"
    val netRaw = Regex("""(?i)\bProfit\s*:\s*([+-]\s*\$?\s*\d{1,5}(?:[.,]\d{1,2})?)""")
      .find(content)?.groupValues?.getOrNull(1)
    val paidRaw = Regex("""(?i)\bPlat[ăa]\s*:\s*(\$?\s*\d{1,5}(?:[.,]\d{1,2})?)""")
      .find(content)?.groupValues?.getOrNull(1)
    val stakeSources = lines.filter {
      Regex("""^\$[0-9]{1,5}(?:[.,][0-9]{1,2})?$""").matches(it)
    }.mapNotNull(::exactMoneyCents437).distinct()
    // 440: ML Kit can return "↘ $1" on the broker's CLOSED summary line,
    // rather than the exact isolated "$1". This is a READ-ONLY witness
    // restricted to the upper-left stake row, never payout/profit labels.
    val stakeRow440 = readable440.filter { line ->
      val rect = line.boundingBox
      rect != null && rect.centerX().toFloat() / frame.width in 0.015f..0.43f &&
        rect.centerY().toFloat() / frame.height in 0.25f..0.38f
    }.flatMap { line ->
      Regex("""(?:^|[^A-Za-z0-9])\$\s*([0-9]{1,5}(?:[.,][0-9]{1,2})?)(?![0-9])""")
        .findAll(line.text).mapNotNull { hit ->
          exactMoneyCents437(hit.groupValues[1])
        }.toList()
    }.distinct()
    if (ids.size != 1 || pairs.size != 1 ||
        openLabel == null || closeLabel == null ||
        netRaw == null || paidRaw == null) return
    val paid = exactMoneyCents437(paidRaw) ?: return
    val net = exactMoneyCents437(netRaw) ?: return
    // Pocket Option displays "$1", "$1.92", "+$0.92" together on a
    // detail header. Only the independently labelled payout MINUS the
    // signed profit can identify which visible amount was the stake.
    val stake = paid - net
    if (stakeSources.count { it == stake } != 1 &&
        !(stakeRow440.size == 1 && stakeRow440.single() == stake)) return
    val pair = pairs.single()
    // 446: Read the payout from the SAME instrument row. The instrument
    // and '+92%' may be separate ML Kit lines and spaces around '/' vary.
    // Never borrow a payout from another historical row.
    val rowPayout446 = Regex(
      """(?i)\b([A-Z]{3})\s*/\s*([A-Z]{3})\s+OTC\s*\+?(\d{2,3})\s*%"""
    )
    val payoutValues = rowPayout446.findAll(pairRowText442)
      .filter { hit ->
        hit.groupValues[1].uppercase() + "/" +
          hit.groupValues[2].uppercase() + " OTC" == pair
      }
      .mapNotNull { it.groupValues[3].toIntOrNull() }.distinct().toList()
    if (payoutValues.size != 1 || payoutValues.single() != 92 ||
        stake <= 0L ||
        net !in -stake..((stake * payoutValues.single() + 99L) / 100L) ||
        paid != stake + net) return
    val opened = openLabel.split(':')
    val closed = closeLabel.split(':')
    if (opened.size != 3 || closed.size != 3) return
    val hh = opened[0].toIntOrNull() ?: return
    val mm = opened[1].toIntOrNull() ?: return
    val ss = opened[2].substringBefore('.').toIntOrNull() ?: return
    if (hh !in 0..23 || mm !in 0..59 || ss !in 0..59) return
    val openingSeconds = hh * 3600 + mm * 60 + ss
    val endedSeconds = run {
      val h = closed[0].toIntOrNull() ?: return
      val m = closed[1].toIntOrNull() ?: return
      val sc = closed[2].substringBefore('.').toIntOrNull() ?: return
      if (h !in 0..23 || m !in 0..59 || sc !in 0..59) return
      h * 3600 + m * 60 + sc
    }
    val elapsed = (endedSeconds - openingSeconds + 86400) % 86400
    if (elapsed !in 240..960) return // never mistake an old list row for an M5 close
    val candidate = ClosedDetail437(packageId, pair, ids.single(),
      stake, payoutValues.single(), net, side437, openingSeconds)
    // The broker's opened CLOSED-detail sheet is not a live price chart:
    // never turn its historical pair/candles into new SHOCK signals.
    historyPageVisible433 = true
    historyPageLastSeen433 = observedAt
    historyPageTab433 = "DETALIU ÎNCHIS"
    if (candidate == firstClosedDetail437 &&
        observedAt - firstClosedDetailAt437 in 1_500L..15_000L) {
      verifiedClosedDetail437 = candidate
      verifiedClosedDetailAt437 = observedAt
    } else {
      firstClosedDetail437 = candidate
      firstClosedDetailAt437 = observedAt
    }
  }

  /**
   * 438: On a visually selected CLOSED history tab, locate exactly ONE row
   * bearing the pending DEMO pair and payout. Two independent OCR frames are
   * required before a bounded navigation-only tap; row matching is NOT
   * settlement proof. A duplicate pair (or unreadable row) fails closed.
   */
  private fun recordClosedListRowOcr438(
    result: com.google.mlkit.vision.text.Text,
    frame: Bitmap,
    observedAt: Long
  ) {
    fun reset() {
      closedRowSamples438 = 0
      closedRowAt438 = 0L
      closedRowX438 = -1f
      closedRowY438 = -1f
    }
    val pkg = TouchTestService.activeDemoExecutorPackageForReview()
    val prior = getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE)
    val expectedPair = prior.getString("expectedPair429", null)
    val expectedPkg = prior.getString("expectedPackage429", null)
    val expectedPayout = prior.getInt("expectedPayout429", -1)
    val validPage = mediaProjection != null && pkg != null &&
      pkg == expectedPkg && pkg == verifiedDemoAccountPackage &&
      prior.getBoolean("attempted", false) &&
      !expectedPair.isNullOrBlank() && expectedPayout in 92..100 &&
      verifiedClosedDetail437 == null && historyPageVisible433 &&
      historyPageTab433 == "ÎNCHIS" &&
      selectedClosedTabVerifiedOnScreen(frame) &&
      lastClosedTabVisualPackage == pkg &&
      closedTabVisualConsecutive >= 2 &&
      observedAt - lastClosedTabVisualAt in 0L..6_000L
    if (!validPage) { reset(); return }
    val payoutRegex = Regex("""\+\s*""" + expectedPayout + """\s*%""")
    val fxRegex446 = Regex(
      """(?i)\b([A-Z]{3})\s*/\s*([A-Z]{3})(?:\s+(OTC))?\b"""
    )
    val lines = result.textBlocks.flatMap { it.lines }
    data class ClosedRow438(val x: Float, val y: Float, val closedMinute: Int?)
    val times = lines.mapNotNull { line ->
      val rect = line.boundingBox ?: return@mapNotNull null
      val x = rect.centerX().toFloat() / frame.width
      val y = rect.centerY().toFloat() / frame.height
      val value = line.text.trim()
      if (x !in 0.74f..0.99f || y !in 0.25f..0.86f ||
          !Regex("""^\d{1,2}:\d{2}$""").matches(value))
        return@mapNotNull null
      val hm = value.split(':').mapNotNull { it.toIntOrNull() }
      if (hm.size != 2 || hm[0] !in 0..23 || hm[1] !in 0..59)
        return@mapNotNull null
      Pair(y, hm[0] * 60 + hm[1])
    }
    // 446: ML Kit commonly returns the currency label, '+92%', and
    // closing clock as SEPARATE lines on a visually single CLOSED row.
    // The previous single-line payout requirement rejected those valid
    // history rows and caused a permanent navigation-only lock.
    // Build the row text from physically aligned lines (not the entire
    // screenshot), reject ambiguous second instruments/payouts, and keep
    // the broker OPEN/CLOSED UUID proof mandatory after navigation.
    val options = lines.mapNotNull { line ->
      val rect = line.boundingBox ?: return@mapNotNull null
      val x = rect.centerX().toFloat() / frame.width
      val y = rect.centerY().toFloat() / frame.height
      val label = line.text.trim()
      if (x !in 0.08f..0.72f || y !in 0.25f..0.86f ||
          !fxRegex446.containsMatchIn(label)) return@mapNotNull null
      val rowText446 = lines.mapNotNull siblingRow446@ { sibling ->
        val bounds = sibling.boundingBox ?: return@siblingRow446 null
        val siblingY = bounds.centerY().toFloat() / frame.height
        val siblingX = bounds.centerX().toFloat() / frame.width
        if (kotlin.math.abs(siblingY - y) > 0.019f ||
            siblingX !in 0.025f..0.985f) return@siblingRow446 null
        Pair(bounds.left, sibling.text)
      }.sortedBy { it.first }.joinToString(" ") { it.second }
        .replace(Regex("""\s+"""), " ").trim()
      val instruments446 = fxRegex446.findAll(rowText446)
        .map { match ->
          match.groupValues[1].uppercase() + "/" +
            match.groupValues[2].uppercase() +
            if (match.groupValues[3].isBlank()) "" else " OTC"
        }.distinct().toList()
      if (instruments446.size != 1 ||
          instruments446.single() != expectedPair!!.uppercase()) return@mapNotNull null
      // Require EXACTLY the pending payout on this row. An additional
      // different payout, or an unlabeled percent elsewhere, cannot count.
      val payoutValues446 = Regex("""\+\s*(\d{2,3})\s*%""")
        .findAll(rowText446).mapNotNull {
          it.groupValues[1].toIntOrNull()
        }.distinct().toList()
      if (payoutValues446.size != 1 ||
          payoutValues446.single() != expectedPayout ||
          !payoutRegex.containsMatchIn(rowText446)) return@mapNotNull null
      val sameRowTimes = times.filter {
        kotlin.math.abs(it.first - y) <= 0.019f
      }
      ClosedRow438(x, y,
        if (sameRowTimes.size == 1) sameRowTimes.single().second else null)
    }
    // The list may contain multiple historical orders for the same pair.
    // Prefer the unique CLOSE clock of the persisted-duration attempt.
    // This clock is only a navigation hint; a later full UUID proof is still
    // mandatory and cannot be inferred from this list.
    val attemptedElapsed = prior.getLong("attemptedAt429", -1L)
    val age = android.os.SystemClock.elapsedRealtime() - attemptedElapsed
    val expectedExpiry703 = attemptExpiry703(prior)
    val expectedCloseMinute = if (attemptedElapsed > 0L &&
        age in expectedExpiry703..86_400_000L) {
      val cal = java.util.Calendar.getInstance(
        java.util.TimeZone.getTimeZone("GMT+03:00")
      ).apply { timeInMillis = System.currentTimeMillis() - age + expectedExpiry703 }
      cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 +
        cal.get(java.util.Calendar.MINUTE)
    } else null
    val timeMatched = if (expectedCloseMinute != null) options.filter { candidate ->
      val minute = candidate.closedMinute ?: return@filter false
      val gap = kotlin.math.abs(minute - expectedCloseMinute)
      minOf(gap, 1440 - gap) <= 3
    } else emptyList()
    val unique = if (timeMatched.size == 1) timeMatched
      else if (options.size == 1 && options.single().closedMinute == null)
        options
      else emptyList()
    if (unique.size != 1) { reset(); return }
    val selected438 = unique.single()
    val row = Pair(selected438.x, selected438.y)
    if (closedRowSamples438 > 0 &&
        observedAt - closedRowAt438 in 1_200L..12_000L &&
        kotlin.math.abs(row.first - closedRowX438) <= 0.035f &&
        kotlin.math.abs(row.second - closedRowY438) <= 0.025f) {
      closedRowSamples438 = (closedRowSamples438 + 1).coerceAtMost(3)
    } else {
      closedRowSamples438 = 1
    }
    closedRowX438 = row.first
    closedRowY438 = row.second
    closedRowAt438 = observedAt
  }

  /** A second independent OCR sample is mandatory; never use a chart screenshot
   * as evidence that a prior physical broker order is closed. */
  private fun recordExplicitEmptyOpenOcr(
    result: com.google.mlkit.vision.text.Text,
    frame: Bitmap,
    observedAt: Long
  ) {
    val lines = result.textBlocks.flatMap { it.lines }
    // 459: Pocket Option sometimes groups both tab labels into one OCR
    // line. Individual ML Kit text ELEMENTS retain each label's own
    // bounding rectangle. Use both sources, never infer empty positions.
    val words459 = lines.flatMap { it.elements }
    fun hasLine(lower: Float, upper: Float, regex: Regex): Boolean =
      lines.any { line ->
        val box = line.boundingBox ?: return@any false
        val centerY = box.centerY().toFloat() / frame.height
        centerY in lower..upper && regex.matches(line.text.trim())
      } || words459.any { element ->
        val box = element.boundingBox ?: return@any false
        val centerY = box.centerY().toFloat() / frame.height
        centerY in lower..upper && regex.matches(element.text.trim())
      }
    val title = hasLine(0.09f, 0.24f,
      Regex("""(?i)^(?:Tranzacții|Tranzactii|Transactions|Trades)$"""))
    val openTab = hasLine(0.15f, 0.30f,
      Regex("""(?i)^(?:Deschis|Open)$"""))
    val closedTab = hasLine(0.15f, 0.30f,
      Regex("""(?i)^(?:Închis|Inchis|Closed)$"""))
    // 454: On the G24 QT Demo screenshot the broker shows BOTH
    // "Deschis" and "Închis" tabs and a selected bottom "Tranzacții"
    // navigation item, but NO full-screen "Tranzacții" heading.
    // Require all these independent screen regions to recognize the page.
    // This is PAGE IDENTITY only; an OPEN-empty proof still needs an
    // explicit message, visually selected OPEN tab and 2 fresh reads.
    val transactionsFooter454 = hasLine(0.86f, 0.98f,
      Regex("""(?i)^(?:Tranzacții|Tranzactii|Transactions|Trades)$"""))
    // 457: On the photographed G24 history screen the bottom label can
    // be tiny in OCR. BOTH tab labels plus a dated history section identify
    // this as the HISTORY PAGE, never as a chart or settlement proof.
    val datedHistory457 = lines.any { line ->
      val y = line.boundingBox?.centerY()?.toFloat()?.div(frame.height)
        ?: return@any false
      y in 0.22f..0.86f &&
        Regex("""^20\d{2}-\d{2}-\d{2}$""").matches(line.text.trim())
    }
    val historyIdentity454 = title ||
      (openTab && closedTab && (transactionsFooter454 || datedHistory457))
    val body = lines.filter { line ->
      val box = line.boundingBox
      box != null && box.centerY().toFloat() / frame.height in 0.22f..0.89f
    }.joinToString(" ") { it.text }
      .replace(Regex("""\s+"""), " ").trim()
    val emptyMessage = Regex(
      """(?i)(?:Nu există tranzacții (?:plasate|deschise|active)|Nu exista tranzactii (?:plasate|deschise|active)|Nu sunt tranzacții deschise|Nu sunt tranzactii deschise|Nicio tranzacție (?:deschisă|activă)|Nicio tranzactie (?:deschisa|activa)|No trades placed|No open trades|No open positions)"""
    ).containsMatchIn(body)
    val pkg = TouchTestService.activeDemoExecutorPackageForReview()
    // 433: Page identity must come from actual history TITLE and both tabs,
    // not the chart footer "Tranzacții" or any historical FX row.
    val trueHistoryPage433 = historyIdentity454 && openTab && closedTab && pkg != null
    // 457: Bottom "Perspective" is a safe NON-ORDER navigation control.
    // Its coordinates must be found independently in two fresh OCR frames.
    val perspectiveLabels457 = if (trueHistoryPage433) lines.mapNotNull { line ->
      val rect = line.boundingBox ?: return@mapNotNull null
      val x = rect.centerX().toFloat() / frame.width
      val y = rect.centerY().toFloat() / frame.height
      if (x !in 0.20f..0.63f || y !in 0.84f..0.985f ||
          !Regex("""(?i)^(?:Perspective|Perspectiva|Perspectivă)$""")
            .matches(line.text.trim()))
        return@mapNotNull null
      Pair(x, y)
    } else emptyList()
    if (perspectiveLabels457.size == 1 && pkg != null) {
      val xy = perspectiveLabels457.single()
      if (perspectiveOcrSamples457 > 0 &&
          perspectiveOcrPackage457 == pkg &&
          observedAt - perspectiveOcrAt457 in 1_000L..12_000L &&
          kotlin.math.abs(xy.first - perspectiveOcrX457) <= 0.035f &&
          kotlin.math.abs(xy.second - perspectiveOcrY457) <= 0.025f)
        perspectiveOcrSamples457 = (perspectiveOcrSamples457 + 1).coerceAtMost(3)
      else perspectiveOcrSamples457 = 1
      perspectiveOcrX457 = xy.first
      perspectiveOcrY457 = xy.second
      perspectiveOcrAt457 = observedAt
      perspectiveOcrPackage457 = pkg
    } else {
      perspectiveOcrSamples457 = 0
      perspectiveOcrAt457 = 0L
      perspectiveOcrPackage457 = null
    }
    // 440: The broker WebView sometimes hides tab text from Android
    // Accessibility. Independently capture the exact visible "Deschis"
    // label twice; this is a navigation coordinate, not a position receipt.
    // Prefer word-level bounds where OCR grouped "Deschis Închis" in
    // one line. Otherwise use the whole-line bounds, as in versions 435+.
    val openWordLabels459 = if (trueHistoryPage433)
      words459.mapNotNull { element ->
        val rect = element.boundingBox ?: return@mapNotNull null
        val x = rect.centerX().toFloat() / frame.width
        val y = rect.centerY().toFloat() / frame.height
        if (x !in 0.08f..0.48f || y !in 0.15f..0.30f ||
            !Regex("""(?i)^(?:Deschis|Open)$""").matches(element.text.trim()))
          return@mapNotNull null
        Pair(x, y)
      }
    else emptyList()
    val openLineLabels440 = if (trueHistoryPage433) lines.mapNotNull { line ->
      val rect = line.boundingBox ?: return@mapNotNull null
      val x = rect.centerX().toFloat() / frame.width
      val y = rect.centerY().toFloat() / frame.height
      if (x !in 0.08f..0.48f || y !in 0.15f..0.30f ||
          !Regex("""(?i)^(?:Deschis|Open)$""").matches(line.text.trim()))
        return@mapNotNull null
      Pair(x, y)
    } else emptyList()
    val openLabels440 = if (openWordLabels459.isNotEmpty())
      openWordLabels459 else openLineLabels440
    if (openLabels440.size == 1 && pkg != null) {
      val xy = openLabels440.single()
      if (historyOpenOcrCount435 > 0 &&
          observedAt - historyOpenOcrAt435 in 1_000L..12_000L &&
          kotlin.math.abs(xy.first - historyOpenOcrX435) <= 0.035f &&
          kotlin.math.abs(xy.second - historyOpenOcrY435) <= 0.025f) {
        historyOpenOcrCount435 = (historyOpenOcrCount435 + 1).coerceAtMost(3)
      } else historyOpenOcrCount435 = 1
      historyOpenOcrX435 = xy.first
      historyOpenOcrY435 = xy.second
      historyOpenOcrAt435 = observedAt
    } else {
      historyOpenOcrCount435 = 0
      historyOpenOcrAt435 = 0L
    }
    if (trueHistoryPage433) {
      // 440: This is a VERIFIED history page, even when the currently
      // selected tab is CLOSED. A previous failed navigation must not
      // permanently claim "history doesn't open" on this screen. Never
      // infer that OPEN is selected or that a trade has settled.
      historyNavPending431 = false
      historyNavPendingAt431 = 0L
      historyNavFailed431 = 0
      historyNavStalled431 = false
      if (!historyPageVisible433) {
        // Invalidate only CHART analysis. Do not clear persisted broker
        // attempts, history receipts, trade gates or recovery accounting.
        tfVerified = false
        pendingTf = null
        pendingTfCount = 0
        marketVerified = false
        pendingMarket = null
        pendingMarketCount = 0
        clearOnInstrumentChange()
      }
      historyPageVisible433 = true
      historyPageLastSeen433 = observedAt
      // 447: The next MediaProjection+OCR frame must observe the real
      // QT Demo banner, not an area occluded by our own status pill.
      dockOverlayForBrokerHistory447()
      historyPageTab433 = when {
        selectedOpenTabVerifiedOnScreen(frame) -> "DESCHIS"
        selectedClosedTabVerifiedOnScreen(frame) -> "ÎNCHIS"
        else -> "FILA NECONFIRMATĂ"
      }
    } else if (historyPageVisible433 &&
               observedAt - historyPageLastSeen433 > 6_000L) {
      historyPageVisible433 = false
      historyPageTab433 = "NECUNOSCUT"
    }
    val selectedOpen429 = historyIdentity454 && openTab && closedTab &&
      selectedOpenTabVerifiedOnScreen(frame) && pkg != null
    if (selectedOpen429) {
      if (lastOpenTabVisualPackage429 == pkg &&
          observedAt - lastOpenTabVisualAt429 in 1000L..12000L)
        openTabVisualConsecutive429 = (openTabVisualConsecutive429 + 1).coerceAtMost(3)
      else openTabVisualConsecutive429 = 1
      lastOpenTabVisualAt429 = observedAt
      lastOpenTabVisualPackage429 = pkg
    } else {
      lastOpenTabVisualAt429 = 0L
      lastOpenTabVisualPackage429 = null
      openTabVisualConsecutive429 = 0
    }
    val qualified = historyIdentity454 && openTab && closedTab && emptyMessage &&
      selectedOpen429
    // CLOSED-tab proof is independent from OPEN-tab empty-state evidence.
    // The result amounts on a generic list are NOT proof of WIN/LOSS.
    val closedSelected = historyIdentity454 && openTab && closedTab &&
      selectedClosedTabVerifiedOnScreen(frame) && pkg != null
    if (closedSelected) {
      if (lastClosedTabVisualPackage == pkg &&
          observedAt - lastClosedTabVisualAt in 1000L..12000L) {
        closedTabVisualConsecutive = (closedTabVisualConsecutive + 1).coerceAtMost(3)
      } else {
        closedTabVisualConsecutive = 1
      }
      lastClosedTabVisualAt = observedAt
      lastClosedTabVisualPackage = pkg
    } else {
      lastClosedTabVisualAt = 0L
      lastClosedTabVisualPackage = null
      closedTabVisualConsecutive = 0
    }
    if (qualified) {
      if (lastEmptyOpenOcrPackage == pkg &&
          observedAt - lastEmptyOpenOcrAt in 1000L..12000L) {
        emptyOpenOcrConsecutive = (emptyOpenOcrConsecutive + 1).coerceAtMost(3)
      } else {
        emptyOpenOcrConsecutive = 1
      }
      lastEmptyOpenOcrAt = observedAt
      lastEmptyOpenOcrPackage = pkg
    } else {
      emptyOpenOcrConsecutive = 0
      lastEmptyOpenOcrAt = 0L
      lastEmptyOpenOcrPackage = null
    }
  }

  private fun scheduleTimeframeOcr(frame: Bitmap, now: Long) {
    if (ocrBusy || now - lastOcrAttemptAt < OCR_INTERVAL_MS) return
    ocrBusy = true
    lastOcrAttemptAt = now
    val identityGeneration560 = chartIdentityGeneration560
    val tfPair752=if(pressureVirtual722 && !fxRotationNavigating && !historyPageVisible433)
      TouchTestService.readVisibleDemoPair() else null
    val semanticTf752=tfPair752?.let { TouchTestService.readVisibleDemoTimeframe752(it) }
    // SA767: reconcile semantic and optical evidence from the same frame
    // before recording M5; a conflicting image must never authorize an order.

    val targetWidth = minOf(840, frame.width)
    val targetHeight = max(1, (frame.height * targetWidth.toFloat() / frame.width).roundToInt())
    val copy = try {
      if (targetWidth == frame.width) frame.copy(Bitmap.Config.ARGB_8888, false)
      else Bitmap.createScaledBitmap(frame, targetWidth, targetHeight, true)
    } catch (error: Throwable) {
      ocrBusy = false
      return
    }
    val frameWidth758=frame.width;val frameHeight758=frame.height
    val captureTick764=android.os.SystemClock.elapsedRealtime()
    ocrRecognizer.process(InputImage.fromBitmap(copy, 0))
      .addOnSuccessListener { result ->
        // Read the broker label from the upper chart or the right-hand chart
        // axis. Pocket Option can put "M10" after other text in an OCR line.
        // Exclude the bottom trading controls and our floating overlay so an
        // expiry duration or "TF AUTO M10" cannot confirm a timeframe.
        val pattern = Regex("""(?i)(?<![A-Z0-9])(?:M\s*(5|10|15)|(5|10|15)\s*M)(?![A-Z0-9])""")
        val overlay758=currentOverlayBounds488()
        val axisTf758=Regex("""(?i)^\s*(?:M\s*(1|2|3|4|5|10|15|30|60)|(5|10|15)\s*M)(?:\s*[,·]?\s*\d{1,2}:\d{2})?\s*$""")
        val tfLines768=result.textBlocks.flatMap { it.lines }
        val tfTokens768=tfLines768.map { it.text to it.boundingBox } +
          (if(pressureVirtual722)tfLines768.flatMap { line -> line.elements.map { it.text to it.boundingBox } }
            else emptyList())
        val values = tfTokens768.mapNotNull { (token, box) ->
          val bounds = box ?: return@mapNotNull null
          val centerX = bounds.centerX().toFloat() / copy.width
          val centerY = bounds.centerY().toFloat() / copy.height
          val screenBounds758=Rect(bounds.left*frameWidth758/copy.width,bounds.top*frameHeight758/copy.height,
            bounds.right*frameWidth758/copy.width,bounds.bottom*frameHeight758/copy.height)
          if (pressureVirtual722 && (centerX<0.55f || centerY !in 0.17f..0.72f ||
              Rect.intersects(screenBounds758,overlay758))) return@mapNotNull null
          if (centerY > 0.73f || (centerY > 0.25f && centerX < 0.55f)) return@mapNotNull null
          val match = (if(pressureVirtual722) axisTf758.matchEntire(token.trim()) else pattern.find(token))
            ?: return@mapNotNull null
          val minutes = match.groupValues[1].ifEmpty { match.groupValues[2] }
          "M" + minutes
        }.distinct()

        val observedAt = System.currentTimeMillis()
        if(!pressureVirtual722 && cfCollect720 && identityGeneration560==chartIdentityGeneration560 && cfIdentity713(observedAt,currentPair(observedAt))) cfSentiment713(result,copy,observedAt)
        // Read-only broker history proof, never an order signal. Requires two
        // separate fresh frames and selected OPEN tab. This runs even though
        // no candle/timeframe can be detected on the Transactions screen.
        if(!cfResearch713) recordExplicitEmptyOpenOcr(result, copy, observedAt)
        // 437: read a uniquely identified CLOSED trade detail in two
        // independent frames. Does not itself rearm or submit an order.
        if(!cfResearch713){recordClosedDetailOcr437(result, copy, observedAt);recordClosedListRowOcr438(result, copy, observedAt);recordBrokerHistoryBottomLabelOcr432(result, copy, observedAt)}
        // 433: On history, M5 and the active FX selector do not exist.
        // Continue the independent OPEN/CLOSED evidence checker above,
        // but NEVER parse past trade rows as live chart identity.
        if (historyPageVisible433 || fxRotationNavigating ||
            identityGeneration560 != chartIdentityGeneration560 || observedAt-now !in 0L..6000L ||
            (pressureVirtual722 && (!TouchTestService.demoFxAccountInForeground() ||
              TouchTestService.realFxAccountVisible() || TouchTestService.fxListVisible(false)))) return@addOnSuccessListener
         // Read an explicit FX pair only when visible on the captured broker screen.
        // If OCR cannot find one, never guess which asset was selected.
        // OTC and ordinary charts using the same currency symbols must NOT
        // share confirmations, locks or per-instrument diagnostics.
        val pairPattern = Regex("""(?i)\b([A-Z]{3})\s*/\s*([A-Z]{3})\b(\s*\(?\s*OTC\s*\)?)?""")

        // Search ONLY the broker's instrument header. Text lower on the chart
        // can contain older labels/prices and must not select a different asset.
        // Join adjacent header lines because ML Kit sometimes splits "BHD/CNY"
        // and "OTC" on the same broker button.
        val headerLines = result.textBlocks.flatMap { it.lines }.filter { line ->
          val box = line.boundingBox ?: return@filter false
          val centerY = box.centerY().toFloat() / copy.height
          centerY in 0.045f..0.31f
        }.sortedWith(compareBy({ it.boundingBox?.centerY() ?: 0 }, { it.boundingBox?.left ?: 0 }))
        val headerText = headerLines.joinToString(" ") { it.text }
        // OCR may separate the OTC label or print it as "O T C".
        val otcPattern = Regex("""(?i)(?<![A-Z0-9])O\s*T\s*C(?![A-Z0-9])""")
        val pairs = pairPattern.findAll(headerText).map { match ->
          val base = match.groupValues[1].uppercase() + "/" + match.groupValues[2].uppercase()
          val nearby = headerText.substring(match.range.last + 1).take(32)
          val otc = match.groupValues[3].contains("OTC", ignoreCase = true) ||
            otcPattern.containsMatchIn(nearby)
          if (otc) "$base OTC" else base
        }.distinct().toList()
        // A second read-only sensor can see the header via Accessibility
        // when the floating panel has masked it in MediaProjection.
        val accessibilityPair = TouchTestService.readVisibleDemoPair()
        val visualLabels764=result.textBlocks.flatMap { it.lines }.flatMap { line ->
          listOf(line.text to line.boundingBox)+line.elements.map{it.text to it.boundingBox}
        }.mapNotNull { (label,bounds) ->
          val r=bounds?:return@mapNotNull null
          label to Rect(r.left*frameWidth758/copy.width,r.top*frameHeight758/copy.height,
            r.right*frameWidth758/copy.width,r.bottom*frameHeight758/copy.height)
        }
        observeChartFooter787(visualLabels764,frameWidth758,frameHeight758,now,identityGeneration560)
        rememberVisualFx764(visualLabels764,frameWidth758,frameHeight758,identityGeneration560,captureTick764)
        rememberVisualPayout766(visualLabels764,frameWidth758,frameHeight758,identityGeneration560,captureTick764,accessibilityPair)
        if(visualFxProof764?.lastTick!=captureTick764)
          schedulePairHeaderOcr(copy,observedAt,frameWidth758,frameHeight758,captureTick764)
        val visiblePairs = when {
          // 548: Full-frame OCR may miss the tiny "OTC" suffix while the
          // independently verified QT Demo accessibility selector explicitly
          // identifies the SAME base pair with OTC. Use that exact selector
          // name, never assume OTC and never merge different currency bases.
          pairs.size == 1 && accessibilityPair?.endsWith(" OTC") == true &&
            pairs[0] == accessibilityPair.removeSuffix(" OTC") ->
            listOf(accessibilityPair)
          pairs.size == 1 && accessibilityPair != null &&
            accessibilityPair != pairs[0] -> emptyList()
          pairs.size == 1 -> pairs
          pairs.isEmpty() && accessibilityPair != null -> listOf(accessibilityPair)
          else -> emptyList()
        }
        // Reject conflicting instrument identities. If only the tiny header
        // was missed, try a 3x zoomed OCR of that same visible header.
        if (accessibilityPair != null && TouchTestService.demoFxAccountInForeground() &&
            !TouchTestService.fxListVisible(false) && !TouchTestService.realFxAccountVisible()) {
          // OCR may have captured the previous chart. Read the actual current
          // selector again inside recordVisiblePair; stale OCR cannot replace it.
          recordVisiblePair(accessibilityPair, observedAt)
        } else if (visiblePairs.size == 1) {
          recordVisiblePair(visiblePairs[0], observedAt)
        } else {
          // Retry the zoomed selector both when regular OCR sees no pair
          // and when it disagrees with the broker Accessibility OTC suffix.
          // Never choose either conflicting sensor without a fresh crop.
          if ((pairs.isEmpty() && accessibilityPair == null) ||
              (pairs.size == 1 && accessibilityPair != null &&
                pairs[0] != accessibilityPair))
            schedulePairHeaderOcr(copy, observedAt,frameWidth758,frameHeight758,captureTick764)
          if (marketVerified && observedAt - latestMarketAt > MARKET_STALE_MS) {
            marketVerified = false
            marketLabelAmbiguous = false
            pendingMarket = null
            pendingMarketCount = 0
            resetSignalState()
            updateOverlay("AȘTEAPTĂ", "Pereche neidentificată",
              "OCR nu a confirmat instrumentul • fără bip")
          }
        }

        if(pressureVirtual722) {
          if(tfPair752==null || accessibilityPair!=tfPair752 ||
              TouchTestService.readVisibleDemoPair()!=tfPair752 ||
              identityGeneration560!=chartIdentityGeneration560)return@addOnSuccessListener
          val semanticNow=TouchTestService.readVisibleDemoTimeframe752(tfPair752)
          val evidence=(values+listOfNotNull(semanticTf752,semanticNow)).distinct()
          if(directChartProof790 && !accountRecheckPending && !rotationConfirmPending774 &&
              observedAt-now in 0L..3000L)
            recordManualTf787(tfPair752,identityGeneration560,now,
              if(evidence.size>1) "CONFLICT" else evidence.singleOrNull())
          if(evidence.size>1) {
            rejectM5Evidence772(now)
            cfDiagnostic717(tfPair752,observedAt,android.os.SystemClock.elapsedRealtime(),"M5_SENSOR_CONFLICT752")
          } else if(evidence.size==1) {
            recordVisibleTimeframe(evidence[0],now,if(semanticNow!=null)"BROKER" else "ECRAN")
          } else {
            scheduleRightAxisTfOcr(copy,now,frameWidth758,frameHeight758)
          }
        } else if (values.size == 1) {
          recordVisibleTimeframe(values[0], now, "ECRAN")
        } else {
          scheduleRightAxisTfOcr(copy, now)
        }

        if (values.size != 1 && tfAutomatic && tfVerified &&
            observedAt - confirmedTfAt > TF_STALE_MS) {
          tfVerified = false
          resetSignalState()
          updateOverlay("AȘTEAPTĂ", "TF necunoscut",
            "Nu se poate confirma intervalul • selectează TF manual")
        }
      }
      .addOnFailureListener {
        if (tfAutomatic && System.currentTimeMillis() - confirmedTfAt > TF_STALE_MS) {
          tfVerified = false
          resetSignalState()
          updateOverlay("AȘTEAPTĂ", "OCR indisponibil",
            "Alege M5, M10 sau M15 manual • fără bip în AUTO")
        }
      }
      .addOnCompleteListener {
        if (copy !== frame) copy.recycle()
        ocrBusy = false
      }
  }

  private fun startProjection(resultCode: Int, resultData: Intent) {
    if (mediaProjection != null) return

    val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    mediaProjection = projectionManager.getMediaProjection(resultCode, resultData)
    mediaProjection?.registerCallback(object : MediaProjection.Callback() {
      override fun onStop() {
        // Android can revoke an ongoing screen capture when it is locked,
        // when an app-share ends or when the user stops sharing. A stopped
        // token is NOT reusable on Android 14. Keep the small panel visible
        // so the user knows WHY LIVE vanished, but never auto-resume capture
        // or attempt trades without a new explicit user consent.
        if (shuttingDown) return
        stopDiagnosticRec566()
        liveDemoEnabled724=false
        liveDemoAutoPending726=false
        if(cfCollect720)cfCore713.invalidate("CAPTURĂ OPRITĂ")
        robotArmedContinuously513 = false
        mainHandler.post { clearMoneyBurst512() }
        demoClickTestPending = false
        autoDemoSessionRequested = false
        autoDemoSessionConsumed = true
        autoDemoArmed = false
        autoDemoMarket = null
        autoDemoExpiry = 0L
        autoDemoButton?.text = "🤖 PORNEȘTE • ON"
        lockedDir = null
        lockedAt = 0L
        lockedUntil = 0L
        lastCapturedImageAt = 0L
        lastAnalysisResultAt = 0L
        resetSignalState()
        try { virtualDisplay?.release() } catch (_: Throwable) {}
        virtualDisplay = null
        try { imageReader?.close() } catch (_: Throwable) {}
        imageReader = null
        mediaProjection = null
        try { captureThread?.quitSafely() } catch (_: Throwable) {}
        captureThread = null
        captureHandler = null
        setKeepScreenForTest(false)
        updateOverlay("AȘTEAPTĂ", "CAPTURĂ OPRITĂ",
          "Repornește LIVE din Scalp Atlas; Android cere acord pentru o nouă captură")
        mainHandler.post {
          compactStatusText?.text = "LIVE OPRIT"
          captureStatusText?.text = "ECRAN?"
          touchProbeStatus?.text = "CAPTURĂ OPRITĂ • REVINO ÎN APLICAȚIE ȘI PORNEȘTE LIVE"
        }
      }
    }, mainHandler)

    val metrics = resources.displayMetrics
    val width = metrics.widthPixels
    val height = metrics.heightPixels
    val density = metrics.densityDpi

    captureThread = HandlerThread("ScalpAtlasCapture").also { it.start() }
    captureHandler = Handler(captureThread!!.looper)

    imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3)

    virtualDisplay = mediaProjection?.createVirtualDisplay(
      "ScalpAtlasLiveCapture",
      width,
      height,
      density,
      DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
      imageReader?.surface,
      null,
      captureHandler
    )

    if (virtualDisplay != null) {
      liveTest.begin(System.currentTimeMillis(), frameCount, resultCount, errorCount)
      setKeepScreenForTest(true)
      mainHandler.post { testStatusText?.text = "LIVE CONTINUU • ECRAN PORNIT" }
    }
    startFramePolling(width, height)
    updateOverlay("AȘTEAPTĂ", "LIVE • flux ecran activ", "Cadre 0 • Rez 0 • Erori 0")
  }

  private fun startFramePolling(width: Int, height: Int) {
    val handler = captureHandler ?: return
    val task = object : Runnable {
      var lastStatusRefreshAt = 0L
      override fun run() {
        if (mediaProjection == null || imageReader == null) return

        processLatestImage(imageReader!!, width, height)

        val now = System.currentTimeMillis()
        // A missing frame/OCR result must still be visible as a specific
        // SCAN diagnostic, not an indefinite unlabeled "SCAN" state.
        if (now - lastStatusRefreshAt >= 2500L) {
          lastStatusRefreshAt = now
          updateOverlay(if (lockedDir != null && now < lockedUntil) lockedDir!! else "AȘTEAPTĂ",
            "Stare flux LIVE", "Verificare captură și OCR")
        }
        // 504: if Android is still producing FRESH frames but the internal
        // HTML analyzer stops reporting for >=20 seconds, the old code only
        // timed out individual frames forever. Gently reload the PRIVATE
        // analysis WebView at most once every 60 seconds. Never refresh the
        // broker, reuse a stale SHOCK, rearm an old order, or touch BUY/SELL.
        val liveImage504 = lastCapturedImageAt > 0L &&
          now - lastCapturedImageAt in 0L..3500L
        val motorDeadline504 = maxOf(lastAnalysisResultAt, analyzerLoadingAt504)
        val staleAnalysis504 = !cfResearch713 && liveImage504 && analyzerWebView != null &&
          motorDeadline504 > 0L &&
          now - motorDeadline504 > 20_000L &&
          (!analyzerReady ||
            (lastFrameAt > 0L && now - lastFrameAt in 0L..3500L))
        if (staleAnalysis504 &&
            (analyzerLastReloadAt504 == 0L ||
             now - analyzerLastReloadAt504 >= 60_000L)) {
          analyzerLastReloadAt504 = now
          mainHandler.post {
            if (!shuttingDown && mediaProjection != null &&
                analyzerWebView != null && overlayView != null &&
                lastCapturedImageAt > 0L &&
                System.currentTimeMillis() - lastCapturedImageAt in 0L..3500L) {
              // Invalidate any pending JS callback BEFORE reload. Global
              // signal/order locks and the account/payout gate are unchanged.
              analyzerReady = false
              resetSignalState()
              autoDemoLockedAt = lockedAt
              analyzerLoadingAt504 = System.currentTimeMillis()
              touchProbeStatus?.text = "MOTOR • RECONEXIUNE AUTOMATĂ • FĂRĂ ORDIN"
              try {
                analyzerWebView?.reload()
              } catch (error: Exception) {
                android.util.Log.e("ScalpAtlas504", "Private analyzer reload failed", error)
              }
            }
          }
        }
        // A refused signal isn't a frozen Android screen stream.
        if (lastCapturedImageAt > 0L &&
            now - lastCapturedImageAt > 3500L &&
            now - lastFreezeNoticeAt > 5000L) {
          lastFreezeNoticeAt = now
          updateOverlay(
            "AȘTEAPTĂ",
            "Captură ecran întreruptă",
            "Nu sosesc imagini de la Android • repornește SUPRAPUNERE"
          )
        }

        // The test does not stop LIVE after 30m; it only closes its report.
        if (now - lastTestStatusAt >= 5_500L) {
          lastTestStatusAt = now
          try {
            val label = liveTest.tick(
              now, frameCount, resultCount, errorCount,
              !tfAutomatic || (tfVerified && now - confirmedTfAt <= TF_STALE_MS),
              lastCapturedImageAt > 0L && now - lastCapturedImageAt <= 3500L,
              lastAnalysisResultAt > 0L && now - lastAnalysisResultAt <= 5000L
            )
            // The 30-minute diagnostic journal expires, NOT the LIVE capture.
            // Keep the visible screen awake for continuous phone monitoring
            // only while the Android-authorized projection is still active.
            setKeepScreenForTest(mediaProjection != null &&
              virtualDisplay != null && !shuttingDown)
            mainHandler.post {
              if (testStatusText?.text?.toString() != label) testStatusText?.text = label
            }
          } catch (_: Throwable) {
            // The test is observational; logging must never stop chart capture.
          }
        }
        handler.postDelayed(this, 550L)
      }
    }
    handler.post(task)
  }

  /**
   * MediaProjection captures our own window. Mask it before analyzing candles;
   * our red SELL, green borders and text are not broker price action.
   * Occluded prices cannot be restored, so signals must fail closed.
   */
  private fun maskSelfOverlay(source: Bitmap, screenWidth: Int, cropTop: Int): Bitmap {
    val view = overlayView ?: return source
    if(view.visibility!=View.VISIBLE)return source
    val w = view.width
    val h = view.height
    if (w <= 0 || h <= 0) return source

    // Read real window location, not Gravity.END arithmetic.
    val location = IntArray(2)
    view.getLocationOnScreen(location)
    val margin = dp(12)
    val left = location[0] - margin
    val right = location[0] + w + margin
    val top = location[1] - cropTop - margin
    val bottom = location[1] - cropTop + h + margin
    if (right <= 0 || left >= source.width || bottom <= 0 || top >= source.height) return source
    val copy = source.copy(Bitmap.Config.ARGB_8888, true)
    Canvas(copy).drawRect(
      left.toFloat().coerceAtLeast(0f),
      top.toFloat().coerceAtLeast(0f),
      right.toFloat().coerceAtMost(copy.width.toFloat()),
      bottom.toFloat().coerceAtMost(copy.height.toFloat()),
      Paint().apply { color = Color.rgb(13, 18, 30); style = Paint.Style.FILL }
    )
    source.recycle()
    return copy
  }

  // SA720: the validated DEMO-only trend executor and pair scanner run normally.
  // CF remains an independent read-only measurement/export, not an order trigger.
  private val manualOnly784 = false // SA790: restore the existing approved Demo strategy.
  private val directChartProof790 = true // strict chart confirmation and stable dock in both modes.
  private val cfResearch713 = false
  private val cfCollect720 = true
  private val pressureVirtual722 = true
  private val manualPairRapid731 = false // SA744: color-run scanning and bounded watch
  // The legacy analyzer/executor remains disabled. SA724 uses only typed CF signals.
  @Volatile private var liveDemoEnabled724=false
  @Volatile private var liveDemoAutoPending726=false
  @Volatile private var liveDemoStatus724="AUTO OFF • QT DEMO"
  // SA791: CF collects diagnostics only; the ONE active strategy is
  // sequence 2–5, directional wick >= filled body.
  private val cfCore713 = CandleForceCore(pressureVirtual722, true, true).apply { observeOnly756() }
  private val wickTracker764=CandleForceCore.SequenceTracker791()
  @Volatile private var lastWickRead764=0L

  private data class DiagnosticArm732(val side:String,val pair:String,val epoch:Long,val generation:Long,val tick:Long)
  private var diagnosticArm732:DiagnosticArm732?=null
  private var diagnosticDispatch775=false
  @Volatile private var explicitReturnRunning794=false

  // One explicit local tap requests a bounded READ-ONLY recovery. Neither
  // account selection nor an order is dispatched from this recovery routine.
  private fun requestExplicitDemoReturn794() {
    if(explicitReturnRunning794 || shuttingDown || mediaProjection==null)return
    explicitReturnRunning794=true
    val started=android.os.SystemClock.elapsedRealtime()
    val wasAuto=resumeAfterChooser771 || liveDemoEnabled724 || liveDemoAutoPending726
    liveDemoEnabled724=false;liveDemoAutoPending726=false
    liveDemoStatus724="VERIFIC QT DEMO • FĂRĂ ORDINE"
    mainHandler.post(object:Runnable{
      override fun run() {
        if(shuttingDown || mediaProjection==null){explicitReturnRunning794=false;return}
        TouchTestService.observeHardDemoReturn793()
        if(TouchTestService.restartVerifiedDemo754() &&
            TouchTestService.demoFxAccountInForeground() && !TouchTestService.realFxAccountVisible()){
          explicitReturnRunning794=false
          realAccountSafetyStop517=false;accountRecheckPending=false
          resumeAfterChooser771=false
          chartIdentityGeneration560+=1L
          cfM5At713=0L;cfM5First713=0L;tfVerified=false;confirmedTfAt=0L;manualTfProof786=null
          cfCore713.invalidate("DEMO REVERIFICAT • CADRE NOI");wickTracker764.reset()
          liveDemoAutoPending726=!manualOnly784 && (wasAuto || pressureVirtual722)
          resetRotationAfterDemo793?.invoke()
          resumeVerifiedRotation772?.invoke()
          liveDemoStatus724="QT DEMO REVERIFICAT • AȘTEPT M5"
          cfDiagnostic717(TouchTestService.readVisibleDemoPair()?:"NEIDENTIFICAT",System.currentTimeMillis(),
            android.os.SystemClock.elapsedRealtime(),"SA794_DEMO_RESTART_VERIFIED")
          Toast.makeText(this@ScalpOverlayService,liveDemoStatus724,Toast.LENGTH_LONG).show()
          refreshSimpleDock783();return
        }
        if(android.os.SystemClock.elapsedRealtime()-started>=8000L){
          explicitReturnRunning794=false
          val reason=TouchTestService.demoIdentityDiagnostic755()
          liveDemoStatus724="STOP • "+reason
          cfDiagnostic717("NEIDENTIFICAT",System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),
            "SA794_DEMO_RESTART_BLOCK_"+reason)
          Toast.makeText(this@ScalpOverlayService,"QT DEMO încă neconfirmat: "+reason,Toast.LENGTH_LONG).show()
          refreshSimpleDock783();return
        }
        mainHandler.postDelayed(this,1250L)
      }
    })
  }

  private var diagnosticPanel775:View?=null
  private val diagnosticButtons738=mutableMapOf<String,TextView>()
  @Volatile private var diagnosticStatus733:String?=null
  @Volatile private var diagnosticStatusUntil733=0L
  // Explicit local touch handling: same pattern as the working CF CSV button.
  private fun bindDirectTouch733(v:View) {
    v.isClickable=true
    v.setOnTouchListener { view,event ->
      when(event.actionMasked) {
        MotionEvent.ACTION_DOWN->{view.isPressed=true;true}
        MotionEvent.ACTION_MOVE->{view.isPressed=event.x>=0&&event.x<view.width&&event.y>=0&&event.y<view.height;true}
        MotionEvent.ACTION_UP->{
          val inside=view.isPressed&&event.x>=0&&event.x<view.width&&event.y>=0&&event.y<view.height
          view.isPressed=false
          if(inside)view.performClick()
          true
        }
        MotionEvent.ACTION_CANCEL->{view.isPressed=false;true}
        else->true
      }
    }
  }
  // SA776: manual diagnostic reads the broker itself, not the strategy's
  // stabilized candle stream. Account, M5, rotation and order safety remain strict.
  private fun diagnosticIdentity776(now:Long,pair:String):String? {
    if(shuttingDown || mediaProjection==null)return "LIVE OPRIT"
    if(explicitReturnRunning794)return "REVERIFICARE QT DEMO"
    if(realAccountSafetyStop517 || accountRecheckPending || TouchTestService.realFxAccountVisible() ||
        !TouchTestService.demoFxAccountInForeground())return "QT DEMO NECONFIRMAT"
    if(historyPageVisible433 || fxRotationNavigating || rotationConfirmPending774 || TouchTestService.fxListVisible(false))return "GRAFIC ÎN ROTAȚIE"
    if(!TouchTestService.isPreferredFxPair517(pair) || TouchTestService.readVisibleDemoPair()!=pair)return "PERECHE NECONFIRMATĂ"
    val tf=TouchTestService.readVisibleDemoTimeframe752(pair)
    if(tf!=null && tf!="M5"){if(directChartProof790)recordManualTf787(pair,chartIdentityGeneration560,now,tf);return "M5 NECONFIRMAT: "+tf}
    if(directChartProof790) {
      if(tf=="M5")recordManualTf787(pair,chartIdentityGeneration560,now,tf)
      // A transient missing Accessibility label is not an explicit conflict.
      // Require two recent independent reads on this exact chart, even when
      // the last synchronous label is temporarily absent.
      val proof=manualTfProof786
      if(proof==null || proof.pair!=pair || proof.generation!=chartIdentityGeneration560 ||
          proof.reads<2 || now-proof.wall !in 0L..6000L)return "M5 NECITIT"
      if(manualTfConflict && proof.wall<=tfConflictAt772)return "M5 CONFLICT"
      return null
    }
    if(manualTfConflict)return "M5 CONFLICT"
    if(tf!="M5" && (currentPair(now)!=pair || cfM5At713<=0L || now-cfM5At713 !in 0L..TF_STALE_MS || selectedTimeframe!="M5"))return "M5 NECITIT"
    return null
  }
  private fun requestDemoDiagnostic732(side:String,singleTap783:Boolean=false) {
    if(side!="BUY" && side!="SELL")return
    if(diagnosticDispatch775 || (!singleTap783 && diagnosticPanel775?.visibility!=View.VISIBLE))return
    // Check eligibility before pausing automatic execution for a deliberate TEST.
    val now=System.currentTimeMillis()
    val tick=android.os.SystemClock.elapsedRealtime()
    val pair=TouchTestService.readVisibleDemoPair() ?: "NEIDENTIFICAT"
    val arm=DiagnosticArm732(side,pair,marketEpoch,chartIdentityGeneration560,tick)
    diagnosticArm732=null
    fun status(message:String) {
      liveDemoStatus724=message
      diagnosticStatus733=message
      diagnosticStatusUntil733=android.os.SystemClock.elapsedRealtime()+15000L
      touchProbeStatus?.text=message
      updateOverlay("AȘTEAPTĂ",cfStatus713,liveDemoStatus724)
    }
    cfDiagnostic717(pair,now,tick,"LIVE_DEMO_TEST_TOUCH_"+side)
    val identity776=diagnosticIdentity776(now,pair)
    if(identity776!=null) {
      status("TEST BLOCAT • "+identity776)
      Toast.makeText(this,"TEST BLOCAT: "+identity776,Toast.LENGTH_LONG).show()
      cfDiagnostic717(pair,now,tick,"LIVE_DEMO_TEST_REJECT_IDENTITY_"+identity776);return
    }
    if(singleTap783 && !simpleDockFits783) {
      status("TEST BLOCAT • SPAȚIU / BUTOANE NECONFIRMATE")
      Toast.makeText(this,liveDemoStatus724,Toast.LENGTH_LONG).show()
      cfDiagnostic717(pair,now,tick,"SA794_TEST_BLOCK_DOCK")
      return
    }
    // Use direct broker chart reconciliation only. A single tap cannot bypass
    // the two-read expiry/position checks or the persisted one-order lock.
    if(directChartProof790 && autoDemoSessionConsumed) {
      val pkg=TouchTestService.activeDemoExecutorPackageForReview()
      recoverExplicitChartZero746(tick,pkg) ?: recoverSimpleExpiredDemo757(tick,pkg)
    }
    if(autoDemoSessionConsumed || getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE).getBoolean("attempted",false) ||
       tradePositionGate.state()!=TradePositionGate.State.READY ||
       demoRecoveryLedger.verifiedOpenPositionId429()!=null) {
      status("TEST BLOCAT • POZIȚIA ANTERIOARĂ NECONFIRMATĂ")
      Toast.makeText(this,"Test blocat: verificarea poziției anterioare nu este completă",Toast.LENGTH_LONG).show()
      cfDiagnostic717(pair,now,tick,"LIVE_DEMO_TEST_REJECT_PREVIOUS_POSITION")
      return
    }
    // Opening TEST and selecting one explicit direction is the authorization.
    // No second direction press and no retry on ambiguity.
    cfDiagnostic717(pair,now,tick,"LIVE_DEMO_TEST_SINGLE_TAP779_"+side)
    // A one-shot TEST must not silently switch a previously enabled AUTO off
    // forever. Restore only its pending intent after this dispatch is finished.
    val resumeAuto794=liveDemoEnabled724 || liveDemoAutoPending726
    // Never queue a strategy signal: the test runs once after the menu closes.
    liveDemoEnabled724=false
    liveDemoAutoPending726=false
    diagnosticDispatch775=true
    diagnosticPanel775?.visibility=View.GONE
    status("TEST $side • VERIFIC QT DEMO")
    mainHandler.postDelayed({
      val freshTick=android.os.SystemClock.elapsedRealtime()
      if(liveDemoEnabled724 || liveDemoAutoPending726 || arm.epoch!=marketEpoch ||
          arm.generation!=chartIdentityGeneration560 || freshTick-tick !in 0L..10_000L ||
          diagnosticIdentity776(System.currentTimeMillis(),pair)!=null) {
        status("TEST BLOCAT • DATE / CONT SCHIMBATE")
        cfDiagnostic717(pair,System.currentTimeMillis(),freshTick,"LIVE_DEMO_TEST_REJECT_STALE_OR_IDENTITY")
      } else {
        cfDiagnostic717(pair,System.currentTimeMillis(),freshTick,"LIVE_DEMO_TEST_REQUEST_"+side)
        sendLiveDemo724(CandleForceCore.LiveEntry(pair,side,arm.epoch,tick),arm.generation,true)
        status(liveDemoStatus724)
      }
      Toast.makeText(this@ScalpOverlayService,liveDemoStatus724,Toast.LENGTH_LONG).show()
      diagnosticDispatch775=false
      if(resumeAuto794 && !manualOnly784 && !shuttingDown && mediaProjection!=null) {
        if(realAccountSafetyStop517 || TouchTestService.realFxAccountVisible())
          resumeAfterChooser771=true
        else if(!accountRecheckPending)liveDemoAutoPending726=true
        // New strategy evidence only. Existing persisted position lock remains.
        wickTracker764.reset()
      }
    },350L)
  }

  private fun sendLiveDemo724(entry:CandleForceCore.LiveEntry, generation:Long, diagnostic732:Boolean=false) {
    // All ML Kit callbacks run on main. No retry, queued signal, or fallback tap.
    if(manualOnly784 && !diagnostic732)return // fail closed: only explicit TEST can place a Demo order
    if(explicitReturnRunning794)return
    val pair=entry.instrument
    fun entryIdentity776():Boolean = if(diagnostic732)
      diagnosticIdentity776(System.currentTimeMillis(),pair)==null
      else cfIdentity713(System.currentTimeMillis(),pair) &&
        diagnosticIdentity776(System.currentTimeMillis(),pair)==null
    // Only the confirmed manual test may use a longer fixed authorization
    // window. No stale strategy signal, retry, or refreshed timestamp.
    fun freshEntry778():Boolean = android.os.SystemClock.elapsedRealtime()-entry.tick in
      0L..(if(diagnostic732)10_000L else 1200L)
    val prefs=getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE)
    fun reject(reason:String){
      if(!diagnostic732)cfCore713.rejectLiveEntry(entry)
      liveDemoStatus724="FĂRĂ ORDIN • "+reason
      cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),
        (if(diagnostic732)"LIVE_DEMO_TEST_REJECT_" else "LIVE_DEMO_REJECT_")+reason)
    }
    if(diagnostic732) {
      if(liveDemoEnabled724 || liveDemoAutoPending726 || !diagnosticDispatch775) {
        reject("TEST / AUTO");return
      }
    } else {
      if(!liveDemoEnabled724 || diagnosticDispatch775){reject("AUTO_OFF / TEST");return}
    }
    if(!simpleDockFits783){reject("PANOU SUB BUY/SELL NECONFIRMAT");return}
    if(chartFooterProbe753){reject("VERIFICARE POZIȚII");return}
    if(audioOptions710?.visibility==View.VISIBLE){reject("MENIU DESCHIS");return}
    if(reviewUntil734>0L || reviewChildren735!=null){reject("VERIFICARE ISTORIC");return}
    if(entry.epoch!=marketEpoch || generation!=chartIdentityGeneration560 ||
        !freshEntry778() ||
        !entryIdentity776() || realAccountSafetyStop517 ||
        accountRecheckPending || fxRotationTradePaused516 || closedHistoryInspectionInProgress ||
        !TouchTestService.isPreferredFxPair517(pair)) {
      reject("IDENTITATE / CADRU");return
    }
    if(prefs.getBoolean("attempted",false)) {reject("ORDIN ANTERIOR NECONFIRMAT");return}
    if(getSharedPreferences(sell404TestPrefs,Context.MODE_PRIVATE).getBoolean("attempted",false)) {
      reject("TEST SELL VECHI NECONFIRMAT");return
    }
    if(demoRecoveryLedger.verifiedOpenPositionId429()!=null) {reject("ID OPEN ACTIV");return}
    if(tradePositionGate.state()!=TradePositionGate.State.READY) {reject("GARDĂ "+tradePositionGate.state());return}
    if(autoDemoSessionConsumed) {reject("SESIUNE ANTERIOARĂ BLOCATĂ");return}
    val badge728=readDemoBadgeForEffect512()
    if(badge728==null) {reject("INDICATOR NECITIT");return}
    if(badge728>0) {reject("INDICATOR POZIȚII ACTIV");return}
    if(visualPayoutVeto766(pair)){reject("PAYOUT OPTIC SUB 92%");return}
    val order=TouchTestService.readBrokerDemoOrder476(pair)
    val pkg=TouchTestService.activeDemoExecutorPackageForReview()
    val preflight=TouchTestService.inspectBrokerDemoOrder488(pair,currentOverlayBounds488())
    if(preflight.contains("PANOU PESTE")) {
      reject("OVERLAY INTERSECTEAZĂ BUTONUL • MUTĂ PANOU DIN ANTET");return
    }
    if(order==null || order.second !in 92..100 || order.first<=0L || pkg==null ||
        !preflight.startsWith("PREGĂTIT AUTO DEMO") ||
        !TouchTestService.confirmedThreeMinuteDemoExpiry651()) {
      reject(preflight.take(100));return
    }
    if(if(diagnostic732) (liveDemoEnabled724 || liveDemoAutoPending726 || !diagnosticDispatch775) else !liveDemoEnabled724) {
      reject("MOD SCHIMBAT");return
    }
    if(!freshEntry778()){reject(if(diagnostic732)"TEST EXPIRAT" else "SEMNAL EXPIRAT");return}
    if(!entryIdentity776() || generation!=chartIdentityGeneration560 || entry.epoch!=marketEpoch) {
      reject("IDENTITATE SCHIMBATĂ");return
    }
    if(!freshEntry778()){reject(if(diagnostic732)"TEST EXPIRAT" else "SEMNAL EXPIRAT");return}
    if(!tradePositionGate.beginAttempt()){reject("GARDĂ "+tradePositionGate.state());return}
    val attemptedWall=System.currentTimeMillis()
    if(!prefs.edit().putBoolean("attempted",true).putBoolean("liveDemo724",true)
        .putString("expectedPair429",pair).putString("expectedPackage429",pkg)
        .putString("expectedSide437",entry.side).putLong("expectedStakeCents429",order.first)
        .putInt("expectedPayout429",order.second).putBoolean("brokerStake476",true)
        .putLong("expectedExpiryMs703",TREND_EXPIRY_MS_703)
        .putLong("attemptedAt429",android.os.SystemClock.elapsedRealtime())
        .putLong("attemptedWallAt454",attemptedWall).commit()){
      tradePositionGate.cancelBeforeDispatch();reject("BLOCARE NESALVATĂ");return
    }
    autoDemoSessionConsumed=true
    chartEntryWall742=attemptedWall;chartEntryEpoch742=entry.epoch
    chartSingleOpenAttempt742=-1L;chartMultipleAttempt745=-1L;chartOpenReadAttempt745=-1L;chartResultProof743=null;chartClearAttempt742=-1L;chartClearRead742=0L
    var callbackSeen737=false
    val result=try {
      if((if(diagnostic732) (liveDemoEnabled724 || liveDemoAutoPending726) else !liveDemoEnabled724) || !entryIdentity776() ||
          generation!=chartIdentityGeneration560)
        "PRECHECK_NO_GESTURE: IDENTITATE SCHIMBATĂ"
      else TouchTestService.pressVerifiedDemoStakeOnce429(entry.side,pair,order.first,order.second,
        requireExpiry649=true,liveDemo724=true,signalTick724=entry.tick,
         manualTest778=diagnostic732,
         manualGuard778=if(diagnostic732) ({ diagnosticDispatch775 && !liveDemoEnabled724 &&
           !liveDemoAutoPending726 && generation==chartIdentityGeneration560 &&
           entry.epoch==marketEpoch && freshEntry778() && entryIdentity776() }) else null,
         overlayBounds737={ overlayView?.takeIf { it.isAttachedToWindow && it.visibility==View.VISIBLE }?.let { currentOverlayBounds488() }?.takeUnless { it.isEmpty } },
         gestureFeedback737={ feedback ->
           callbackSeen737=true
           if (!shuttingDown && prefs.getBoolean("attempted",false) && prefs.getLong("attemptedWallAt454",-1L)==attemptedWall) {
             cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_DEMO_"+entry.side+"_"+feedback)
             val delivered770=feedback=="ANDROID_COMPLETED" || feedback=="ACCESSIBILITY_CLICK_ACCEPTED"
             liveDemoStatus724=if(delivered770) "GEST FINALIZAT ANDROID • ORDIN ÎNCĂ NECONFIRMAT" else "GEST ANULAT ANDROID • FĂRĂ REPETARE"
             if(diagnostic732){diagnosticStatus733=liveDemoStatus724;diagnosticStatusUntil733=android.os.SystemClock.elapsedRealtime()+15000L}
             if(delivered770) {
               androidAcceptedAttempt787=attemptedWall
               // Sound is independent of broker confirmation, and never authorizes a tap.
               // Manual TEST sound only after broker-visible confirmation.
               if(!diagnostic732)try { playLiveGestureAudio741(entry.side,attemptedWall) } catch(_:Throwable) {}
               if(!directChartProof790)verifyNewVisualDemoBadge512(pair,attemptedWall,badge728)
             }
           }
         })
    } catch(_:Throwable) { "GEST ANDROID NECONFIRMAT • FĂRĂ REPETARE" }
    if(result.startsWith("PRECHECK_NO_GESTURE:")){
      if(prefs.edit().putBoolean("attempted",false).remove("liveDemo724").commit() &&
          tradePositionGate.cancelBeforeDispatch()){
        autoDemoSessionConsumed=false
        if(!diagnostic732)cfCore713.rejectLiveEntry(entry)
      }
      else tradePositionGate.uncertainResult()
    }else{
      tradePositionGate.uncertainResult()
      if(directChartProof790)verifyNewVisualDemoBadge512(pair,attemptedWall,badge728)
      if(result.contains("TRANSMIS • AȘTEPT ID OPEN")){
        // SA740: observe the submitted gesture; recording is not order proof.
        try { startTradeDiagnosticRec618(pair,entry.side,diagnostic732) }
        catch(e:Throwable) { android.util.Log.w("ScalpAtlasRec618","Auto REC failed",e) }
        cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_DEMO_"+entry.side+"_ANDROID_SUBMITTED")
        mainHandler.postDelayed({
          if(!callbackSeen737 && !shuttingDown && prefs.getBoolean("attempted",false) && prefs.getLong("attemptedWallAt454",-1L)==attemptedWall) {
            cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),"LIVE_DEMO_"+entry.side+"_ANDROID_CALLBACK_TIMEOUT")
            liveDemoStatus724="GEST FĂRĂ RĂSPUNS ANDROID • FĂRĂ REPETARE"
            if(diagnostic732){diagnosticStatus733=liveDemoStatus724;diagnosticStatusUntil733=android.os.SystemClock.elapsedRealtime()+15000L}
          }
        },2500L)
      }
    }
    liveDemoStatus724=if(diagnostic732 && result.startsWith("PRECHECK_NO_GESTURE:"))
      "FĂRĂ GEST • "+result.removePrefix("PRECHECK_NO_GESTURE:").trim() else result
    cfDiagnostic717(pair,System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),
      (if(diagnostic732)"LIVE_DEMO_TEST_" else "LIVE_DEMO_")+result.take(100))
  }
  @Volatile private var cfM5At713 = 0L
  @Volatile private var cfSentBuy713 = -1
  @Volatile private var cfSentAt713 = 0L
  @Volatile private var cfSentEpoch713 = -1L
  private fun cfSentiment713(result: com.google.mlkit.vision.text.Text, copy: Bitmap, now:Long) {
    val pattern=Regex("""^(100|[0-9]{1,2})\s*%$""")
    val values=result.textBlocks.flatMap{it.lines}.flatMap{it.elements}.mapNotNull{e->
      val b=e.boundingBox ?: return@mapNotNull null
      val x=b.centerX().toFloat()/copy.width;val y=b.centerY().toFloat()/copy.height
      if(y !in 0.62f..0.74f || (x>0.16f && x<0.85f))return@mapNotNull null
      val n=pattern.matchEntire(e.text.trim())?.groupValues?.getOrNull(1)?.toIntOrNull()
        ?:return@mapNotNull null
      Triple(x,y,n)
    }
    val l=values.filter{it.first<=0.16f}.distinct()
    val r=values.filter{it.first>=0.85f}.distinct()
    if(l.size==1&&r.size==1&&kotlin.math.abs(l[0].second-r[0].second)<=0.015f&&
      l[0].third+r[0].third==100){
      cfSentBuy713=l[0].third;cfSentAt713=now;cfSentEpoch713=marketEpoch
    }else{cfSentBuy713=-1;cfSentAt713=0L}
  }
  @Volatile private var cfM5First713 = 0L
  @Volatile private var tfConflictAt772 = 0L
  private fun rejectM5Evidence772(at:Long) {
    tfConflictAt772=maxOf(tfConflictAt772,at)
    manualTfProof786=null
    cfM5At713=0L;cfM5First713=0L;tfVerified=false;confirmedTfAt=0L
    manualTfConflict=true
    pendingTf=null;pendingTfCount=0;pendingTfAt=0L
    cfCore713.invalidate("M5 CONFLICT • CADRE NOI")
  }
  private fun cfTimeframe713(found: String, at: Long) {
    if(at<cfM5First713 || at<cfM5At713)return
    if(found!="M5"){cfM5At713=0L;cfM5First713=0L;return}
    if(cfM5First713<=0L || at-cfM5First713>9000L){cfM5First713=at;return}
    if(at-cfM5First713>=400L){cfM5At713=at;cfM5First713=at}
  }
  @Volatile private var cfBusy713 = false
  @Volatile private var cfPriceOnlyRetry719 = false
  @Volatile private var cfLastAttempt713 = 0L
  @Volatile private var cfLastTimerAttempt727 = -3000L
  @Volatile private var cfLastAccepted713 = 0L
  @Volatile private var cfStatus713 = "CF • AȘTEPT GRAFIC QT DEMO"
  private val cfRecognizer713 by lazy {
    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
  }

  private fun cfIdentityReason725(now: Long, pair: String): String? = when {
    shuttingDown || mediaProjection == null -> "CAPTURE_OFF"
    historyPageVisible433 -> "HISTORY"
    fxRotationNavigating || rotationConfirmPending774 || TouchTestService.fxListVisible(false) -> "ROTATING"
    TouchTestService.realFxAccountVisible() || !TouchTestService.demoFxAccountInForeground() -> "DEMO_UNCONFIRMED_"+TouchTestService.demoIdentityDiagnostic755()
    manualTfConflict -> "M5_CONFLICT"
    cfM5At713<=0L || now-cfM5At713 !in 0L..TF_STALE_MS || selectedTimeframe != "M5" -> "M5_UNCONFIRMED"
    directChartProof790 && manualTfProof786?.let { it.pair==pair && it.generation==chartIdentityGeneration560 &&
        it.reads>=2 && now-it.wall in 0L..6000L && it.wall>tfConflictAt772 }!=true -> "M5_UNCONFIRMED"
    pair == "NEIDENTIFICAT" || !pairReady(now) || currentPair(now)!=pair -> "PAIR_STABILIZING"
    TouchTestService.readVisibleDemoPair()!=pair -> "PAIR_UNCONFIRMED"
    else -> null
  }
  private fun cfIdentity713(now: Long, pair: String): Boolean = cfIdentityReason725(now,pair)==null

  // SA715: a real price badge can be inset in an Android capture. Scan the
  // full right chart band, not a narrow strip at a hardcoded frame edge.
  @Volatile private var cfBadgeDiagnostic715="0/0"
  private fun cfPriceBadge713(frame: Bitmap): Rect? {
    val w=frame.width;val h=frame.height
    if(w<240 || h<450 || h<w){cfBadgeDiagnostic715="DIM";return null}
    val x0=(w*.65f).toInt()
    val y0=(h*.135f).toInt()
    val y1=(h*.735f).toInt()
    val sw=w-x0;val sh=y1-y0
    val px=IntArray(sw*sh)
    frame.getPixels(px,0,sw,x0,y0,sw,sh)
    val b=CandleForceCore.findQuoteBadge(px,sw,sh,x0,y0,w,h)
    cfBadgeDiagnostic715="${b.bands}/${b.candidates}"
    if(!b.found())return null
    return Rect((b.left-2).coerceAtLeast(0),(b.top-2).coerceAtLeast(0),
      (b.right+2).coerceAtMost(w),(b.bottom+2).coerceAtMost(h))
  }

  // Different contrast curves for the blue live badge and the slate timer.
  // OCR sees dark glyphs on a white field, with no price-axis distractors.
  private fun cfMonochrome714(frame:Bitmap,area:Rect,scale:Int,price:Boolean):Bitmap {
    val dst=Bitmap.createBitmap(area.width()*scale,area.height()*scale,Bitmap.Config.ARGB_8888)
    Canvas(dst).drawBitmap(frame,area,Rect(0,0,dst.width,dst.height),Paint(Paint.FILTER_BITMAP_FLAG))
    val q=IntArray(dst.width*dst.height)
    dst.getPixels(q,0,dst.width,0,0,dst.width,dst.height)
    for(i in q.indices)q[i]=CandleForceCore.contrastInk(q[i],price)
    dst.setPixels(q,0,dst.width,0,0,dst.width,dst.height)
    return dst
  }

  // SA717: diagnostic rows are separate from accepted quotes.
  private fun cfDiagnostic717(pair:String,wall:Long,tick:Long,reason:String) {
    cfCore713.diagnostic(pair,wall,tick,reason)
    maybeCfCheckpoint716()
  }

  // SA744: independent read-only rotation observer, no order/entry calls.
  private data class RotationTarget744(val pair:String,val generation:Long,val epoch:Long,val started:Long)
  private data class RotationEvidence744(val target:RotationTarget744,val run:Int,val tick:Long,val reads:Int)
  @Volatile private var rotationTarget744:RotationTarget744?=null
  @Volatile private var rotationEvidence744:RotationEvidence744?=null
  @Volatile private var lastRotationRead744=0L
  private fun observeRotation744(frame:Bitmap) {
    val target=rotationTarget744?:return
    val tick=android.os.SystemClock.elapsedRealtime()
    if(tick-target.started !in 300L..12000L || tick-lastRotationRead744<600L ||
        fxRotationNavigating || historyPageVisible433 || manualTfConflict || selectedTimeframe!="M5" ||
        target.generation!=chartIdentityGeneration560 || target.epoch!=marketEpoch ||
        !TouchTestService.demoFxAccountInForeground() || TouchTestService.realFxAccountVisible() ||
        TouchTestService.fxListVisible(false) || TouchTestService.readVisibleDemoPair()!=target.pair)return
    lastRotationRead744=tick
    val badge=cfPriceBadge713(frame)?:return
    val w=frame.width;val h=frame.height
    val top=(h*.17f).toInt();val bottom=(h*.62f).toInt()
    val pixels=IntArray(w*(bottom-top))
    frame.getPixels(pixels,0,w,0,top,w,bottom-top)
    val body=CandleForceCore.findLiveBody(pixels,w,bottom-top,badge.centerY()-top,
      (badge.right-w*.06f).toInt(),true)
    val run=body?.rotationRun744 ?: Int.MIN_VALUE
    if(rotationTarget744!=target || target.generation!=chartIdentityGeneration560 ||
        target.epoch!=marketEpoch || fxRotationNavigating ||
        TouchTestService.readVisibleDemoPair()!=target.pair)return
    if(run==Int.MIN_VALUE){rotationEvidence744=null;return}
    val prior=rotationEvidence744
    val reads=if(prior!=null && prior.target==target && prior.run==run &&
      tick-prior.tick in 300L..2500L) (prior.reads+1).coerceAtMost(2) else 1
    rotationEvidence744=RotationEvidence744(target,run,tick,reads)
  }

  // SA791: live directional sequence 2–5; independent of price OCR and CSV.
  // Keep the existing identity gate and route through the same verified Demo executor.
  private fun observeWick764(frame:Bitmap,wall:Long) {
    val tick=android.os.SystemClock.elapsedRealtime()
    if(tick-lastWickRead764<500L)return
    lastWickRead764=tick
    val pair=currentPair(wall)
    val epoch=marketEpoch;val generation=chartIdentityGeneration560
    if(!pressureVirtual722 || cfIdentityReason725(wall,pair)!=null ||
        realAccountSafetyStop517 || accountRecheckPending || fxRotationTradePaused516 ||
        chartFooterProbe753 || reviewUntil734>0L || reviewChildren735!=null ||
        autoDemoSessionConsumed || tradePositionGate.state()!=TradePositionGate.State.READY ||
        getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE).getBoolean("attempted",false)) {
      wickTracker764.reset();return
    }
    val badge=try{cfPriceBadge713(frame)}catch(_:Throwable){null}
    if(badge==null){wickTracker764.observe(pair,epoch,generation,tick,null);return}
    val body=try{
      val w=frame.width;val h=frame.height
      val top=(h*.17f).toInt();val bottom=(h*.62f).toInt()
      val pixels=IntArray(w*(bottom-top))
      frame.getPixels(pixels,0,w,0,top,w,bottom-top)
      CandleForceCore.findSequenceWick791(pixels,w,bottom-top,badge.centerY()-top,
        (badge.right-w*.06f).toInt())
    }catch(_:Throwable){null}
    // Discard a nonqualifying payout BEFORE feeding confirmation/deduplication.
    // The payout and Demo identity are checked again by the main-thread executor.
    val snapshotPayout=TouchTestService.readFxChartPayout(pair,false)?:-1
    // Record actual wick motor status, not the disabled legacy pressure signal.
    cfDiagnostic717(pair,wall,tick,when {
      body==null -> "WICK769_BODY_UNREADABLE"
      body.dynamic==null -> "WICK769_BODY_OK_NO_SETUP"
      snapshotPayout !in 92..100 || visualPayoutVeto766(pair) -> "WICK769_PAYOUT_BLOCKED"
      !body.dynamic.rejected -> "SEQ791_WAIT_WICK_1_TO_1_"+body.dynamic.sequence791
      else -> "WICK769_SETUP_OBSERVED_"+body.dynamic.sequence791
    })
    val entry=wickTracker764.observe(pair,epoch,generation,tick,if(liveDemoEnabled724 && snapshotPayout in 92..100 && !visualPayoutVeto766(pair))body else null)
    if(entry==null && !liveDemoAutoPending726)return
    mainHandler.post{
      if(shuttingDown || epoch!=marketEpoch || generation!=chartIdentityGeneration560 ||
        android.os.SystemClock.elapsedRealtime()-tick !in 0L..1200L ||
        !cfIdentity713(System.currentTimeMillis(),pair) || realAccountSafetyStop517 ||
        accountRecheckPending || fxRotationTradePaused516)return@post
      val payout=TouchTestService.readFxChartPayout(pair,false)?:-1
      if(liveDemoAutoPending726 && !diagnosticDispatch775 && !explicitReturnRunning794 && payout in 92..100 && !visualPayoutVeto766(pair) && body!=null){
        liveDemoAutoPending726=false
        liveDemoEnabled724=!manualOnly784
        liveDemoStatus724="AUTO ON • QT DEMO • 3 MIN"
        cfDiagnostic717(pair,System.currentTimeMillis(),tick,"LIVE_AUTO_ARM_DEMO_WICK764")
      }
      if(entry!=null && !liveDemoEnabled724)
        cfDiagnostic717(pair,System.currentTimeMillis(),tick,"WICK782_ENTRY_BLOCKED_AUTO_OFF_"+entry.side)
      if(entry!=null && liveDemoEnabled724 && payout in 92..100 && !visualPayoutVeto766(pair)){
        cfDiagnostic717(pair,System.currentTimeMillis(),tick,"SEQ791_"+entry.side)
        sendLiveDemo724(entry,generation)
      }
    }
  }

  private data class ManualTfProof786(val pair:String,val generation:Long,val wall:Long,val reads:Int)
  @Volatile private var manualTfProof786:ManualTfProof786?=null
  // Independent samples from the broker accessibility reader and the
  // existing screen OCR. Missing labels do not erase fresh evidence;
  // identity changes or an explicit non-M5 observation always invalidate it.
  @Synchronized private fun recordManualTf787(pair:String,generation:Long,wall:Long,tf:String?) {
    if(generation!=chartIdentityGeneration560 || tf==null)return
    if(tf!="M5"){manualTfProof786=null;rejectM5Evidence772(wall);return}
    if(wall<=tfConflictAt772)return
    val prior=manualTfProof786
    if(prior!=null && prior.pair==pair && prior.generation==generation &&
       wall-prior.wall in 0L..999L)return
    if(prior!=null && wall<prior.wall)return
    manualTfProof786=ManualTfProof786(pair,generation,wall,
      if(prior!=null && prior.pair==pair && prior.generation==generation &&
        wall-prior.wall in 1000L..6000L && prior.wall>tfConflictAt772) 2 else 1)
    if(manualTfProof786?.reads==2) {
      // The exact same pair/generation-bound M5 proof serves TEST and AUTO.
      cfM5At713=wall;cfM5First713=wall
      selectedTimeframe="M5";tfVerified=true;confirmedTfAt=wall
      manualTfConflict=false
    }
  }

  // Only broker identity and payout telemetry, no price/body motor.
  private var directTelemetryAt790=0L
  private fun observeManual784(wall:Long) {
    val tick=android.os.SystemClock.elapsedRealtime()
    if(tick-directTelemetryAt790<2500L)return
    directTelemetryAt790=tick
    val pair=TouchTestService.readVisibleDemoPair() ?: "NEIDENTIFICAT"
    val valid=!realAccountSafetyStop517 && !accountRecheckPending && !fxRotationNavigating &&
        !historyPageVisible433 && !rotationConfirmPending774 && TouchTestService.demoFxAccountInForeground() &&
        !TouchTestService.realFxAccountVisible() && TouchTestService.isPreferredFxPair517(pair)
    if(!valid)manualTfProof786=null
    else recordManualTf787(pair,chartIdentityGeneration560,wall,TouchTestService.readVisibleDemoTimeframe752(pair))
    val reason=diagnosticIdentity776(wall,pair)
    if(reason!=null){cfDiagnostic717(pair,wall,tick,"TEST784_BLOCK_"+reason);return}
    val payout=TouchTestService.readFxChartPayout(pair,false)
    cfDiagnostic717(pair,wall,tick,"TEST784_M5_DEMO_PAYOUT_"+(payout?.toString()?:"UNKNOWN"))
  }

  private fun cfFrame713(frame: Bitmap, wall: Long) {
    if(!cfCollect720 || cfCore713.full())return
    val attemptTick=android.os.SystemClock.elapsedRealtime()
    if(cfBusy713 || attemptTick-cfLastAttempt713<CandleForceCore.LIVE_SAMPLE_MS)return
    cfLastAttempt713=attemptTick
    val pair=currentPair(wall)
    val identityReason725=cfIdentityReason725(wall,pair)
    // Only the user-authorized LIVE projection can request this one-time
    // automatic arm. Real account visibility cancels it; pause stays paused.
    if(pressureVirtual722 && TouchTestService.realFxAccountVisible()){
      resumeAfterChooser771 = resumeAfterChooser771 || liveDemoEnabled724 || liveDemoAutoPending726
      liveDemoAutoPending726=false
      liveDemoEnabled724=false
      liveDemoStatus724="AUTO OFF • QT REAL BLOCAT"
    }
    if(identityReason725!=null){
      cfDiagnostic717(pair,wall,attemptTick,"IDENTITY_"+identityReason725)
      cfCore713.invalidate("M5 / DEMO / PERECHE NECONFIRMATĂ")
      cfStatus713="CF • VERIFIC M5 ȘI QT DEMO"
      return
    }
    val badge=try{cfPriceBadge713(frame)}catch(_:Throwable){cfBadgeDiagnostic715="ERR";null}
    if(badge==null){
      cfDiagnostic717(pair,wall,android.os.SystemClock.elapsedRealtime(),"QUOTE_BADGE_UNREADABLE")
      if(wall-cfLastAccepted713>2500L)cfStatus713="CF • ETICHETĂ B/C "+cfBadgeDiagnostic715
      return
    }
    val epoch=marketEpoch
    val generation=chartIdentityGeneration560
    val tick=android.os.SystemClock.elapsedRealtime()
    // Direct native optical read of closed staircase pivots and the live body;
    // no sentiment values or WebView history. Fixed crop prevents a changing chart denominator.
    val liveBody723=if(pressureVirtual722) try {
      val w=frame.width;val h=frame.height
      val top=(h*.17f).toInt();val bottom=(h*.62f).toInt()
      val pixels=IntArray(w*(bottom-top))
      frame.getPixels(pixels,0,w,0,top,w,bottom-top)
      CandleForceCore.findLiveBody(pixels,w,bottom-top,badge.centerY()-top,
        (badge.right-w*.06f).toInt(), true,true)
    }catch(_:Throwable){null} else null
    // On a rejected composite OCR, retry on the NEXT fresh frame using a
    // price-only bitmap. Alternate with full timer reads; never replay a quote.
    val retryPrice719=cfPriceOnlyRetry719
    // Keep timer OCR as a periodic boundary observation, not a per-frame
    // dependency. Interleave smaller, fresh price/body captures.
    // SA782: keep fresh timer OCR frequent even after repeated price-only
    // retries. Do not invent countdown values or change the wick strategy.
    val priceOnly719=if(pressureVirtual722)
      tick-cfLastTimerAttempt727<1250L
    else retryPrice719
    if(!priceOnly719)cfLastTimerAttempt727=tick
    cfPriceOnlyRetry719=false
    // SA767: scale by glyph height even when the blue price line widens the badge.
    val scale=max((420f/badge.width()).roundToInt(),(72f/badge.height()).roundToInt()).coerceIn(2,6)
    // SA721 video 25547: the detector can include the thin price line and
    // overestimate badge width. Keep the wide proven OCR crop; locate the
    // countdown relative to the stable RIGHT edge, not the variable left edge.
    val timerArea=Rect((badge.left-frame.width*.28f).toInt().coerceAtLeast(0),
      max((frame.height*.135f).toInt(),(badge.top-frame.height*.055f).toInt()),
      (badge.right+frame.width*.04f).toInt().coerceAtMost(frame.width),
      (badge.bottom+frame.height*.060f).toInt().coerceAtMost((frame.height*.735f).toInt()))
    val timerMinX721=badge.right-frame.width*.37f
    val timerMaxX721=badge.right-frame.width*.06f
    val timerScale=(640f/timerArea.width()).roundToInt().coerceIn(2,3)
    val pad=24
    val priceHeight=badge.height()*scale
    val priceWidth=badge.width()*scale
    val rawTop=pad
    val rawBottom=rawTop+priceHeight
    val monoTop=rawBottom+pad*2
    val monoBottom=monoTop+priceHeight
    val timerTop=monoBottom+pad*2
    val timerHeight=timerArea.height()*timerScale
    val timerMonoTop=timerTop+timerHeight+pad*2
    val crop=try{
      val priceImage=cfMonochrome714(frame,badge,scale,true)
      try {
        if(priceOnly719) {
          val c=Bitmap.createBitmap(priceWidth+2*pad,monoBottom+pad,Bitmap.Config.ARGB_8888)
          val canvas=Canvas(c);canvas.drawColor(Color.WHITE)
          canvas.drawBitmap(frame,badge,Rect(pad,rawTop,pad+priceWidth,rawBottom),Paint(Paint.FILTER_BITMAP_FLAG))
          canvas.drawBitmap(priceImage,pad.toFloat(),monoTop.toFloat(),null)
          c
        } else {
        val timerImage=cfMonochrome714(frame,timerArea,timerScale,false)
        try {
          val c=Bitmap.createBitmap(max(priceImage.width,timerImage.width)+2*pad,
            timerMonoTop+timerImage.height+pad,Bitmap.Config.ARGB_8888)
          val canvas=Canvas(c);canvas.drawColor(Color.WHITE)
          // Both images are from the same exact badge and capture timestamp.
          canvas.drawBitmap(frame,badge,Rect(pad,rawTop,pad+priceWidth,rawBottom),Paint(Paint.FILTER_BITMAP_FLAG))
          canvas.drawBitmap(priceImage,pad.toFloat(),monoTop.toFloat(),null)
          canvas.drawBitmap(frame,timerArea,Rect(pad,timerTop,pad+timerImage.width,timerTop+timerImage.height),Paint(Paint.FILTER_BITMAP_FLAG))
          canvas.drawBitmap(timerImage,pad.toFloat(),timerMonoTop.toFloat(),null)
          c
        } finally {timerImage.recycle()}
        }
      } finally {priceImage.recycle()}
    }catch(_:Throwable){cfDiagnostic717(pair,wall,tick,"OCR_CROP_ERROR");cfStatus713="CF • CADRU OCR NECITIBIL";return}
    cfBusy713=true
    try { cfRecognizer713.process(InputImage.fromBitmap(crop,0))
      .addOnSuccessListener { result ->
        try {
        val now=System.currentTimeMillis()
        if(epoch!=marketEpoch || generation!=chartIdentityGeneration560 || !cfIdentity713(now,pair)){
          cfDiagnostic717(pair,wall,tick,"IDENTITY_CALLBACK_REJECTED")
          cfCore713.invalidate("CADRU EXPIRAT / ALTĂ PERECHE")
          return@addOnSuccessListener
        }
        // A slow OCR result is discarded, not a quote and not an identity change.
        // The core still enforces the unchanged maximum 2500 ms quote gap.
        val ocrAge=android.os.SystemClock.elapsedRealtime()-tick
        if(ocrAge !in 0L..2500L){
          cfDiagnostic717(pair,wall,tick,"OCR_FRAME_EXPIRED_MS="+ocrAge)
          return@addOnSuccessListener
        }
        val lines=result.textBlocks.flatMap{it.lines}
        fun readLabel(top:Int,bottom:Int):String {
          val priceLines=lines.filter { line ->
            val box=line.boundingBox ?: return@filter false
            box.centerY() in (top-pad/2)..(bottom+pad/2)
          }.sortedBy{it.boundingBox?.left ?: 0}
          val centers=priceLines.mapNotNull{it.boundingBox?.centerY()}
          if(centers.isEmpty() || (centers.maxOrNull()!!-centers.minOrNull()!!) > max(8,priceHeight/5))return ""
          return priceLines.joinToString(" "){it.text}
        }
        val raw=readLabel(rawTop,rawBottom)
        val mono=readLabel(monoTop,monoBottom)
        // Never guess or prefer one of two contradictory decimal prices.
        val quote=CandleForceCore.agreePrice(raw,mono)
        val timerLines=lines.filter{(it.boundingBox?.centerY() ?: -1)>=timerTop}
        fun timerCandidate721(text:String, box:Rect?):Int {
          if(box==null)return -1
          val centerX=timerArea.left+(box.centerX()-pad).toFloat()/timerScale
          if(centerX<timerMinX721 || centerX>timerMaxX721)return -1
          val imageTop=if(box.centerY()>=timerMonoTop)timerMonoTop else timerTop
          val centerY=timerArea.top+(box.centerY()-imageTop).toFloat()/timerScale
          // The timer is near the active price level, never the order expiry.
          if(centerY !in (badge.top-frame.height*.035f)..(badge.bottom+frame.height*.035f))return -1
          return CandleForceCore.parseCountdown(text)
        }
        val timers=timerLines.flatMap{line->
          listOf(timerCandidate721(line.text,line.boundingBox))+
            line.elements.map{timerCandidate721(it.text,it.boundingBox)}
        }.filter{it>=0}.distinct()
        if(quote==null){
          // Retry unreadable price-only frames too, but let the periodic timer
          // run on the next frame once the timer interval has elapsed.
          if(!priceOnly719 || tick-cfLastTimerAttempt727<2500L) cfPriceOnlyRetry719=true
          val a=CandleForceCore.parsePrice(raw);val b=CandleForceCore.parsePrice(mono)
          val why=if(a!=null && b!=null && a!=b)"CONFLICT" else "UNREADABLE"
          cfDiagnostic717(pair,wall,tick,"QUOTE_OCR_REJECTED_"+why)
          if(now-cfLastAccepted713>2500L) {
            fun short(s:String)=s.filter{it.isLetterOrDigit() || it=='.' || it==',' || it==':'}.take(10).ifEmpty{"-"}
            cfStatus713="CF • OCR A:"+short(raw)+" B:"+short(mono)
          }
          return@addOnSuccessListener
        }
        if(retryPrice719)cfDiagnostic717(pair,wall,tick,"PRICE_ONLY_RETRY_ACCEPTED")
        else if(priceOnly719)cfDiagnostic717(pair,wall,tick,"LIVE_PRICE_BODY_FRAME")
        else if(timers.size>1)cfDiagnostic717(pair,wall,tick,"M5_TIMER_AMBIGUOUS")
        else if(timers.isEmpty())cfDiagnostic717(pair,wall,tick,"M5_TIMER_NO_OCR_CANDIDATE")
        val payout=TouchTestService.readFxChartPayout(pair,false) ?: -1
        val before=cfCore713.quoteCount()
        cfStatus713=cfCore713.ingestLive(pair,epoch,wall,tick,quote,
          payout,timers.singleOrNull() ?: -1,
          if(cfSentEpoch713==epoch)cfSentBuy713 else -1, wall-cfSentAt713,
          if(ocrAge<=1200L)liveBody723 else null)
        // Auto-arm once after fresh verified Demo data. No automatic rearm
        // after pause or Real; persisted position guards remain independent.
        if(liveDemoAutoPending726 && pressureVirtual722 && !realAccountSafetyStop517 &&
            !diagnosticDispatch775 && !explicitReturnRunning794 &&
            !accountRecheckPending && payout in 92..100 &&
            cfCore713.sampleReady(pair,epoch,android.os.SystemClock.elapsedRealtime()) &&
            cfIdentity713(System.currentTimeMillis(),pair)){
          liveDemoAutoPending726=false
          liveDemoEnabled724=!manualOnly784
          liveDemoStatus724="AUTO ON • QT DEMO • 3 MIN"
          cfDiagnostic717(pair,now,tick,"LIVE_AUTO_ARM_DEMO")
        }
        // Consume once even when OFF or blocked; never replay an older signal.
        cfCore713.takeLiveEntry(pair,epoch,tick)?.let{sendLiveDemo724(it,generation)}
        if(cfCore713.quoteCount()>before){
          cfLastAccepted713=wall
          // A CF quote never counts as a fresh trend analyzer result or entry frame.
          if(cfResearch713) { lastAnalysisResultAt=now;resultCount+=1 }
          maybeCfCheckpoint716()
        }
        if(cfResearch713) updateOverlay("AȘTEAPTĂ", "CF OBS", "FĂRĂ ORDINE")
        else if(pressureVirtual722) updateOverlay("AȘTEAPTĂ", cfStatus713, liveDemoStatus724)
        }catch(_:Throwable){if(epoch==marketEpoch && cfIdentity713(System.currentTimeMillis(),pair))cfDiagnostic717(pair,wall,tick,"OCR_CALLBACK_ERROR");cfStatus713="CF • OCR INVALID"}
      }
      .addOnFailureListener {
        if(epoch==marketEpoch && cfIdentity713(System.currentTimeMillis(),pair))cfDiagnostic717(pair,wall,tick,"OCR_FAILURE")
        if(System.currentTimeMillis()-cfLastAccepted713>2500L)cfStatus713="CF • OCR INDISPONIBIL"
      }
      .addOnCompleteListener {crop.recycle();cfBusy713=false}
    }catch(_:Throwable){crop.recycle();cfBusy713=false;cfDiagnostic717(pair,wall,tick,"OCR_START_FAILURE");cfStatus713="CF • OCR INDISPONIBIL"}
  }

  // SA716: persist observation data independently of whether a tap or toast
  // is delivered. A private atomic checkpoint survives process restarts.
  private val cfCsvLock716=Any()
  private val cfCsvAutoBusy716=AtomicBoolean(false)
  private val cfCsvManualBusy716=AtomicBoolean(false)
  @Volatile private var cfCsvButton716:TextView?=null
  @Volatile private var cfLastCheckpoint716=0L
  @Volatile private var cfLastPublic716=0L
  private val cfSession716 by lazy {cfCsvName716()}
  private fun cfCsvName716():String="ScalpAtlas_CF_"+java.text.SimpleDateFormat(
    "yyyyMMdd_HHmmss",java.util.Locale.US).format(java.util.Date())+"_"+
    java.util.UUID.randomUUID().toString().take(6)+".csv"
  private fun cfCsvDirectory716():File=File(filesDir,"candle_force_exports")
  private fun checkpointCf716(data:ByteArray){
    val dir=cfCsvDirectory716()
    if(!dir.isDirectory&&!dir.mkdirs())error("Checkpoint indisponibil")
    val atomic=android.util.AtomicFile(File(dir,cfSession716))
    val out=atomic.startWrite()
    try {out.write(data);atomic.finishWrite(out)}
    catch(e:Throwable){atomic.failWrite(out);throw e}
  }
  private fun latestCf716():ByteArray? {
    val latest=cfCsvDirectory716().listFiles()
      ?.filter{it.isFile&&it.name.startsWith("ScalpAtlas_CF_")&&it.name.endsWith(".csv")}
      ?.maxByOrNull{it.lastModified()} ?: return null
    return android.util.AtomicFile(latest).openRead().use{it.readBytes()}
  }

  // Write to the actual primary external volume; if the vendor provider
  // refuses the subfolder, retry at the Downloads root. Never announce a
  // public file without verifying its published data. A failed new entry
  // is cleaned up, but existing exports and private checkpoints are retained.
  private fun publishCf716(bytes:ByteArray,name:String):String? {
    if(Build.VERSION.SDK_INT<29)return null
    val paths=listOf(Environment.DIRECTORY_DOWNLOADS+"/ScalpAtlas/",Environment.DIRECTORY_DOWNLOADS+"/")
    val collection=MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    for(path in paths){
      var uri:android.net.Uri?=null
      try {
        val values=ContentValues().apply{
          put(MediaStore.Downloads.DISPLAY_NAME,name)
          put(MediaStore.Downloads.MIME_TYPE,"text/csv")
          put(MediaStore.Downloads.RELATIVE_PATH,path)
          put(MediaStore.Downloads.IS_PENDING,1)
        }
        val dest=contentResolver.insert(collection,values) ?: error("Downloads indisponibil")
        uri=dest
        contentResolver.openOutputStream(dest,"w")?.use{it.write(bytes)}
          ?:error("Scriere indisponibilă")
        contentResolver.update(dest,ContentValues().apply{put(MediaStore.Downloads.IS_PENDING,0)},null,null)
        val actual=contentResolver.query(dest,arrayOf(MediaStore.Downloads.DISPLAY_NAME,
          MediaStore.Downloads.RELATIVE_PATH,MediaStore.Downloads.IS_PENDING),null,null,null)?.use { c ->
          if(c.moveToFirst() && c.getInt(2)==0)(c.getString(1) ?: path)+(c.getString(0) ?: name) else null
        } ?: error("Publicare neconfirmată")
        val verified=contentResolver.openInputStream(dest)?.use{it.readBytes().contentEquals(bytes)} ?: false
        if(!verified)error("Conținut neconfirmat")
        return actual
      }catch(_:Throwable){
        uri?.let{try{contentResolver.delete(it,null,null)}catch(_:Throwable){}}
      }
    }
    return null
  }
  private fun cfShareUri716(bytes:ByteArray,name:String):android.net.Uri {
    val dir=File(cacheDir,"candle_force_shares")
    if(!dir.isDirectory&&!dir.mkdirs())error("Partajare indisponibilă")
    val f=File(dir,name)
    f.writeBytes(bytes)
    return androidx.core.content.FileProvider.getUriForFile(this,packageName+".journalfiles",f)
  }
  private fun maybeCfCheckpoint716(force:Boolean=false) {
    if(!cfCollect720||cfCore713.rowCount()==0)return
    val now=android.os.SystemClock.elapsedRealtime()
    if(!force && (cfCore713.rowCount()<5 || (cfLastCheckpoint716>0L&&now-cfLastCheckpoint716<30000L)))return
    if(!cfCsvAutoBusy716.compareAndSet(false,true))return
    cfLastCheckpoint716=now
    Thread {
      var privateOk=false;var publicPath:String?=null
      try {
        synchronized(cfCsvLock716) {
          val bytes=cfCore713.csvSnapshot().toByteArray(Charsets.UTF_8)
          checkpointCf716(bytes);privateOk=true
          // First automatic public snapshot, then every five minutes. Each
          // has a unique name and never overwrites a previously sent CSV.
          if(cfLastPublic716==0L || now-cfLastPublic716>=300000L || force){
            publicPath=publishCf716(bytes,cfCsvName716())
            if(publicPath!=null)cfLastPublic716=now
          }
        }
      }catch(_:Throwable){}finally{
        cfCsvAutoBusy716.set(false)
        val ok=privateOk;val pub=publicPath!=null
        mainHandler.post{
          if(!cfCsvManualBusy716.get() && !shuttingDown)
            cfCsvButton716?.text=if(pub)"CSV AUTO OK" else if(ok)"CF CSV ✓" else "CSV EROARE"
        }
      }
    }.start()
  }

  private fun saveCfCsv713() {
    if(!cfCsvManualBusy716.compareAndSet(false,true))return
    cfCsvButton716?.text="CSV SALVEZ"
    Thread {
      var privateOk=false
      var path:String?=null
      var share:android.net.Uri?=null
      var empty=false
      val name=cfCsvName716()
      try {
        synchronized(cfCsvLock716) {
          val fresh=cfCore713.rowCount()>0
          val bytes=if(fresh)cfCore713.csvSnapshot().toByteArray(Charsets.UTF_8) else latestCf716()
          if(bytes==null)empty=true
          else{
            if(fresh){try{checkpointCf716(bytes);privateOk=true}catch(_:Throwable){}}
            else privateOk=true
            // A private checkpoint failure must not block a working public
            // export or explicit share; likewise MediaStore failure is not
            // allowed to discard the shareable copy.
            path=try{publishCf716(bytes,name)}catch(_:Throwable){null}
            share=try{cfShareUri716(bytes,name)}catch(_:Throwable){null}
          }
        }
      }catch(_:Throwable){}finally{
        val dest=path;val uri=share;val kept=privateOk;val none=empty
        mainHandler.post{
          cfCsvManualBusy716.set(false)
          cfCsvButton716?.text=when{
            dest!=null->"CSV SALVAT"
            uri!=null||kept->"CSV INTERN"
            none->"CF CSV 0"
            else->"CSV EROARE"
          }
          val msg=when{
            dest!=null->"CSV salvat: "+dest
            uri!=null->"CSV pregătit pentru trimitere"
            kept->"CSV păstrat intern • export public nereușit"
            none->"CF: nu există încă un CSV"
            else->"CF CSV • salvare nereușită"
          }
          Toast.makeText(applicationContext,msg,Toast.LENGTH_LONG).show()
          if(uri!=null&&!shuttingDown){
            try{
              val send=Intent(Intent.ACTION_SEND).apply{
                type="text/csv"
                putExtra(Intent.EXTRA_STREAM,uri)
                clipData=android.content.ClipData.newRawUri("Candle Force CSV",uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
              }
              val chooser=Intent.createChooser(send,"Trimite CSV ScalpAtlas").apply{
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
              }
              startActivity(chooser)
            }catch(_:Throwable){
              // Durable export remains available even when Android blocks
              // a service-launched chooser. Do not retry as a background action.
            }
          }
        }
      }
    }.start()
  }

  private fun processLatestImage(reader: ImageReader, width: Int, height: Int) {
    val image = reader.acquireLatestImage() ?: return
    try {
      val now = System.currentTimeMillis()
      lastCapturedImageAt = now
      if (analysisBusy && now - analysisStartedAt > ANALYSIS_TIMEOUT_MS) {
        analysisBusy = false
        activeFrameId = -1L
        errorCount += 1
        updateOverlay("AȘTEAPTĂ", "Motor întârziat", "Rezultat expirat • reiau analiza")
      }
      // Independent cadences: CF must neither stall the trend analyzer nor
      // increment its frame counters / refresh its order evidence.
      val trendDue720 = !pressureVirtual722 && !cfResearch713 && analyzerReady && !analysisBusy &&
        now-lastFrameAt >= MIN_FRAME_INTERVAL_MS
      val reviewDue734=reviewUntil734>0L && !ocrBusy && now-lastOcrAttemptAt>=OCR_INTERVAL_MS
      // Independent result frames even when the quote OCR is busy or CF CSV full.
      val resultPrefs745=getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE)
      val resultAge745=now-resultPrefs745.getLong("attemptedWallAt454",-1L)
      val resultDue745=pressureVirtual722 && reviewUntil734==0L && resultPrefs745.getBoolean("attempted",false) &&
        resultAge745 in (TREND_EXPIRY_MS_703-25_000L)..(TREND_EXPIRY_MS_703+25_000L) &&
        confirmedAudioAttemptWall711==resultPrefs745.getLong("attemptedWallAt454",-1L) &&
        !winBadgeOcrBusy553 && android.os.SystemClock.elapsedRealtime()-winBadgeLastScan553>=500L
      val wickDue764=!manualOnly784 && pressureVirtual722 && reviewUntil734==0L && android.os.SystemClock.elapsedRealtime()-lastWickRead764>=500L
      val cfDue720 = (manualOnly784 && android.os.SystemClock.elapsedRealtime()-cfLastAttempt713>=2500L) || wickDue764 || resultDue745 || reviewDue734 || (rotationTarget744!=null &&
        android.os.SystemClock.elapsedRealtime()-lastRotationRead744>=600L) || (cfCollect720 && !cfBusy713 && !cfCore713.full() &&
        android.os.SystemClock.elapsedRealtime()-cfLastAttempt713 >= CandleForceCore.LIVE_SAMPLE_MS)
      val recDue740=diagnosticRec566?.sampleDue740()==true
      if(!trendDue720 && !cfDue720 && !recDue740)return

      val plane = image.planes.firstOrNull() ?: return
      val buffer = plane.buffer
      val pixelStride = plane.pixelStride
      val rowStride = plane.rowStride
      val rowPadding = rowStride - pixelStride * width
      val bitmapWidth = width + rowPadding / max(1, pixelStride)

      val raw = Bitmap.createBitmap(bitmapWidth, height, Bitmap.Config.ARGB_8888)
      raw.copyPixelsFromBuffer(buffer)

      var fullFrame = Bitmap.createBitmap(raw, 0, 0, width, height)
      if (fullFrame !== raw) raw.recycle()
      // REC taps the existing full frame before the analyzer masks its own UI.
      // Best-effort: a failure, busy encoder or unverified account drops only REC.
      try {
        diagnosticRec566?.offer(fullFrame) {
          TouchTestService.demoFxAccountInForeground() && !TouchTestService.realFxAccountVisible()
        }
      } catch (_: Throwable) { /* recording never interrupts analysis */ }
      if(!trendDue720 && !cfDue720) { fullFrame.recycle(); return }
      // MediaProjection captures the floating panel as well as the broker.
      // Never let our BUY/SELL colors/text contaminate OCR or candle evidence.
      fullFrame = maskSelfOverlay(fullFrame, width, 0)

      // OCR reads the BROKER SCREEN, not the reduced chart crop.
      // No signal is permitted in AUTO until timeframe is confirmed.
      if(resultDue745)try{observeChartWinVisual553(fullFrame,now)}catch(_:Throwable){}
      if(cfDue720){
        if(rotationConfirmPending774 && !TouchTestService.fxListVisible(false))
          schedulePairHeaderOcr(fullFrame,now)
        // The large identity OCR and quote OCR compete for ML Kit on the G24.
        // Reduce identity OCR frequency only while its broker evidence is fresh.
        // All existing per-frame account and pair guards remain required.
        val identityFresh719=cfM5At713>0L && now-cfM5At713 in 0L..10000L &&
          latestMarketAt>0L && now-latestMarketAt in 0L..6000L
        if(reviewUntil734>0L || !identityFresh719 || now-lastOcrAttemptAt>=5000L) {
          scheduleTimeframeOcr(fullFrame,now)
        }
        // The direct M5 proof expires after six seconds. Read the enlarged
        // axis independently of full-frame OCR so a missed label does not
        // force waiting for the slower full-frame scheduling cycle.
        if(directChartProof790 && reviewUntil734==0L && !fxRotationNavigating &&
            !rotationConfirmPending774 && !accountRecheckPending &&
            (manualTfProof786?.let { it.reads>=2 && now-it.wall in 0L..2700L }!=true))
          scheduleRightAxisTfOcr(fullFrame,now)
        if(wickDue764)try{observeWick764(fullFrame,now)}catch(_:Throwable){}
        if(!manualOnly784 && reviewUntil734==0L)try{observeRotation744(fullFrame)}catch(_:Throwable){}
        if(directChartProof790)observeManual784(now)
        if(!manualOnly784 && reviewUntil734==0L)try{cfFrame713(fullFrame,now)}catch(_:Throwable){cfStatus713="CF • CADRU NECITIBIL"}
      }
      if(!trendDue720){
        if(pressureVirtual722 && reviewUntil734==0L && getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE)
            .getBoolean("attempted",false))try{observeChartWinVisual553(fullFrame,now)}catch(_:Throwable){}
        fullFrame.recycle()
        if(cfResearch713){
          lastFrameAt=now;frameCount+=1
          updateOverlay("AȘTEAPTĂ","CF OBS","FĂRĂ ORDINE")
        }
        return
      }
      try { observeChartWinVisual553(fullFrame, now) }
      catch (_: Throwable) { /* Cosmetic observer cannot interrupt the motor. */ }
      scheduleTimeframeOcr(fullFrame, now)
      // 433: The transaction-history screen is not a chart. Prevent all
      // new optical trade analysis until the chart is independently
      // re-identified after navigating back.
      if (historyPageVisible433 &&
          now - historyPageLastSeen433 in 0L..6_000L) {
        fullFrame.recycle()
        resetSignalState()
        if (now - lastTfStatusAt >= 2_000L) {
          lastTfStatusAt = now
          updateOverlay("AȘTEAPTĂ", "ISTORIC DEMO",
            "Fără semnale pe istoricul tranzacțiilor")
        }
        return
      }
      // Only the isolated observer can use unconfirmed/non-M5 chart frames.
      if (selectedTimeframe != "M5" || manualTfConflict || !pairReady(now) ||
          realAccountSafetyStop517 ||
          (tfAutomatic && (!tfVerified || now - confirmedTfAt > TF_STALE_MS))) {
        captureScaritaOnly600(fullFrame,width,height,now)
        return
      }
      if (tfAutomatic && (!tfVerified || now - confirmedTfAt > TF_STALE_MS)) {
        if (tfVerified) {
          tfVerified = false
          resetSignalState()
        }
        fullFrame.recycle()
        if (now - lastTfStatusAt >= 2000L) {
          lastTfStatusAt = now
          updateOverlay("AȘTEAPTĂ", "TF AUTO • caut M5/M10/M15",
            "Intervalul brokerului nu este confirmat • bip dezactivat")
        }
        return
      }

      if (!tfAutomatic && manualTfConflict) {
        resetSignalState()
        fullFrame.recycle()
        if (now - lastTfStatusAt >= 2000L) {
          lastTfStatusAt = now
          updateOverlay("AȘTEAPTĂ", "Timeframe diferit",
            "Setează TF din aplicație identic cu Pocket Option • fără bip")
        }
        return
      }

      // New pair or stale/unknown OCR label: NEVER emit a BUY/SELL. A
      // generic screenshot is not a verified instrument identity.
      if (!pairReady(now)) {
        resetSignalState()
        fullFrame.recycle()
        if (now - lastTfStatusAt >= 2000L) {
          lastTfStatusAt = now
          updateOverlay(
            "AȘTEAPTĂ",
            if (marketVerified) "Pereche " + latestMarket + " • stabilizare"
              else "Pereche neconfirmată",
            "Aștept două citiri OCR și grafic stabil • fără bip"
          )
        }
        return
      }

      // Single automatic visible chart region. Exclude the trading buttons
      // beneath Pocket Option candles; the hidden old GRAFIC 1/2/3 switch
      // no longer controls the region. Other brokers must pass optical gates.
      val portrait = height >= width
      val topFraction = if (portrait) 0.17f else 0.06f
      val bottomFraction = if (portrait) 0.73f else 0.90f
      val cropTop = (height * topFraction).roundToInt().coerceIn(0, height - 2)
      var cropBottom = (height * bottomFraction).roundToInt().coerceIn(cropTop + 1, height)
      // SA721: the recording shows the red/green sentiment bar INSIDE the
      // previous 73% crop. Exclude only a positively detected broad strip;
      // keep the original crop when no such strip is present.
      if(portrait && width>=240){
        val bandTop=(height*.62f).toInt()
        val bandHeight=cropBottom-bandTop
        if(bandHeight>3){
          val strip=IntArray(width*bandHeight)
          fullFrame.getPixels(strip,0,width,0,bandTop,width,bandHeight)
          val stripTop=CandleForceCore.sentimentStripTop(strip,width,bandHeight)
          if(stripTop>=0)cropBottom=(bandTop+stripTop-3).coerceIn(cropTop+1,cropBottom)
        }
      }
      val chartHeight = max(1, cropBottom - cropTop)
      val originalChartFrame = Bitmap.createBitmap(fullFrame, 0, cropTop, width, chartHeight)
      if (originalChartFrame !== fullFrame) fullFrame.recycle()
      val chartFrame = maskSelfOverlay(originalChartFrame, width, cropTop)
      if (!isUsableChartImage(chartFrame)) {
        chartFrame.recycle()
        resetSignalState()
        resetVisualBaseline()
        updateOverlay("AȘTEAPTĂ", "GRAFIC NECITIBIL", "Alege altă zonă • fără alerte")
        return
      }
      if (!hasFreshChartMotion(chartFrame, now)) {
        chartFrame.recycle()
        resetSignalState()
        updateOverlay(
          "AȘTEAPTĂ",
          "Nu văd mișcare în ultimele 35s",
          "Captură activă • aștept lumânări noi • fără bip"
        )
        return
      }

      // STREAM FIX v1.0.17: smaller payload + direct JS entrypoint.
      // 568: preserve native G24 candle detail; bounded width to limit WebView payload.
      val targetWidth = minOf(720, width)
      val targetHeight = max(1, (chartHeight * (targetWidth.toFloat() / width)).roundToInt())
      val scaled = if (targetWidth != width) Bitmap.createScaledBitmap(chartFrame, targetWidth, targetHeight, true) else chartFrame
      if (scaled !== chartFrame) chartFrame.recycle()

      val stream = ByteArrayOutputStream()
      scaled.compress(Bitmap.CompressFormat.JPEG, 88, stream)
      scaled.recycle()

      val capturedJpeg = stream.toByteArray()
      latestChartJpegBytes = capturedJpeg
      // A follow-up is only a saved picture; never mark WIN/LOSS from pixels.
      val observedMarket = currentPair(now)
      try {
        journal.followUp(now, observedMarket, selectedTimeframe, capturedJpeg)
      } catch (_: Throwable) {
        // Journal I/O must never stop the actual chart analysis loop.
      }

      val base64 = Base64.encodeToString(capturedJpeg, Base64.NO_WRAP)
      lastFrameAt = now
      frameCount += 1
      val frameId = frameCount
      val tfAtCapture = selectedTimeframe
      val pairAtCapture = currentPair(now)
      val epochAtCapture = marketEpoch
      frameMarket = pairAtCapture
      frameMarketEpoch = epochAtCapture
      channelFrameRect555 = Rect(0,cropTop,width,cropBottom)
      channelFrameId555 = frameId
      activeFrameId = frameId
      analysisBusy = true
      analysisStartedAt = now

      mainHandler.post {
        if (activeFrameId == frameId) {
          val dataUrl = "data:image/jpeg;base64," + base64
          val quotedUrl = JSONObject.quote(dataUrl)
          analyzerWebView?.evaluateJavascript(
            "window.ScalpAtlasAnalyze && window.ScalpAtlasAnalyze(" + quotedUrl + "," +
              JSONObject.quote(tfAtCapture) + "," + frameId + "," +
              JSONObject.quote(pairAtCapture) + "," + epochAtCapture + ");",
            null
          )
        }
      }
    } catch (error: Throwable) {
      analysisBusy = false
      activeFrameId = -1L
      errorCount += 1
      updateOverlay("AȘTEAPTĂ", "Captură nereușită",
        (error.message ?: "Eroare captură") + " • Erori " + errorCount)
    } finally {
      image.close()
    }
  }

  // 578: a fresh same-color, stair-aligned result is required at dispatch.
  // 580: short, read-only reason for the last analyzed frame.
  private var entryReason580 = ""
  private var entryReasonFrame580 = -1L
  private var entryReasonEpoch580 = -1L
  private var entryReasonPair580 = ""
  private var entryColorFrame578 = -1L
  private var entryColorDirection578 = ""
  private var entryColorEpoch578 = -1L
  private var entryColorPair578 = ""
  private fun clearEntryColor578() {
    entryReason580 = ""
    entryReasonFrame580 = -1L
    entryReasonEpoch580 = -1L
    entryReasonPair580 = ""
    entryColorFrame578 = -1L
    entryLine624 = null
    entryColorDirection578 = ""
    entryColorEpoch578 = -1L
    entryColorPair578 = ""
  }
  private fun freshEntryColor578(frame: Long, direction: String): Boolean {
    val now = System.currentTimeMillis()
    // No visual marker or price line: entry is bound to the proven fresh candle frame.
    return lockedAt > 0L && now-lockedAt in 0L..ENTRY_WINDOW_624_MS &&
      lockedEpoch610 == marketEpoch && lockedPair610 == currentPair(now) &&
      frame > 0L && frame == entryColorFrame578 && frame == frameCount &&
      frame == channelFrameId555 && direction in listOf("BUY","SELL") &&
      direction == entryColorDirection578 && entryColorEpoch578 == marketEpoch &&
      entryColorPair578 == currentPair(now) && now-lastFrameAt in 0L..2500L &&
      selectedTimeframe == "M5" && !fxRotationNavigating
  }
  // V1 observation is isolated from activeSignal, entryColor and order authorization.
  private var scaritaObservation600 = ""
  @Volatile private var observerOnlyReason611 = ""
  private var scaritaAt600 = 0L
  private var scaritaEpoch600 = -1L
  private fun showScarita600(evidence: JSONObject?, now: Long, observationBlocker611: String = "") {
    val side = evidence?.optString("side","NONE") ?: "NONE"
    scaritaObservation600 = when {
      observationBlocker611.isNotBlank() -> "OBS • " + observationBlocker611
      evidence?.optString("mode") != "CLEAN_CANDLE_709" -> "TREND • AȘTEPT MODELUL"
      side in listOf("BUY","SELL") -> "TREND • "+side+" • VERIFIC"
      else -> "TREND • AȘTEPT RELUARE"
    }
    scaritaAt600=now
    scaritaEpoch600=marketEpoch
    fibObservationView592?.text=scaritaObservation600
  }

  // An unsupported or unconfirmed timeframe can be inspected visually, never
  // sent to the legacy entry handler. All its order and rotation guards remain.
  private fun captureScaritaOnly600(fullFrame: Bitmap, width: Int, height: Int, now: Long) {
    observerOnlyReason611 = when {
      realAccountSafetyStop517 -> "CONT REAL • BLOCAT"
      manualTfConflict -> "TF DIFERIT • FĂRĂ ORDIN"
      selectedTimeframe != "M5" -> "M5 NECONFIRMAT"
      !pairReady(now) -> "PERECHE NECONFIRMATĂ"
      tfAutomatic && (!tfVerified || now - confirmedTfAt > TF_STALE_MS) -> "TF OCR NECONFIRMAT"
      else -> "CADRU DOAR OBSERVARE"
    }
    resetSignalState()
    clearEntryColor578()
    val portrait=height>=width
    val top=(height*(if(portrait) 0.17f else 0.06f)).roundToInt().coerceIn(0,height-2)
    val bottom=(height*(if(portrait) 0.73f else 0.90f)).roundToInt().coerceIn(top+1,height)
    channelFrameRect555.set(0,top,width,bottom)
    val crop=Bitmap.createBitmap(fullFrame,0,top,width,bottom-top)
    if(crop!==fullFrame)fullFrame.recycle()
    val chart=maskSelfOverlay(crop,width,top)
    if(!isUsableChartImage(chart)){chart.recycle();return}
    val target=minOf(720,width)
    val scaled=if(target!=width)Bitmap.createScaledBitmap(chart,target,
      max(1,(chart.height*target.toFloat()/width).roundToInt()),true) else chart
    if(scaled!==chart)chart.recycle()
    val out=ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG,88,out)
    scaled.recycle()
    val url="data:image/jpeg;base64,"+Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP)
    lastFrameAt=now
    frameCount+=1
    val id=frameCount
    channelFrameId555=id
    frameMarket=currentPair(now)
    frameMarketEpoch=marketEpoch
    activeFrameId=id
    analysisBusy=true
    analysisStartedAt=now
    mainHandler.post {
      if(!shuttingDown && activeFrameId==id)
        analyzerWebView?.evaluateJavascript("window.ScaritaObserve600 && window.ScaritaObserve600("+
          JSONObject.quote(url)+","+id+");",null)
    }
  }

  private var cfOpticalAt721=0L
  private var cfOpticalEpoch721=-1L
  private fun exportCfOptical721(result:JSONObject, channel:JSONObject?, now:Long) {
    if(!cfCollect720 || cfCore713.full() || result.optLong("frameId",-1L)!=frameCount ||
        now-lastFrameAt !in 0L..2500L || !cfIdentity713(now,frameMarket))return
    if(TouchTestService.readFxChartPayout(frameMarket,false)!=92)return
    val tick=android.os.SystemClock.elapsedRealtime()
    if(cfOpticalEpoch721==marketEpoch && tick-cfOpticalAt721<(if(pressureVirtual722)1000L else 10000L))return
    val bars=channel?.optJSONArray("cfOptical721")
    if(bars==null || bars.length() !in 4..7){
      cfDiagnostic717(frameMarket,now,tick,"M5_OPTICAL_HISTORY_UNREADABLE");return
    }
    cfOpticalEpoch721=marketEpoch;cfOpticalAt721=tick
    for(i in 0 until bars.length()){
      val b=bars.optJSONObject(i) ?: continue
      if(pressureVirtual722 && !b.optBoolean("forming",false))continue
      cfCore713.opticalCandle(frameMarket,lastFrameAt,tick,i,b.optBoolean("forming",false),
        b.optDouble("openY",Double.NaN),b.optDouble("highY",Double.NaN),
        b.optDouble("lowY",Double.NaN),b.optDouble("closeY",Double.NaN))
    }
    maybeCfCheckpoint716()
  }

  private fun handleResult(result: JSONObject) {
    clearEntryColor578()
    val now = System.currentTimeMillis()
    if (result.optString("timeframe", "") != selectedTimeframe) return
    val analysisAgeMs = now - lastFrameAt
    if (lastFrameAt <= 0L || analysisAgeMs < 0L ||
        analysisAgeMs > MAX_ALERT_ANALYSIS_AGE_MS) {
      resetSignalState()
      updateOverlay("AȘTEAPTĂ", "Analiză întârziată",
        "Cadru vechi • fără candidat și fără bip")
      return
    }
    // Results coming back after OCR detects a different pair belong to the
    // previous chart; they must never be published as signals on this one.
    if (manualTfConflict || !pairReady(now) || frameMarketEpoch != marketEpoch ||
        frameMarket != currentPair(now)) {
      resetSignalState()
      updateOverlay("AȘTEAPTĂ", "Pereche neconfirmată sau schimbată",
        "Rezultat vechi respins • fără bip")
      return
    }
    if (tfAutomatic && (!tfVerified || now - confirmedTfAt > TF_STALE_MS)) {
      resetSignalState()
      return
    }
    // LIVE broker screen is the sole source: require result provenance,
    // confirmed instrument and epoch from the SAME captured frame.
    if (result.optString("source") != "ANDROID_SCREEN_CAPTURE" ||
        result.optString("brokerPair") != frameMarket ||
        result.optLong("marketEpoch", -1L) != frameMarketEpoch) {
      resetSignalState()
      updateOverlay("AȘTEAPTĂ", "Flux neconfirmat",
        "Pereche sau cadru schimbat • fără bip")
      return
    }
    // SA709: no chart rectangle, line or historical marker is required or drawn.
    if (channelMarker555 != null) clearChannelMarker555()
    // 582: strict independent staircase is the only automated-entry structure.
    // Parallel channel A/B remains diagnostic only.
    val channel557 = result.optJSONObject("channelObservation")
    if(result.optLong("frameId",-1L)==frameCount && now-lastFrameAt in 0L..2500L &&
        !fxRotationNavigating) showScarita600(channel557?.optJSONObject("pattern709"),now)
    val channelReject564 = try { channelChartReject564() } catch (_: Throwable) { "CITIRE ANDROID NECONFIRMATĂ" }
    val channelDemo557 = channelReject564 == null
    if(channelDemo557) try{exportCfOptical721(result,channel557,now)}catch(_:Throwable){}
    if(pressureVirtual722){
      updateOverlay("AȘTEAPTĂ",cfStatus713,"PRESIUNE VIRTUALĂ")
      return
    }
    // ATLAS70 is a diagnostic only; it must never change scan, order or stake decisions.
    atlas70ObservationText588 = "DATE OPTICE NECONFIRMATE"
    atlas70ObservationPair588 = ""
    atlas70ObservationAt588 = 0L
    if (!continuationOnly596 && channelDemo557 && result.optLong("frameId",-1L)==channelFrameId555 &&
        result.optLong("frameId",-1L)==frameCount && now-lastFrameAt in 0L..2500L) {
      val atlas = channel557?.optJSONObject("atlas70Optical")
      if (atlas != null && atlas.optString("mode") == "OPTICAL_OBSERVATION_ONLY" &&
          !atlas.optBoolean("quoteVerified",true) && atlas.isNull("reason") &&
          atlas.optInt("count",0) in 12..35) {
        val shapes = atlas.optJSONArray("shapes")
        val labels = mutableListOf<String>()
        if (shapes != null) {
          for (i in 0 until minOf(shapes.length(),70)) {
            val shape = shapes.optJSONObject(i) ?: continue
            val id = shape.optInt("id",0)
            val label = shape.optString("label","").take(65)
            if (id in 1..70 && label.isNotBlank()) labels.add("$id: $label")
          }
        }
        atlas70ObservationText588 = if (labels.isEmpty()) "NICIUN MODEL" else labels.distinct().take(4).joinToString(" • ")
        atlas70ObservationPair588 = currentPair(now)
        atlas70ObservationAt588 = now
      }
    }
    // Reversal is an independent observation, not an entry signal.
    reversalObservation594 = ""
    reversalAt594 = 0L
    if (!continuationOnly596 && channelDemo557 && result.optLong("frameId",-1L)==channelFrameId555 &&
        result.optLong("frameId",-1L)==frameCount && now-lastFrameAt in 0L..2500L) {
      val rev = channel557?.optJSONObject("reversalOptical594")
      if (rev != null && rev.optString("mode") == "REVERSAL_OPTICAL_OBS_ONLY" &&
          !rev.optBoolean("quoteVerified",true) && rev.isNull("reason")) {
        val direction = rev.optString("candidate","")
        val depth = rev.optDouble("depth",Double.NaN)
        if (direction in listOf("BUY","SELL") && depth in 0.236..0.786) {
          reversalObservation594 = direction
          reversalPair594 = currentPair(now)
          reversalEpoch594 = marketEpoch
          reversalFrame594 = frameCount
          reversalAt594 = now
        }
      }
    }
    // Read-only Fibonacci observation. Fail closed on stale or mismatched pixels.
    fibObservationText592 = "FIB OBS —"
    fibObservationDetail592 = "DATE OPTICE NECONFIRMATE"
    fibObservationAt592 = 0L
    if (!continuationOnly596 && channelDemo557 && result.optLong("frameId",-1L)==channelFrameId555 &&
        result.optLong("frameId",-1L)==frameCount && now-lastFrameAt in 0L..2500L) {
      val fib = channel557?.optJSONObject("fibOptical")
      if (fib != null && fib.optString("mode") == "FIB_OPTICAL_OBSERVATION_ONLY" &&
          !fib.optBoolean("quoteVerified",true)) {
        val depth = fib.optDouble("depth",Double.NaN)
        val trend = fib.optString("trend","")
        val match = fib.optBoolean("match",false) && fib.isNull("reason") &&
          depth in 0.382..0.618
        val reason = fib.optString("reason","")
        val sameTrend = trend in listOf("BUY","SELL") &&
          trend == channel557?.optJSONObject("staircase")?.optString("direction")
        if (sameTrend && depth.isFinite() && depth in 0.0..1.0) {
          val percent = Math.round(depth*100)
          fibObservationText592 = when {
            match -> "FIB OBS OK"
            depth in 0.382..0.618 -> "FIB OBS ZONĂ"
            else -> "FIB OBS AFARĂ"
          }
          fibObservationDetail592 = trend + " • RETRAGERE " + percent + "% • " +
            if (match) "RELUARE OBS" else when (reason) {
              "RETRACEMENT_OUTSIDE_ZONE" -> "ÎN AFARA ZONEI"
              "RESUMPTION_UNCONFIRMED" -> "RELUARE NECONFIRMATĂ"
              else -> "NECONFIRMAT"
            }
        } else {
          fibObservationDetail592 = "STRUCTURĂ / EXTREME NECONFIRMATE"
        }
        fibObservationPair592 = currentPair(now)
        fibObservationEpoch592 = marketEpoch
        fibObservationFrame592 = frameCount
        fibObservationAt592 = now
      }
    }
    // 582: share the same strict staircase evidence for display, scan and entry.
    val stair574 = channel557?.optJSONObject("staircase")
    val stairDirection574 = stair574?.optString("direction") ?: ""
    val stairState574 = stair574?.optString("status") ?: ""
    val stairGeometry582 = validStaircase582(stair574)
    val trendConflict587 = dominantTrendOpposes587(stair574)
    val breakout601 = channel557?.optJSONObject("pattern709")
    val breakoutSide601 = breakout601?.optString("side","NONE") ?: "NONE"
    val phase709 = breakout601?.optString("phase","NONE") ?: "NONE"
    val scanValid558 = breakout601?.optString("mode")=="CLEAN_CANDLE_709" &&
      (breakout601?.optInt("run",0) ?: 0) >= 3
    val freshPattern709 = scanValid558 && channelDemo557 &&
      result.optLong("frameId",-1L)==channelFrameId555 &&
      channelFrameId555==frameCount && now-lastFrameAt in 0L..2500L &&
      selectedTimeframe=="M5" && !fxRotationNavigating
    val watchZone707=freshPattern709 && phase709 in listOf("WATCH","ENTRY")
    val watchElapsed704 = android.os.SystemClock.elapsedRealtime()
    patternWatchFrame709=if(watchZone707) frameCount else -1L
    patternWatchPair709=if(watchZone707) currentPair(now) else ""
    patternWatchEpoch709=if(watchZone707) marketEpoch else -1L
    if (!fxRotationNavigating && currentDwellPair549==currentPair(now)) {
      if(watchZone707) {
        if(strictZoneAt707==0L || watchElapsed704-strictZoneAt707>2500L)
          strictZoneFirst707=watchElapsed704
        strictZoneAt707=watchElapsed704
        val direction707=if(breakout601?.optString("trend")=="UP") "ASC" else "DESC"
        if(channelWatchUntil558==0L || channelWatchDirection561==direction707)
          nearWatchLast704=watchElapsed704
      } else {
        strictZoneAt707=0L
        strictZoneFirst707=0L
      }
    }
    // Only the current trend detector can invalidate the WATCH, not the retired staircase.
    val freshContrary587 = freshPattern709 &&
      ((channelWatchDirection561=="ASC" && breakout601?.optString("trend")=="DOWN") ||
       (channelWatchDirection561=="DESC" && breakout601?.optString("trend")=="UP"))
    val elapsed587 = android.os.SystemClock.elapsedRealtime()
    if (channelWatchActive558() && freshContrary587) {
      if (contraryLast587 == 0L || elapsed587-contraryLast587 !in 0L..3000L)
        contraryStart587 = elapsed587
      contraryLast587 = elapsed587
    } else {
      contraryStart587 = 0L
      contraryLast587 = 0L
    }
    if (scanValid558 && stair574 != null) {
      val orientation574 = if (stairDirection574 == "BUY") "ASC" else "DESC"
      staircaseLabel574 = "BREAKOUT $orientation574" +
        if (stairState574 == "RESUMPTION") " • RELUARE OBS" else " • OBS"
      staircaseAt574 = now
      staircaseDominant593 = stair574.optString("dominantDirection587", "NEUTRAL")
      val score576 = stair574.optInt("qualityScore",-1)
      staircaseScore576 = if (score576 in 0..100) score576 else -1
      mainHandler.removeCallbacks(expireStaircaseScore576)
      mainHandler.postDelayed(expireStaircaseScore576, (2500L-(now-lastFrameAt)).coerceAtLeast(0L))
      staircasePair574 = currentPair(now)
      staircaseEpoch574 = marketEpoch
    } else clearStaircase574()
    // SA595: Reversal is a separate DEMO candidate only when no valid
    // staircase geometry exists. Never override an opposing staircase.
    val reversalScan595 = !stairGeometry582 && channelDemo557 && !continuationOnly596 &&
      freshReversal594(now) && reversalObservation594 in listOf("BUY","SELL")
    val reversalWatch595 = reversalScan595 && channelWatchActive558() &&
      channelWatchDirection561 == (if (reversalObservation594 == "BUY") "ASC" else "DESC")
    val scanStatus558 = channel557?.optString("status") ?: ""
    if (!fxRotationNavigating && channelScanDeadline558 > 0L && channelWatchUntil558 == 0L && currentDwellPair549 == currentPair(now)) {
      channelScanFrames561 += 1
      channelScanReason561 = when {
        !channelDemo557 -> channelReject564 ?: "DEMO/PAYOUT NECONFIRMAT"
        watchZone707 -> "TREND • AȘTEPT RELUAREA"
        freshPattern709 && phase709=="LATE" -> "RELUARE TÂRZIE • SAR"
        reversalScan595 -> "REVERSAL • CONFIRM"
        trendConflict587 -> "TRENDURI OPUSE • SAR"
        stairGeometry582 -> "CADRU BREAKOUT NECONFIRMAT"
        scanStatus558 in listOf("WATCH","OBSERVED","NO_CHANNEL_SIGNAL","CHANNEL_OUTSIDE_FRAME") -> "FĂRĂ BREAKOUT"
        else -> channelReason561(scanStatus558,channel557?.optInt("count",0) ?: 0)
      }
    }
    val stairScanKey595 = if (watchZone707) currentPair(now)+":"+marketEpoch+":BREAKOUT:"+
      (if (breakout601?.optString("trend")=="UP") "BUY" else "SELL") else ""
    recordChannelScan558(
      stairScanKey595,
      result.optLong("frameId",-1L),android.os.SystemClock.elapsedRealtime())
    val rawSignal = if (freshPattern709 && phase709=="ENTRY" && breakoutSide601 in listOf("BUY","SELL")) breakoutSide601 else "NONE"
    val rawStrategy = if (rawSignal == "BUY" || rawSignal == "SELL") "BREAKOUT" else "NONE"
    val stairX582 = stair574?.optJSONObject("marker")?.optDouble("x",Double.NaN) ?: Double.NaN
    val channelKey557 = if (rawSignal != "NONE") currentPair(now)+":"+marketEpoch+":"+
      (now / 300_000L)+":BREAKOUT:"+rawSignal
      else ""
    val score = 0 // no unvalidated probability displayed
    val quality = result.optInt("quality", 0)
    // Optical recognition is NOT a BUY/SELL signal. Show it in the miniature.
    val observed = result.optString("observedCandleDirection", "NONE")
    val detected = result.optBoolean("candleDetected", false)
    val opticalQuality = result.optInt("opticalQuality", 0).coerceIn(0, 99)
    if (detected && opticalQuality > 0 && (observed == "BUY" || observed == "SELL")) {
      observedCandleDirection = observed
      observedOpticalQuality = opticalQuality
      observedCandleAt = now
      observedBodyPx = result.optInt("observedBodyHeightPx", 24).coerceIn(5, 200)
      observedUpperWickPx = result.optInt("observedTopWickPx", 8).coerceIn(0, 150)
      observedLowerWickPx = result.optInt("observedBottomWickPx", 8).coerceIn(0, 150)
    } else {
      observedCandleDirection = "NONE"
      observedOpticalQuality = 0
      observedCandleAt = 0L
    }
    if (fxRotationNavigating) return
    val timeframe = selectedTimeframe
    val tPoints = result.optJSONArray("trendVisualPoints")
    val trendMeasured = result.optBoolean("trendMeasured", false)
    observedTrendHistoryCount = if (detected)
      result.optInt("trendHistoryCount", 0).coerceIn(0, 3) else 0
    if (detected && trendMeasured && tPoints != null && tPoints.length() == 3) {
      observedTrendPoints = FloatArray(3) { i ->
        tPoints.optDouble(i, 50.0).coerceIn(0.0, 100.0).toFloat()
      }
      observedTrendStrengthPercent =
        result.optInt("trendStrengthPercent", 0).coerceIn(0,100)
      observedTrendMeasured = true
      observedTrendAt = now
    } else {
      observedTrendMeasured = false
      observedTrendPoints = floatArrayOf()
      observedTrendAt = 0L
    }
    val opticalGate = result.optBoolean("shockOpticalVerified", false)
    val shockSameCandle = result.optBoolean("shockSameCandle", false)
    val shockRetraced = result.optBoolean("shockRetraced", false)
    val shockRecovered = result.optBoolean("shockRecovered", false)
    val shockFrameFresh = result.optLong("shockFrameId", -1L) == result.optLong("frameId", -2L)
    val shockBodyPercent = result.optInt("shockRetracementPercent", 0).coerceIn(0, 100)
    val shockReboundPercent = result.optInt("shockRecoveryPercent", 0).coerceIn(0, 100)
    val shockDropDurationMs = result.optLong("shockDropDurationMs", -1L)
    val shockObservedDurationMs = result.optLong("shockObservedDurationMs", 0L)
    val trendDirection = result.optString("trendDirection", "NONE")
    observedTrendDirection = if (trendDirection == "BUY" || trendDirection == "SELL") trendDirection else "NONE"
    shockBlocker = result.optString("shockBlocker", "URMĂRESC")
    scalpBlocker = result.optString("scalpBlocker", "URMĂRESC")
    val wickMeasured = result.optInt("shockWickPercent", 0).coerceIn(0, 100)
    if (detected && (observed == "BUY" || observed == "SELL")) {
      observedWickPercent = wickMeasured
      observedWickAt = now
    } else {
      observedWickPercent = 0
      observedWickAt = 0L
    }
    // 511: each fresh optical frame updates the measured percentage, even
    // when the current candle has 0% retracement or no confirmed BUY/SELL.
    // Missing or unreadable pixels are UNKNOWN (—%), not a fabricated 0%.
    if (detected && opticalQuality > 0 && (observed == "BUY" || observed == "SELL")) {
      observedShockPercent = shockBodyPercent
      // Maximum observed body retracement is NOT a confirmed trade signal.
      demoDiagMaxObservedDepth548 = maxOf(demoDiagMaxObservedDepth548, shockBodyPercent)
      observedShockAt = now
      observedShockDurationMs = shockObservedDurationMs.coerceIn(0L, SHOCK_MAX_DROP_MS)
    } else {
      observedShockPercent = 0
      observedShockAt = 0L
      observedShockDurationMs = 0L
    }
    // 406: SHOCK FLEX on verified demo. Reject any missing candle, wick,
    // time, market, trend, second confirmation, or pair evidence.
    // Screen-relative percentages are not win probability.
    val rawDirectionValid = rawSignal == "BUY" || rawSignal == "SELL"
    // 450 SIMPLE: optical SHOCK needs the observed forming candle's
    // direction, two rebound frames, and real wick. The preceding three
    // candles are an optional veto ONLY if they show an opposite trend.
    // A missing trend is not invented and no longer suppresses the signal.
    val sameOpticalDirection = rawDirectionValid && detected &&
      observed == rawSignal
    val independentlyOppositeTrend = observedTrendMeasured &&
      observedTrendDirection != "NONE" &&
      observedTrendDirection != rawSignal
    val sameShockDirection = sameOpticalDirection &&
      !independentlyOppositeTrend
    val wickRejected = rawStrategy == "SHOCK" && rawDirectionValid &&
      !result.optBoolean("wickEntry", false)
    if (wickRejected) shockBlocker = if (rawSignal == "BUY")
      "BUY • AȘTEPT REVENIRE TIMPURIE" else "SELL • AȘTEPT REVENIRE TIMPURIE"
    val sameCandleColors = rawDirectionValid && sameOpticalDirection &&
      result.optString("previousCandleDirection") == rawSignal
    val oppositeWickRatio = result.optDouble("oppositeWickToPreviousBodyRatio", 0.0)
    val confirmedShock = sameCandleColors && rawStrategy == "SHOCK" && timeframe == "M5" &&
      oppositeWickRatio >= 0.40 &&
      !wickRejected && quality >= 55 &&
      opticalGate && shockSameCandle && shockRetraced && shockRecovered &&
      shockFrameFresh && shockBodyPercent > SHOCK_MIN_DEPTH &&
      shockReboundPercent >= 30 &&
      wickMeasured >= 1 &&
      shockDropDurationMs in 300L..SHOCK_MAX_DROP_MS &&
      result.optBoolean("directTwoCandleShock", false) &&
      result.optString("shockDirection") == rawSignal
    if (!confirmedShock && rawStrategy == "SHOCK" && rawDirectionValid) {
      shockBlocker = when {
        !sameCandleColors -> "DIRECȚIA LUMÂNĂRILOR NECONFIRMATĂ"
        timeframe != "M5" -> "TF M5 NECONFIRMAT"
        oppositeWickRatio < 0.40 -> "FITIL SUB 40% DIN CORPUL ANTERIOR"
        wickRejected -> "REVENIRE TIMPURIE NECONFIRMATĂ"
        quality < 55 || !opticalGate -> "CITIRE OPTICĂ NECONFIRMATĂ"
        !shockSameCandle -> "ȘOCUL ȘI REVENIREA PE LUMÂNĂRI DIFERITE"
        !shockFrameFresh -> "CADRU ȘOC EXPIRAT"
        !shockRetraced || shockBodyPercent <= SHOCK_MIN_DEPTH -> "RETRAGERE NECONFIRMATĂ"
        !shockRecovered || shockReboundPercent < 30 -> "REVENIRE SUB PRAGUL DE 30%"
        wickMeasured < 1 -> "FITIL NEMĂSURAT"
        shockDropDurationMs !in 300L..SHOCK_MAX_DROP_MS -> "DURATA RETRAGERII ÎN AFARA INTERVALULUI"
        else -> "MODELUL ȘOC CU DOUĂ LUMÂNĂRI NECONFIRMAT"
      }
    }
    // 547: independent, DEMO-only M5 trend+pullback signal. No SHOCK
    // requirement, but never infer BUY/SELL from color alone.
    val scalpDepth547 = result.optInt("scalpRetracementPercent", 0).coerceIn(0, 100)
    val scalpRebound547 = result.optInt("scalpRecoveryPercent", 0).coerceIn(0, 100)
    val scalpDuration547 = result.optLong("scalpPullbackDurationMs", -1L)
    val confirmedScalp547 = rawStrategy == "SCALP_TREND" &&
      rawDirectionValid && sameOpticalDirection && timeframe == "M5" &&
      quality >= 55 && shockFrameFresh &&
      result.optBoolean("scalpOpticalVerified", false) &&
      result.optBoolean("scalpSameCandle", false) &&
      scalpDepth547 in 21..50 && scalpRebound547 >= 35 &&
      scalpDuration547 in 700L..15_000L &&
      observedTrendMeasured && observedTrendDirection == rawSignal &&
      observedTrendStrengthPercent > 50
    // 553: additional strategy never bypasses the two-callback confirmation.
    val confirmedSimple553 = rawStrategy == "SIMPLE_TREND" &&
      rawDirectionValid && sameOpticalDirection && timeframe == "M5" &&
      detected && opticalQuality >= 75 && shockFrameFresh &&
      sameCandleColors &&
      result.optString("beforePreviousCandleDirection") ==
        (if (rawSignal == "BUY") "SELL" else "BUY") &&
      result.optInt("observedBodyHeightPx", 0) >= 5 &&
      result.optInt("previousBodyHeight553", 0) > result.optInt("observedBodyHeightPx", 0)
    val colors578 = channel557?.optJSONObject("twoCandle578")
    val sameColor586 = colors578 != null && colors578.optBoolean("matched",false) &&
      colors578.optString("previous") == rawSignal && colors578.optString("current") == rawSignal &&
      sameCandleColors
    // SA597: only two consecutive matching candle colors in the staircase direction.
    val twoColors578 = sameColor586
    val alignedStair578 = colors578?.optBoolean("stairAligned",false) == true &&
      stairGeometry582 && stair574?.optBoolean("observationOnly",false) == true && stairDirection574 == rawSignal &&
      stairState574 in listOf("STRUCTURE","RESUMPTION")
    val ordinal599 = colors578?.optInt("resumeOrdinal599",0) ?: 0
    val entryWindow584 = colors578?.optBoolean("entryWindow584",false) == true && ordinal599 == 2
    // Only the first forming continuation candle may authorize a DEMO signal.
    // The existing independent screen provenance, payout, position and executor gates remain.
    val expectedTrend709 = if(rawSignal=="BUY") "UP" else "DOWN"
    val expectedPrevious709 = if(rawSignal=="BUY") "SELL" else "BUY"
    val formingX709=breakout601?.optDouble("formingX",Double.NaN) ?: Double.NaN
    val formingOpen709=breakout601?.optDouble("formingOpen",Double.NaN) ?: Double.NaN
    val last709=lastPatternSignal709[currentPair(now)] ?: 0L
    val confirmedChannel557 = freshPattern709 && phase709=="ENTRY" &&
      rawDirectionValid && sameOpticalDirection && validLiveBody583(result) &&
      breakout601?.optString("trend")==expectedTrend709 &&
      breakout601?.optString("previous")==expectedPrevious709 &&
      result.optString("previousCandleDirection")==expectedPrevious709 &&
      formingX709 in 0.0..1.0 && formingOpen709 in -1.0..0.0 &&
      (last709==0L || now-last709>=300_000L)
    previousCrossing701=null
    val revEvidence595 = channel557?.optJSONObject("reversalEntry595")
    val revExtreme595 = channel557?.optJSONObject("reversalOptical594")?.optDouble("extremeX",Double.NaN) ?: Double.NaN
    val confirmedReversal595 = rawSignal == "NONE" && !continuationOnly596 && reversalWatch595 &&
      channelDemo557 && timeframe == "M5" && detected && opticalQuality >= 75 &&
      validLiveBody583(result) && observed == reversalObservation594 &&
      result.optString("previousCandleDirection") == reversalObservation594 &&
      revEvidence595 != null && revEvidence595.optString("mode") == "REVERSAL_ENTRY_EVIDENCE" &&
      revEvidence595.isNull("reason") && revEvidence595.optInt("strictCount",0) >= 13 &&
      revEvidence595.optString("direction") == reversalObservation594 &&
      revEvidence595.optString("previous") == reversalObservation594 &&
      revEvidence595.optString("current") == reversalObservation594 &&
      revExtreme595.isFinite() && revExtreme595 >= 0.0 &&
      revEvidence595.optDouble("extremeX",Double.NaN) == revExtreme595
    if (confirmedChannel557) {
      entryColorFrame578 = result.optLong("frameId",-1L)
      entryLine624 = null
      entryColorDirection578 = rawSignal
      entryColorEpoch578 = marketEpoch
      entryColorPair578 = currentPair(now)
    }
    entryReason580 = when {
      !channelDemo557 -> (channelReject564 ?: "EXECUTARE NECONFIRMATĂ").take(40)
      confirmedChannel557 -> "TREND • RELUARE CONFIRMATĂ"
      !freshPattern709 -> "AȘTEPT 3+ LUMÂNĂRI ȘI RETRAGERE"
      phase709=="LATE" -> "RELUARE TÂRZIE • FĂRĂ INTRARE"
      phase709=="WATCH" -> "RETRAGERE • AȘTEPT PRIMA RELUARE"
      else -> "RELUARE / CADRU NECONFIRMAT"
    }
    entryReasonFrame580 = result.optLong("frameId",-1L)
    entryReasonEpoch580 = marketEpoch
    entryReasonPair580 = currentPair(now)
    val confirmedSignal = if (confirmedChannel557) rawSignal else "NONE"
    val confirmedStrategy = when {
      confirmedChannel557 -> rawStrategy
      else -> "NONE"
    }
    // 549: A raw 81% body retreat is not a validated SHOCK. Persist why the
    // independently returned two strategy candidates did not qualify.
    // These counters have NO control-flow effect on BUY/SELL execution.
    if (currentPair(now) == currentDwellPair549 && !fxRotationNavigating) {
      pairAnalysisFrames549 += 1
      lastShockReject549 = if (confirmedShock) "CONFIRMAT"
        else shockBlocker.take(75)
      lastTrendReject549 = if (confirmedScalp547) "CONFIRMAT"
        else scalpBlocker.take(75)
    }
    val rejectionText = entryReason580
    val expiry = 180 // SA651 broker expiry; direction lock synchronized in SA703
    val directionMax = result.optInt("directionMax", 0)
    val pattern = if (confirmedChannel557) "TREND • O RETRAGERE • RELUARE • EXPIRARE 180 S • DEMO" else "AȘTEAPTĂ SEMNAL"
    val reason = result.optString("reason", "")
    val opticalCount = if (opticalGate) 1 else 0

    try {
      liveTest.onClassifier(
        now, confirmedSignal, result.optString("candidateDirection", "NONE"),
        score, quality, opticalGate, opticalCount, currentPair(now),
        result.optString("marketRegime", "NEDETERMINAT")
      )
    } catch (_: Throwable) {}

    // Sample diagnostic telemetry locally: track which gate rejects signals.
    // Observations are never labelled wins/losses and do not place orders.
    try {
      val market = currentPair(now)
      val picture = if (now - lastFrameAt <= 4000L) latestChartJpegBytes else null
      val tentativeDirection = result.optString("candidateDirection", "NONE")
      journal.observe(
        now, timeframe, market, tentativeDirection,
        confirmedSignal == "BUY" || confirmedSignal == "SELL",
        score, quality, opticalGate, opticalCount, reason, picture,
        result.optString("marketRegime", "NEDETERMINAT")
      )
    } catch (_: Throwable) {
      // A diagnostic error must not interrupt the audio or live chart stream.
    }

    // The lock is independent of OCR and frame-capture reset paths.
    // A confirmed SELL cannot turn into a candidate BUY until it expires.
    val currentLock = lockedDir
    if (currentLock != null && now < lockedUntil) {
      val seconds = max(0L, (lockedUntil - now) / 1000L)
      // SA701: an entry belongs only to its crossing frame. Never retry
      // an expired or missed crossing on later frames during this lock.
      autoDemoLockedAt = lockedAt
      // Show the confirmed direction for the full three-minute display window.
      // The countdown is NOT a fresh entry invitation after the original BIP.
      updateOverlay(
        currentLock,
        "Semnal emis la BIP • afișare rămasă " + formatSeconds(seconds),
        "Semnal anterior, NU intrare nouă • " + timeframe,
        entryFrameId = -1L
      )
      return
    }

    if (currentLock != null && now >= lockedUntil) {
      lockedDir = null
      lockedUntil = 0L
      lockedAt = 0L
      activeStrategy = "NONE"
      lastConfirmedShockPercent = 0
      lastConfirmedScalpPercent = 0
      lastConfirmedSimple553 = false
      lastConfirmedShockDurationMs = 0L
      candidateDir = null
      candidateStrategy = null
      candidateCount = 0
      candidateLastAt = 0L
      candidateLastSeenAt = 0L
      candidateStartedAt = 0L
    }

    if (confirmedSignal != "BUY" && confirmedSignal != "SELL") {
      // No new crossing: no candidate and no order.
      candidateDir = null
      candidateStrategy = null
      candidateCount = 0
      candidateLastAt = 0L
      candidateLastSeenAt = 0L
      candidateStartedAt = 0L
      if (watchZone707) {
        candidateCount = 1
        candidateLastSeenAt = now
        candidateStartedAt = now
      }
      updateOverlay(
        "AȘTEAPTĂ",
        if (rejectionText.isNotBlank()) rejectionText else if (reason.isNotBlank()) reason else "Analiza graficului este neconcludentă",
        timeframe + " • scor orientativ " + score +
          " • lumânări recunoscute " + opticalCount
      )
      return
    }

    // The approach frame plus crossing frame are the two optical observations.
    // Dispatch this frame; do not require a THIRD frame further beyond the line.
    entryReason580 = "$confirmedSignal • RELUARE • EXECUTOR"
    lastPatternSignal709[currentPair(now)]=now
    if (robotArmedContinuously513 &&
        lastBrokerAccountStatus.startsWith("QT DEMO IDENTIFICAT")) {
      lastShockOrderStatus = "$confirmedSignal • RELUARE CONFIRMATĂ"
    }
    // No chart marker in SA709.
    // SIGNAL LOCK v1.0.23
    // Blocarea direcției urmează fereastra indicativă a semnalului,
    // pentru a evita alerte contradictorii în câteva secunde.
    // The single DEMO strategy uses a three-minute phone-wide signal lock.
    // A lock prevents opposite notifications; it is not a trade order.
    val lockMinutes = 3 // 180-second marker and direction lock
    // Publish expiry before direction so other callbacks cannot treat the
    // freshly published direction as an expired lock.
    lockedUntil = now + lockMinutes * 60_000L
    lockedAt = now
    lockedPair610 = currentPair(now)
    lockedEpoch610 = marketEpoch
    lockedLine624 = null
    executorReject613 = ""
    executorRejectLock613 = lockedAt
    lockedDir = confirmedSignal
    activeStrategy = confirmedStrategy
    // Count only published, two-stage-confirmed SHOCK signals, not raw candle colors.
    if (confirmedStrategy == "SHOCK") demoDiagConfirmedShocks546 += 1
    if (confirmedStrategy == "SCALP_TREND") demoDiagConfirmedTrends547 += 1
    if (confirmedStrategy == "SIMPLE_TREND") demoDiagConfirmedSimple553 += 1
    lastConfirmedSimple553 = confirmedStrategy == "SIMPLE_TREND"
    lastShockQuality = quality // Internal optical quality, NOT displayed as win %
    lastConfirmedShockPercent = if (confirmedShock) shockBodyPercent else 0
    lastConfirmedScalpPercent = if (confirmedScalp547) scalpDepth547 else 0
    lastConfirmedShockDurationMs = if (confirmedScalp547) scalpDuration547 else shockDropDurationMs
    candidateDir = null
    candidateStrategy = null
    candidateCount = 0
    candidateLastAt = 0L
    candidateLastSeenAt = 0L
    candidateStartedAt = 0L

    // Record every genuine BIP once, along with a private chart snapshot.
    // This is a SIMULATED signal log, NOT a broker-order or profit log.
    try {
      val market = currentPair(now)
      val picture = if (now - lastFrameAt <= 4000L) latestChartJpegBytes else null
      val count = journal.record(
        now, confirmedSignal, timeframe, market, score, pattern, picture
      )
      mainHandler.post { journalControl?.text = "JURNAL " + count + " ▸" }
    } catch (_: Throwable) {
      // The signal/audio can still work if file storage temporarily fails.
    }
    // Classic BIP remains silent until an accepted DEMO gesture. Voice mode
    // adds a separate notification for this already-confirmed trend signal.
    updateOverlay(
      confirmedSignal,
      "Scor orientativ " + score + " • Durată " + if (expiry > 0) expiry.toString() + " sec" else "—",
      pattern + " • direcție estimată " + if (directionMax > 0) directionMax.toString() + " min" else timeframe,
      entryFrameId = result.optLong("frameId", -1L)
    )
    playTrend710(confirmedSignal)
  }

  private fun formatSeconds(total: Long): String {
    val minutes = total / 60
    val seconds = total % 60
    return "%02d:%02d".format(minutes, seconds)
  }

  private fun refreshAudioMode710() {
    bellControl?.text = audioMode710.icon
    bellControl?.contentDescription = "Notificări sonore: " + audioMode710.label
    audioOptionViews710.forEach { (mode, choice) ->
      choice.text = (if (mode == audioMode710) "✓  " else "○  ") + mode.label
      choice.contentDescription = mode.label + if (mode == audioMode710) ", selectat" else ""
    }
  }

  private fun selectAudioMode710(mode: AudioMode710) {
    // Mute (and switching mode) cancel ALL queued/current sound and vibration.
    if (mode != audioMode710) {
      audioMode710 = mode
      stopAudio710()
    }
    getSharedPreferences(bellPrefsName, Context.MODE_PRIVATE).edit()
      .putString(audioModeKey710, mode.name).putBoolean(bellPrefsKey, bellEnabled).apply()
    refreshAudioMode710()
  }

  private fun stopAudio710() {
    audioEpoch710++
    audioQueue710.clear()
    val player = audioPlayer710
    audioPlayer710 = null
    try { player?.release() } catch (_: Throwable) {}
    try { (getSystemService(VIBRATOR_SERVICE) as Vibrator).cancel() } catch (_: Throwable) {}
  }

  private fun enqueueAudio710(resource: Int, requiredMode: AudioMode710, vibrate: Boolean = false) {
    val epoch = audioEpoch710
    if (shuttingDown || audioMode710 != requiredMode || !bellEnabled) return
    mainHandler.post {
      if (shuttingDown || audioMode710 != requiredMode || epoch != audioEpoch710 || !bellEnabled) return@post
      if (audioQueue710.size >= 6) return@post
      audioQueue710.addLast(AudioRequest710(resource, vibrate))
      nextAudio710()
    }
  }

  private fun nextAudio710() {
    if (shuttingDown || !bellEnabled || audioPlayer710 != null) return
    val request = audioQueue710.pollFirst() ?: return
    var player: MediaPlayer? = null
    try {
      player = MediaPlayer.create(this, request.resource)
      if (player == null) {
        nextAudio710()
        return
      }
      audioPlayer710 = player
      player.setVolume(1f, 1f)
      player.setOnCompletionListener { finished -> finishAudio710(finished) }
      player.setOnErrorListener { failed, _, _ -> finishAudio710(failed); true }
      player.start()
      if (request.vibrate) {
        try {
          val vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            vibrator.vibrate(VibrationEffect.createOneShot(180, VibrationEffect.DEFAULT_AMPLITUDE))
          else vibrator.vibrate(180)
        } catch (_: Throwable) {}
      }
    } catch (error: Throwable) {
      if (audioPlayer710 === player) audioPlayer710 = null
      try { player?.release() } catch (_: Throwable) {}
      android.util.Log.w("ScalpAtlasAudio", "Playback failed", error)
      nextAudio710()
    }
  }

  private fun finishAudio710(player: MediaPlayer) {
    if (audioPlayer710 !== player) return
    audioPlayer710 = null
    try { player.release() } catch (_: Throwable) {}
    nextAudio710()
  }

  private fun playTestBip() {
    when (audioMode710) {
      AudioMode710.SILENT -> Toast.makeText(this, "Mod silențios • niciun sunet", Toast.LENGTH_SHORT).show()
      AudioMode710.BIP -> enqueueAudio710(R.raw.scalp_buy_bip, AudioMode710.BIP)
      AudioMode710.ALINA -> enqueueAudio710(R.raw.alina_trend_buy, AudioMode710.ALINA)
      AudioMode710.CLAUDIA -> playClaudia729("buy")
    }
    if (bellEnabled)
      Toast.makeText(this, "TEST AUDIO • nu este semnal de tranzacționare", Toast.LENGTH_SHORT).show()
  }

  private fun playBip(direction: String) {
    val resource = when (direction) {
      "BUY" -> R.raw.scalp_buy_bip
      "SELL" -> R.raw.scalp_sell_bip
      else -> return
    }
    enqueueAudio710(resource, AudioMode710.BIP, true)
  }

  private fun playTrend710(direction: String) {
    val resource = when (direction) {
      "BUY" -> R.raw.alina_trend_buy
      "SELL" -> R.raw.alina_trend_sell
      else -> return
    }
    enqueueAudio710(resource, AudioMode710.ALINA)
  }

  private fun claudiaResource729(name:String):Int =
    resources.getIdentifier("claudia_"+name,"raw",packageName)
  private fun claudiaReady729():Boolean =
    listOf("buy","sell","win","loss").all { claudiaResource729(it)!=0 }
  private fun playClaudia729(name:String) {
    val id=claudiaResource729(name)
    if(id!=0)enqueueAudio710(id,AudioMode710.CLAUDIA)
  }
  // One immediate alert per completed LIVE gesture; no replay on cancellation or badge.
  private var lastGestureAudioWall741 = -1L
  private var lastConfirmedEntryAudioWall741 = -1L
  @Synchronized private fun playLiveGestureAudio741(direction:String, attemptWall:Long) {
    if(attemptWall<=0L || direction !in listOf("BUY","SELL") || attemptWall==lastGestureAudioWall741 || shuttingDown) return
    lastGestureAudioWall741=attemptWall
    when(audioMode710) {
      AudioMode710.BIP -> playBip(direction)
      AudioMode710.ALINA -> playTrend710(direction) // original Marius/attention recording; not order proof
      AudioMode710.SILENT, AudioMode710.CLAUDIA -> Unit // Claudia existing confirmation only
    }
  }
  @Synchronized private fun playConfirmedEntry741(direction:String?, attemptWall:Long) {
    if(attemptWall<=0L || direction==null || direction !in listOf("BUY","SELL") || attemptWall==lastConfirmedEntryAudioWall741 || shuttingDown) return
    lastConfirmedEntryAudioWall741=attemptWall
    if(audioMode710==AudioMode710.BIP) playLiveGestureAudio741(direction,attemptWall)
    else if(audioMode710!=AudioMode710.SILENT) playExecuted710(direction)
  }
  private fun playExecuted710(direction: String?) {
    if(audioMode710==AudioMode710.CLAUDIA){
      when(direction){"BUY"->playClaudia729("buy");"SELL"->playClaudia729("sell")}
      return
    }
    val resource = when (direction) {
      "BUY" -> R.raw.alina_executed_buy
      "SELL" -> R.raw.alina_executed_sell
      else -> return
    }
    enqueueAudio710(resource, AudioMode710.ALINA)
  }

  // Shared chart/receipt audio deduplication. Never writes the trade ledger.
  @Synchronized private fun playResultForAttempt711(netProfitCents: Long, attemptWall: Long) {
    if (netProfitCents == 0L) return
    if (attemptWall <= 0L) { playResult710(netProfitCents); return }
    val prefs = getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE)
    if (prefs.getLong("lastResultAudioWall711", -1L) == attemptWall) return
    if (!prefs.edit().putLong("lastResultAudioWall711", attemptWall).commit()) return
    playResult710(netProfitCents)
  }

  private fun playResult710(netProfitCents: Long) {
    if(audioMode710==AudioMode710.CLAUDIA){
      if(netProfitCents>0L)playClaudia729("win") else if(netProfitCents<0L)playClaudia729("loss")
      return
    }
    val resource = when {
      netProfitCents > 0L -> R.raw.alina_win
      netProfitCents < 0L -> R.raw.alina_loss
      else -> return // Equal/unknown is neither WIN nor LOSS.
    }
    enqueueAudio710(resource, AudioMode710.ALINA)
  }

  /**
   * 500: unrestricted manual overlay location within Android's visible app
   * window. The earlier fake "bottom" at 69% was near screen CENTER.
   * Exact manual X/Y coordinates are preferred; tapping the brain switches
   * to real top/bottom corners. This modifies no broker order state.
   * An overlay that physically obscures a broker safety field must still
   * fail the independent DEMO/amount/payout/gesture preflight.
   */
  private var dockInset738:Int?=null
  private var simplePanel783:LinearLayout?=null
  private var simpleHeader783:LinearLayout?=null
  private var simpleInfo783:LinearLayout?=null
  private var simpleTest783:TextView?=null
  private var simpleDemoBadge783:TextView?=null
  private var simpleRec783:TextView?=null
  private var simpleDockMode783=2
  private var dockAnchored785=false
  @Volatile private var simpleDockFits783=false
  // The broker controls cannot be resized by an Android overlay. Use their
  // independently verified screen bounds to choose a safe bottom-only layout.
  // Never authorize an order when no safe slot exists; never move onto BUY/SELL.
  private fun refreshSimpleDock783() {
    if(!pressureVirtual722 || shuttingDown || chartFooterProbe753 || reviewChildren735!=null)return
    val root=overlayView ?:return
    val panel=simplePanel783 ?:return
    val header=simpleHeader783 ?:return
    val info=simpleInfo783 ?:return
    val test=simpleTest783 ?:return
    val demo=TouchTestService.demoFxAccountInForeground() && !TouchTestService.realFxAccountVisible()
    simpleDemoBadge783?.apply {
      text=if(explicitReturnRunning794)"VERIFIC" else if(realAccountSafetyStop517)"STOP"
        else if(demo && liveDemoEnabled724)"AUTO ON"
        else if(demo && liveDemoAutoPending726)"DEMO"
        else if(demo)"AUTO OFF" else "VERIFIC"
      val c=if(demo && !realAccountSafetyStop517)Color.rgb(25,135,74)
        else if(realAccountSafetyStop517)Color.rgb(188,52,62) else Color.rgb(53,70,92)
      background=rounded(c,c)
    }
    simpleRec783?.text=if(diagnosticRec566!=null)"REC" else ""
    val recent=diagnosticStatus733?.takeIf{android.os.SystemClock.elapsedRealtime()<=diagnosticStatusUntil733}
    test.text=if(realAccountSafetyStop517 || !demo) "TEST TRADE · STOP"
      else if(autoDemoSessionConsumed) {
      if(simpleDockMode783==2) (recent ?: liveDemoStatus724).take(48)
      else if(chartSingleOpenAttempt742==getSharedPreferences(autoShockAttemptPrefs,Context.MODE_PRIVATE).getLong("attemptedWallAt454",-2L)) "ORDIN 2/2" else "AȘTEPT"
    } else "TEST TRADE"
    val bounds=if(demo)TouchTestService.readVerifiedDemoButtonBounds783() else null
    if(bounds==null || root.height<=0 || audioOptions710?.visibility==View.VISIBLE) {
      simpleDockFits783=false
      test.isEnabled=!diagnosticDispatch775 && !explicitReturnRunning794 && audioOptions710?.visibility!=View.VISIBLE
      return
    }
    val params=overlayWindowParams ?:return
    val loc=IntArray(2);root.getLocationOnScreen(loc)
    // Bottom gravity: adding the existing inset recovers the available bottom.
    // Preserve the last verified dock while read-only rotation is in progress.
    val bottom=loc[1]+root.height+params.y
    val room=bottom-bounds.bottom-dp(2)
    val mode=if(room>=dp(84))2 else if(room>=dp(36))1 else 0
    if(mode!=simpleDockMode783) {
      simpleDockFits783=false
      simpleDockMode783=mode
      (test.parent as? android.view.ViewGroup)?.removeView(test)
      if(mode==2) {
        panel.visibility=View.VISIBLE;header.visibility=View.VISIBLE;info.visibility=View.VISIBLE
        info.layoutParams=LinearLayout.LayoutParams(-1,dp(22))
        panel.addView(test,LinearLayout.LayoutParams(-1,dp(30)))
      } else if(mode==1) {
        panel.visibility=View.VISIBLE;header.visibility=View.GONE;info.visibility=View.VISIBLE
        info.layoutParams=LinearLayout.LayoutParams(-1,dp(30))
        info.addView(test,LinearLayout.LayoutParams(dp(97),dp(30)))
      } else {
        panel.visibility=View.GONE
        Toast.makeText(this,"Nu există spațiu sigur sub BUY/SELL • TEST/AUTO blocate",Toast.LENGTH_LONG).show()
      }
      test.isEnabled=false
      root.requestLayout()
      return
    }
    if(mode==0) {simpleDockFits783=false;test.isEnabled=false;return}
    val area=currentOverlayBounds488()
    val targetWidth=bounds.width()
    val targetX=params.x+bounds.centerX()-area.centerX()
    val targetY=(bottom-bounds.bottom-dp(2)-root.height).coerceAtLeast(dp(2))
    if(params.width!=targetWidth || kotlin.math.abs(area.centerX()-bounds.centerX())>2 ||
        kotlin.math.abs(area.top-(bounds.bottom+dp(2)))>2 && params.y!=targetY) {
      simpleDockFits783=false;test.isEnabled=false
      params.width=targetWidth;params.x=targetX;params.y=targetY
      dockAnchored785=true
      try { windowManager.updateViewLayout(root,params);root.post {refreshSimpleDock783()} } catch(_:Throwable){}
      return
    }
    dockAnchored785=true
    simpleDockFits783=(mode>0 && area.top>=bounds.bottom && !Rect.intersects(area,bounds) &&
      kotlin.math.abs(area.left-bounds.left)<=2 && kotlin.math.abs(area.right-bounds.right)<=2)
    // The local TEST click may report a rejection; only request/send can
    // authorize a gesture. This avoids silent taps when a safety guard is active.
    test.isEnabled=!diagnosticDispatch775 && !explicitReturnRunning794
  }
  private fun horizontalOverlayWidth553(): Int =
    WindowManager.LayoutParams.MATCH_PARENT

  private fun positionSavedCorner498(): Boolean {
    val view = overlayView ?: return false
    val params = overlayWindowParams ?: return false
    if (shuttingDown || reviewChildren735!=null) return false
    // 577: ignore historic drag/corner preferences; Android's available
    // window defines the bottom, not raw display height or saved Y.
    val gravity577 = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
    if(directChartProof790 && simplePanel783!=null && dockAnchored785) {
      refreshSimpleDock783()
      return false
    }
    val width577 = horizontalOverlayWidth553()
    val inset577 = dp(2)
    if (params.gravity == gravity577 && params.width == width577 &&
        params.x == 0 && params.y == inset577) return false
    params.gravity = gravity577
    params.width = width577
    params.x = 0
    params.y = inset577
    return try {
      windowManager.updateViewLayout(view, params)
      true
    } catch (_: Throwable) { false }
  }

  // 498: no more auto-centering when checking broker balance or orders.
  // Uncovered chart corners are used by positionSavedCorner498. A manual
  // obstruction must continue to FAIL the independent broker preflight.
  private fun uncoverDemoHeader496(): Boolean = false

  private fun currentOverlayBounds488(): Rect {
    val view = overlayView ?: return Rect()
    val location = IntArray(2)
    view.getLocationOnScreen(location)
    return Rect(location[0], location[1], location[0] + view.width, location[1] + view.height)
  }

  private fun updateOverlay(
    signal: String, details: String, model: String, entryFrameId: Long = -1L
  ) {
    val update = Runnable {
      if (shuttingDown) return@Runnable
      val now = System.currentTimeMillis()
      if(cfResearch713 || pressureVirtual722){
        // SA791 • STRATEGIA 2–5.
        compactStatusText?.text=if(!pressureVirtual722) "CF OBS" else when {
          realAccountSafetyStop517 -> "SA791 • STOP"
          diagnosticStatus733!=null && android.os.SystemClock.elapsedRealtime()<=diagnosticStatusUntil733 -> diagnosticStatus733.orEmpty()
          autoDemoSessionConsumed -> "SA791 • PAUZĂ"
          liveDemoEnabled724 -> "SA791 • DEMO"
          liveDemoAutoPending726 -> "SA791 • SCAN"
          else -> "SA791 • OFF"
        }
        fibObservationView592?.text=if(pressureVirtual722)cfStatus713 else "CF numeric • FĂRĂ ORDINE"
        touchProbeStatus?.text=if(pressureVirtual722) (diagnosticStatus733?.takeIf{android.os.SystemClock.elapsedRealtime()<=diagnosticStatusUntil733} ?: liveDemoStatus724) else cfStatus713+" • "+cfCore713.quoteCount()+" citiri"
        diagnosticButtons738.forEach { (side,button) ->
          button.text="TEST "+side
        }
        signalText?.text="OBS"
        captureStatusText?.text=if(mediaProjection!=null) "LIVE" else "PAUZĂ"
        autoDemoButton?.text=if(pressureVirtual722) (if(liveDemoEnabled724)"AUTO ON • QT DEMO • 3 MIN" else if(liveDemoAutoPending726)"AȘTEPT QT DEMO • OPREȘTE" else "AUTO OFF • QT DEMO") else "DEMO AUTO • PAUZĂ CF"
        return@Runnable
      }
      // The accessibility service can bind/unbind while LIVE is running.
      // Refresh only on state changes; never erase a SIM BUY/SELL test result.
      if (!autoDemoSessionRequested && !autoDemoSessionConsumed &&
          touchProbeStatus?.visibility == View.VISIBLE) {
        val diagnostic = TouchTestService.accessDiagnostic(this@ScalpOverlayService)
        if (diagnostic != lastRobotConnectionDiagnostic) {
          lastRobotConnectionDiagnostic = diagnostic
          touchProbeStatus?.text = diagnostic
        }
      }
      val signalChanged = signal != lastRenderedSignal
      lastRenderedSignal = signal
      val green = signal == "BUY"
      val red = signal == "SELL"
      val opticalFresh = observedCandleAt > 0L &&
        now - observedCandleAt in 0L..5000L && observedOpticalQuality > 0
      val visualDirection = when {
        green -> "BUY"
        red -> "SELL"
        opticalFresh -> observedCandleDirection
        else -> "NONE"
      }
      val visualTone = when (visualDirection) {
        "BUY" -> Color.rgb(0, 137, 75)
        "SELL" -> Color.rgb(192, 50, 64)
        else -> Color.rgb(105, 120, 126)
      }
      // Keep strategy identity visible when the SINGLE shared BIP is issued.
      strategyHeaderText?.text = if ((green || red) && activeStrategy == "SCALP_TREND")
        "SCALP TREND" else if (green || red) "ȘOC" else "ȘOC / SCALP"
      // Repaint the miniature and optical percentage for EVERY live result.
      // The arrow still shows BUY/SELL only after a confirmed SHOCK beep.
      candleGraphic?.direction = visualDirection
      // Repaint shape from most recent observed candle dimensions only.
      if (opticalFresh) candleGraphic?.updateObserved(
        observedBodyPx, observedUpperWickPx, observedLowerWickPx
      )
      if (signalChanged) {
        signalText?.text = when {
          green -> "↑ BUY"
          red -> "↓ SELL"
          else -> "AȘTEAPTĂ"
        }
        signalText?.textSize = if (green || red) 16f else 11f
        signalText?.setTextColor(
          if (green || red) visualTone else Color.rgb(105, 120, 126)
        )
      }
      val streamRecent = lastCapturedImageAt > 0L &&
        now - lastCapturedImageAt in 0L..3500L
      val tfReady = !tfAutomatic || (tfVerified &&
        now - confirmedTfAt in 0L..TF_STALE_MS)
      val brokerConnected = analyzerReady && streamRecent && tfReady &&
        pairReady(now) &&
        lastAnalysisResultAt > 0L &&
        now - lastAnalysisResultAt in 0L..5000L
      val trendFresh = brokerConnected && observedTrendMeasured &&
        observedTrendAt > 0L && now - observedTrendAt in 0L..3500L
      val candleFresh = opticalFresh &&
        (observedCandleDirection == "BUY" || observedCandleDirection == "SELL")
      // Trend of previous CLOSED candles may disagree with the current
      // forming candle. In that case DO NOT paint a green BUY indication
      // while the current market candle is red (or vice versa).
      val trendContradicted = trendFresh && candleFresh &&
        observedTrendDirection != "NONE" &&
        observedTrendDirection != observedCandleDirection
      val trendThresholdMet = trendFresh &&
        observedTrendStrengthPercent > SHOCK_MIN_TREND
      val trendAgrees = trendFresh && candleFresh &&
        observedTrendDirection != "NONE" && !trendContradicted && trendThresholdMet
      val trendDir = if (trendAgrees) observedTrendDirection else "NONE"
      val trendColor = when (trendDir) {
        "BUY" -> Color.rgb(35, 212, 116)
        "SELL" -> Color.rgb(242, 84, 91)
        else -> Color.rgb(180, 192, 206)
      }
      // Measured historical points remain visible in GREY on reversal.
      // Missing/stale candles show a blank guide instead of invented data.
      trendMiniView?.showData(
        if (trendFresh && candleFresh) observedTrendPoints else floatArrayOf(),
        trendDir
      )
      // Keep the measured percent visible even below the DEMO 50% entry gate;
      // grey means observation only and must not suggest a BUY/SELL alert.
      // Show the measured screen-relative movement even when the THREE
      // historical candles give no reliable BUY/SELL trend. Neutral text
      // is an observation only; entry gates remain unchanged.
      trendPercentLabel?.text = if (trendFresh && candleFresh)
        (when (observedTrendDirection) {
          "SELL" -> "−"
          "BUY" -> "+"
          else -> ""
        }) + observedTrendStrengthPercent.toString() + "%"
        else "—%"
      trendPercentLabel?.setTextColor(trendColor)
      trendDirectionLabel?.setTextColor(trendColor)
      trendDirectionLabel?.text = when {
        !candleFresh -> "LUMÂNARE NECITITĂ"
        !trendFresh -> "ISTORIC " + observedTrendHistoryCount + "/3"
        trendContradicted -> "CONTRA TREND"
        observedTrendDirection == "NONE" -> "LATERAL • FĂRĂ SEMNAL"
        !trendThresholdMet -> "PANTĂ ≤25%"
        trendDir == "BUY" -> "ASCENDENT"
        trendDir == "SELL" -> "DESCENDENT"
        else -> "NECONFIRMAT"
      }
      // A new BUY/SELL is displayed on the first confirmed analysis callback.
      // Animation is gated by a real, unexpired signal lock, never OCR colors.
      val activeSignal = if (brokerConnected && (green || red) &&
          lockedDir == signal && now < lockedUntil) signal else "NONE"
      // Single-pair pilot. Auto SIM runs only on a NEW confirmed BIP lock.
      // This is an own-app gesture test, NEVER an order in the broker.
      if (onePairEvalEnabled) {
        val trackedPair = onePairEvalPair
        val observedPair = currentPair(now)
        if (!pairReady(now) && latestMarketAt > 0L &&
            now - latestMarketAt > MARKET_STALE_MS) {
          onePairEvalEnabled = false
          onePairEvalPair = null
          onePairEvalButton?.text = "AUTO SIM OFF"
          touchProbeStatus?.text = "PERECHE PIERDUTĂ • AUTO SIM OPRIT"
        } else if (observedPair != "NEIDENTIFICAT" &&
            pairReady(now) && observedPair != trackedPair) {
          onePairEvalEnabled = false
          onePairEvalPair = null
          onePairEvalButton?.text = "AUTO SIM OFF"
          touchProbeStatus?.text = "ALTĂ PERECHE • AUTO SIM OPRIT"
        } else if (activeSignal != "NONE" && lockedAt > 0L &&
            lockedAt != onePairEvalLastLockAt &&
            trackedPair != null && observedPair == trackedPair &&
            onePairEvalRow?.visibility == View.VISIBLE &&
            touchProbeRow?.visibility == View.VISIBLE &&
            TouchTestService.ready()) {
          onePairEvalLastLockAt = lockedAt
          onePairEvalTouch?.invoke(activeSignal)
        }
      }
      // Test BUY is driven by its own foreground timer, independently of the
      // optical analyzer and updateOverlay() callbacks. No SHOCK gates here.
      // No ON/OFF button: the user explicitly starts Android screen capture
      // once in the app. Auto-arming uses EXACTLY the same QT Demo, 1 USD,
      // payout exact 92%, visible-pair and unique BUY/SELL checks as the former button.
      // If Android/WebView cannot prove them, NO ORDER is sent.
      val eligibleSignal547 =
        activeStrategy == "BREAKOUT" &&
        selectedTimeframe == "M5" &&
        try { channelDisplayAllowed555() } catch (_: Throwable) { false }
      val freshShockForPreflight = entryFrameId > 0L && entryFrameId == frameCount &&
        now - lastFrameAt in 0L..MAX_ALERT_ANALYSIS_AGE_MS &&
        activeSignal != "NONE" && eligibleSignal547 &&
        freshEntryColor578(entryFrameId,activeSignal) &&
        lockedAt > autoDemoEntryCycleStartedAt && lockedAt != autoDemoLockedAt &&
        now - lockedAt in 0L..4_000L
      // Drop only the per-pair permit if the independently visible chart
      // changed; never clear persisted attempted/position state here.
      val currentExecutorPair612 = currentPair(now)
      val visibleExecutorPair612 = if (!fxRotationNavigating &&
        autoDemoSessionRequested && !autoDemoSessionConsumed)
        TouchTestService.readVisibleDemoPair() else null
      if (autoDemoArmed && !fxRotationNavigating &&
          (autoDemoMarket != currentExecutorPair612 ||
           (visibleExecutorPair612 != null && autoDemoMarket != visibleExecutorPair612))) {
        autoDemoArmed = false
        autoDemoMarket = null
        autoDemoExpiry = 0L
        autoDemoLastPreflightAt = 0L
        autoDemoLastPreflightReason = "SINCRONIZEZ PERECHEA ACTUALĂ"
      }
      if (!manualDemoDiagnosticActive552 &&
          !fxRotationNavigating && autoDemoSessionRequested && !autoDemoSessionConsumed && !autoDemoArmed &&
          tradePositionGate.state() == TradePositionGate.State.READY &&
          !closedHistoryInspectionInProgress) {
        val nowClock = android.os.SystemClock.elapsedRealtime()
        if (nowClock >= autoDemoSessionEndAt) {
          autoDemoSessionRequested = false
          autoDemoSessionConsumed = true
          touchProbeStatus?.text = "SESIUNE ÎNCHEIATĂ • PORNEȘTE LIVE DIN NOU"
        } else if (freshShockForPreflight || nowClock - autoDemoLastPreflightAt >= 2500L ||
            autoDemoLastPreflightAt == 0L) {
          autoDemoLastPreflightAt = nowClock
          val pair = currentPair(now)
          val diagnostic = when {
            realAccountSafetyStop517 -> "QT REAL DETECTAT • RESTART LIVE DOAR PE DEMO"
            !TouchTestService.ready() -> "ACCESIBILITATE NECONECTATĂ"
            // 550: "NEIDENTIFICAT" is a temporarily unreadable broker
            // selector, NOT an exotic currency. Check OCR readiness FIRST.
            // Keep strict broker, FX fiat and payout guards unchanged.
            !pairReady(now) || pair == "NEIDENTIFICAT" ->
              if (pendingMarket != null)
                "PERECHE OCR: " + pendingMarket + " • " +
                  pendingMarketCount.coerceAtMost(MARKET_OCR_CONFIRMATIONS) +
                  "/" + MARKET_OCR_CONFIRMATIONS +
                  (if (marketVerified) " • STABILIZARE" else " • VERIFICARE")
              else "PERECHE OCR NECITITĂ • MĂRESC SELECTORUL"
            visibleExecutorPair612 != pair -> "SINCRONIZEZ PERECHEA ACTUALĂ"
            !TouchTestService.isPreferredFxPair517(pair) ->
              "PERECHE FX NEACCEPTATĂ • FĂRĂ ORDINE"
            // Audible BIP is a preference, NOT an execution prerequisite.
            // A verified SHOCK may trigger the one-shot DEMO order with audio
            // muted; all visual, broker and position safety gates stay on.
            !tfReady -> "TF NECONFIRMAT"
            !brokerConnected -> "CADRE LIVE NECONFIRMATE"
            else -> try {
              val nextStake429 = if (CHART_ONLY_DEMO_462) null else desiredVerifiedDemoStake429(pair)
              when {
                // A fresh confirmed signal goes directly to the single
                // final read-only quote below, not through the preview again.
                CHART_ONLY_DEMO_462 && freshShockForPreflight ->
                  "PREGĂTIT AUTO DEMO • VERIFICARE FINALĂ"
                CHART_ONLY_DEMO_462 ->
                  TouchTestService.inspectBrokerDemoOrder488(pair, currentOverlayBounds488())
                nextStake429 == null -> "BLOCAT: REZULTAT / MIZĂ DEMO NECONFIRMATĂ"
                nextStake429 == 100L ->
                  TouchTestService.preflightOneDollarDemoOrder(pair)
                else -> TouchTestService.preflightVerifiedDemoStake429(pair, nextStake429)
              }
            } catch (error: Exception) {
              android.util.Log.e("ScalpAtlasRobot", "Auto start DEMO preflight failed", error)
              "EROARE ANDROID " + error.javaClass.simpleName.take(20)
            }
          }
          autoDemoLastPreflightReason = diagnostic.take(95)
          if (diagnostic.startsWith("PREGĂTIT AUTO DEMO")) {
            demoDiagPreflightEverReady546 = true
            autoDemoLastPreflightReason = "PREGĂTIT"
            autoDemoArmed = true
            autoDemoMarket = pair
            // 453: Analyzer-confirmed BIP and broker preflight may complete
            // in the SAME overlay callback. 452 copied lockedAt here, making
            // the genuine just-emitted SHOCK look like an old signal; it was
            // silently skipped even though DEMO was already user-authorized.
            // Accept this fresh, current-cycle SHOCK once (<=4 seconds old).
            // Never replay a pre-capture BIP or one from a previously
            // unresolved trade. The gesture still needs ALL independent
            // broker/amount/payout/fresh-frame checks below.
            val freshJustConfirmedShock453 = activeSignal != "NONE" &&
              eligibleSignal547 &&
              lockedAt > autoDemoEntryCycleStartedAt &&
              now - lockedAt in 0L..4_000L
            autoDemoLockedAt = if (freshJustConfirmedShock453)
              lockedAt - 1L else lockedAt
            autoDemoExpiry = autoDemoSessionEndAt
            touchProbeStatus?.text = "🤖 DEMO AUTO • MIZĂ VERIFICATĂ • CHANNEL"
          } else {
            if (freshShockForPreflight) {
              lastShockOrderStatus = "FĂRĂ ORDIN • " + diagnostic.take(90)
            }
            touchProbeStatus?.text = "🤖 DEMO AȘTEAPTĂ: " + diagnostic
          }
        }
      }
      // One-shot DEMO order ONLY on a NEW analyzer-confirmed SHOCK lock (sound optional).
      // A five-minute signal display is never a fresh entry instruction.
      if (autoDemoArmed && !manualDemoDiagnosticActive552) {
        val expectedPair = autoDemoMarket
        val seenPair = currentPair(now)
        val nowClock = android.os.SystemClock.elapsedRealtime()
        val pairMismatch = expectedPair == null ||
          (seenPair != "NEIDENTIFICAT" && seenPair != expectedPair)
        val pairLostLong = seenPair == "NEIDENTIFICAT" &&
          latestMarketAt > 0L && now - latestMarketAt > MARKET_STALE_MS
        val uiClosed = overlayView == null || !autoDemoSessionRequested
        // A stale persisted order marker always wins over a fresh BIP.
        // Even a concurrently re-armed UI cannot submit a duplicate order.
        val previousDemoUnresolved453 =
          getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE)
            .getBoolean("attempted", false) ||
          getSharedPreferences(sell404TestPrefs, Context.MODE_PRIVATE)
            .getBoolean("attempted", false)
        // 516: an independently visible active QT DEMO trade must stop
        // NEW automatic orders as well as pausing FX rotation. A badge
        // is only a conservative blocking hint, never settlement evidence.
        val brokerOpenTradeHint516 =
          TouchTestService.inspectVisibleDemoOpenBadgeReadOnly()
            .startsWith("QT DEMO • INDICATOR ")
        val readyForDemo = !fxRotationNavigating &&
          !realAccountSafetyStop517 && !accountRecheckPending &&
          eligibleSignal547 &&
          expectedPair != null && TouchTestService.isPreferredFxPair517(expectedPair) &&
          !fxRotationTradePaused516 && !brokerOpenTradeHint516 && brokerConnected &&
          !autoDemoSessionConsumed && !previousDemoUnresolved453 &&
          tradePositionGate.state() == TradePositionGate.State.READY &&
          TouchTestService.ready() && pairReady(now) &&
          !pairMismatch && !pairLostLong &&
          seenPair == expectedPair && visibleExecutorPair612 == expectedPair &&
          lastCapturedImageAt > 0L &&
          now - lastCapturedImageAt in 0L..3500L &&
          !manualTfConflict &&
          (!tfAutomatic || (tfVerified &&
            now - confirmedTfAt in 0L..TF_STALE_MS))
        // A displayed signal lock must never replay an entry from an older frame.
        val entryFrameCurrent = entryFrameId > 0L && entryFrameId == frameCount &&
          now - lastFrameAt in 0L..MAX_ALERT_ANALYSIS_AGE_MS
        val newShock = activeSignal != "NONE" && entryFrameCurrent &&
          lockedPair610 == seenPair && lockedEpoch610 == marketEpoch &&
          lockedAt > autoDemoEntryCycleStartedAt &&
          freshEntryColor578(entryFrameId,activeSignal) && eligibleSignal547 &&
          lockedAt > 0L && now - lockedAt in 0L..5000L &&
          lockedAt != autoDemoLockedAt
        // A transient OCR/capture gap must not cancel the whole arm.
        // Suspend while waiting for evidence; NEVER tap without fresh data.
        if (nowClock >= autoDemoExpiry || pairMismatch || pairLostLong ||
            uiClosed || !TouchTestService.ready()) {
          if (nowClock >= autoDemoExpiry || uiClosed) {
            autoDemoSessionRequested = false
            autoDemoSessionConsumed = true
          }
          autoDemoArmed = false
          autoDemoMarket = null
          autoDemoExpiry = 0L
          autoDemoButton?.text = if (robotArmedContinuously513)
            "🤖 ARMAT • QT DEMO" else "🤖 PORNEȘTE • ON"
          touchProbeStatus?.text = if (robotArmedContinuously513)
            "🤖 ARMAT • EXECUȚIE ÎN PAUZĂ • REVERIFIC PERECHEA"
          else "AUTO DEMO OPRIT • LIVE INDISPONIBIL"
        } else if (newShock) {
        // 408: A rejected optical/freshness check is NOT a broker order attempt.
        // Never replay this candle, but keep the DEMO session armed so the
        // next NEW verified SHOCK can be evaluated. No click in these paths.
        // Readiness failure before persistence or a gesture is not an order.
        // SA701: if the crossing-frame preflight fails, skip it. The next
        // independently observed crossing may qualify after the existing lock.
        if (closedHistoryInspectionInProgress) autoDemoLockedAt = lockedAt
        // 424 does not yet have a broker-verified dynamic-stake order path.
        // Never submit a new fixed-1USD order after a verified DEMO loss:
        // preparing the next stake field is NOT permission to trade it.
        if (closedHistoryInspectionInProgress) {
          touchProbeStatus?.text = "ISTORIC ÎNCHIS • VERIFICARE READ-ONLY • FĂRĂ ORDIN"
        } else if (!CHART_ONLY_DEMO_462 && demoRecoveryLedger.isRecovering429() &&
            desiredVerifiedDemoStake429(expectedPair ?: "NEIDENTIFICAT") == null) {
          touchProbeStatus?.text =
            "RECUPERARE DEMO • QUOTE / PAYOUT / SOLD NECONFIRMATE"
        } else if (!readyForDemo) {
          val blocker612 = when {
            !tfReady -> "TF OCR NECONFIRMAT"
            visibleExecutorPair612 != expectedPair || seenPair != expectedPair -> "PERECHE NESINCRONIZATĂ"
            previousDemoUnresolved453 || tradePositionGate.state() != TradePositionGate.State.READY -> "ORDIN ANTERIOR NECONFIRMAT"
            fxRotationTradePaused516 || brokerOpenTradeHint516 -> "INDICATOR POZIȚIE ACTIVĂ"
            accountRecheckPending || realAccountSafetyStop517 -> "CONT NECONFIRMAT"
            !brokerConnected -> "CADRE LIVE NECONFIRMATE"
            else -> "REVERIFIC EXECUTOR"
          }
          executorReject613 = blocker612
          executorRejectLock613 = lockedAt
          touchProbeStatus?.text = "BREAKOUT " + activeSignal + " • " + blocker612
        } else {
          // 419: CRITICAL ORDERING FIX. In 418 the prior-attempt marker was
          // committed BEFORE the broker preflight. If WebView rejected an
          // amount, instrument or payout check, the application nonetheless
          // consumed the session and could remain locked indefinitely without
          // even requesting an Android gesture.
          //
          // A read-only broker preflight must succeed BEFORE beginAttempt()
          // or persistent attempted=true. The gesture function still performs
          // its own fresh preflight after the marker is safely committed.
          // A rejection before persistence never licenses an automatic retry
          // of the SAME SHOCK; only a different, new confirmed lock qualifies.
          val tradePair429 = expectedPair ?: "NEIDENTIFICAT"
          val manualOrder = if (CHART_ONLY_DEMO_462) try {
            TouchTestService.readBrokerDemoOrder476(tradePair429)
          } catch (_: Exception) { null } else null
          val stake429 = if (CHART_ONLY_DEMO_462) manualOrder?.first
            else desiredVerifiedDemoStake429(tradePair429)
          val payout429 = if (CHART_ONLY_DEMO_462) manualOrder?.second
            else if (stake429 != null)
            TouchTestService.readVerifiedDemoPayoutForStake429(tradePair429, stake429)
          else null
          val package429 = TouchTestService.activeDemoExecutorPackageForReview()
          val quoteMatches429 = stake429 != null && payout429 != null &&
            demoRecoveryLedger.quote(payout429).stakeCents == stake429
          val latestPreflight = try {
            when {
              !freshEntryColor578(entryFrameId,activeSignal) ->
                "BLOCAT: CULOARE/CADRU EXPIRAT • FĂRĂ ORDIN"
              CHART_ONLY_DEMO_462 && manualOrder == null ->
                TouchTestService.inspectBrokerDemoOrder488(tradePair429, currentOverlayBounds488()).let {
                  if (it.startsWith("PREGĂTIT AUTO DEMO")) "BLOCAT: MIZĂ NECONFIRMATĂ" else it
                }
              !eligibleSignal547 || payout429 != 92 ->
                "BLOCAT: CHANNEL / QT DEMO / PAYOUT 92% NECONFIRMAT"
              CHART_ONLY_DEMO_462 && package429 == null ->
                "BLOCAT: BROKER NECONFIRMAT"
              CHART_ONLY_DEMO_462 ->
                TouchTestService.inspectBrokerDemoOrder488(tradePair429, currentOverlayBounds488())
              !channelDisplayAllowed555() || !quoteMatches429 || package429 == null ->
                "BLOCAT: MIZĂ / PAYOUT / BROKER NECONFIRMATE"
              stake429 == 100L ->
                TouchTestService.preflightOneDollarDemoOrder(tradePair429)
              else ->
                TouchTestService.preflightVerifiedDemoStake429(tradePair429, stake429!!)
            }
          } catch (error: Exception) {
            android.util.Log.e("ScalpAtlas429", "Dynamic DEMO read-only preflight", error)
            "BLOCAT: VERIFICARE ANDROID " + error.javaClass.simpleName.take(22)
          }
          if (!latestPreflight.startsWith("PREGĂTIT AUTO DEMO")) {
            autoDemoLastPreflightReason = latestPreflight.take(95)
            executorReject613 = latestPreflight.take(95)
            executorRejectLock613 = lockedAt
            touchProbeStatus?.text =
              "FĂRĂ ORDIN • PREFLIGHT: " + latestPreflight.take(90)
          } else if (!tradePositionGate.beginAttempt()) {
            autoDemoLockedAt = lockedAt
            executorReject613 = "POZIȚIE ANTERIOARĂ NECONFIRMATĂ"
            executorRejectLock613 = lockedAt
            touchProbeStatus?.text =
              "FĂRĂ ORDIN NOU • POZIȚIE ANTERIOARĂ NECONFIRMATĂ"
          } else {
            autoDemoLockedAt = lockedAt
            executorReject613 = ""
            // Once an actual gesture MAY be attempted, persist the global
            // one-shot marker first. A crash must NEVER duplicate a trade.
            val saved = getSharedPreferences(
              autoShockAttemptPrefs, Context.MODE_PRIVATE
            ).edit()
              .putBoolean("attempted", true)
              .putString("expectedPair429", tradePair429)
              .putString("expectedPackage429", package429)
              .putLong("expectedStakeCents429", stake429 ?: -1L)
              .putBoolean("brokerStake476", CHART_ONLY_DEMO_462)
              .putInt("expectedPayout429", payout429 ?: -1)
              .putString("expectedSide437", activeSignal)
              .putLong("expectedExpiryMs703", TREND_EXPIRY_MS_703)
              .putLong("attemptedAt429", android.os.SystemClock.elapsedRealtime())
              .putLong("attemptedWallAt454", System.currentTimeMillis())
              .commit()
            if (!saved) {
              tradePositionGate.cancelBeforeDispatch()
              executorReject613 = "NU POT SALVA BLOCAREA"
              executorRejectLock613 = lockedAt
              touchProbeStatus?.text =
                "FĂRĂ ORDIN • NU POT SALVA BLOCAREA • AȘTEPT ALT ȘOC"
            } else {
              autoDemoSessionConsumed = true // only a persisted attempt consumes session
              autoDemoArmed = false
              autoDemoMarket = null
              autoDemoExpiry = 0L
              autoDemoButton?.text = "🤖 PORNEȘTE • ON"
              // The exact second preflight runs immediately before the
              // physical gesture. Its explicit PRECHECK_NO_GESTURE result
              // proves that no gesture helper was entered and no broker order
              // was possible. Only THIS case may safely undo a persisted
              // attempted marker, and never replay the old SHOCK lock.
              try {
                // A visual counter INCREASE is required before the cosmetic
                // effect; an Android gesture alone cannot trigger it.
                val badgeBefore512 = if (CHART_ONLY_DEMO_462)
                  readDemoBadgeForEffect512() else null
                // This is a helper invocation count, not a broker-order count.
                demoDiagGestureChecks546 += 1
                demoDiagLastGesture546 = "VERIFICARE ANDROID ÎN CURS"
                val result = if (!freshEntryColor578(entryFrameId,activeSignal))
                  "PRECHECK_NO_GESTURE: CULOARE/CADRU EXPIRAT"
                else if (CHART_ONLY_DEMO_462)
                  TouchTestService.pressVerifiedDemoStakeOnce429(
                    activeSignal, tradePair429, stake429!!, payout429!!, requireExpiry649 = true
                  )
                else if (stake429 == 100L)
                  TouchTestService.pressAutoOneDollarDemoOrderOnce(
                    activeSignal, tradePair429
                  )
                else TouchTestService.pressVerifiedDemoStakeOnce429(
                  activeSignal, tradePair429, stake429!!, requireExpiry649 = true
                )
                demoDiagLastGesture546 = result.take(95)
                if (result.contains("ACCEPTAT DE ANDROID") ||
                    result.contains("TRANSMIS • AȘTEPT ID OPEN")) {
                  // Observe the existing accepted gesture without changing execution.
                  try { startTradeDiagnosticRec618(tradePair429, activeSignal) }
                  catch (e: Throwable) { android.util.Log.w("ScalpAtlasRec618", "Auto REC failed", e) }
                  if (audioMode710 == AudioMode710.BIP) {
                    try { liveTest.onBeep(System.currentTimeMillis(), activeSignal, tradePair429) } catch (_: Throwable) {}
                    playBip(activeSignal)
                  }
                }
                if (CHART_ONLY_DEMO_462 &&
                    (result.contains("ACCEPTAT DE ANDROID") ||
                     result.contains("TRANSMIS • AȘTEPT ID OPEN"))) {
                  val attemptedWall512 = getSharedPreferences(
                    autoShockAttemptPrefs, Context.MODE_PRIVATE
                  ).getLong("attemptedWallAt454", -1L)
                  verifyNewVisualDemoBadge512(tradePair429, attemptedWall512, badgeBefore512)
                }
                if (result.startsWith("PRECHECK_NO_GESTURE:")) {
                  val cleared = getSharedPreferences(
                    autoShockAttemptPrefs, Context.MODE_PRIVATE
                  ).edit().putBoolean("attempted", false).commit()
                  if (cleared && tradePositionGate.cancelBeforeDispatch()) {
                    autoDemoSessionConsumed = false
                    autoDemoArmed = false
                    autoDemoMarket = null
                    autoDemoExpiry = 0L
                    autoDemoLastPreflightAt = 0L
                    autoDemoLastPreflightReason =
                      result.removePrefix("PRECHECK_NO_GESTURE: ").take(95)
                    touchProbeStatus?.text =
                      "FĂRĂ GEST • " + autoDemoLastPreflightReason.take(82) +
                        " • AȘTEPT ALT ȘOC"
                  } else {
                    // Inability to persist the rollback is ambiguous: do
                    // NOT repeat any action until an explicit broker review.
                    tradePositionGate.uncertainResult()
                    touchProbeStatus?.text =
                      "BLOCAT: NU POT MEMORA ANULAREA • FĂRĂ REPETARE"
                  }
                } else {
                  // Any result from a physical gesture helper is uncertain
                  // even if Android reported cancellation or rejection.
                  tradePositionGate.uncertainResult()
                  touchProbeStatus?.text = result
                }
              } catch (error: Exception) {
                android.util.Log.e("ScalpAtlasRobot", "419 uncertain gesture", error)
                demoDiagLastGesture546 = "EROARE GEST: " + error.javaClass.simpleName.take(25)
                tradePositionGate.uncertainResult()
                touchProbeStatus?.text =
                  "GEST NECONFIRMAT • ANDROID " + error.javaClass.simpleName.take(22) +
                    " • VERIFICĂ ISTORIC"
              }
            }
          }
        }
        lastShockOrderStatus = touchProbeStatus?.text?.toString()
      } else if (!readyForDemo) {
          // Diagnostic only; keeps the arm alive for the next fresh frame.
          touchProbeStatus?.text =
            "AUTO DEMO ARMAT • AȘTEAPTĂ CADRU/TF ACTUAL • FĂRĂ ORDIN"
        }
      }
      setPulseRing(activeSignal)
      setSignalBlink(activeSignal)
      // 511: permanent LIVE SHOCK percentage. The engine measures the
      // forming candle on each confirmed screen-capture frame (not WIN odds).
      // NEVER freeze the last alerted/locked percentage for five minutes.
      // A selector, unreadable candle, or stale frame has NO known percent.
      val shockObserved = !fxRotationNavigating && brokerConnected && opticalFresh &&
        observedShockAt > 0L && now - observedShockAt in 0L..3000L
      val percentFromCandle = if (shockObserved) observedShockPercent else 0
      val shockDisplay = if (shockObserved) percentFromCandle.toString() + "%" else "—%"
      qualityText?.text = shockDisplay
      compactStatusText?.text = when {
        fxRotationNavigating -> "SA • ROTAȚIE"
        activeSignal == "BUY" || activeSignal == "SELL" ->
          activeSignal + (if (activeStrategy == "REVERSAL") " • REVERSAL" else " • TREND SCALPING")
        freshStaircase574(now) -> "SA723 • LUMÂNARE VIE"
        channelWatchActive558() -> "SA • WATCH " + channelWatchDirection561
        channelScanDeadline558 > android.os.SystemClock.elapsedRealtime() -> "SA • SCAN " + currentDwellPair549.take(17)
        else -> "SA723 • LUMÂNARE VIE"
      }
      staircaseScoreText576?.visibility = View.GONE
      val fibDemoDisplay592 = lastBrokerAccountStatus.contains("QT DEMO IDENTIFICAT") &&
        !lastBrokerAccountStatus.contains("QT REAL IDENTIFICAT")
      // Direction is a fresh, independent optical observation, not an order.
      val marketLabel593 = if (brokerConnected && fibDemoDisplay592 && freshStaircase574(now))
        when (staircaseDominant593) {
          "BUY" -> "PIAȚĂ ↑"
          "SELL" -> "PIAȚĂ ↓"
          else -> "PIAȚĂ NECLARĂ"
        } else "PIAȚĂ —"
      fibObservationView592?.text = if (brokerConnected && freshFibObservation592(now) &&
        fibDemoDisplay592)
        marketLabel593 + " · " + fibObservationText592 else marketLabel593 + " · FIB OBS —"
      // Temporarily prioritize the observed reversal over the Fibonacci label;
      // keep the same compact row and never change the main BUY/SELL status.
      if (brokerConnected && fibDemoDisplay592 && freshReversal594(now))
        fibObservationView592?.text = "REV OBS " + reversalObservation594
      if (continuationOnly596) fibObservationView592?.text = marketLabel593
      if(scaritaEpoch600==marketEpoch && now-scaritaAt600 in 0L..2500L && !fxRotationNavigating)
        fibObservationView592?.text=scaritaObservation600
      if(cfCollect720) fibObservationView592?.text = "CF • ${cfCore713.quoteCount()} citiri"
      compactStatusText?.setTextColor(when (activeSignal) {
        "BUY" -> Color.rgb(13, 119, 69)
        "SELL" -> Color.rgb(174, 50, 65)
        else -> Color.rgb(74, 93, 106)
      })
      // The candle glyph may be red/green, but the percentage stays NEUTRAL
      // unless the engine emitted the corresponding confirmed signal.
      qualityText?.setTextColor(if (green || red) visualTone else Color.rgb(90, 104, 114))
      val measuredTime = when {
        brokerConnected && (green || red) && lockedDir == signal &&
          now < lockedUntil -> lastConfirmedShockDurationMs
        brokerConnected && observedShockAt > 0L &&
          now - observedShockAt in 0L..3000L -> observedShockDurationMs
        else -> 0L
      }
      shockDurationText?.text = if (measuredTime > 0L)
        ((measuredTime / 100f).roundToInt() / 10f).toString() + " s" else "— s"
      shockReasonText?.text = when {
        fxRotationNavigating -> "ȘOC ÎN PAUZĂ • SELECTOR"
        brokerConnected -> if (green || red) "BIP CONFIRMAT" else shockBlocker
        else -> "FĂRĂ DATE LIVE"
      }
      wickText?.text = if (brokerConnected && observedWickAt > 0L &&
        now-observedWickAt in 0L..3000L) "FITIL " + observedWickPercent + "%"
        else "FITIL —%"
      val candleConnected = brokerConnected && opticalFresh
      val scanStatus = when {
        candleConnected -> "LIVE"
        brokerConnected -> "LUMÂNARE?"
        !analyzerReady -> "MOTOR?"
        !streamRecent -> "ECRAN?"
        !tfReady -> "TF?"
        marketLabelAmbiguous -> "ETICHETĂ?"
        !marketVerified || now - latestMarketAt > MARKET_STALE_MS -> "PERECHE?"
        !pairReady(now) -> "STABIL"
        else -> "GRAFIC?"
      }
      // Show the precise gate holding back LIVE on the main screen, without
      // making the floating panel larger or weakening any signal gate.
      if (now - lastDiagnosticWriteAt >= 2_000L || scanStatus != lastDiagnosticStage) {
        lastDiagnosticWriteAt = now
        lastDiagnosticStage = scanStatus
        val diagnosticReason = when (scanStatus) {
          "MOTOR?" -> "Motorul de analiză nu este pregătit"
          "ECRAN?" -> "Android nu trimite imagini recente"
          "TF?" -> "Intervalul M5/M10/M15 nu este confirmat"
          "PERECHE?" -> "Perechea nu este confirmată"
          "ETICHETĂ?" -> "Nu disting sigur OTC de standard; fără bip"
          "STABIL" -> "Stabilizare: " +
            max(0L, (MARKET_SETTLE_MS - (now - marketStableAt) + 999L) / 1000L) + " s"
          "GRAFIC?" -> "Pereche și TF confirmate; aștept analiza graficului"
          "LUMÂNARE?" -> "Cadre primite, dar nu detectez lumânarea activă"
          else -> "Flux activ; semnal numai după ȘOC confirmat"
        }
        try {
          getSharedPreferences("scalp_atlas_live_diagnostics", Context.MODE_PRIVATE)
            .edit()
            .putString("stage", scanStatus)
            .putString("atlas70Observation", if (atlas70ObservationPair588 == currentPair(now) &&
              atlas70ObservationAt588 > 0L && now-atlas70ObservationAt588 in 0L..2500L &&
              !fxRotationNavigating) atlas70ObservationText588 else "DATE NECONFIRMATE")
            .putString("fibObservation592", if (brokerConnected && freshFibObservation592(now) &&
              fibDemoDisplay592)
              fibObservationDetail592 else "DATE NECONFIRMATE")
            .putString("reversalObservation594", if (brokerConnected && fibDemoDisplay592 &&
              freshReversal594(now)) "REV OBS " + reversalObservation594 else "NICIUN REV CONFIRMAT")
            .putString("reason", diagnosticReason)
            .putString("pair", currentPair(now))
            .putString("timeframe", if (tfAutomatic && !tfVerified) "AUTO ?" else selectedTimeframe)
            .putString("tfOcrSource", if (tfReady) lastTfOcrSource else "NECONFIRMAT")
            .putString("shockBlocker", if (brokerConnected) shockBlocker else "NECONFIRMAT")
            .putInt("demoConfirmedShocks546", demoDiagConfirmedShocks546)
            .putInt("demoConfirmedTrends547", demoDiagConfirmedTrends547)
            .putInt("demoConfirmedSimple553", demoDiagConfirmedSimple553)
            .putInt("demoObservedMaxDepth548", demoDiagMaxObservedDepth548)
            .putString("fxPairMismatch548", lastFxRotationMismatch548)
            .putString("currentDwellPair549", currentDwellPair549)
            .putInt("pairAnalysisFrames549", pairAnalysisFrames549)
            .putLong("pairStudiedSeconds549", if (chartDwellStartedAt549 > 0L)
              (android.os.SystemClock.elapsedRealtime() - chartDwellStartedAt549)
                .coerceAtLeast(0L) / 1000L else 0L)
            .putString("shockRejection549", lastShockReject549)
            .putString("trendRejection549", lastTrendReject549)
            .putString("lastCompletedPair549", lastCompletedPair549)
            .putBoolean("demoPreflightEverReady546", demoDiagPreflightEverReady546)
            .putInt("demoGestureHelperChecks546", demoDiagGestureChecks546)
            .putString("demoLastPreflight546", autoDemoLastPreflightReason)
            .putString("demoLastGesture546", demoDiagLastGesture546)
            .putString("autoGate591", tradePositionGate.state().name)
            .putBoolean("autoPending591", getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE).getBoolean("attempted", false))
            .putBoolean("autoLegacyPending591", getSharedPreferences(sell404TestPrefs, Context.MODE_PRIVATE).getBoolean("attempted", false))
            .putBoolean("autoArmed591", autoDemoArmed)
            .putBoolean("autoRequested591", autoDemoSessionRequested)
            .putBoolean("autoConsumed591", autoDemoSessionConsumed)
            .putBoolean("autoManualTest591", manualDemoDiagnosticActive552)
            .putString("autoOrderReason591", demoOrderVerificationReason ?: autoDemoLastPreflightReason)
            .putString("autoEntry591", if (freshShockForPreflight) "CANDIDAT PROASPĂT" else "FĂRĂ CANDIDAT PROASPĂT")
            .putString("scalpBlocker", if (brokerConnected) scalpBlocker else "NECONFIRMAT")
            .putString("demoRecoveryPlan92ReadOnly", demoRecoveryLedger.diagnostic(92))
            .putLong("frames", frameCount)
            .putLong("results", resultCount)
            .putLong("errors", errorCount)
            .putInt("trendHistoryCount", if (opticalFresh) observedTrendHistoryCount else 0)
            .putBoolean("trendMeasured", trendFresh)
            .putInt("opticalQuality", if (opticalFresh) observedOpticalQuality else 0)
            .putString("candleDirection", if (opticalFresh) observedCandleDirection else "NONE")
            .putLong("updatedAt", now)
            .apply()
        } catch (_: Throwable) {
          // Diagnostics must never interrupt screen capture or SHOCK signals.
        }
      }
      // 451: Draw a read-only recovery quote in the always-visible compact
      // row. It comes from the SAME persisted broker-receipt ledger used by
      // the executor. The actual ORDER stake still needs fresh broker payout,
      // balance and amount-field read-back in the separate QT DEMO preflight.
      // Never infer a LOSS from candle colour, timer, empty OPEN tab or bip.
      val mgText451 = martingaleStatusText
      if (mgText451 != null) {
        val verifiedDemo451 =
          lastBrokerAccountStatus.contains("QT DEMO IDENTIFICAT") &&
          !lastBrokerAccountStatus.contains("QT REAL")
        val unresolvedOld451 = autoDemoSessionConsumed ||
          getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE)
            .getBoolean("attempted", false) ||
          getSharedPreferences(sell404TestPrefs, Context.MODE_PRIVATE)
            .getBoolean("attempted", false)
        val recoveryQuote451 = demoRecoveryLedger.quote(92) // preview only
        val recoveryCents451 = recoveryQuote451.stakeCents
        val recoveryActive451 = demoRecoveryLedger.isRecovering429()
        mgText451.text = when {
          CHART_ONLY_DEMO_462 -> "MIZĂ SETATĂ ÎN BROKER"
          !verifiedDemo451 -> "MG: DOAR QT DEMO"
          unresolvedOld451 || demoRecoveryLedger.verifiedOpenPositionId429() != null ->
            "MG BLOCAT • ORDIN NEVERIFICAT"
          demoRecoveryLedger.needsBaseStakeReset() ->
            "MG: RESET 1,00 USD • AȘTEPT"
          recoveryCents451 == null -> "MG STOP • " + recoveryQuote451.reason.take(17)
          recoveryActive451 ->
            "MG PLAN 92%: " +
              (recoveryCents451 / 100L).toString() + "," +
              (recoveryCents451 % 100L).toString().padStart(2, '0') + " USD"
          else -> "MIZĂ 1,00 USD • MG DEMO"
        }
        mgText451.setTextColor(
          if (verifiedDemo451 && !unresolvedOld451 &&
              recoveryCents451 != null && recoveryActive451)
            Color.rgb(39, 111, 79)
          else Color.rgb(97, 108, 119)
        )
      }
      val demoAccountIdentified =
        lastBrokerAccountStatus.contains("QT DEMO IDENTIFICAT")
      val realAccountIdentified =
        lastBrokerAccountStatus.contains("QT REAL IDENTIFICAT")
      // Account safety has priority over rotation and order status.
      val persistentRobotStatus513 = if (!robotArmedContinuously513 ||
          mediaProjection == null || shuttingDown) null else when {
        realAccountIdentified -> "🤖 OPRIT • QT REAL • ORDINE BLOCATE"
        realAccountSafetyStop517 -> "🤖 OPRIT • PORNEȘTE LIVE PE QT DEMO"
        accountRecheckPending -> "🤖 CONT ÎN VERIFICARE • ORDINE ÎN PAUZĂ"
        !TouchTestService.ready() -> if (TouchTestService.accessDiagnostic(this).startsWith("ACCES DEJA PERMIS"))
          "ACCES PERMIS • ANDROID NECONECTAT"
        else "ACTIVEAZĂ SCALP ATLAS 622 ÎN ACCESIBILITATE"
        !demoAccountIdentified -> "🤖 CONT NECONFIRMAT • ORDINE ÎN PAUZĂ"
        fxRotationTradePaused516 ->
          "ARMAT · TRADE ACTIV"
        tradePositionGate.state() != TradePositionGate.State.READY ||
          autoDemoSessionConsumed -> demoOrderVerificationStatus()
        fxRotationNavigating ->
          "🤖 ARMAT • ROTAȚIE • FĂRĂ ORDIN"
        autoDemoArmed && autoDemoSessionRequested ->
          "🤖 ARMAT • PREFLIGHT QT DEMO OK • ȘOC/TREND"
        autoDemoSessionRequested ->
          "🤖 ARMAT • PREFLIGHT: " + autoDemoLastPreflightReason.take(56)
        else -> "🤖 ARMAT • FĂRĂ SESIUNE EXECUTABILĂ"
      }
      // Reuse the existing narrow footer; no extra controls in compact mode.
      // Display a reason, not a false probability of winning.
      signalGateNote?.text = when {
        persistentRobotStatus513 != null -> persistentRobotStatus513
        realAccountIdentified ->
          "QT REAL • SCANARE LIVE • ORDINE BLOCATE"
        lastBrokerAccountStatus.contains("QT DEMO IDENTIFICAT") &&
          autoDemoArmed && !autoDemoSessionConsumed ->
          "🤖 ȘOC ADAPTIV + FITIL • " + if (activeStrategy == "SHOCK" &&
              activeSignal != "NONE") "ȘOC CONFIRMAT"
            else "ȘOC: " + shockBlocker.take(42)
        lastBrokerAccountStatus.contains("QT DEMO IDENTIFICAT") &&
          autoDemoSessionConsumed -> {
          val priorSellTest = getSharedPreferences(
            sell404TestPrefs, Context.MODE_PRIVATE
          ).getBoolean("attempted", false)
          if (priorSellTest)
            "🔒 ȘOC FLEX • ORDINE BLOCATE • TEST SELL ANTERIOR NECONFIRMAT"
          else "🔒 ȘOC FLEX • ORDINE BLOCATE • ÎNCHIDERE NEVERIFICATĂ"
        }
        lastBrokerAccountStatus.contains("QT DEMO IDENTIFICAT") ->
          if (autoDemoSessionRequested)
            "ARMAT • EXECUȚIE ÎN PAUZĂ: " + autoDemoLastPreflightReason.take(53)
          else "ARMAT • FĂRĂ SESIUNE EXECUTABILĂ"
        lastBrokerAccountStatus.contains("BROKER NECONFIGURAT") -> {
          // 401: show the actual active Android package and SHOCK gate,
          // so a screenshot distinguishes Chrome/PWA/overlay from the
          // verified broker app without sending unsafe orders.
          val appId = lastBrokerAccountStatus
            .substringAfter("APP: ", "NECITIT")
            .substringBefore(" •").take(37)
          "APP: " + appId + "\n" +
            (if (activeSignal == "NONE") "FĂRĂ BUY/SELL: " +
              shockBlocker.take(42) else "SEMNAL • BROKER NECONFIGURAT")
        }
        tradePositionGate.state() == TradePositionGate.State.UNKNOWN ->
          "POZIȚIE NECONFIRMATĂ • VERIFICĂ BROKERUL"
        green || red -> "SEMNAL CONFIRMAT • NU EXECUTĂ ORDINE"
        scanStatus != "LIVE" -> "SCAN " + scanStatus + " • FĂRĂ SEMNAL"
        selectedTimeframe == "M5" && shockBlocker == "AȘTEAPTĂ ȘOC" ->
          "M5 • " + scalpBlocker
        else -> "ȘOC: " + shockBlocker + " • NU WIN"
      }
      // 402: compact card shows probeStatus (the note above is hidden in
      // minimized mode). Keep the exact SHOCK reason visible to the user
      // without opening PROBĂ and without inventing BUY/SELL orders.
      if (autoDemoSessionRequested && !autoDemoSessionConsumed &&
          lastBrokerAccountStatus.contains("QT DEMO IDENTIFICAT")) {
        touchProbeStatus?.text = when {
          fxRotationNavigating -> "🤖 AUTO ACTIV • ROTAȚIE • EXECUȚIE ÎN PAUZĂ"
          // A real SCALP TREND alert may legitimately BIP on M5; only SHOCK
          // is permitted to submit a DEMO broker order in this build.
          activeSignal != "NONE" && activeStrategy == "SCALP_TREND" ->
            "🔔 " + activeSignal + " • SCALP M5 • VERIFIC EXECUȚIE QT DEMO"
          activeSignal != "NONE" && !autoDemoArmed ->
            "🔔 " + activeSignal + " • FĂRĂ ORDIN: " +
              autoDemoLastPreflightReason.take(47)
          autoDemoArmed && activeSignal == "NONE" ->
            if (scanStatus != "LIVE")
              "🤖 AUTO DEMO • SCAN " + scanStatus
            else "🤖 DEMO ARMAT • " + shockBlocker.take(39)
          !autoDemoArmed ->
            "🤖 AUTO ACTIV • VERIFICARE DEMO: " + autoDemoLastPreflightReason.take(49)
          else -> touchProbeStatus?.text?.toString().orEmpty()
        }
      }
      // Preserve the result of a user-triggered physical DEMO gesture pilot;
      // the frequent account monitor must not hide a possible broker order.
      if (autoDemoSessionConsumed &&
          lastBrokerAccountStatus.contains("QT DEMO IDENTIFICAT")) {
        touchProbeStatus?.text = when {
          demoEmptyReviewReads == 1 ->
            "🔒 DEMO • 0 POZIȚII 1/2 • AȘTEPT A DOUA CITIRE"
          // The recorded broker gesture cooldown is mandatory, even if an
          // apparently empty chart would otherwise appear executable.
          !TouchTestService.priorDemoGestureCooldownComplete() ->
            "🔒 DEMO • AȘTEPT EXPIRAREA / VERIFIC POZIȚIA"
          !TouchTestService.ready() ->
            "🔒 DEMO • ACCESIBILITATE NECONECTATĂ"
          verifiedClosedDetail437 != null &&
            now - verifiedClosedDetailAt437 in 0L..90_000L ->
            "📋 ÎNCHIS 2/2 • DESCHIDE TRANZACȚII > DESCHIS"
          firstClosedDetail437 != null &&
            now - firstClosedDetailAt437 in 0L..15_000L ->
            "📋 DETALIU ÎNCHIS 1/2 • CITES CEA DE-A DOUA DOVADĂ"
          // 440: Real navigation errors must be visible above the generic
          // old-ID lock. The lock is still mandatory and never auto-cleared
          // just because the page, pair or any price changed.
          lastAutoDemoHistoryNavStatus.isNotBlank() &&
            android.os.SystemClock.elapsedRealtime() - lastAutoDemoHistoryNavStatusAt in 0L..14_000L ->
            "🔒 DEMO • " + lastAutoDemoHistoryNavStatus.take(90)
          getSharedPreferences(autoShockAttemptPrefs, Context.MODE_PRIVATE)
            .let { prior ->
              prior.getBoolean("attempted", false) &&
                !prior.getString("expectedPair429", null).isNullOrBlank() &&
                demoRecoveryLedger.verifiedOpenPositionId429() == null &&
                android.os.SystemClock.elapsedRealtime() -
                  prior.getLong("attemptedAt429", -1L) !in 0L..110_000L
            } ->
            "🔒 DEMO • ID ORDIN ANTERIOR NECONFIRMAT • CAUT ÎNCHIS"
          activeSignal != "NONE" && activeStrategy == "SCALP_TREND" ->
            "🔒 BIP " + activeSignal + " • SCALP M5 • ȘOC NECONFIRMAT"
          activeSignal != "NONE" && activeStrategy == "SHOCK" ->
            "🔒 BIP " + activeSignal + " • ȘOC VALID • ORDIN BLOCAT: ISTORIC"
          else -> "🔒 DEMO • " + TouchTestService.demoEmptyReviewDiagnostic().take(72)
        }
      }
      // 433: Present a stable history-mode explanation, not the chart
      // errors "TF NECONFIRMAT" or "PERECHE OCR" when browsing old trades.
      // Important broker safety / verified-zero status must remain visible.
      if (historyPageVisible433 && now - historyPageLastSeen433 in 0L..6_000L) {
        val oldLabel433 = touchProbeStatus?.text?.toString().orEmpty()
        val chartOnlyMessage433 =
          oldLabel433.contains("TF NECONFIRMAT") ||
          oldLabel433.contains("PERECHE OCR") ||
          oldLabel433.contains("DEMO NEARMAT") ||
          oldLabel433.contains("SCAN TF") ||
          oldLabel433.contains("AȘTEAPTĂ ȘOC") ||
          oldLabel433.contains("LUMÂNARE?")
        if (chartOnlyMessage433) {
          touchProbeStatus?.text = "📋 ISTORIC DEMO • " +
            historyPageTab433 + " • FĂRĂ ANALIZĂ ȘOC"
        }
      }
      // The old manual SELL pilot must not overwrite current automatic
      // readiness or lock diagnostics. It is only shown while no automatic
      // DEMO workflow is in progress and no previous order remains pending.
      if (!autoDemoSessionRequested && !autoDemoSessionConsumed) {
        sell404Diagnostic?.let { touchProbeStatus?.text = it.take(120) }
      }
      // 546: compact, read-only stage counters survive FX rotation in this LIVE
      // session. "GEST" counts helper checks, never confirmed broker orders.
      // No permissions, trading guards, 20s rotation, or SHOCK thresholds change.
      if (persistentRobotStatus513 != null) {
        if (lastShockOrderStatus != null && demoRecoveryLedger.verifiedOpenPositionId429() != null) {
          lastShockOrderStatus = "ORDIN DEMO CONFIRMAT"
        }
        // Historic PREFL DA was misleading across successive FX pairs.
        val counts546 = "OBS " + demoDiagMaxObservedDepth548 + "% • ȘOC " +
          demoDiagConfirmedShocks546 + " • T" + demoDiagConfirmedTrends547 +
          " • S" + demoDiagConfirmedSimple553 +
          " • G" + demoDiagGestureChecks546
        // One compact line shows scan evidence while detailed reasons remain
        // in the read-only diagnostic preferences above.
        val shockShort549 = when {
          lastShockReject549.contains("REVENIRE/TIMP") -> "REV/TIMP"
          lastShockReject549.contains("FITIL") -> "FITIL"
          lastShockReject549.contains("CONTRA") -> "CONTRA"
          lastShockReject549.contains("AȘTEAPTĂ ȘOC") -> "AȘTEAPTĂ"
          lastShockReject549.contains("CONFIRMAT") -> "OK"
          else -> lastShockReject549.take(13)
        }
        val trendShort549 = when {
          lastTrendReject549.contains("TREND NECLAR") -> "NECLAR"
          lastTrendReject549.contains("CONTRA") -> "CONTRA"
          lastTrendReject549.contains("PANTĂ") -> "PANTĂ"
          lastTrendReject549.contains("RETRAGERE") -> "RETRAGERE"
          lastTrendReject549.contains("CONFIRMAT") -> "OK"
          else -> lastTrendReject549.take(13)
        }
        val reason546 = when {
          realAccountIdentified || realAccountSafetyStop517 -> "QT REAL: ORDINE BLOCATE"
          !demoAccountIdentified -> "CONT DEMO NECONFIRMAT"
          manualDemoTapStatus552 != null ->
            manualDemoTapStatus552!!.take(75)
          fxRotationNavigating ->
            if (channelLastScan561.isNotEmpty()) "ULTIMA: " + channelLastScan561.take(61)
            else if (lastCompletedPair549 != "FĂRĂ PERECHE ANALIZATĂ")
              "ULTIMA: " + lastCompletedPair549.take(61)
            else "ROTAȚIE: " + lastFxRotationMismatch548.take(72)
          autoDemoSessionConsumed ->
            "ORDIN: " + demoOrderVerificationStatus().take(72)
          demoDiagGestureChecks546 > 0 ->
            "ULTIMUL GEST: " + demoDiagLastGesture546.take(61)
          executorReject613.isNotBlank() && executorRejectLock613 == lockedAt &&
            lockedAt > 0L && lockedPair610 == currentPair(now) && lockedEpoch610 == marketEpoch ->
            "EXECUTOR: " + executorReject613.take(75)
          lastShockOrderStatus != null && activeSignal != "NONE" ->
            "ULTIMUL SEMNAL: " + lastShockOrderStatus!!.take(61)
          !autoDemoArmed ->
            "PREFLIGHT: " + autoDemoLastPreflightReason.take(61)
          activeSignal == "NONE" && currentDwellPair549.isNotEmpty() ->
            "F" + pairAnalysisFrames549 +
              " Ș:" + shockShort549 + " T:" + trendShort549
          activeSignal == "NONE" ->
            "SEMNAL: " + shockBlocker.take(61)
          else -> "SEMNAL: " + activeSignal
        }
        val state546 = when {
          realAccountIdentified || realAccountSafetyStop517 ||
            accountRecheckPending || !demoAccountIdentified ||
            autoDemoSessionConsumed -> persistentRobotStatus513
          fxRotationNavigating -> "🤖 ARMAT • ROTAȚIE"
          autoDemoArmed -> "🤖 ARMAT • DEMO VERIFICAT"
          else -> "🤖 ARMAT • PREFLIGHT " + autoDemoLastPreflightReason.take(26)
        }
        // Keep the full diagnostics in the existing journal; the second
        // visible line now exposes the current A/B rejection instead of SHOC counters.
        val freshReason580 = entryReason580.isNotBlank() &&
          entryReasonFrame580 > 0L && entryReasonFrame580 == channelFrameId555 &&
          entryReasonFrame580 == frameCount && entryReasonEpoch580 == marketEpoch &&
          entryReasonPair580 == currentPair(now) && now-lastFrameAt in 0L..2500L &&
          !fxRotationNavigating
        val compactReason580 = if (autoDemoSessionConsumed || activeSignal != "NONE" ||
          !autoDemoArmed || fxRotationNavigating || !demoAccountIdentified ||
          realAccountIdentified || realAccountSafetyStop517 || accountRecheckPending)
          reason546 else if (freshReason580) entryReason580 else "AȘTEPT CADRU NOU"
        // Keep the safety reason and state visible; detailed counters remain in diagnostics.
        touchProbeStatus?.text = state546 + "\n" + compactReason580 + "\n" +
          "BO: " + (if (autoDemoSessionConsumed) "ORDIN ÎN CURS / VERIFICARE"
            else if (freshReason580) entryReason580 else "CADRU NECONFIRMAT")
      }
      captureStatusText?.text = scanStatus
      setLiveCameraDotActive(scanStatus == "LIVE")
      captureStatusText?.setTextColor(
        if (brokerConnected) Color.rgb(0, 137, 75)
        else Color.rgb(105, 120, 126)
      )
      // Internal diagnostics remain in journal/monitor, not over broker graph.
      lastRenderedDetails = details
      lastRenderedModel = model
    }
    // A confirmed signal is evaluated while its analyzer frame is still held.
    // Ordinary visual refreshes retain their queued behavior.
    if (entryFrameId > 0L && Looper.myLooper() == Looper.getMainLooper())
      update.run()
    else mainHandler.post(update)
  }

  override fun onDestroy() {
    disarmAndDetach588()
    try { stopDiagnosticRec566() } catch (_: Throwable) {}
    clearChannelMarker555()
    robotArmedContinuously513 = false
    demoClickTestPending = false
    demoClickMonitorRunning = false
    brokerAccountMonitorRunning = false
    sell404Diagnostic = null
    autoDemoSessionRequested = false
    autoDemoSessionConsumed = true
    shuttingDown = true
    fxRotationTradePaused516 = false
    if (activeOverlayService === this) activeOverlayService = null
    mainHandler.post {
      stopLiveCameraDot()
      stopPulseRing()
      stopNeonEdge434()
      stopSignalBlink()
    }
    try {
      getSharedPreferences("scalp_atlas_live_diagnostics", Context.MODE_PRIVATE)
        .edit()
        .putString("stage", "OPRIT")
        .putString("reason", "Captura ecranului este oprită")
        .putLong("updatedAt", System.currentTimeMillis())
        .apply()
    } catch (_: Throwable) {}
    setKeepScreenForTest(false)
    try {
      liveTest.end(System.currentTimeMillis(), frameCount, resultCount, errorCount, false)
    } catch (_: Throwable) {}
    // Service shutdown ends the session; no signal lock survives a new start.
    lockedDir = null
    lockedUntil = 0L
    lockedAt = 0L
    try { virtualDisplay?.release() } catch (_: Throwable) {}
    try { imageReader?.close() } catch (_: Throwable) {}
    try { mediaProjection?.stop() } catch (_: Throwable) {}
    try { ocrRecognizer.close() } catch (_: Throwable) {}
    try { winBadgeOcr553.close() } catch (_: Throwable) {}
    try { tfCropOcrRecognizer.close() } catch (_: Throwable) {}
    try { pairCropOcrRecognizer.close() } catch (_: Throwable) {}
    onePairEvalEnabled = false
    onePairEvalPair = null
    onePairEvalTouch = null
    onePairEvalButton = null
    onePairEvalRow = null
    demoBrokerInspectionRow = null
    demoBrokerOrderRow = null
    demoAmountCheckRow = null
    autoDemoArmed = false
    autoDemoMarket = null
    autoDemoExpiry = 0L
    autoDemoButton = null
    autoDemoRow = null
    fxRotationStatusButton513 = null
    martingaleStatusText = null
    onePairEvalAutoPending = false
    overlayWindowParams = null
    virtualDisplay = null
    imageReader = null
    mediaProjection = null

    try { captureThread?.quitSafely() } catch (_: Throwable) {}
    captureThread = null
    captureHandler = null

    mainHandler.post {
      clearMoneyBurst512()
      rotatingBrainAnimator467?.cancel()
      rotatingBrainAnimator467 = null
      try { analyzerWebView?.destroy() } catch (_: Throwable) {}
      analyzerWebView = null
      try { overlayView?.let { windowManager.removeView(it) } } catch (_: Throwable) {}
      retryDemoRotationAfterLiveRestart = null
      resumeVerifiedRotation772 = null
      resetRotationAfterDemo793 = null
      overlayView = null
    }

    super.onDestroy()
  }
}


/**
 * REC 566: local silent diagnostic MP4 from the EXISTING captured bitmap.
 * Never creates a MediaProjection, VirtualDisplay, broker gesture or order.
 * One in-flight scaled frame at most, at most one sample per second.
 * The encoder and disk operations run on a dedicated worker.
 */
private class DiagnosticRec566(
  private val context: Context,
  durationMs: Long,
  initialLabel: String?,
  private val finished: (Boolean,String)->Unit
) {
  private val worker = HandlerThread("ScalpAtlasRec566").apply { start() }
  private val handler = Handler(worker.looper)
  private val started = android.os.SystemClock.elapsedRealtime()
  private val startedWall618 = System.currentTimeMillis()
  @Volatile private var deadline618 = started + durationMs
  @Volatile private var label618 = initialLabel
  private val pending = AtomicBoolean(false)
  @Volatile private var accepting = true
  private var lastSample = -1000L
  private var encoder: MediaCodec? = null
  private var muxer: MediaMuxer? = null
  private var temp: File? = null
  private var track = -1
  private var muxStarted = false
  private var width = 0
  private var height = 0
  private var submitted = 0
  private var written = 0
  private var lastPts = -1L
  private var failure: String? = null
  private var pixels = IntArray(0)
  private val info = MediaCodec.BufferInfo()
  fun isAccepting() = accepting
  @Synchronized fun sampleDue740(): Boolean = accepting &&
    android.os.SystemClock.elapsedRealtime()-started-lastSample>=1000L
  fun remainingMs618() = (deadline618 - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L)

  @Synchronized fun extendForTrade618(durationMs: Long, label: String): Boolean {
    if (!accepting) return false
    deadline618 = android.os.SystemClock.elapsedRealtime() + durationMs
    label618 = label
    return true
  }

  @Synchronized fun offer(source: Bitmap, verifiedDemo: ()->Boolean) {
    if (!accepting) return
    val elapsed = android.os.SystemClock.elapsedRealtime()-started
    if (remainingMs618() == 0L) { stop(); return }
    if (elapsed-lastSample < 1000L || !pending.compareAndSet(false,true)) return
    lastSample = elapsed
    // Do not sample other apps, settings or a non-demo broker.
    if (!try { verifiedDemo() } catch (_: Throwable) { false }) {
      pending.set(false)
      return
    }
    val copy = try {
      val w = minOf(480,source.width).coerceAtLeast(2) and -2
      val h = ((source.height.toLong()*w/source.width).toInt().coerceAtLeast(2)) and -2
      val scaled = Bitmap.createScaledBitmap(source,w,h,true)
      if (scaled === source) source.copy(Bitmap.Config.ARGB_8888,false) else scaled
    } catch (_: Throwable) { pending.set(false); return }
    if (copy == null) { pending.set(false); return }
    if (!handler.post {
      try {
        if (failure == null) encode(copy,elapsed*1000L)
      } catch (e: Throwable) {
        failure = e.javaClass.simpleName
        stop()
      } finally {
        copy.recycle()
        pending.set(false)
      }
    }) { copy.recycle(); pending.set(false) }
  }

  private fun setup(frame: Bitmap) {
    width=frame.width; height=frame.height
    pixels=IntArray(width*height)
    val file=File.createTempFile("sa566_",".mp4",context.cacheDir)
    temp=file
    val c=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
    encoder=c
    val format=MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,width,height).apply {
      setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
      setInteger(MediaFormat.KEY_BIT_RATE,650_000)
      setInteger(MediaFormat.KEY_FRAME_RATE,1)
      setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1)
    }
    c.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE)
    c.start()
    muxer=MediaMuxer(file.absolutePath,MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
  }

  private fun encode(frame: Bitmap, pts: Long) {
    if (encoder == null) setup(frame)
    if (frame.width != width || frame.height != height) return
    val c=encoder ?: return
    drain(false)
    val input=c.dequeueInputBuffer(0)
    if (input < 0) return
    val image=c.getInputImage(input) ?: error("YUV indisponibil")
    val planes=image.planes
    if (planes.size != 3) error("YUV invalid")
    frame.getPixels(pixels,0,width,0,0,width,height)
    fun put(plane: android.media.Image.Plane,x:Int,y:Int,v:Int) {
      val buffer=plane.buffer
      val index=y*plane.rowStride+x*plane.pixelStride
      buffer.put(index,v.coerceIn(0,255).toByte())
    }
    // BT.601 limited-range YUV420, chroma averaged across the 2x2 block.
    for (y in 0 until height step 2) for (x in 0 until width step 2) {
      var rs=0; var gs=0; var bs=0
      for (dy in 0..1) for (dx in 0..1) {
        val p=pixels[(y+dy)*width+x+dx]
        val r=p shr 16 and 255; val g=p shr 8 and 255; val b=p and 255
        put(planes[0],x+dx,y+dy,((66*r+129*g+25*b+128) shr 8)+16)
        rs+=r;gs+=g;bs+=b
      }
      val r=rs/4;val g=gs/4;val b=bs/4
      put(planes[1],x/2,y/2,((-38*r-74*g+112*b+128) shr 8)+128)
      put(planes[2],x/2,y/2,((112*r-94*g-18*b+128) shr 8)+128)
    }
    val timestamp=maxOf(pts,lastPts+1)
    c.queueInputBuffer(input,0,width*height*3/2,timestamp,0)
    lastPts=timestamp
    submitted++
    drain(false)
  }

  private fun drain(finishing: Boolean): Boolean {
    val c=encoder ?: return false
    val m=muxer ?: return false
    val deadline=android.os.SystemClock.elapsedRealtime()+if(finishing) 2000L else 30L
    do {
      val out=c.dequeueOutputBuffer(info,if(finishing) 10_000L else 0L)
      when {
        out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
          if(muxStarted) error("Format schimbat")
          track=m.addTrack(c.outputFormat)
          m.start();muxStarted=true
        }
        out>=0 -> {
          val eos=info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
          try {
            val b=c.getOutputBuffer(out)
            if (muxStarted && b!=null && info.size>0 &&
                info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG==0) {
              b.position(info.offset);b.limit(info.offset+info.size)
              m.writeSampleData(track,b,info);written++
            }
          } finally { c.releaseOutputBuffer(out,false) }
          if(eos)return true
        }
        out==MediaCodec.INFO_TRY_AGAIN_LATER && !finishing -> return false
      }
    } while (android.os.SystemClock.elapsedRealtime()<deadline)
    return false
  }

  @Synchronized fun stop() {
    if (!accepting) return
    accepting=false
    handler.post { finish() }
  }

  private fun finish() {
    var published=false
    try {
      if(failure==null && submitted>0) {
        val c=encoder ?: error("Encoder absent")
        drain(false)
        val input=c.dequeueInputBuffer(100_000L)
        if(input<0) error("EOS indisponibil")
        c.queueInputBuffer(input,0,0,maxOf(lastPts+1,0L),MediaCodec.BUFFER_FLAG_END_OF_STREAM)
        if(!drain(true)) error("Finalizare video incompletă")
        if(!muxStarted || written<2) error("Prea puține cadre")
        muxer?.stop();muxStarted=false
        muxer?.release();muxer=null
        val file=temp ?: error("Fișier absent")
        val name="ScalpAtlas_REC_"+java.text.SimpleDateFormat("yyyyMMdd_HHmmss",java.util.Locale.US)
          .format(java.util.Date(startedWall618))+(label618?.let { "_"+it } ?: "")+".mp4"
        val values=ContentValues().apply {
          put(MediaStore.Video.Media.DISPLAY_NAME,name)
          put(MediaStore.Video.Media.MIME_TYPE,"video/mp4")
          put(MediaStore.Video.Media.RELATIVE_PATH,Environment.DIRECTORY_MOVIES+"/ScalpAtlas")
          put(MediaStore.Video.Media.IS_PENDING,1)
        }
        val resolver=context.contentResolver
        val uri=resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,values)
          ?: error("Galerie indisponibilă")
        try {
          resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            ?: error("Scriere indisponibilă")
          val complete=ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING,0) }
          if(resolver.update(uri,complete,null,null)<=0) error("Publicare eșuată")
          published=true
          // A local pointer only; the gallery owns the published MP4.
          try { context.getSharedPreferences("scalpatlas_rec740",Context.MODE_PRIVATE).edit()
            .putString("lastUri",uri.toString()).apply() } catch(_:Throwable) {}
        } catch(e:Throwable) { resolver.delete(uri,null,null);throw e }
      }
    } catch(e:Throwable) {
      failure=e.javaClass.simpleName
    } finally {
      try { encoder?.stop() } catch (_:Throwable) {}
      try { encoder?.release() } catch (_:Throwable) {}
      try { if(muxStarted) muxer?.stop() } catch (_:Throwable) {}
      try { muxer?.release() } catch (_:Throwable) {}
      temp?.delete()
      worker.quitSafely()
      finished(published,if(published) "REC salvat în Galerie • ScalpAtlas" else
        "REC nesalvat • "+(failure ?: "cadre insuficiente"))
    }
  }
}
