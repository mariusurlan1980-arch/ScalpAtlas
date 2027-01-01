package com.scalpatlas.app

import android.graphics.Rect
import android.graphics.Path
import android.accessibilityservice.GestureDescription
import android.os.Handler
import android.os.Looper
import android.content.Context
import android.util.DisplayMetrics
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo as Node

/** REAL FX navigation only. Semantic action first; a single tap on a freshly verified
 * pair label is the fallback. No fixed coordinates, account switches, orders or stake edits. */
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
  private data class ListProof825(val header:Rect,val bottom:Int,val rows:List<Triple<String,List<Pair<Node,Rect>>,Rect>>)
  private fun listProof825(labels:List<Pair<Node,Rect>>,previous:String,w:Int,h:Int):ListProof825? {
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
    return ListProof825(header,bottom,rows)
  }
  // Only receives queried, uniquely located FX label bounds. Reacquire the tree,
  // verify the same Real account/same foreground chart or list, and rebuild proof.
  private fun tapVerified825(s:TouchTestService,r:Node,previous:String,targetPair:String,
      old:Rect,overlay:Rect,list:Boolean):Boolean {
    val fresh=snapshot()?:return fail("SELECTOR NECONFIRMAT")
    val (svc,root,labels)=fresh
    val m=metrics(svc)?:return fail("ECRAN NECITIT")
    val w=m.widthPixels;val h=m.heightPixels
    if(svc!==s||root!=r||!valid(svc,root)||TouchTestService.fxListVisible(true)!=list||hasOpenHint())
      return fail("CONT/GRAFIC SCHIMBAT")
    val label:Pair<Node,Rect>
    if(list){
      val proof=listProof825(labels,previous,w,h)?:return false
      val row=proof.rows.singleOrNull{it.first==targetPair}?:return fail("RÂND 92% NECONFIRMAT")
      label=row.second.minByOrNull{(_,b)->b.width()*b.height()}?:return fail("RÂND NECITIT")
      val b=label.second
      if(b.centerY()<=proof.header.bottom||b.centerY()>=proof.bottom||
         b.centerY() !in (h*.28).toInt()..(h*.70).toInt()||
         b.centerX() !in (w*.15).toInt()..(w*.65).toInt())return fail("RÂND ÎN AFARA ZONEI SIGURE")
    }else{
      if(targetPair!=previous||TouchTestService.readVisibleFxPair(true)!=previous)return fail("PERECHE SCHIMBATĂ")
      val proof=openProof825(labels,previous,w,h)?:return false
      label=proof.first
      val b=label.second
      if(b.centerX() !in (w*.07).toInt()..(w*.50).toInt()||
         b.centerY() !in (h*.12).toInt()..(h*.27).toInt()||
         proof.second.any{(_,a)->b.top<a.bottom+(h*.014).toInt()})
        return fail("SELECTOR ÎN AFARA ZONEI SIGURE")
    }
    val (n,b)=label
    if(kotlin.math.abs(b.centerX()-old.centerX())>w*.015||
       kotlin.math.abs(b.centerY()-old.centerY())>h*.012||
       !n.refresh()||n.packageName!=root.packageName||!n.isVisibleToUser||!n.isEnabled||n.isEditable||
       values(n).any{danger.containsMatchIn(it)}||
       !bounds(n).contains(b.centerX(),b.centerY())||Rect.intersects(b,overlay))
      return fail("ETICHETĂ INSTABILĂ")
    val x=b.centerX();val y=b.centerY()
    // Never dispatch inside the account tile, overlay or lower order controls.
    // The verified pair label must remain unchanged after refreshing the node.
    if(!valid(svc,root)||TouchTestService.fxListVisible(true)!=list||
       bounds(n)!=b||pairOf(n,b,labels,w,h)!=targetPair)return fail("SELECTOR SCHIMBAT")
    val path=Path().apply{moveTo(x.toFloat(),y.toFloat())}
    val gesture=GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path,0L,75L)).build()
    val accepted=try{valid(svc,root)&&svc.dispatchGesture(gesture,null,Handler(Looper.getMainLooper()))}
      catch(_:Throwable){false}
    if(!accepted)return fail("ANDROID A REFUZAT TAPUL")
    return true
  }
  private fun openProof825(labels:List<Pair<Node,Rect>>,pair:String,w:Int,h:Int):
      Triple<Pair<Node,Rect>,List<Pair<Node,Rect>>,List<Pair<Node,Rect>>>? {
    val accounts=labels.filter{(n,b)->b.centerY()<h*.19&&b.centerX()>w*.42&&b.width()<=w*.62&&b.height()<=h*.15&&values(n).any{Regex("""(?i)\bQT\s*Real\b""").containsMatchIn(it)}}
    if(accounts.isEmpty()){fail("CONT REAL NECONFIRMAT");return null}
    val allowed=Rect((w*.03).toInt(),(h*.105).toInt(),(w*.53).toInt(),(h*.33).toInt())
    val nodes=labels.filter{(n,b)->allowed.contains(b)&&b.height()<h*.075&&pairOf(n,b,labels,w,h)==pair}
    val chosen=nodes.minByOrNull{(_,b)->b.width()*b.height()}?:run{fail("ETICHETĂ PERECHE NECITITĂ");return null}
    if(nodes.any{(_,b)->!Rect.intersects(chosen.second,b)||kotlin.math.abs(b.centerY()-chosen.second.centerY())>h*.030}){
      fail("SELECTOR AMBIGUU");return null
    }
    return Triple(chosen,accounts,nodes)
  }
  fun open(pair:String,overlay:Rect,alternate:Boolean=false):Boolean {
    val(s,r,labels)=snapshot()?:return fail("CONT REAL NECITIT")
    val m=metrics(s)?:return fail("ECRAN NECITIT");val w=m.widthPixels;val h=m.heightPixels
    if(!valid(s,r)||TouchTestService.readVisibleFxPair(true)!=pair||TouchTestService.fxListVisible(true)||hasOpenHint())return fail("GRAFIC NECONFIRMAT")
    val (chosen,accounts,nodes)=openProof825(labels,pair,w,h)?:return false
    val allowed=Rect((w*.03).toInt(),(h*.105).toInt(),(w*.53).toInt(),(h*.33).toInt())
    val anchor=chosen.second
    val candidates=targets(nodes,anchor,r,allowed,overlay,(w*.48).toInt(),(h*.065).toInt()).filter{t->
      val b=bounds(t);accounts.all{(_,a)->b.top>=a.bottom+(h*.008).toInt()||b.right+(w*.025).toInt()<=a.left}
    }
    val t=candidates.firstOrNull()
    if(!alternate&&t!=null&&click(s,r,t,allowed,overlay,anchor,(w*.48).toInt(),(h*.065).toInt(),false)){
      message824="SELECTOR TRIMIS • AȘTEPT LISTA";return true
    }
    // Confirmed SA824 failure: ACTION_CLICK returned true but the list never
    // appeared, and there was no second clickable ancestor. Use a fresh,
    // bounded instrument-label tap instead of requiring a second ancestor.
    if(tapVerified825(s,r,pair,pair,anchor,overlay,false)){
      message824="SELECTOR • TAP VERIFICAT";return true
    }
    return false
  }
  fun select(previous:String,visited:Set<String>,overlay:Rect,onlyPair:String?=null,alternate:Boolean=false):String? {
    val(s,r,labels)=snapshot()?:run{fail("CONT REAL NECITIT");return null}
    val m=metrics(s)?:run{fail("ECRAN NECITIT");return null};val w=m.widthPixels;val h=m.heightPixels
    if(!valid(s,r)||!TouchTestService.fxListVisible(true)||hasOpenHint()){fail("LISTĂ NECONFIRMATĂ");return null}
    val proof=listProof825(labels,previous,w,h)?:return null
    val header=proof.header;val bottom=proof.bottom;val rows=proof.rows
    val row=if(onlyPair!=null)rows.firstOrNull{it.first==onlyPair} else (rows.firstOrNull{it.first !in visited}?:rows.firstOrNull())
    if(row==null){fail("NICIO PERECHE 92% VIZIBILĂ");return null}
    val (p,nodes,b)=row
    val dy=minOf((h*.030).toInt(),maxOf(b.height(),(h*.020).toInt()))
    val band=Rect((w*.02).toInt(),maxOf(header.bottom,b.top-dy),(w*.97).toInt(),minOf(bottom,b.bottom+dy))
    val ts=targets(nodes,b,r,band,overlay,(w*.95).toInt(),(h*.075).toInt())
    val t=ts.firstOrNull()
    if(!alternate&&t!=null&&click(s,r,t,band,overlay,b,(w*.95).toInt(),(h*.075).toInt(),true)){
      message824="PERECHE TRIMISĂ • VERIFIC GRAFIC";return p
    }
    if(tapVerified825(s,r,previous,p,b,overlay,true)){
      message824="RÂND • TAP VERIFICAT";return p
    }
    return null
  }
}
