package com.scalpatlas.livealerts

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.ComponentName
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.graphics.Rect
import android.view.View
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/** A user-invoked read-only broker-label probe and isolated test gestures. No broker orders. */
class TouchTestService : AccessibilityService() {
  companion object {
    @Volatile private var connected: TouchTestService? = null
    fun ready(): Boolean = connected != null && connected?.realLatch660 == false
    // All broker actions must use a freshly identified accessibility control.
    // A detected Real label latches the session off until manual re-enable.
    private fun safeAction660(svc:TouchTestService,root:AccessibilityNodeInfo,node:AccessibilityNodeInfo,
      action:Int, expected:Rect, expiresAt:Long=Long.MAX_VALUE):Boolean {
      if(svc.realLatch660 || svc.rootInActiveWindow != root)return false
      if(!node.refresh() || !node.isVisibleToUser || !node.isEnabled ||
        node.packageName != root.packageName || node.windowId != root.windowId ||
        node.actionList.none{it.id==action})return false
      val freshBounds=Rect();node.getBoundsInScreen(freshBounds)
      if(freshBounds!=expected)return false
      if(listOfNotNull(node.text,node.contentDescription).any{
        Regex("""(?i)\bQT\s*(?:Demo|Real)\b""").containsMatchIn(it.toString())
      })return false
      // One fresh full broker-tree proof after target refresh: checks Demo and vetoes Real.
      val verified=activeRotationNodes(false,foregroundOnly=true) ?: return false
      if(verified.first!==svc || verified.second!=root || svc.rootInActiveWindow!=root || svc.realLatch660)return false
      if(android.os.SystemClock.elapsedRealtime()>expiresAt)return false
      val accepted=try{node.performAction(action)}catch(_:Throwable){false}
      svc.stopOnReal660()
      return accepted
    }
    internal fun sendShock647(signal:com.scalpatlas.app.VisionDemoExecutionM5.Signal,expectedBalance:Long,expectedStake:Long,overlay:Rect,lock:()->Boolean):String{
      val svc=connected ?: return "ACCESIBILITATE OPRITĂ"
      if(android.os.SystemClock.elapsedRealtime()-signal.captured !in 0L..2000L ||
        !demoFxAccountInForeground() || realFxAccountVisible() || fxListVisible(false) || readVisibleFxPair(false)!=signal.pair)return "ȘOC • PRECHECK NECONFIRMAT"
      val a=RotationPayoutReader.target647(svc,signal.side,expectedBalance,expectedStake,overlay) ?: return "ȘOC • BUTON/MIZĂ/TIMP NECONFIRMAT"
      val b=RotationPayoutReader.target647(svc,signal.side,expectedBalance,expectedStake,overlay) ?: return "ȘOC • GRAFIC SCHIMBAT"
      if(a!=b || !demoFxAccountInForeground() || realFxAccountVisible() || readVisibleFxPair(false)!=signal.pair ||
        android.os.SystemClock.elapsedRealtime()-signal.captured !in 0L..2000L)return "ȘOC • SEMNAL EXPIRAT"
      val (_,root,labels)=activeRotationNodes(false,foregroundOnly=true) ?: return "ȘOC • QT DEMO NECONFIRMAT"
      val name=if(signal.side==com.scalpatlas.app.VisionDemoExecutionM5.Side.BUY)
        Regex("""(?i)^(CUMPĂRAȚI|CUMPARATI|BUY)(?:\s+92\s*%)?$""")
      else Regex("""(?i)^(VINDEȚI|VINDETI|SELL)(?:\s+92\s*%)?$""")
      val candidates=labels.filter{(node,rect)->rect==b.rect && node.isClickable &&
        listOfNotNull(node.text,node.contentDescription).any{name.matches(it.toString().trim())}}
        .map{it.first}.distinct()
      val target=candidates.singleOrNull() ?: return "ȘOC • BUTON NATIV NECONFIRMAT"
      if(!lock())return "ȘOC • MEMORIE BLOCATĂ"
      return if(safeAction660(svc,root,target,AccessibilityNodeInfo.ACTION_CLICK,b.rect))
        "GEST QT DEMO "+signal.side.name+" TRANSMIS" else "GEST NECONFIRMAT • PAUZĂ"
    }

    // 446 diagnostic: Android 14 may focus SystemUI while Pocket Option
    // remains visibly underneath. Report only package/window visibility,
    // never a screenshot, account balance, UUID or an order instruction.
    // Diagnostic readings NEVER authorize broker gestures.
    fun brokerWindowDiagnostic446(): String {
      val svc = connected ?: return "ACC:OFF"
      val activePackage = try {
        svc.rootInActiveWindow?.packageName?.toString().orEmpty()
      } catch (_: Throwable) { "" }
      val windows = try { svc.windows.orEmpty() } catch (_: Throwable) {
        emptyList<AccessibilityWindowInfo>()
      }
      val appWindows = windows.filter {
        it.type == AccessibilityWindowInfo.TYPE_APPLICATION
      }
      val foundBrokerWindow = appWindows.any {
        try {
          BrokerAdapterRegistry.hasDemoExecutor(it.root?.packageName?.toString().orEmpty())
        } catch (_: Throwable) { false }
      }
      val readableBroker = try { readOnlyBrokerRoot(svc) != null }
        catch (_: Throwable) { false }
      val app = when {
        activePackage.isBlank() -> "NUL"
        BrokerAdapterRegistry.hasDemoExecutor(activePackage) -> "BROKER"
        activePackage == svc.packageName -> "SCALP"
        activePackage.contains("systemui", ignoreCase = true) -> "SYSTEMUI"
        else -> activePackage.substringAfterLast('.').take(16)
      }
      return "ACT:" + app + " W:" + windows.size +
        " B:" + (if (foundBrokerWindow) "DA" else "NU") +
        " R:" + (if (readableBroker) "DA" else "NU")
    }

    /**
     * 411: Android may temporarily focus com.android.systemui while the
     * Pocket Option chart remains visibly underneath screen-share UI.
     * Read-only probes may inspect the visible, verified broker application
     * window. NEVER use this fallback to dispatch gestures or place orders:
     * the order path still requires rootInActiveWindow and all fresh checks.
     */
    private fun readOnlyBrokerRoot(svc: TouchTestService): AccessibilityNodeInfo? {
      val foreground = svc.rootInActiveWindow
      val foregroundPkg = foreground?.packageName?.toString().orEmpty()
      if (BrokerAdapterRegistry.hasDemoExecutor(foregroundPkg)) return foreground

      val metrics = android.util.DisplayMetrics()
      try {
        val manager = svc.getSystemService(Context.WINDOW_SERVICE)
          as android.view.WindowManager
        @Suppress("DEPRECATION")
        manager.defaultDisplay.getRealMetrics(metrics)
      } catch (_: Throwable) { return null }
      if (metrics.widthPixels < 300 || metrics.heightPixels < 600) return null

      return try {
        svc.windows.orEmpty().asSequence()
          .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
          .filter { window ->
            val bounds = Rect()
            window.getBoundsInScreen(bounds)
            bounds.width() >= metrics.widthPixels * 0.60f &&
              bounds.height() >= metrics.heightPixels * 0.50f
          }
          .mapNotNull { it.root }
          .firstOrNull { node ->
            val pkg = node.packageName?.toString().orEmpty()
            if (!BrokerAdapterRegistry.hasDemoExecutor(pkg)) return@firstOrNull false
            if (node.isVisibleToUser) return@firstOrNull true
            // 443: On Android 14 a broker WebView can have a non-visible
            // ROOT while its actual child controls are visibly rendered.
            // Read-only detection may use a visible descendant of that same
            // full-size, allowlisted broker window. Gestures still require
            // the independently checked active foreground broker root.
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            queue.add(node)
            var scanned = 0
            var visibleBrokerChild = false
            while (queue.isNotEmpty() && scanned++ < 100 &&
                   !visibleBrokerChild) {
              val candidate = queue.removeFirst()
              if (candidate !== node &&
                  candidate.packageName?.toString() == pkg &&
                  candidate.isVisibleToUser) {
                val b = Rect()
                candidate.getBoundsInScreen(b)
                visibleBrokerChild = !b.isEmpty &&
                  b.left >= 0 && b.top >= 0 &&
                  b.right <= metrics.widthPixels &&
                  b.bottom <= metrics.heightPixels
              }
              if (!visibleBrokerChild)
                for (i in 0 until candidate.childCount.coerceAtMost(25))
                  candidate.getChild(i)?.let(queue::addLast)
            }
            visibleBrokerChild
          }
      } catch (_: Throwable) { null }
    }

    /**
     * Distinguish the user-granted Android accessibility setting from the
     * live service binding. Enabling a service is exclusively Android's job.
     * No gesture is allowed unless the service is genuinely bound.
     */
    fun accessDiagnostic(context: Context): String {
      if (ready()) return "ACCESIBILITATE CONECTATĂ"
      return try {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE)
          as AccessibilityManager
        val enabled = manager.getEnabledAccessibilityServiceList(
          AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        ).any { info ->
          val serviceInfo = info.resolveInfo?.serviceInfo
          serviceInfo?.packageName == context.packageName &&
            serviceInfo.name == TouchTestService::class.java.name
        }
        // Some OEMs omit a stopped or failed accessibility binding from
        // the active feedback list even though the user enabled it. Read the
        // documented setting too, without changing it or granting access.
        val enabledSetting = Settings.Secure.getString(
          context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty().split(':').any { flat ->
          val component = ComponentName.unflattenFromString(flat.trim())
          component?.packageName == context.packageName &&
            component?.className == TouchTestService::class.java.name
        }
        if (enabled || enabledSetting)
          "ACCES DEJA PERMIS • SERVICIUL ANDROID NU ESTE CONECTAT"
        else
          "ACCES OPRIT ÎN ANDROID • VERIFICĂ ACCESIBILITATE"
      } catch (_: Throwable) {
        "NU POT CITI STAREA SERVICIULUI ANDROID"
      }
    }
    /**
     * 399: Read-only REAL/DEMO identification from the broker's VISIBLE header.
     * Never performs gestures or infers a REAL account from prices/balance.
     * Unknown brokers remain analysis-only until an adapter is validated.
     */
    fun inspectBrokerAccountReadOnly(): String {
      val svc = connected ?: return "ACCESIBILITATE NECONECTATĂ • NUMAI SCANARE"
      val root = readOnlyBrokerRoot(svc)
        ?: return "BROKER INVIZIBIL • " + brokerWindowDiagnostic446() +
          " • FĂRĂ ORDIN"
      val pkg = root.packageName?.toString().orEmpty()
      val adapter = BrokerAdapterRegistry.forPackage(pkg)
      if (adapter.id == "unrecognized") {
        return "BROKER NECONFIGURAT • APP: " + pkg.take(55) + " • FĂRĂ ORDINE"
      }
      val metrics = android.util.DisplayMetrics()
      try {
        val wm = svc.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
      } catch (_: Exception) {
        return "ECRAN NECONFIRMAT • FĂRĂ ORDINE"
      }
      val labels = ArrayList<String>()
      val queue = ArrayDeque<AccessibilityNodeInfo>()
      queue.add(root)
      var visited = 0
      while (queue.isNotEmpty() && visited++ < 250) {
        val node = queue.removeFirst()
        if (node.packageName?.toString() == pkg && node.isVisibleToUser) {
          val rect = Rect()
          node.getBoundsInScreen(rect)
          if (!rect.isEmpty && rect.top >= 0 &&
              rect.bottom <= metrics.heightPixels &&
              rect.centerY() < metrics.heightPixels * 0.29f) {
            node.text?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let {
              labels.add(it.take(100))
            }
            node.contentDescription?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let {
              labels.add(it.take(100))
            }
          }
        }
        for (i in 0 until node.childCount.coerceAtMost(30))
          node.getChild(i)?.let(queue::addLast)
      }
      val observed = BrokerAdapterRegistry.observeAccount(pkg, labels)
      return when (observed.account) {
        BrokerAdapterRegistry.Account.REAL ->
          "QT REAL IDENTIFICAT • SCANARE ȘOC • EXECUȚIE REAL BLOCATĂ"
        BrokerAdapterRegistry.Account.DEMO ->
          "QT DEMO IDENTIFICAT • SCANARE ȘOC • TEST DEMO DISPONIBIL"
        BrokerAdapterRegistry.Account.UNKNOWN ->
          "CONT NECLAR • SCANARE ȘOC • FĂRĂ ORDINE"
      }
    }

    /**
     * READ-ONLY validation of the visible broker interface for a future
     * explicit DEMO-only test. The service never clicks, dispatches gestures,
     * or captures text/screenshot in this method.
     *
     * In particular, DEMO cannot be inferred from a balance or a screenshot
     * pattern; the Accessibility tree must explicitly expose "QT Demo".
     */

    /**
     * Read-only FX pair from the currently visible QT Demo broker header.
     * Returns just one unambiguous instrument label, otherwise null.
     * This never clicks broker buttons or submits orders.
     */
    fun readVisibleDemoPair(): String? = readVisibleFxPair(false)

    fun readVisibleFxPair(realAccount: Boolean): String? {
      val svc = connected ?: return null
      val root = readOnlyBrokerRoot(svc) ?: return null
      val pkg = root.packageName?.toString().orEmpty()
      if (pkg.isBlank() || pkg == svc.packageName ||
          pkg.startsWith("com.android.settings") ||
          pkg.contains("calculator", ignoreCase = true)) return null
      val metrics = android.util.DisplayMetrics()
      try {
        val manager = svc.getSystemService(Context.WINDOW_SERVICE)
          as android.view.WindowManager
        @Suppress("DEPRECATION")
        manager.defaultDisplay.getRealMetrics(metrics)
      } catch (_: Throwable) { return null }
      if (metrics.heightPixels < 650) return null
      val labels = ArrayList<Pair<String, Rect>>()
      val queue = ArrayDeque<AccessibilityNodeInfo>()
      queue.add(root)
      var visited = 0
      while (queue.isNotEmpty() && visited++ < 300) {
        val node = queue.removeFirst()
        if (node.packageName?.toString() == pkg && node.isVisibleToUser) {
          val bounds = Rect()
          node.getBoundsInScreen(bounds)
          if (!bounds.isEmpty && bounds.top >= 0 &&
              bounds.bottom <= metrics.heightPixels &&
              bounds.left >= 0 && bounds.right <= metrics.widthPixels) {
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            if (text.isNotEmpty()) labels.add(text.take(90) to Rect(bounds))
            if (desc.isNotEmpty() && desc != text)
              labels.add(desc.take(90) to Rect(bounds))
          }
        }
        for (i in 0 until node.childCount.coerceAtMost(35))
          node.getChild(i)?.let { queue.addLast(it) }
      }
      val all = labels.map { it.first }
      val demo = all.any { Regex("""(?i)\bQT\s*Demo\b""").containsMatchIn(it) }
      val real = all.any { Regex("""(?i)\bQT\s*Real\b""").containsMatchIn(it) }
      if (if (realAccount) !real || demo else !demo || real) return null
      val pattern = Regex("""(?i)(?<![A-Z])([A-Z]{3})\s*/\s*([A-Z]{3})\b(?:\s*\(?\s*(OTC)\s*\)?)?""")
      // 548 G24: Some broker WebViews expose "EUR/RUB" and "OTC" as
      // separate accessibility labels on the SAME instrument button.
      // Join an explicit adjacent OTC token only in the upper-left selector;
      // never infer OTC from a chart candle or transactions history.
      val otcOnly548 = Regex("""(?i)^\s*\(?\s*O\s*T\s*C\s*\)?\s*$""")
      val otcTokens548 = labels.filter { (text, r) ->
        otcOnly548.matches(text) &&
          r.centerY() in (metrics.heightPixels * .105f).toInt()..
            (metrics.heightPixels * .33f).toInt() &&
          r.centerX() < metrics.widthPixels * .70f
      }.map { it.second }
      val instruments = labels.mapNotNull { (value, bounds) ->
        if (bounds.centerY() !in
          (metrics.heightPixels * 0.105f).toInt()..(metrics.heightPixels * 0.33f).toInt() ||
          bounds.centerX() > metrics.widthPixels * 0.70f ||
          value.length > 46) return@mapNotNull null
        val match = pattern.find(value) ?: return@mapNotNull null
        val adjacentOtc548 = otcTokens548.any { token ->
          kotlin.math.abs(token.centerY() - bounds.centerY()) <=
            maxOf(bounds.height(), token.height(), (metrics.heightPixels * .024f).toInt()) &&
            token.left >= bounds.left - (metrics.widthPixels * .015f).toInt() &&
            token.left <= bounds.right + (metrics.widthPixels * .075f).toInt()
        }
        val suffix = if (match.groupValues[3].isNotBlank() || adjacentOtc548)
          " OTC" else ""
        match.groupValues[1].uppercase() + "/" + match.groupValues[2].uppercase() + suffix
      }.distinct()
      // 551: The same broker header may expose parent/child labels as
      // "EUR/RUB" and "EUR/RUB OTC". Honor an explicitly visible OTC
      // suffix only when EVERY other label shares exactly that base pair.
      // No pair, mismatching pairs, or absent QT Demo proof still block orders.
      val soleOtc551 = instruments.filter { it.endsWith(" OTC") }.singleOrNull()
      return when {
        instruments.size == 1 -> instruments.single()
        soleOtc551 != null &&
          instruments.all { it == soleOtc551 || it == soleOtc551.removeSuffix(" OTC") } ->
            soleOtc551
        else -> null
      }
    }

    private fun activeRotationNodes(
      cachedDemoVerifiedOnChart: Boolean, realAccount: Boolean = false,
      foregroundOnly: Boolean = false
    ): Triple<TouchTestService, AccessibilityNodeInfo, List<Pair<AccessibilityNodeInfo, Rect>>>? {
      val svc = connected ?: return null
      // 443: Collect READ-ONLY broker labels from the same visible,
      // allowlisted application window even if Android focuses SystemUI.
      // Every navigation/gesture helper independently requires the active
      // foreground broker root before any ACTION_CLICK/dispatchGesture.
      // Never treat this fallback as authorization for BUY/SELL.
      val root = (if (foregroundOnly) svc.rootInActiveWindow else readOnlyBrokerRoot(svc))
        ?: return null
      val pkg = root.packageName?.toString().orEmpty()
      if (!BrokerAdapterRegistry.hasDemoExecutor(pkg)) return null
      val display = android.util.DisplayMetrics()
      try {
        val manager = svc.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
        @Suppress("DEPRECATION")
        manager.defaultDisplay.getRealMetrics(display)
      } catch (_: Throwable) { return null }
      if (display.widthPixels < 300 || display.heightPixels < 600) return null
      val result = ArrayList<Pair<AccessibilityNodeInfo, Rect>>()
      val queue = ArrayDeque<AccessibilityNodeInfo>()
      queue.add(root)
      var checked = 0
      var seenDemo = false
      var seenReal = false
      while (queue.isNotEmpty() && checked++ < 350) {
        val node = queue.removeFirst()
        if (node.packageName?.toString() == pkg && node.isVisibleToUser) {
          val rect = Rect()
          node.getBoundsInScreen(rect)
          if (!rect.isEmpty && rect.left >= 0 && rect.top >= 0 &&
              rect.right <= display.widthPixels && rect.bottom <= display.heightPixels) {
            val texts = listOfNotNull(node.text?.toString(), node.contentDescription?.toString())
            val inAccountTile = rect.centerX() >= display.widthPixels * .42f &&
              rect.centerX() <= display.widthPixels * .90f &&
              rect.centerY() < display.heightPixels * .19f &&
              rect.width() <= display.widthPixels * .62f &&
              rect.height() <= display.heightPixels * .15f
            val accountHeader = if (foregroundOnly) inAccountTile
              else rect.centerY() < display.heightPixels * .29f
            if (accountHeader) {
              if (texts.any { Regex("""(?i)\bQT\s*Real\b""").containsMatchIn(it) })
                seenReal = true
              if (texts.any { Regex("""(?i)\bQT\s*Demo\b""").containsMatchIn(it) })
                seenDemo = true
            }
            if (texts.isNotEmpty()) result.add(node to Rect(rect))
          }
        }
        for (i in 0 until node.childCount.coerceAtMost(35))
          node.getChild(i)?.let(queue::addLast)
      }
      // Treat any visible Real account label in the broker tree as a veto,
      // including account menus outside the usual header geometry.
      if(result.any{(node,_)->listOfNotNull(node.text,node.contentDescription).any{
        Regex("""(?i)\bQT\s*Real\b""").containsMatchIn(it.toString())
      }})seenReal=true
      if (realAccount) {
        // A visible Real label is enough to STOP, including mixed account menus.
        if (!seenReal) return null
      } else if (svc.realLatch660 || seenReal || (!seenDemo && !cachedDemoVerifiedOnChart)) return null
      return Triple(svc, root, result)
    }

    data class DemoFxQuote(val pair: String, val payout: Int)

    private data class DemoFxRow(val quote: DemoFxQuote, val node: AccessibilityNodeInfo, val bounds: Rect)
    data class DemoFxNavigation(val pair: String? = null, val scrolled: Boolean = false,
      val endOfList: Boolean = false, val rejectedPair: String? = null, val message: String)

    private val fxPairLabel = Regex("""(?i)\b([A-Z]{3})\s*/\s*([A-Z]{3})\b(?:\s*\(?\s*(OTC)\s*\)?)?""")
    private val fxPayoutLabel = Regex("""(?<![\d.,-])\+?\s*(\d{1,3})\s*%""")
    private val fiatCodes by lazy {
      java.util.Currency.getAvailableCurrencies().map { it.currencyCode }.toSet() -
        setOf("XAU", "XAG", "XPD", "XPT", "XTS", "XXX")
    }

    // Accept recognized fiat pairs. Verify availability and payout on each broker row.
    fun isPreferredFxPair517(pair: String): Boolean {
      val matched = fxPairLabel.matchEntire(pair.trim()) ?: return false
      val base = matched.groupValues[1].uppercase(java.util.Locale.ROOT)
      val quote = matched.groupValues[2].uppercase(java.util.Locale.ROOT)
      return base != quote && base in fiatCodes && quote in fiatCodes
    }

    fun realFxAccountVisible(): Boolean = activeRotationNodes(false, true) != null

    fun realFxAccountInForeground(): Boolean =
      activeRotationNodes(false, realAccount = true, foregroundOnly = true) != null

    fun demoFxAccountInForeground(): Boolean =
      activeRotationNodes(false, foregroundOnly = true) != null

    internal fun positiveOpenBadge637():Int? {
      val svc=connected ?: return null
      if(fxListVisible(false))return null
      return RotationPayoutReader.positiveOpenBadge637(svc)
    }

    internal fun readLiveSnapshot637(readOnlyAnyPayout:Boolean=false): RotationPayoutReader.LiveSnapshot? {
      val svc=connected ?: return null
      if(svc.realLatch660)return null
      return RotationPayoutReader.readLiveSnapshot637(svc,readOnlyAnyPayout)
    }

    fun readFxChartPayout(pair: String, realAccount: Boolean): Int? {
      val svc = connected ?: return null
      if (readVisibleFxPair(realAccount) != pair || fxListVisible(realAccount)) return null
      val payout = RotationPayoutReader.readRotationPayout(svc, realAccount) ?: return null
      return payout.takeIf { connected === svc && readVisibleFxPair(realAccount) == pair }
    }

    fun fxListVisible(realAccount: Boolean): Boolean {
      val (_, _, labels) = activeRotationNodes(false, realAccount) ?: return false
      return labels.any { (node, _) -> hasFxCurrencyHeader(node) }
    }

    private fun hasFxCurrencyHeader(node: AccessibilityNodeInfo): Boolean =
      listOfNotNull(node.text, node.contentDescription).any {
        val label = it.toString().trim()
        label.equals("Valute", true) || label.equals("Currencies", true)
      }

    private fun visibleDemoFxRows(
      labels: List<Pair<AccessibilityNodeInfo, Rect>>
    ): List<DemoFxRow> {
      fun rowTexts(node: AccessibilityNodeInfo): List<String> =
        listOfNotNull(node.text?.toString(), node.contentDescription?.toString())
          .map(String::trim).distinct()
      val currencyHeader = labels.firstOrNull { (node, _) ->
        hasFxCurrencyHeader(node)
      }?.second ?: return emptyList()
      val payoutHeader = labels.firstOrNull { (node, rect) ->
        rect.centerX() > currencyHeader.centerX() &&
          kotlin.math.abs(rect.centerY() - currencyHeader.centerY()) <=
            maxOf(currencyHeader.height(), rect.height()) / 2 &&
          rowTexts(node).any {
            Regex("""(?i)^(?:Venit|Payout)\s*[⌄▾▼▲△▽]?$""").matches(it)
          }
      }?.second
      // Some WebViews omit the accessible column title but expose the quotes.
      // Use the chart width only to locate the column, never to infer a payout.
      val screenWidth = connected?.resources?.displayMetrics?.widthPixels ?: return emptyList()
      val payoutColumnX = payoutHeader?.centerX() ?: (screenWidth * .68f).toInt()
      val payoutColumnLeft = payoutHeader?.let { it.left - it.width() / 2 }
        ?: payoutColumnX
      val listBottom = labels.filter { (node, rect) ->
        rect.top > currencyHeader.bottom && rowTexts(node).any {
          it.equals("Timp", true) || it.equals("Time", true) ||
            it.equals("Suma", true) || it.equals("Sumă", true) || it.equals("Amount", true)
        }
      }.minOfOrNull { it.second.top } ?: Int.MAX_VALUE
      val listLabels = labels.filter { (_, rect) ->
        rect.centerY() in currencyHeader.bottom until listBottom
      }
      val quotes = listLabels.mapNotNull { (node, bounds) ->
        if (bounds.centerX() >= payoutColumnX) return@mapNotNull null
        val values = listOfNotNull(node.text?.toString(), node.contentDescription?.toString())
          .map(String::trim).filter { it.length in 1..75 }.distinct()
        val pairs = values.flatMap { value ->
          fxPairLabel.findAll(value).map { match ->
            val (_, base, quote, otc) = match.groupValues
            Triple(base.uppercase(java.util.Locale.ROOT), quote.uppercase(java.util.Locale.ROOT), otc.isNotEmpty())
          }.toList()
        }.distinct()
        val (base, quote, otc) = pairs.singleOrNull() ?: return@mapNotNull null
        if (base == quote || base !in fiatCodes || quote !in fiatCodes)
          return@mapNotNull null
        // Pocket Option exposes the pair and payout in separate columns.
        // Restrict the match to that row and to the payout column.
        val rowValues = values + listLabels.filter { (_, rect) ->
          kotlin.math.abs(rect.centerY() - bounds.centerY()) <=
            maxOf(bounds.height(), rect.height()) / 2 &&
            rect.centerX() > bounds.centerX() &&
            rect.centerX() >= payoutColumnLeft
        }.flatMap { (payoutNode, _) ->
          rowTexts(payoutNode).filter { fxPayoutLabel.matches(it) }
        }
        val payout = rowValues.flatMap { value ->
          fxPayoutLabel.findAll(value).mapNotNull { it.groupValues[1].toIntOrNull() }.toList()
        }.distinct().singleOrNull()?.takeIf { it in 0..100 } ?: return@mapNotNull null
        DemoFxRow(DemoFxQuote("$base/$quote" + if (otc) " OTC" else "", payout), node, bounds)
      }
      return quotes.groupBy { it.quote.pair }.values.mapNotNull { rows ->
        if (rows.map { it.quote.payout }.distinct().size != 1) null
        else rows.minByOrNull { it.bounds.height() }?.takeIf { narrow ->
          rows.all { it.bounds.contains(narrow.bounds.centerX(), narrow.bounds.centerY()) }
        }
      }.sortedBy { it.bounds.top }
    }

    // Inspect the entire small accessibility control before allowing a click.
    // A parent may be the actual clickable currency selector while its text
    // child is not clickable. Never allow a subtree containing account actions.
    private fun isolatedFxControl(node:AccessibilityNodeInfo,pair:String):Boolean {
      val queue=ArrayDeque<AccessibilityNodeInfo>();queue.add(node)
      val found=mutableSetOf<String>()
      var explicitOtc=false
      var count=0
      while(queue.isNotEmpty()){
        if(++count>35)return false
        val n=queue.removeFirst()
        for(value in listOfNotNull(n.text,n.contentDescription)){
          val label=value.toString().trim()
          if(Regex("""(?i)\b(?:QT\s*(?:Demo|Real)|(?:Demo|Real)\s*(?:account|cont)|cont\s*(?:demo|real)|BUY|SELL|CUMPĂRAȚI|VINDEȚI)\b""").containsMatchIn(label))return false
          if(Regex("""(?i)^\(?\s*OTC\s*\)?$""").matches(label))explicitOtc=true
          fxPairLabel.findAll(label).forEach{m->
            found.add(m.groupValues[1].uppercase(java.util.Locale.ROOT)+"/"+m.groupValues[2].uppercase(java.util.Locale.ROOT)+if(m.groupValues[3].isNotEmpty())" OTC" else "")
          }
        }
        if(n.childCount>15)return false
        for(i in 0 until n.childCount)n.getChild(i)?.let(queue::addLast)
      }
      val base=pair.removeSuffix(" OTC")
      return found==setOf(pair) || (pair.endsWith(" OTC") && found.isNotEmpty() &&
        found.all{it==base || it==pair} && (explicitOtc || pair in found))
    }

    var selectorMessage673="SELECTOR VALUTE"
      private set
    /** Reopen the selector from the verified chart's instrument control. */
    fun reopenFxList(pair: String, overlayBounds: Rect, physicalOnly: Boolean, realAccount: Boolean,
      alternateClickable519: Boolean = false): Boolean {
      fun fail(reason:String):Boolean{selectorMessage673=reason;return false}
      if (realAccount || physicalOnly) return fail("CONT / MOD INTERZIS")
      val (svc, root, labels) = activeRotationNodes(false, realAccount, foregroundOnly = true) ?: return fail("QT DEMO NECONFIRMAT")
      if(readVisibleFxPair(false)!=pair)return fail("PERECHE NECONFIRMATĂ")
      if (svc.rootInActiveWindow != root ||
          labels.any { (node, _) -> hasFxCurrencyHeader(node) }) return fail("LISTĂ / FEREASTRĂ SCHIMBATĂ")
      val display = android.util.DisplayMetrics()
      val wm = svc.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
      @Suppress("DEPRECATION")
      wm.defaultDisplay.getRealMetrics(display)
      val height = display.heightPixels
      val width = display.widthPixels
      val headerTop = (height * .105f).toInt()
      val headerBottom = (height * .33f).toInt()
      val headerRight = (width * .60f).toInt()
      val selectorSuffix = Regex("""\s*(?:\+?\d{1,3}\s*%\s*)?[⌄▾▼]?\s*""")
      val matches = labels.filter { (node, bounds) ->
        bounds.centerY() in headerTop..headerBottom &&
          bounds.centerX() in 1..headerRight &&
          bounds.height() <= height * .075f &&
          listOfNotNull(node.text, node.contentDescription).any { text ->
            val label = text.toString().trim()
            val match = fxPairLabel.find(label)
            match != null &&
              // 515: QT WebView may prefix this SAME selector label
              // with flag emoji. Only a short non-alphanumeric prefix
              // is allowed; never consume a balance or account label.
              label.substring(0, match.range.first).let { prefix ->
                prefix.length <= 12 && prefix.none { it.isLetterOrDigit() }
              } &&
              selectorSuffix.matches(label.substring(match.range.last + 1)) &&
              pair.removeSuffix(" OTC").equals(match.groupValues[1]+"/"+match.groupValues[2],true) &&
              (match.groupValues[3].isEmpty() || pair.endsWith(" OTC"))
          }
      }
      // 508 DEMO account safety: the previous fallback tapped raw screen
      // coordinates in the broker header. When the WebView changed layout,
      // that could hit the account chooser instead of the FX selector.
      // No physical header tap, no broad clickable ancestor, no QT Real.
      // 509: QT WebView can duplicate the SAME pair label across nodes, and
      // several nested ancestors may report ACTION_CLICK. These do NOT mean
      // several different currency selectors. De-duplicate matching bounds,
      // then prefer the smallest eligible clickable control on the pair path.
      // Never fall back to physical tapping in the broker account header.
      if (svc.realLatch660) return fail("REAL • OPRIT")
      val distinctBounds = matches.map { it.second }.distinct()
      // 510: Android WebView often exposes the SAME pair as nested text and
      // selector nodes with slightly different overlapping bounds. Reject
      // separate/nonoverlapping labels, but do not reject one verified control.
      val narrow=distinctBounds.filter{it.left>=0 && it.right<=width*.53f &&
        it.centerY() in (height*.12f).toInt()..(height*.23f).toInt()}
      val bounds = narrow.minByOrNull {
        it.width().toLong() * it.height().toLong()
      } ?: return fail("ETICHETĂ VALUTĂ NECITITĂ")
      if (narrow.any { other -> !Rect.intersects(bounds, other) ||
            kotlin.math.abs(bounds.centerY() - other.centerY()) > height * .030f
        }) return fail("ETICHETE VALUTĂ AMBIGUE")
      val action = AccessibilityNodeInfo.ACTION_CLICK
      val candidates = matches.flatMap { (pairNode, _) ->
        generateSequence(pairNode){it.parent}.take(6).toList()
      }.distinct().filter { candidate ->
          val rect = Rect()
          candidate.getBoundsInScreen(rect)
          val values = listOfNotNull(
            candidate.text?.toString(), candidate.contentDescription?.toString()
          )
          candidate.isVisibleToUser && candidate.isEnabled &&
            isolatedFxControl(candidate,pair) && candidate.packageName == root.packageName &&
            candidate.actionList.any { it.id == action } &&
            !rect.isEmpty && rect.contains(bounds.centerX(), bounds.centerY()) &&
            rect.centerX() in 1 until (width * .50f).toInt() &&
            rect.left >= width * .015f && rect.right <= width * .53f &&
            rect.centerY() in (height*.12f).toInt()..(height*.23f).toInt() &&
            rect.width() <= width * .52f &&
            rect.height() <= height * .065f &&
            values.none { Regex("""(?i)\bQT\s*(?:Demo|Real)\b""").containsMatchIn(it) }
        }
      // 519: WebView may acknowledge ACTION_CLICK on the smallest text node
      // but never open Valute. Retry ONE other independently clickable
      // ancestor for the SAME verified FX label, not a physical screen tap.
      val ranked = candidates.sortedBy { candidate ->
        val rect = Rect()
        candidate.getBoundsInScreen(rect)
        rect.width().toLong() * rect.height().toLong()
      }
      if (overlayBounds.contains(bounds.centerX(), bounds.centerY()) ||
          svc.rootInActiveWindow != root) return fail("SELECTOR ACOPERIT / FEREASTRĂ SCHIMBATĂ")
      // Re-read visible account identity immediately before a broker click.
      val fresh = activeRotationNodes(false, foregroundOnly = true) ?: return fail("QT DEMO NECONFIRMAT")
      if (fresh.first !== svc || fresh.second != root ||
          fresh.third.any { (node, _) ->
            listOfNotNull(node.text, node.contentDescription).any {
              Regex("""(?i)\bQT\s*Real\b""").containsMatchIn(it.toString())
            }
          }) return fail("FEREASTRĂ / CONT SCHIMBAT")
      // The pair selector can sit below the account label or to its left.
      // Keep a gap and reject any ancestor covering the account dropdown.
      val demoHeaders = fresh.third.filter { (node, rect) ->
        rect.centerX() >= width * .42f && rect.centerX() <= width * .90f &&
          rect.centerY() < height * .19f &&
          rect.width() <= width * .62f && rect.height() <= height * .15f &&
          listOfNotNull(node.text?.toString(), node.contentDescription?.toString()).any {
            Regex("""(?i)\bQT\s*Demo\b""").containsMatchIn(it)
          }
      }
      if (demoHeaders.isEmpty()) return fail("ANTET DEMO NECITIT")
      val accountGap = (height * .008f).toInt()
      val horizontalGap = (width * .025f).toInt()
      val safeTargets = ranked.filter { candidate ->
        val candidateBounds = Rect()
        candidate.getBoundsInScreen(candidateBounds)
        demoHeaders.all { (_, accountBounds) ->
            candidateBounds.top >= accountBounds.bottom + accountGap ||
              candidateBounds.right + horizontalGap <= accountBounds.left
          } &&
          candidateBounds.right <= width * .53f &&
          !Rect.intersects(candidateBounds, overlayBounds)
      }
      // Prefer an actual clickable parent/control over a text leaf that merely
      // advertises ACTION_CLICK. Retry only a geometrically distinct control.
      val uniqueTargets=safeTargets.sortedWith(compareByDescending<AccessibilityNodeInfo>{it.isClickable}
        .thenByDescending{candidate->
          val rect=Rect();candidate.getBoundsInScreen(rect)
          rect.width().toLong()*rect.height().toLong()
        }).distinctBy{candidate->Rect().also{candidate.getBoundsInScreen(it)}}
      val target = uniqueTargets.getOrNull(if(alternateClickable519)1 else 0)
        ?: return fail(if(alternateClickable519)"FĂRĂ AL DOILEA CONTROL SIGUR"
          else if(ranked.isEmpty())"SELECTOR FĂRĂ ACȚIUNE NATIVĂ" else "SELECTOR ÎN AFARA ZONEI SIGURE")
      if(!isolatedFxControl(target,pair))return fail("SELECTOR AMBIGUU")
      val exact=Rect();target.getBoundsInScreen(exact)
      val accepted=safeAction660(svc,root,target,action,exact)
      selectorMessage673=if(accepted)"SELECTOR TRIMIS • VERIFIC LISTA" else "ACȚIUNE NATIVĂ RESPINSĂ"
      return accepted
    }

    /**
     * 506: If a two-way selector sweep still leaves known eligible rows
     * unvisited, use its verified SEARCH input instead of cycling forever.
     * This mutates ONLY the currency-list search text, not stake, expiration,
     * trading controls or chart. It is unavailable unless QT Demo/Real
     * identity, list header and ONE editable input are independently proven.
     */
    fun searchVisibleFxPair506(pair: String, realAccount: Boolean): Boolean {
      if (!isPreferredFxPair517(pair)) return false
      return setVisibleFxSearchText(
        pair.removeSuffix(" OTC").replace("/", "").lowercase(java.util.Locale.ROOT), realAccount)
    }

    fun clearVisibleFxSearch(realAccount: Boolean): Boolean =
      setVisibleFxSearchText("", realAccount)

    private fun setVisibleFxSearchText(text: String, realAccount: Boolean): Boolean = false

    /**
     * 515: One narrow fallback after an accessibility ACTION_CLICK on the
     * exact currency selector did NOT visibly open "Valute". Unlike the
     * removed 508 blind header tap, this uses the freshly located instrument
     * label, requires its non-overlapping QT Demo account header ABOVE it,
     * and rejects ambiguous bounds or QT Real. Visual navigation only.
     */
    fun tapVerifiedDemoFxSelector515(pair: String, overlayBounds: Rect): Boolean = false

    /** 506: exit a verified broker currency selector without a broker trade. */
    fun closeVisibleFxList506(realAccount: Boolean): Boolean = false

    /** A single selector action. The caller must verify the resulting chart. */
    fun navigateOpenFxList(
      excluded: Set<String>, allowScroll: Boolean, forward: Boolean, overlayBounds: Rect,
      onlyPair: String? = null, scrollHistory: MutableSet<List<String>>? = null,
      // 505: retain what was ACTUALLY seen in the selector during this round.
      // These are diagnostics/round-completion evidence, never trade signals.
      observedEligible: MutableSet<String>? = null,
      observedViewports: MutableSet<List<String>>? = null,
      realAccount: Boolean,
      allowSearchVariant: Boolean = false
    ): DemoFxNavigation {
      val expiresAt=android.os.SystemClock.elapsedRealtime()+2_000L
      val (svc, root, labels) = activeRotationNodes(false, realAccount,foregroundOnly=true)
        ?: return DemoFxNavigation(message = "CONT QT NECONFIRMAT")
      if (svc.rootInActiveWindow != root)
        return DemoFxNavigation(message = "BROKERUL NU ESTE ÎN FAȚĂ")
      if (realAccount || svc.realLatch660 || labels.none { (node, _) -> hasFxCurrencyHeader(node) })
        return DemoFxNavigation(message = "LISTĂ QT DEMO NECONFIRMATĂ")
      val rows = visibleDemoFxRows(labels)
      if(android.os.SystemClock.elapsedRealtime()>expiresAt)return DemoFxNavigation(message="2 S • CITIRE EXPIRATĂ")
      if (rows.isEmpty()) return DemoFxNavigation(message = "RÂNDURI VALUTE NECITITE")
      // 505: distinguish several genuinely different selector viewports
      // from the SAME five currencies reopened over and over. No assumed
      // total list length, and no automatic resetting of an incomplete pass.
      observedViewports?.add(rows.map { it.quote.pair })
      rows.filter { it.quote.payout == 92 && isPreferredFxPair517(it.quote.pair) }.forEach {
        observedEligible?.add(it.quote.pair)
      }
      val next = rows.firstOrNull {
        it.quote.payout == 92 && isPreferredFxPair517(it.quote.pair) && it.quote.pair !in excluded &&
          (onlyPair == null || onlyPair == it.quote.pair ||
            (allowSearchVariant && onlyPair.removeSuffix(" OTC") == it.quote.pair.removeSuffix(" OTC")))
      }
      if (next != null) {
        val action=AccessibilityNodeInfo.ACTION_CLICK
        val fresh=activeRotationNodes(false,foregroundOnly=true)
          ?: return DemoFxNavigation(message="QT DEMO NECONFIRMAT")
        if(fresh.first!==svc || fresh.second!=root)return DemoFxNavigation(message="GRAFIC SCHIMBAT")
        val row=visibleDemoFxRows(fresh.third).singleOrNull{it.quote==next.quote && it.bounds==next.bounds}
          ?: return DemoFxNavigation(message="RÂND VALUTAR NECONFIRMAT")
        val header=fresh.third.firstOrNull{(n,_)->hasFxCurrencyHeader(n)}?.second
          ?: return DemoFxNavigation(message="LISTĂ NECONFIRMATĂ")
        val h=svc.resources.displayMetrics.heightPixels
        val w=svc.resources.displayMetrics.widthPixels
        val targets=generateSequence(row.node){it.parent}.take(6).filter{node->
          val b=Rect();node.getBoundsInScreen(b)
          node.isVisibleToUser && node.isEnabled &&
            node.actionList.any{it.id==action} && node.packageName==root.packageName &&
            b.contains(row.bounds.centerX(),row.bounds.centerY()) &&
            b.top>header.bottom && b.top>=h*.25f && b.bottom<=h*.72f &&
            b.height()<=h*.08f && b.left>=0 && b.right<=w &&
            !Rect.intersects(b,overlayBounds) && isolatedFxControl(node,next.quote.pair)
        }.toList()
        val target=targets.sortedWith(compareByDescending<AccessibilityNodeInfo>{it.isClickable}
          .thenByDescending{node->val b=Rect();node.getBoundsInScreen(b);b.width().toLong()*b.height().toLong()})
          .firstOrNull() ?: return DemoFxNavigation(rejectedPair=next.quote.pair,message="RÂND VALUTAR NEAPĂSABIL")
        val rect=Rect();target.getBoundsInScreen(rect)
        return if(safeAction660(svc,root,target,action,rect,expiresAt))
          DemoFxNavigation(pair=next.quote.pair,message="VERIFIC PERECHEA")
        else if(android.os.SystemClock.elapsedRealtime()>expiresAt)DemoFxNavigation(message="2 S • REIAU CITIREA")
        else DemoFxNavigation(rejectedPair=next.quote.pair,message="SELECTOR NATIV NECONFIRMAT")
      }
      if (!allowScroll) return DemoFxNavigation(message = "PERECHE ELIGIBILĂ NEVIZIBILĂ")
      val end = DemoFxNavigation(endOfList = true, message = "CAPĂT LISTĂ VALUTE")
      val viewport = rows.map { it.quote.pair }
      if (scrollHistory?.add(viewport) == false) return end
      val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
      val first = rows.first()
      val last = rows.last()
      val scroll = generateSequence(first.node) { it.parent }.take(8).firstOrNull { node ->
        val rect = Rect()
        node.getBoundsInScreen(rect)
        node.isVisibleToUser && node.isScrollable && node.packageName == root.packageName &&
          rect.top <= first.bounds.top && rect.bottom >= last.bounds.bottom &&
          node.actionList.any { it.id == action } &&
          generateSequence(last.node) { it.parent }.take(8).any { it == node }
      }
      val target=scroll ?: return end
      val rect=Rect();target.getBoundsInScreen(rect)
      val h=svc.resources.displayMetrics.heightPixels
      if(rect.top<h*.25f || rect.bottom>h*.75f || Rect.intersects(rect,overlayBounds))return end
      return if(safeAction660(svc,root,target,action,rect))
        DemoFxNavigation(scrolled=true,message="VERIFIC LISTA DERULATĂ") else end
    }
  }
  @Volatile private var realLatch660=false
  private val eventHandler676=Handler(Looper.getMainLooper())
  private val eventGate676=com.scalpatlas.app.EventScanGate676(750L)
  private val eventScan676=Runnable{
    eventGate676.completed(android.os.SystemClock.elapsedRealtime())
    if(connected===this)stopOnReal660()
  }
  private fun latchReal676(){
    if(realLatch660)return
    realLatch660=true
    eventHandler676.removeCallbacks(eventScan676)
    disableSelf()
  }
  private fun stopOnReal660(){
    if(!realLatch660 && realFxAccountVisible())latchReal676()
  }
  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if(realLatch660 || event==null || event.packageName?.toString()?.let{BrokerAdapterRegistry.hasDemoExecutor(it)}!=true)return
    // A direct Real event still stops immediately. All actual actions also
    // independently prove current Demo in safeAction660; never use a cache.
    val real=Regex("""(?i)\bQT\s*Real\b""")
    if((event.text.orEmpty()+listOfNotNull(event.contentDescription)).any{real.containsMatchIn(it.toString())}){
      latchReal676();return
    }
    // Dynamic candle updates can emit many events per second. Coalesce
    // full-tree probes instead of synchronously scanning twice per event.
    val delay=eventGate676.request(android.os.SystemClock.elapsedRealtime()) ?: return
    eventHandler676.postDelayed(eventScan676,delay)
  }
  override fun onInterrupt() {}
  override fun onServiceConnected() {
    super.onServiceConnected()
    connected = this
    stopOnReal660()
  }
  override fun onUnbind(intent: android.content.Intent?): Boolean {
    eventHandler676.removeCallbacks(eventScan676)
    eventGate676.reset()
    if (connected === this) connected = null
    return super.onUnbind(intent)
  }
  override fun onDestroy() {
    eventHandler676.removeCallbacks(eventScan676)
    eventGate676.reset()
    if (connected === this) connected = null
    super.onDestroy()
  }
}
