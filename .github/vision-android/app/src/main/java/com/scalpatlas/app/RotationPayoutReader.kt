package com.scalpatlas.livealerts

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.graphics.Path
import android.accessibilityservice.GestureDescription
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import android.content.Context
import java.util.Locale

/** Strict QT Demo chart reads and one verified stake-field edit; no order gestures. */
object RotationPayoutReader {
  private data class Item(val node: AccessibilityNodeInfo, val value: String, val rect: Rect)
  private data class Chart(
    val root: AccessibilityNodeInfo, val pkg: String, val w: Int, val h: Int,
    val labels: List<Item>
  )

  private fun readChart(svc: AccessibilityService, realAccount: Boolean = false): Pair<Chart?, String> {
    val root = svc.rootInActiveWindow ?: return null to "BROKER NECONFIRMAT"
    val pkg = root.packageName?.toString().orEmpty()
    if (!BrokerAdapterRegistry.hasDemoExecutor(pkg))
      return null to "BLOCAT: BROKER NECUNOSCUT/REAL"
    val metrics = android.util.DisplayMetrics()
    try {
      val manager = svc.getSystemService(Context.WINDOW_SERVICE)
        as android.view.WindowManager
      @Suppress("DEPRECATION")
      manager.defaultDisplay.getRealMetrics(metrics)
    } catch (_: Throwable) {
      return null to "BLOCAT: ECRAN NECONFIRMAT"
    }
    val w = metrics.widthPixels
    val h = metrics.heightPixels
    if (w < 300 || h < 650) return null to "BLOCAT: ECRAN NECONFIRMAT"
    val labels = ArrayList<Item>()
    val nodes = ArrayDeque<AccessibilityNodeInfo>()
    nodes.add(root)
    var seen = 0
    while (nodes.isNotEmpty() && seen++ < 350) {
      val node = nodes.removeFirst()
      if (node.packageName?.toString() == pkg && node.isVisibleToUser) {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (!rect.isEmpty && rect.left >= 0 && rect.right <= w &&
            rect.top >= 0 && rect.bottom <= h) {
          val txt = node.text?.toString()?.trim().orEmpty()
          val description = node.contentDescription?.toString()?.trim().orEmpty()
          if (txt.isNotBlank()) labels.add(Item(node, txt.take(120), Rect(rect)))
          if (description.isNotBlank() && description != txt)
            labels.add(Item(node, description.take(120), Rect(rect)))
        }
      }
      for (i in 0 until node.childCount.coerceAtMost(35))
        node.getChild(i)?.let(nodes::addLast)
    }
    val demo = labels.any { it.rect.centerY() < h * .19 && it.rect.centerX() in (w*.42).toInt()..(w*.90).toInt() &&
      it.rect.width()<=w*.62 && it.rect.height()<=h*.15 &&
      Regex("""(?i)\bQT\s*Demo\b""").containsMatchIn(it.value) }
    val real = labels.any {
      Regex("""(?i)\bQT\s*Real\b""").containsMatchIn(it.value)
    }
    if (if (realAccount) !real || demo else !demo || real)
      return null to "BLOCAT: CONTUL QT NU ESTE CONFIRMAT"

    return Chart(root, pkg, w, h, labels) to "QT DEMO"
  }

  private fun readChartPayout(chart: Chart): Pair<Int?, String> {
    val (_, _, w, h, labels) = chart
    val actionLabels = labels.filter {
      it.rect.centerY() > h * .76f && it.rect.centerY() < h * .97f &&
        Regex("""(?i)^(?:CUMPĂRAȚI|CUMPARATI|VINDEȚI|VINDETI)(?:\s+\d{1,3}\s*%)?$""")
          .matches(it.value.replace('\n', ' ').trim())
    }
    if (!actionLabels.any { it.rect.centerX() < w * .49f } ||
        !actionLabels.any { it.rect.centerX() > w * .51f })
      return null to "BLOCAT: BUTOANE BUY/SELL NEIDENTIFICATE"
    val payoutPattern = Regex("""(?<!\d)(\d{1,3})\s*%(?!\d)""")
    fun pct(isBuy: Boolean) = labels.filter {
      it.rect.centerY() > h * .75f && it.rect.centerY() < h * .97f &&
        (if (isBuy) it.rect.centerX() < w * .49f
         else it.rect.centerX() > w * .51f)
    }.mapNotNull { payoutPattern.find(it.value)?.groupValues?.getOrNull(1)?.toIntOrNull() }
      .distinct().singleOrNull()
    val buyPayout = pct(true)
    val sellPayout = pct(false)
    if (buyPayout == null || buyPayout != sellPayout || buyPayout !in 0..100)
      return null to "BLOCAT: PAYOUT BUY/SELL NECONFIRMAT"

    return buyPayout to "QT DEMO"
  }

  fun readRotationPayout(svc: AccessibilityService, realAccount: Boolean = false): Int? {
    val chart = readChart(svc, realAccount).first ?: return null
    val payout = readChartPayout(chart).first ?: return null
    return payout.takeIf { svc.rootInActiveWindow == chart.root }
  }

  internal data class LiveSnapshot(val pkg:String,val stake:Long?,val balance:Long?,val openCount:Int?,val tradesFooterSeen:Boolean=false,val payout:Int=92,val pair:String?=null)

  // Use the very same broker tree for pair, payout and position state.
  private fun chartPair674(chart:Chart):String? {
    val (_,_,w,h,labels)=chart
    val re=Regex("""(?i)(?<![A-Z])([A-Z]{3})\s*/\s*([A-Z]{3})\b(?:\s*\(?\s*(OTC)\s*\)?)?""")
    val zone=labels.filter{it.rect.centerX()<w*.62 && it.rect.centerY() in (h*.105).toInt()..(h*.23).toInt() &&
      it.rect.height()<=h*.075 && it.value.length<=60}
    val otc=zone.filter{Regex("""(?i)^\(?\s*OTC\s*\)?$""").matches(it.value.trim())}
    val hits=zone.mapNotNull{item->
      val m=re.find(item.value) ?: return@mapNotNull null
      val base=m.groupValues[1].uppercase(Locale.ROOT)+"/"+m.groupValues[2].uppercase(Locale.ROOT)
      val suffix=m.groupValues[3].isNotEmpty() || otc.any{ token->
        kotlin.math.abs(token.rect.centerY()-item.rect.centerY())<=maxOf(item.rect.height(),token.rect.height(),(h*.024).toInt()) &&
        token.rect.left>=item.rect.left-w*.015 && token.rect.left<=item.rect.right+w*.075
      }
      base+if(suffix)" OTC" else ""
    }.distinct()
    val full=hits.filter{it.endsWith(" OTC")}.singleOrNull()
    return if(hits.size==1)hits.single() else full?.takeIf{hits.all{hit->hit==full || hit==full.removeSuffix(" OTC")}}
  }
  private fun exactCents637(raw:String):Long? {
    val clean=raw.trim().replace(Regex("""(?i)^USD\s*|\s*USD$"""),"").trim().removePrefix("$").trim()
    val normalized=when {
      Regex("""^\d{1,3}(,\d{3})+\.\d{2}$""").matches(clean)->clean.replace(",","")
      Regex("""^\d{1,3}(\.\d{3})+,\d{2}$""").matches(clean)->clean.replace(".","").replace(",",".")
      Regex("""^\d{1,7}(?:[.,]\d{1,2})?$""").matches(clean)->clean.replace(",",".")
      else -> return null
    }
    val parts=normalized.split(".")
    return (parts[0].toLongOrNull() ?: return null)*100+
      (parts.getOrNull(1).orEmpty().padEnd(2,'0').toLongOrNull() ?: return null)
  }

  private fun stakeFieldItems(chart:Chart):List<Item> {
    val (_,_,w,h,labels)=chart
    val captions=labels.filter {
      it.rect.centerX()>w*.46f && it.rect.centerY() in (h*.62f).toInt()..(h*.88f).toInt() &&
      it.rect.width()<=w*.48f && Regex("""(?i)^Sum[ăa]\s*:?$""").matches(it.value)
    }
    val anchor=captions.firstOrNull() ?: return emptyList()
    if(captions.any{kotlin.math.abs(it.rect.centerY()-anchor.rect.centerY())>h*.035f ||
      kotlin.math.abs(it.rect.left-anchor.rect.left)>w*.06f})return emptyList()
    val sellTop=labels.filter{it.rect.centerX()>w*.51f &&
      Regex("""(?i)^(?:VINDEȚI|VINDETI)(?:\s+\d{1,3}\s*%)?$""").matches(it.value.replace('\n',' ').trim())}
      .minOfOrNull{it.rect.top} ?: return emptyList()
    return labels.filter{it.node.isEnabled && it.rect.left>=w*.48f && it.rect.right<=w*.96f &&
      it.rect.top>=anchor.rect.bottom-h*.008f && it.rect.bottom<sellTop &&
      it.rect.centerY()<=anchor.rect.bottom+h*.065f &&
      it.rect.height()<=h*.075f && exactCents637(it.value)!=null}
  }

  internal fun readLiveSnapshot637(svc:AccessibilityService,readOnlyAnyPayout:Boolean=false):LiveSnapshot? {
    val chart=readChart(svc,false).first ?: return null
    return snapshot674(svc,chart,readOnlyAnyPayout)
  }
  private fun snapshot674(svc:AccessibilityService,chart:Chart,readOnlyAnyPayout:Boolean):LiveSnapshot? {
    if(chart.labels.any{it.value.equals("Valute",true)||it.value.equals("Currencies",true)||it.value.equals("Calculator",true)})return null
    val payout=readChartPayout(chart).first ?: return null
    // Non-92 snapshots are diagnostics/navigation evidence only.
    if(!readOnlyAnyPayout && payout!=92)return null
    val (_,pkg,w,h,labels)=chart
    // Read the displayed amount even when the broker exposes it as a
    // clickable label rather than an editable Android input.
    val stakes=stakeFieldItems(chart).mapNotNull{exactCents637(it.value)}.distinct()
    val headerLabels=labels.map{
      LiveMartingalePreview637.VisualLabel(it.value,it.rect.left.toFloat()/w,
        it.rect.top.toFloat()/h,it.rect.right.toFloat()/w,it.rect.bottom.toFloat()/h)
    }
    val balance=LiveMartingalePreview637.readHeaderBalance(headerLabels)
    val countPattern=Regex("""(?i)^(?:open (?:positions|trades)|poziții deschise|pozitii deschise|tranzacții deschise|tranzactii deschise)\s*:\s*(\d{1,4})$""")
    val counts=labels.mapNotNull{
      countPattern.matchEntire(it.value.trim())?.groupValues?.get(1)?.toIntOrNull()
    }.distinct()
    if(svc.rootInActiveWindow!=chart.root) return null
    val footer=labels.any{
      it.rect.centerX()<w*.36f && it.rect.centerY()>h*.83f &&
        LiveMartingalePreview637.isTradesFooter(it.value)
    }
    val footerCounts=labels.filter{
      it.rect.centerX()<w*.36f && it.rect.centerY()>h*.83f &&
        LiveMartingalePreview637.isTradesFooter(it.value)
    }.mapNotNull{Regex("[1-9][0-9]{0,2}$").find(it.value.trim())?.value?.toIntOrNull()}
    val open=(counts+footerCounts+listOfNotNull(positiveBadge674(chart))).filter{it>0}.maxOrNull() ?: counts.singleOrNull()
    val pair=chartPair674(chart) ?: return null
    if(svc.rootInActiveWindow!=chart.root)return null
    return LiveSnapshot(pkg,stakes.singleOrNull(),balance,open,footer,payout,pair)
  }


  internal data class OrderTarget647(val pkg:String,val window:Int,val rect:Rect,val balance:Long,val stake:Long)
  internal fun target647(svc:AccessibilityService,side:com.scalpatlas.app.VisionDemoExecutionM5.Side,expectedBalance:Long,expectedStake:Long,overlay:Rect):OrderTarget647?{
    val chart=readChart(svc,false).first ?: return null
    if(readChartPayout(chart).first!=92)return null
    val snap=snapshot674(svc,chart,false) ?: return null
    if(expectedStake<=0L || snap.stake!=expectedStake || snap.balance!=expectedBalance || expectedBalance<expectedStake || (snap.openCount ?: 0)>0)return null
    val (_,pkg,w,h,labels)=chart
    if(labels.any{it.value.equals("Calculator",true)||it.value.equals("Valute",true)||it.value.equals("Currencies",true)})return null
    val time=labels.filter{it.rect.centerX()<w*.49 && it.rect.centerY() in (h*.65).toInt()..(h*.83).toInt() && it.value.trim()=="00:05:00"}
    if(time.isEmpty())return null
    val left=side==com.scalpatlas.app.VisionDemoExecutionM5.Side.BUY
    val name=if(left)Regex("""(?i)^(CUMPĂRAȚI|CUMPARATI|BUY)(?:\s+92\s*%)?$""")else Regex("""(?i)^(VINDEȚI|VINDETI|SELL)(?:\s+92\s*%)?$""")
    val hits=labels.filter{it.node.isEnabled && name.matches(it.value.trim().replace(Regex("""\s+""")," ")) && (it.rect.centerX()<w*.5)==left && it.rect.centerY() in (h*.76).toInt()..(h*.88).toInt() && it.rect.width()>=20 && it.rect.height()>=12}
    val target=hits.minByOrNull{it.rect.height()}?.rect ?: return null
    if(hits.any{!it.rect.contains(target.centerX(),target.centerY())} || overlay.contains(target.centerX(),target.centerY()) || svc.rootInActiveWindow!=chart.root)return null
    return OrderTarget647(pkg,chart.root.windowId,Rect(target),expectedBalance,expectedStake)
  }

  // Read-only positive order badge.
  internal fun positiveOpenBadge637(svc:AccessibilityService):Int? {
    val chart=readChart(svc,false).first ?: return null
    return positiveBadge674(chart).takeIf{svc.rootInActiveWindow==chart.root}
  }
  private fun positiveBadge674(chart:Chart):Int? {
    val (_,_,w,h,labels)=chart
    val tabs=labels.filter {
      it.rect.centerX()<w*.36f && it.rect.centerY()>h*.83f &&
      Regex("""(?i)^(?:Tranzac[țţt]ii|Transactions|Trades)$""").matches(it.value.trim())
    }
    val positives=labels.filter { item ->
      item.value.matches(Regex("""[1-9]""")) &&
      item.rect.width()<=w*.08f && item.rect.height()<=h*.045f &&
      tabs.any { tab ->
        kotlin.math.abs(item.rect.centerX()-tab.rect.centerX())<w*.15f &&
        item.rect.centerY()>=tab.rect.centerY()-h*.065f &&
        item.rect.centerY()<=tab.rect.centerY()+h*.015f
      }
    }.mapNotNull{it.value.toIntOrNull()}.distinct()
    return positives.maxOrNull()
  }

}
