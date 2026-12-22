package com.scalpatlas.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.facebook.react.bridge.ActivityEventListener
import com.facebook.react.bridge.BaseActivityEventListener
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod

class ScalpOverlayModule(
  private val reactContext: ReactApplicationContext
) : ReactContextBaseJavaModule(reactContext) {

  companion object {
    private const val CAPTURE_REQUEST = 4815
    private var capturePromise: Promise? = null
  }

  private val activityListener: ActivityEventListener = object : BaseActivityEventListener() {
    override fun onActivityResult(activity: Activity, requestCode: Int, resultCode: Int, data: Intent?) {
      if (requestCode != CAPTURE_REQUEST) return

      val promise = capturePromise
      capturePromise = null

      if (resultCode != Activity.RESULT_OK || data == null) {
        promise?.reject("CAPTURE_DENIED", "Capturarea ecranului nu a fost permisă.")
        return
      }

      if (!TouchTestService.ready()) {
        promise?.resolve("ACCESS_NOT_CONNECTED")
        return
      }

      val serviceIntent = Intent(reactContext, ScalpOverlayService::class.java).apply {
        action = ScalpOverlayService.ACTION_START
        putExtra(ScalpOverlayService.EXTRA_RESULT_CODE, resultCode)
        putExtra(ScalpOverlayService.EXTRA_RESULT_DATA, data)
      }

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        reactContext.startForegroundService(serviceIntent)
      } else {
        reactContext.startService(serviceIntent)
      }

      promise?.resolve("STARTED")
    }
  }

  init {
    reactContext.addActivityEventListener(activityListener)
  }

  override fun getName(): String = "ScalpOverlay"

  @ReactMethod
  fun startOverlayMode(promise: Promise) {
    val activity = reactContext.currentActivity
    if (activity == null) {
      promise.reject("NO_ACTIVITY", "Aplicația nu este activă.")
      return
    }

    // Android alone binds accessibility. Give a pending bind a short chance,
    // never grant it ourselves and never open the diagnostic activity on LIVE.
    val handler = Handler(Looper.getMainLooper())
    fun startWhenReady(remaining: Int) {
      if (activity.isFinishing || activity.isDestroyed || reactContext.currentActivity !== activity) {
        promise.reject("NO_ACTIVITY", "Redeschide ScalpAtlas.")
        return
      }
      if (!TouchTestService.ready()) {
        if (remaining > 0) {
          handler.postDelayed({ startWhenReady(remaining - 1) }, 300L)
        } else {
          promise.resolve("ACCESS_NOT_CONNECTED")
        }
        return
      }
      if (!Settings.canDrawOverlays(reactContext)) {
        val intent = Intent(
          Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
          Uri.parse("package:" + reactContext.packageName)
        ).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        reactContext.startActivity(intent)
        promise.resolve("OVERLAY_PERMISSION_REQUIRED")
        return
      }
      if (capturePromise != null) {
        promise.reject("BUSY", "Cererea pentru capturarea ecranului este deja deschisă.")
        return
      }
      try {
        val manager = reactContext.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        capturePromise = promise
        activity.startActivityForResult(manager.createScreenCaptureIntent(), CAPTURE_REQUEST)
      } catch (error: Throwable) {
        capturePromise = null
        promise.reject("CAPTURE_START_FAILED", "Nu pot porni captura Android.", error)
      }
    }
    activity.runOnUiThread { startWhenReady(10) }
  }

  @ReactMethod
  fun openAccessibilitySettings(promise: Promise) {
    val activity = reactContext.currentActivity
    if (activity == null) {
      promise.reject("NO_ACTIVITY", "Redeschide ScalpAtlas.")
      return
    }
    activity.runOnUiThread {
      try {
        activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        promise.resolve("SETTINGS_OPENED")
      } catch (error: Throwable) {
        promise.reject("SETTINGS_ERROR", "Nu pot deschide accesibilitatea.", error)
      }
    }
  }

  @ReactMethod
  fun openAppSettings(promise: Promise) {
    val activity = reactContext.currentActivity
    if (activity == null) {
      promise.reject("NO_ACTIVITY", "Redeschide ScalpAtlas.")
      return
    }
    activity.runOnUiThread {
      try {
        activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
          Uri.parse("package:" + reactContext.packageName)))
        promise.resolve("SETTINGS_OPENED")
      } catch (error: Throwable) {
        promise.reject("SETTINGS_ERROR", "Nu pot deschide informațiile aplicației.", error)
      }
    }
  }

  /**
   * Expose the ACTUAL installed versionCode to the main screen.
   * This detects stale APKs and accidentally opened duplicate apps without
   * writing any version label over the broker chart.
   */
  @ReactMethod
  fun getBuildInfo(promise: Promise) {
    try {
      val info = reactContext.packageManager.getPackageInfo(reactContext.packageName, 0)
      val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        info.longVersionCode
      } else {
        @Suppress("DEPRECATION")
        info.versionCode.toLong()
      }
      promise.resolve("BUILD " + versionCode + " · " + reactContext.packageName)
    } catch (error: Throwable) {
      promise.reject("BUILD_INFO_ERROR", "Nu pot citi versiunea instalată.", error)
    }
  }

  /**
   * Read only non-sensitive LIVE counters and gating status. The user can
   * inspect why SCAN is blocked on the home screen; no image is exported.
   */
  @ReactMethod
  fun getLiveDiagnostics(promise: Promise) {
    try {
      val prefs = reactContext.getSharedPreferences(
        "scalp_atlas_live_diagnostics", Context.MODE_PRIVATE
      )
      val now = System.currentTimeMillis()
      val updatedAt = prefs.getLong("updatedAt", 0L)
      val fresh = updatedAt > 0L && updatedAt <= now && now - updatedAt <= 8_000L
      val stage = if (fresh) prefs.getString("stage", "OPRIT") ?: "OPRIT" else "OPRIT"
      if (stage == "OPRIT") {
        promise.resolve("FLUX OPRIT · pornește LIVE pentru diagnostic")
      } else {
        val tf = prefs.getString("timeframe", "AUTO ?") ?: "AUTO ?"
        val pair = prefs.getString("pair", "NEIDENTIFICAT") ?: "NEIDENTIFICAT"
        val reason = prefs.getString("reason", "În verificare") ?: "În verificare"
        val frames = prefs.getLong("frames", 0L)
        val results = prefs.getLong("results", 0L)
        val errors = prefs.getLong("errors", 0L)
        val tfSource = prefs.getString("tfOcrSource", "NECONFIRMAT") ?: "NECONFIRMAT"
        val opticalQuality = prefs.getInt("opticalQuality", 0)
        val candleDirection = prefs.getString("candleDirection", "NONE") ?: "NONE"
        val candleState = if (opticalQuality > 0 && candleDirection != "NONE")
          "LUMÂNARE: detectată" else "LUMÂNARE: neconfirmată"
        val m5State = when {
          tf != "M5" -> "M5: neconfirmat"
          opticalQuality <= 0 || candleDirection == "NONE" -> "M5: date indisponibile"
          else -> "M5: lumânare detectată"
        }
        val account = TouchTestService.inspectBrokerAccountReadOnly().substringBefore(" •")
        val shockBlock = prefs.getString("shockBlocker", "NECONFIRMAT") ?: "NECONFIRMAT"
        val scalpBlock = prefs.getString("scalpBlocker", "NECONFIRMAT") ?: "NECONFIRMAT"
        val autoState591 = prefs.getString("autoGate591", "?") ?: "?"
        val pending591 = prefs.getBoolean("autoPending591", false) || prefs.getBoolean("autoLegacyPending591", false)
        val autoFlags591 = "CERUT=" + prefs.getBoolean("autoRequested591", false) +
          " ARMAT=" + prefs.getBoolean("autoArmed591", false) +
          " CONSUMAT=" + prefs.getBoolean("autoConsumed591", false) +
          " TEST=" + prefs.getBoolean("autoManualTest591", false)
        val autoReason591 = prefs.getString("autoOrderReason591", "NECONFIRMAT")
        val autoEntry591 = prefs.getString("autoEntry591", "NECONFIRMAT")
        val autoChecks591 = prefs.getInt("demoDiagGestureChecks546", 0)
        val lastGesture591 = prefs.getString("demoLastGesture546", "FĂRĂ GEST")
        promise.resolve(
          "FLUX " + stage + " · TF " + tf + " · " + pair + "\n" +
            "Citire TF: " + tfSource + " · " + candleState + "\n" +
            account + " · " + m5State + "\n" +
            "ȘOC: " + shockBlock + " · SCALP: " + scalpBlock + "\n" +
            "AUTO: " + autoState591 + " · ORDIN VECHI=" + pending591 + "\n" +
            autoFlags591 + "\n" + autoReason591 + "\n" + autoEntry591 +
            " · VERIFICĂRI GEST=" + autoChecks591 + "\n" + lastGesture591 + "\n" +
            "FIB OBS: " + (if (TouchTestService.demoFxAccountInForeground() &&
              !TouchTestService.realFxAccountVisible() && tf == "M5")
              prefs.getString("fibObservation592", "DATE NECONFIRMATE") else "DEMO M5 NECONFIRMAT") + "\n" +
            "REV OBS: " + (if (TouchTestService.demoFxAccountInForeground() &&
              !TouchTestService.realFxAccountVisible() && tf == "M5")
              prefs.getString("reversalObservation594", "DATE NECONFIRMATE") else "DEMO M5 NECONFIRMAT") + "\n" +
            "Cadre " + frames + " · Analize " + results + " · Erori " + errors +
            "\nATLAS 70 • OBS: " + (if (TouchTestService.demoFxAccountInForeground() && !TouchTestService.realFxAccountVisible() && tf == "M5") prefs.getString("atlas70Observation", "DATE NECONFIRMATE") else "DEMO M5 NECONFIRMAT") + "\n" + reason
        )
      }
    } catch (error: Throwable) {
      promise.reject("LIVE_DIAGNOSTICS_ERROR", "Nu pot citi starea LIVE.", error)
    }
  }

  @ReactMethod
  fun getTouchTestStatus(promise: Promise) {
    // Read-only diagnostic. This does not request or change Android permissions.
    val diagnostic = TouchTestService.accessDiagnostic(reactContext)
    promise.resolve(when {
      TouchTestService.ready() -> "CONECTAT • ACCESIBILITATE ACTIVĂ"
      diagnostic.startsWith("ACCES DEJA PERMIS") ->
        "PERMISIUNE ACORDATĂ • ANDROID NECONECTAT"
      else -> "NECONECTAT • " + diagnostic
    })
  }

  @ReactMethod
  fun openTouchTest(promise: Promise) {
    val activity = reactContext.currentActivity
    if (activity == null) {
      promise.reject("NO_ACTIVITY", "Scalp Atlas trebuie deschis.")
      return
    }
    activity.runOnUiThread {
      activity.startActivity(Intent(activity, TouchTestActivity::class.java))
      promise.resolve("TEST_OPENED")
    }
  }

  @ReactMethod
  fun stopOverlayMode(promise: Promise) {
    // stopService is immediate and works even when Android forbids starting
    // background services; onDestroy removes the floating window and capture.
    val intent = Intent(reactContext, ScalpOverlayService::class.java)
    reactContext.stopService(intent)
    promise.resolve("STOPPED")
  }
}
