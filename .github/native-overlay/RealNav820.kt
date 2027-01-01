package com.scalpatlas.app

import android.graphics.Rect
import android.content.Context
import android.util.DisplayMetrics
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo as Node

/** REAL selector only: semantic, bounded, fresh accessibility actions.
 * No raw taps, account changes, order actions, scrolling or stake edits. */
@Suppress("DEPRECATION")
object RealNav820 {
  private val fx=Regex("""(?i)^(?:[^\p{L}\p{N}]{0,12})?([A-Z]{3})\s*/\s*([A-Z]{3})(?:\s*\(?\s*(OTC)\s*\)?)?\s*(?:\+?\s*\d{1,3}\s*%)?\s*[⌄▾▼]?\s*$""")
  private val otcOnly=Regex("""(?i)^\s*\(?\s*O\s*T\s*C\s*\)?\s*$""")
  private val danger=Regex("""(?i)\b(QT\s*(?:Demo|Real)|BUY|SELL|Cumpărați|Vindeți|Amount|Suma|Sumă|Time|Expirare|Închidere automată)\b""")
  private val listHeader=Regex("""(?i)^(Valute|Currencies)$""")
  private val payout=Regex("""(?<![\d.,-])\+?\s*(\d{1,3})\s*%""")
  @Volatile private var message824="SELECTOR NEÎNCERCAT"
  fun diagnostic824()=message824
  private fun fail(msg:String):Boolean{message824=msg;return false}
  private fun values(n:Node)=listOfNotNull(n.text?.toString()?.trim(),n.contentDescription?.toString()?.trim()).distinct()
  private fun bounds(n:Node)=Rect().also{n.getBoundsInScreen(it)}
  private fun pairOf(n:Node,b:Rect,labels:List<Pair<Node,Rect>>,w:Int,h:Int):String? {
    val pairs=values(n).mapNotNull{fx.matchEntire(it)?.let {m->
      m.groupValues[1].uppercase(java.util.Locale.ROOT)+"/"+m.groupValues[2].uppercase(java.util.Locale.ROOT)+if(m.groupValues[3].isNotEmpty())" OTC" else ""
    }}.distinct()
    val base=pairs.map{it.removeSuffix(" OTC")}.distinct().singleOrNull()?:return null
    val hasOtc=pairs.any{it.endsWith(" OTC")}||labels.any{(other,r)->
      values(other).any{otcOnly.matches(it)}&&
      kotlin.math.abs(r.centerY()-b.centerY())<=maxOf(b.height(),r.height(),(h*.020).toInt())/2&&
      r.left>=b.left-(w*.015).toInt()&&r.left<=b.right+(w*.075).toInt()
    }
    return base+if(hasOtc)" OTC" else ""
  }
  private fun metrics(s:TouchTestService):DisplayMetrics?=try {
    DisplayMetrics().also{(s.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(it)}
  }catch(_:Throwable){null}
  private fun snapshot()=TouchTestService.realNavigationSnapshot820()
  private fun valid(s:TouchTestService,r:Node)=s.rootInActiveWindow==r &&
    TouchTestService.realFxAccountInForeground()&&!TouchTestService.demoFxAccountInForeground()
  private fun safe(t:Node,r:Node,box:Rect,overlay:Rect,maxWidth:Int,maxHeight:Int,anchor:Rect):Boolean{
    val b=bounds(t)
    return t.packageName==r.packageName&&t.isVisibleToUser&&t.isEnabled&&t.isClickable&&!t.isEditable&&
      t.actionList.any{it.id==Node.ACTION_CLICK}&&!b.isEmpty&&box.contains(b)&&b.contains(anchor.centerX(),anchor.centerY())&&
      b.width()<=maxWidth&&b.height()<=maxHeight&&!Rect.intersects(b,overlay)&&values(t).none{danger.containsMatchIn(it)}
  }
  private fun targets(nodes:List<Pair<Node,Rect>>,anchor:Rect,r:Node,box:Rect,overlay:Rect,maxWidth:Int,maxHeight:Int):List<Node> =
    nodes.flatMap{(n,_)->generateSequence(n){it.parent}.take(6).toList()}.distinct()
      .filter{safe(it,r,box,overlay,maxWidth,maxHeight,anchor)}
      .sortedBy{val b=bounds(it);b.width().toLong()*b.height().toLong()}
  private fun click(s:TouchTestService,r:Node,t:Node,box:Rect,overlay:Rect,anchor:Rect,maxWidth:Int,maxHeight:Int,expectList:Boolean):Boolean {
    if(!valid(s,r)||TouchTestService.fxListVisible(true)!=expectList||!t.refresh())return false
    if(!safe(t,r,box,overlay,maxWidth,maxHeight,anchor))return false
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
  fun open(pair:String,overlay:Rect,alternate:Boolean=false):Boolean {
    val(s,r,labels)=snapshot()?:return fail("CONT REAL NECITIT")
    val m=metrics(s)?:return fail("ECRAN NECITIT");val w=m.widthPixels;val h=m.heightPixels
    if(!valid(s,r)||TouchTestService.readVisibleFxPair(true)!=pair||TouchTestService.fxListVisible(true)||hasOpenHint())return fail("GRAFIC NECONFIRMAT")
    val accounts=labels.filter{(n,b)->b.centerY()<h*.19&&b.centerX()>w*.42&&b.width()<=w*.62&&b.height()<=h*.15&&values(n).any{it.contains("QT Real",true)}}
    if(accounts.isEmpty())return fail("CONT REAL NECONFIRMAT")
    val allowed=Rect((w*.03).toInt(),(h*.105).toInt(),(w*.53).toInt(),(h*.33).toInt())
    val nodes=labels.filter{(n,b)->allowed.contains(b)&&b.height()<h*.075&&pairOf(n,b,labels,w,h)==pair}
    val chosen=nodes.minByOrNull{(_,b)->b.width()*b.height()}?:return fail("ETICHETĂ PERECHE NECITITĂ")
    if(nodes.any{(_,b)->!Rect.intersects(chosen.second,b)||kotlin.math.abs(b.centerY()-chosen.second.centerY())>h*.030})return fail("SELECTOR AMBIGUU")
    val anchor=chosen.second
    val candidates=targets(nodes,anchor,r,allowed,overlay,(w*.48).toInt(),(h*.065).toInt()).filter{t->
      val b=bounds(t);accounts.all{(_,a)->b.top>=a.bottom+(h*.008).toInt()||b.right+(w*.025).toInt()<=a.left}
    }
    val t=candidates.getOrNull(if(alternate)1 else 0)?:return fail(if(alternate)"FĂRĂ AL DOILEA SELECTOR SIGUR" else "SELECTOR FĂRĂ ACȚIUNE SIGURĂ")
    if(!click(s,r,t,allowed,overlay,anchor,(w*.48).toInt(),(h*.065).toInt(),false))return fail("ANDROID A REFUZAT SELECTORUL")
    message824="SELECTOR TRIMIS • AȘTEPT LISTA";return true
  }
  fun select(previous:String,visited:Set<String>,overlay:Rect,onlyPair:String?=null,alternate:Boolean=false):String? {
    val(s,r,labels)=snapshot()?:run{fail("CONT REAL NECITIT");return null}
    val m=metrics(s)?:run{fail("ECRAN NECITIT");return null};val w=m.widthPixels;val h=m.heightPixels
    if(!valid(s,r)||!TouchTestService.fxListVisible(true)||hasOpenHint()){fail("LISTĂ NECONFIRMATĂ");return null}
    val headers=labels.filter{(n,b)->b.centerY() in (h*.15).toInt()..(h*.55).toInt()&&values(n).any{listHeader.matches(it)}}.map{it.second}
    val header=headers.minByOrNull{it.width()*it.height()}?:run{fail("ANTET VALUTE NECITIT");return null}
    if(headers.any{!Rect.intersects(header,it)}){fail("ANTET VALUTE AMBIGUU");return null}
    val bottom=minOf((h*.70).toInt(),labels.filter{(n,b)->b.top>header.bottom&&values(n).any{danger.containsMatchIn(it)}}.minOfOrNull{it.second.top}?:Int.MAX_VALUE)
    val listLabels=labels.filter{(_,b)->b.centerY() in header.bottom until bottom}
    val rows=listLabels.mapNotNull{(n,b)->
      val p=pairOf(n,b,listLabels,w,h)?:return@mapNotNull null
      if(p==previous||!TouchTestService.isPreferredFxPair517(p)||b.centerX() !in (w*.12).toInt()..(w*.64).toInt()||b.height()>h*.075)return@mapNotNull null
      val texts=values(n)+listLabels.filter{(_,v)->v.centerX()>b.centerX()&&v.centerX()>w*.55&&kotlin.math.abs(v.centerY()-b.centerY())<=maxOf(b.height(),v.height())/2}.flatMap{values(it.first).filter{v->payout.matches(v)}}
      if(texts.flatMap{v->payout.findAll(v).mapNotNull{it.groupValues[1].toIntOrNull()}.toList()}.distinct().singleOrNull()!=92)return@mapNotNull null
      Triple(p,n,b)
    }.groupBy{it.first}.mapNotNull{(p,copies)->
      val one=copies.minByOrNull{it.third.width()*it.third.height()}?:return@mapNotNull null
      if(copies.any{!Rect.intersects(it.third,one.third)})null else Triple(p,copies.map{it.second to it.third},one.third)
    }.sortedBy{it.third.centerY()}
    val row=if(onlyPair!=null)rows.firstOrNull{it.first==onlyPair} else (rows.firstOrNull{it.first !in visited}?:rows.firstOrNull())
    if(row==null){fail("NICIO PERECHE 92% VIZIBILĂ");return null}
    val (p,nodes,b)=row
    val dy=minOf((h*.030).toInt(),maxOf(b.height(),(h*.020).toInt()))
    val band=Rect((w*.02).toInt(),maxOf(header.bottom,b.top-dy),(w*.97).toInt(),minOf(bottom,b.bottom+dy))
    val ts=targets(nodes,b,r,band,overlay,(w*.95).toInt(),(h*.075).toInt())
    val t=ts.getOrNull(if(alternate)1 else 0)?:run{fail("RÂND FĂRĂ ACȚIUNE SIGURĂ");return null}
    if(!click(s,r,t,band,overlay,b,(w*.95).toInt(),(h*.075).toInt(),true)){fail("ANDROID A REFUZAT RÂNDUL");return null}
    message824="PERECHE TRIMISĂ • VERIFIC GRAFIC";return p
  }
}
