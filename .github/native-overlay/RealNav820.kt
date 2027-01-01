package com.scalpatlas.app

import android.graphics.Rect
import android.content.Context
import android.util.DisplayMetrics
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo as Node

/** REAL navigation only: exact accessibility selector/row actions, never coordinates,
 * never order buttons, stake, expiry, account switch, history or dispatchGesture. */
@Suppress("DEPRECATION")
object RealNav820 {
  private val fx=Regex("""(?i)^(?:[^\p{L}\p{N}]{0,12})?([A-Z]{3})\s*/\s*([A-Z]{3})(?:\s*\(?\s*(OTC)\s*\)?)?\s*(?:\+?\s*\d{1,3}\s*%)?\s*[⌄▾▼]?\s*$""")
  private val danger=Regex("""(?i)\b(QT\s*(?:Demo|Real)|BUY|SELL|Cumpărați|Vindeți|Amount|Suma|Sumă|Time|Expirare|Închidere automată)\b""")
  private val listHeader=Regex("""(?i)^(Valute|Currencies)$""")
  private val payout=Regex("""^\+?\s*92\s*%$""")
  private fun values(n:Node)=listOfNotNull(n.text?.toString()?.trim(),n.contentDescription?.toString()?.trim())
  private fun pairOf(n:Node):String?=values(n).mapNotNull{fx.matchEntire(it)?.let {m->
    m.groupValues[1].uppercase(java.util.Locale.ROOT)+"/"+m.groupValues[2].uppercase(java.util.Locale.ROOT)+if(m.groupValues[3].isNotEmpty())" OTC" else ""
  }}.distinct().singleOrNull()
  private fun metrics(s:TouchTestService):DisplayMetrics?=try {
    DisplayMetrics().also{(s.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(it)}
  }catch(_:Throwable){null}
  private fun snapshot()=TouchTestService.activeDemoHistoryNodes(false,true,true)
  private fun valid(s:TouchTestService,r:Node)=s.rootInActiveWindow==r &&
    TouchTestService.realFxAccountInForeground()&&!TouchTestService.demoFxAccountInForeground()
  private fun target(n:Node,r:Node,box:Rect,overlay:Rect,maxWidth:Int,maxHeight:Int):Node? {
    return generateSequence(n){it.parent}.take(4).firstOrNull{ t->
      val b=Rect();t.getBoundsInScreen(b)
      t.packageName==r.packageName&&t.isVisibleToUser&&t.isEnabled&&t.isClickable&&
        t.actionList.any{it.id==Node.ACTION_CLICK}&&!b.isEmpty&&box.contains(b)&&
        b.width()<=maxWidth&&b.height()<=maxHeight&&!Rect.intersects(b,overlay)&&values(t).none{danger.containsMatchIn(it)}
    }
  }
  private fun click(s:TouchTestService,r:Node,t:Node,box:Rect,overlay:Rect,expectList:Boolean):Boolean {
    if(!valid(s,r)||TouchTestService.fxListVisible(true)!=expectList||!t.refresh())return false
    val b=Rect();t.getBoundsInScreen(b)
    if(!box.contains(b)||Rect.intersects(b,overlay)||!t.isVisibleToUser||!t.isEnabled||!t.isClickable||
       t.packageName!=r.packageName||values(t).any{danger.containsMatchIn(it)})return false
    return valid(s,r)&&t.performAction(Node.ACTION_CLICK)
  }
  fun hasOpenHint():Boolean {
    val(s,r,labels)=snapshot()?:return true
    val m=metrics(s)?:return true
    if(!valid(s,r))return true
    val tabs=labels.filter{(n,b)->b.centerY()>m.heightPixels*.80&&b.centerX()<m.widthPixels*.36&&
      values(n).any{Regex("""(?i)^(Tranzacții|Tranzactii|Transactions|Trades)$""").matches(it)}}
    return labels.any{(n,b)->values(n).any{Regex("""^[1-9]\d?$""").matches(it)}&&
      b.width()<m.widthPixels*.09&&b.height()<m.heightPixels*.05&&tabs.any{(_,tab)->
        kotlin.math.abs(b.centerX()-tab.centerX())<m.widthPixels*.14&&
        b.centerY()>=tab.centerY()-m.heightPixels*.065&&b.centerY()<=tab.centerY()+m.heightPixels*.015}}
  }
  fun open(pair:String,overlay:Rect):Boolean {
    val(s,r,labels)=snapshot()?:return false
    val m=metrics(s)?:return false;val w=m.widthPixels;val h=m.heightPixels
    if(!valid(s,r)||TouchTestService.readVisibleFxPair(true)!=pair||TouchTestService.fxListVisible(true)||hasOpenHint())return false
    val accounts=labels.filter{(n,b)->b.centerY()<h*.19&&b.centerX()>w*.42&&values(n).any{it.contains("QT Real",true)}}
    if(accounts.isEmpty())return false
    val allowed=Rect((w*.03).toInt(),(h*.105).toInt(),(w*.52).toInt(),(h*.33).toInt())
    val nodes=labels.filter{(n,b)->allowed.contains(b)&&b.height()<h*.075&&pairOf(n)==pair}
    val chosen=nodes.minByOrNull{(_,b)->b.width()*b.height()}?:return false
    if(nodes.any{(_,b)->!Rect.intersects(chosen.second,b)})return false
    val band=Rect(allowed.left,maxOf(allowed.top,chosen.second.top-(h*.027).toInt()),allowed.right,minOf(allowed.bottom,chosen.second.bottom+(h*.027).toInt()))
    val t=target(chosen.first,r,band,overlay,(w*.48).toInt(),(h*.065).toInt())?:return false
    val b=Rect();t.getBoundsInScreen(b)
    if(accounts.any{(_,a)->!(b.top>=a.bottom+(h*.008).toInt()||b.right+(w*.025).toInt()<=a.left)})return false
    return click(s,r,t,band,overlay,false)
  }
  fun select(previous:String,visited:Set<String>,overlay:Rect):String? {
    val(s,r,labels)=snapshot()?:return null
    val m=metrics(s)?:return null;val w=m.widthPixels;val h=m.heightPixels
    if(!valid(s,r)||!TouchTestService.fxListVisible(true)||hasOpenHint())return null
    val header=labels.filter{(n,b)->b.centerY() in (h*.18).toInt()..(h*.55).toInt()&&values(n).any{listHeader.matches(it)}}
      .map{it.second}.distinct().singleOrNull()?:return null
    val votes=labels.filter{(n,b)->b.centerY()>header.bottom&&b.centerY()<h*.70&&b.centerX()>w*.55&&values(n).any{payout.matches(it)}}
    val rows=labels.mapNotNull{(n,b)-> val p=pairOf(n)?:return@mapNotNull null
      if(p==previous||!TouchTestService.isPreferredFxPair517(p)||b.centerY()<=header.bottom||b.centerY()>=h*.70||b.centerX() !in (w*.12).toInt()..(w*.64).toInt()||
        votes.none{(_,v)->kotlin.math.abs(v.centerY()-b.centerY())<=maxOf(b.height(),v.height())/2})null else Triple(p,n,b)
    }.groupBy{it.first}.mapNotNull{(_,copies)->val one=copies.minByOrNull{it.third.width()*it.third.height()}?:return@mapNotNull null
      if(copies.any{!Rect.intersects(it.third,one.third)})null else one}.sortedBy{it.third.centerY()}
    val row=rows.firstOrNull{it.first !in visited}?:rows.firstOrNull()?:return null
    val (_,n,b)=row
    val dy=minOf((h*.023).toInt(),maxOf(b.height(),(h*.012).toInt()))
    val band=Rect((w*.02).toInt(),maxOf(header.bottom,b.top-dy),(w*.97).toInt(),minOf((h*.70).toInt(),b.bottom+dy))
    val t=target(n,r,band,overlay,(w*.95).toInt(),(h*.07).toInt())?:return null
    return if(click(s,r,t,band,overlay,true))row.first else null
  }
}
