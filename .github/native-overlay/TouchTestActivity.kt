package com.scalpatlas.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.graphics.Rect
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Isolated Android gesture test. No broker, strategy or order API is called. */
class TouchTestActivity : Activity() {
  private lateinit var status: TextView
  private data class PendingTap(val id: Long, val side: String, var completed: Boolean = false, var received: Boolean = false)
  private var pending: PendingTap? = null
  private var sequence = 0L

  private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
  private fun button(label: String, color: Int) = Button(this).apply {
    text = label
    isAllCaps = false
    textSize = 14f
    setTextColor(Color.WHITE)
    setBackgroundColor(color)
  }
  private fun label(value: String) = TextView(this).apply {
    text = value
    textSize = 15f
    setTextColor(Color.WHITE)
    gravity = Gravity.CENTER
    setPadding(dp(4), dp(4), dp(4), dp(4))
  }
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // The test is deliberately standalone. Release any covering LIVE window
    // and never clear its persisted order ledger.
    stopService(Intent(this, ScalpOverlayService::class.java))
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      gravity = Gravity.CENTER_HORIZONTAL
      setPadding(dp(12), dp(12), dp(12), dp(12))
      setBackgroundColor(Color.rgb(14, 19, 26))
    }
    val scroll = ScrollView(this).apply { isFillViewport = true }
    scroll.addView(root)
    setContentView(scroll)
    fun add(v: View, height: Int = 48) {
      root.addView(v, LinearLayout.LayoutParams(-1, dp(height)).apply { bottomMargin = dp(6) })
    }
    fun row(left: View, right: View, height: Int = 56) {
      val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
      line.addView(left, LinearLayout.LayoutParams(0, -1, 1f).apply { marginEnd = dp(4) })
      line.addView(right, LinearLayout.LayoutParams(0, -1, 1f))
      add(line, height)
    }
    add(label("TEST APĂSARE • SA736"), 43)
    status = label("Verific accesibilitatea…").apply { setTextColor(Color.rgb(216,231,247)) }
    add(status, 90)
    add(label("Comandă manuală către ScalpAtlas"), 32)
    val requestBuy = button("TEST BUY", Color.rgb(8, 122, 71))
    val requestSell = button("TEST SELL", Color.rgb(155, 33, 58))
    row(requestBuy, requestSell)
    add(label("Ținte virtuale • nu apăsa aici"), 30)
    val buy = button("ȚINTĂ BUY", Color.rgb(4, 67, 40))
    val sell = button("ȚINTĂ SELL", Color.rgb(92, 19, 35))
    row(buy, sell, 66)
    buy.setOnClickListener { received("BUY") }
    sell.setOnClickListener { received("SELL") }
    requestBuy.setOnClickListener { simulate("BUY", buy) }
    requestSell.setOnClickListener { simulate("SELL", sell) }
    val settings = button("VERIFICĂ ACCESIBILITATE", Color.rgb(43,76,104))
    add(settings, 48)
    settings.setOnClickListener {
      if (TouchTestService.ready()) status.text = "ROBOT CONECTAT • ACCESIBILITATE ACTIVĂ"
      else startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }
    val appInfo = button("INFO APLICAȚIE", Color.rgb(54,76,95))
    val battery = button("BATERIE", Color.rgb(54,76,95))
    row(appInfo, battery, 46)
    val openInfo = {
      startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + packageName)))
    }
    appInfo.setOnClickListener { openInfo() }
    battery.setOnClickListener { openInfo() }
    add(label("Test local. Nicio tranzacție. Nu atinge țintele cu degetul."), 50)
  }

  override fun onResume() {
    super.onResume()
    val resumeSequence = sequence
    status.postDelayed({
      if (!isFinishing && pending == null && sequence == resumeSequence) {
        status.text = if (TouchTestService.ready()) "ROBOT CONECTAT • ALEGE BUY SAU SELL"
          else TouchTestService.accessDiagnostic(this)
      }
    }, 350L)
  }

  override fun onPause() {
    pending = null
    super.onPause()
  }

  private fun successIfConfirmed(tap: PendingTap) {
    if (pending?.id == tap.id && tap.completed && tap.received) {
      pending = null
      status.text = "SUCCES: ScalpAtlas a apăsat " + tap.side + " • gest și țintă confirmate."
    }
  }

  private fun received(direction: String) {
    val tap = pending
    if (tap == null || tap.side != direction) {
      status.text = "Atingere manuală în țintă. Folosește TEST " + direction + "."
      return
    }
    tap.received = true
    successIfConfirmed(tap)
  }

  private fun simulate(direction: String, target: View) {
    if (!TouchTestService.ready()) {
      status.text = TouchTestService.accessDiagnostic(this)
      return
    }
    if (!hasWindowFocus()) {
      status.text = "TEST BLOCAT • ECRANUL NU ESTE ACTIV"
      return
    }
    if (pending != null) {
      status.text = "Așteaptă rezultatul atingerii în curs."
      return
    }
    val visible = Rect()
    if (!target.isShown || target.width <= 0 || target.height <= 0 ||
        !target.getLocalVisibleRect(visible) || !visible.contains(target.width / 2, target.height / 2)) {
      status.text = "TEST BLOCAT • CENTRUL ȚINTEI NU ESTE VIZIBIL"
      return
    }
    val tap = PendingTap(++sequence, direction)
    pending = tap
    val screen = IntArray(2)
    target.getLocationOnScreen(screen)
    val x = screen[0] + target.width / 2f
    val y = screen[1] + target.height / 2f
    status.text = "ScalpAtlas trimite gestul " + direction + "…"
    // The service independently checks that its own package is foreground.
    val sent = TouchTestService.tryTestTap(x, y) { completed ->
      if (pending?.id == tap.id) {
        if (!completed) {
          pending = null
          status.text = "EȘEC • gest anulat de Android."
        } else {
          tap.completed = true
          successIfConfirmed(tap)
        }
      }
    }
    if (!sent) {
      pending = null
      status.text = "EȘEC • Android nu a pornit gestul; verifică accesibilitatea."
      return
    }
    status.postDelayed({
      if (pending?.id == tap.id) {
        pending = null
        status.text = if (tap.completed) "EȘEC • gest transmis, țintă nerecepționată."
          else "EȘEC • Android nu a confirmat gestul."
      }
    }, 2500L)
  }
}
