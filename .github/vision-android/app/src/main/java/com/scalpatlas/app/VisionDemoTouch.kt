package com.scalpatlas.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.SystemClock
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/** One DEMO pilot gesture, persisted before dispatch. No stake editing,
 * history navigation, real account path or automatic retry. */
class VisionDemoTouch:AccessibilityService(){
  companion object {
    @Volatile internal var active:VisionDemoTouch?=null
      private set
  }
  override fun onServiceConnected(){super.onServiceConnected();active=this}
  override fun onAccessibilityEvent(event:AccessibilityEvent?){}
  override fun onInterrupt(){active=null}
  override fun onDestroy(){active=null;super.onDestroy()}
  private data class Label(val text:String,val rect:Rect)
  private data class Verified(val pkg:String,val target:Rect,val windowId:Int,val balance:Long)
  private fun verify(pair:String,side:VisionDemoExecutionM5.Side):Verified?{
    val root=rootInActiveWindow ?: return null
    val pkg=root.packageName?.toString() ?: return null
    if(pkg !in setOf("com.pocketoption.broker","com.potradeweb"))return null
    val wm=getSystemService(WindowManager::class.java) ?: return null
    val m=android.util.DisplayMetrics()
    @Suppress("DEPRECATION")
    wm.defaultDisplay.getRealMetrics(m)
    val w=m.widthPixels;val h=m.heightPixels
    if(w<300 || h<650)return null
    val queue=java.util.ArrayDeque<AccessibilityNodeInfo>();queue.add(root)
    val labels=mutableListOf<Label>();var seen=0
    while(queue.isNotEmpty() && seen++<450){
      val n=queue.removeFirst()
      if(n.isVisibleToUser && n.packageName?.toString()==pkg){
        val box=Rect();n.getBoundsInScreen(box)
        if(!box.isEmpty && box.left>=0 && box.top>=0 && box.right<=w && box.bottom<=h){
          listOfNotNull(n.text?.toString(),n.contentDescription?.toString()).map{it.trim().replace(Regex("""\s+""")," ")}
            .filter{it.isNotBlank() && it.length<=120}.distinct().forEach{labels.add(Label(it,Rect(box)))}
        }
      }
      if(n.childCount>60)return null
      for(i in 0 until n.childCount)n.getChild(i)?.let(queue::addLast)
    }
    if(queue.isNotEmpty())return null
    val ls=labels.distinctBy{it.text+"@"+it.rect.toShortString()}
    if(ls.any{Regex("""(?i)\bQT\s*Real\b""").containsMatchIn(it.text)})return null
    if(ls.none{it.rect.centerY()<h*.23 && Regex("""(?i)\bQT\s*Demo\b""").containsMatchIn(it.text)})return null
    val pairs=ls.filter{it.rect.centerY()<h*.23 && Regex("""[A-Z]{3}/[A-Z]{3}(?: OTC)?""").matches(it.text)}.map{it.text}.distinct()
    if(pairs.singleOrNull()!=pair)return null
    val count=Regex("""(?i)^(?:open (?:positions|trades)|poziții deschise|pozitii deschise|tranzacții deschise|tranzactii deschise)\s*:\s*(\d{1,4})$""")
    val count2=Regex("""(?i)^(\d{1,4})\s+(?:open (?:positions|trades)|poziții deschise|pozitii deschise|tranzacții deschise|tranzactii deschise)$""")
    if(ls.mapNotNull{(count.matchEntire(it.text) ?: count2.matchEntire(it.text))?.groupValues?.get(1)?.toIntOrNull()}.distinct().singleOrNull()!=0)return null
    if(ls.any{it.rect.centerY() in (h*.20).toInt()..(h*.70).toInt() &&
      Regex("""(?:[$]\s*\d|\d\s*USD)""",RegexOption.IGNORE_CASE).containsMatchIn(it.text)})return null
    fun field(caption:Regex,left:Boolean,value:Regex):String?{
      val caps=ls.filter{caption.matches(it.text) && it.rect.centerY() in (h*.63).toInt()..(h*.83).toInt() && (it.rect.centerX()<w*.5)==left}
      if(caps.isEmpty())return null
      return ls.filter{l->value.matches(l.text) && (l.rect.centerX()<w*.5)==left &&
        caps.any{c->l.rect.centerY()>=c.rect.centerY() && l.rect.centerY()-c.rect.centerY()<h*.085 &&
          kotlin.math.abs(l.rect.centerX()-c.rect.centerX())<w*.30}}
        .map{it.text}.distinct().singleOrNull()
    }
    if(field(Regex("""(?i)^(Timp|Time)\s*:?$"""),true,Regex("""\d{2}:\d{2}:\d{2}"""))!="00:05:00")return null
    val stake=field(Regex("""(?i)^(Sumă|Suma|Amount|Investment|Miză|Miza)\s*:?$"""),false,Regex("""(?:[$]\s*)?\d+(?:[.,]\d{1,2})?(?:\s*USD)?""")) ?: return null
    if(stake.replace("$","").replace("USD","").trim().replace(',','.')!="1.09")return null
    fun button(left:Boolean):Rect?{
      val name=if(left)Regex("""(?i)^(Cumpărați|Cumparati|Buy)(?:\s+92\s*%)?$""")else Regex("""(?i)^(Vindeți|Vindeti|Sell)(?:\s+92\s*%)?$""")
      val hit=ls.filter{l->name.matches(l.text) && (l.rect.centerX()<w*.5)==left &&
        l.rect.top>=h*.76 && l.rect.bottom<=h*.97 && l.rect.width()>=65 && l.rect.height()>=35}
        .distinctBy{it.rect.toShortString()}.singleOrNull() ?: return null
      val payout=hit.text.contains("92%") || ls.any{l->l.text=="92%" &&
        (l.rect.centerX()<w*.5)==left && kotlin.math.abs(l.rect.centerY()-hit.rect.centerY())<h*.045}
      if(!payout)return null
      if(ls.any{l->Regex("""\d{1,3}\s*%""").matches(l.text) && l.text!="92%" &&
        (l.rect.centerX()<w*.5)==left && kotlin.math.abs(l.rect.centerY()-hit.rect.centerY())<h*.045})return null
      return hit.rect
    }
    val buy=button(true) ?: return null;val sell=button(false) ?: return null
    val balance=headerBalance(ls,w,h) ?: return null
    if(balance<109)return null
    return Verified(pkg,if(side==VisionDemoExecutionM5.Side.BUY)buy else sell,root.windowId,balance)
  }
  private data class Nav(val pkg:String,val windowId:Int,val w:Int,val h:Int,val labels:List<Label>)
  private fun navSnapshot(allowLocked:Boolean=false):Nav?{
    if(!allowLocked && locked())return null
    val root=rootInActiveWindow ?: return null
    val pkg=root.packageName?.toString() ?: return null
    if(pkg !in setOf("com.pocketoption.broker","com.potradeweb"))return null
    val wm=getSystemService(WindowManager::class.java) ?: return null
    val m=android.util.DisplayMetrics()
    @Suppress("DEPRECATION")
    wm.defaultDisplay.getRealMetrics(m)
    val w=m.widthPixels;val h=m.heightPixels
    if(w<300 || h<650)return null
    val queue=java.util.ArrayDeque<AccessibilityNodeInfo>();queue.add(root)
    val labels=mutableListOf<Label>();var seen=0
    while(queue.isNotEmpty() && seen++<450){
      val n=queue.removeFirst()
      if(n.isVisibleToUser && n.packageName?.toString()==pkg){
        val box=Rect();n.getBoundsInScreen(box)
        if(!box.isEmpty && box.left>=0 && box.top>=0 && box.right<=w && box.bottom<=h)
          listOfNotNull(n.text?.toString(),n.contentDescription?.toString()).map{it.trim().replace(Regex("""\s+""")," ")}
            .filter{it.isNotBlank() && it.length<=120}.distinct().forEach{labels.add(Label(it,Rect(box)))}
      }
      if(n.childCount>60)return null
      for(i in 0 until n.childCount)n.getChild(i)?.let(queue::addLast)
    }
    if(queue.isNotEmpty())return null
    val ls=labels.distinctBy{it.text+"@"+it.rect.toShortString()}
    if(ls.any{Regex("""(?i)\bQT\s*Real\b""").containsMatchIn(it.text)})return null
    if(ls.none{it.rect.centerY()<h*.16 && Regex("""(?i)\bQT\s*Demo\b""").containsMatchIn(it.text)})return null
    val count=Regex("""(?i)^(?:open (?:positions|trades)|poziții deschise|pozitii deschise|tranzacții deschise|tranzactii deschise)\s*:\s*(\d{1,4})$""")
    val count2=Regex("""(?i)^(\d{1,4})\s+(?:open (?:positions|trades)|poziții deschise|pozitii deschise|tranzacții deschise|tranzactii deschise)$""")
    if(!allowLocked && ls.mapNotNull{(count.matchEntire(it.text) ?: count2.matchEntire(it.text))?.groupValues?.get(1)?.toIntOrNull()}.distinct().singleOrNull()!=0)return null
    return Nav(pkg,root.windowId,w,h,ls)
  }
  internal data class ChartRead(val pair:String?,val payout:Int?,val menu:Boolean,val count:Int?,val chart:Boolean)
  internal fun readChart():ChartRead?{
    val n=navSnapshot(true) ?: return null
    val menu=n.labels.any{it.text.equals("Valute",true)||it.text.equals("Currencies",true)}
    val pairs=n.labels.filter{it.rect.centerY() in (n.h*.12).toInt()..(n.h*.27).toInt() && it.rect.centerX()<n.w*.55}
      .mapNotNull{currency.find(it.text)?.value}.distinct()
    val pair=pairs.singleOrNull()
    val buttons=n.labels.filter{it.rect.centerY() in (n.h*.76).toInt()..(n.h*.86).toInt()}
    fun side(left:Boolean):Int?{
      val name=if(left)Regex("""(?i)^(Cumpărați|Cumparati|Buy)(?:\s+\d{1,3}\s*%)?$""")else Regex("""(?i)^(Vindeți|Vindeti|Sell)(?:\s+\d{1,3}\s*%)?$""")
      val hits=buttons.filter{(it.rect.centerX()<n.w*.5)==left && name.matches(it.text)}
      if(hits.isEmpty())return null
      return buttons.filter{(it.rect.centerX()<n.w*.5)==left && hits.any{hit->kotlin.math.abs(hit.rect.centerY()-it.rect.centerY())<n.h*.04}}
        .flatMap{Regex("""(?<!\d)(\d{1,3})\s*%""").findAll(it.text).mapNotNull{m->m.groupValues[1].toIntOrNull()}.toList()}.distinct().singleOrNull()
    }
    val buy=side(true);val sell=side(false)
    val payout=buy?.takeIf{it==sell && it in 0..100}
    val time=n.labels.any{it.rect.centerY() in (n.h*.68).toInt()..(n.h*.79).toInt() && it.rect.centerX()<n.w*.5 && it.text=="00:05:00"}
    return ChartRead(pair,payout,menu,position(n),!menu && pair!=null && payout!=null && time)
  }
  private val currency=Regex("""[A-Z]{3}/[A-Z]{3}(?: OTC)?""")
  private fun selector(n:Nav,pair:String):Rect?{
    if(n.labels.any{it.text.equals("Valute",true)||it.text.equals("Currencies",true)})return null
    val accountBottom=n.labels.filter{Regex("""(?i)\bQT\s*Demo\b""").containsMatchIn(it.text)}.maxOfOrNull{it.rect.bottom} ?: return null
    return n.labels.filter{it.text==pair && it.rect.centerX()<n.w*.50 && it.rect.top>accountBottom+n.h*.014 &&
      it.rect.centerY() in (n.h*.12).toInt()..(n.h*.27).toInt() && it.rect.width() in 20..(n.w*.49).toInt() &&
      it.rect.height() in 14..(n.h*.07).toInt()}.map{it.rect}.distinct().singleOrNull()
  }
  private fun rows(n:Nav):Map<String,Rect>{
    val header=n.labels.filter{it.text.equals("Valute",true)||it.text.equals("Currencies",true)}.map{it.rect}.distinct().singleOrNull() ?: return emptyMap()
    val payout=n.labels.filter{Regex("""(?i)^(Venit|Payout)\s*[⌄▾▼▲△▽]?$""").matches(it.text) &&
      it.rect.centerX()>header.centerX() && kotlin.math.abs(it.rect.centerY()-header.centerY())<n.h*.04}.map{it.rect}.distinct().singleOrNull() ?: return emptyMap()
    val bottom=n.labels.filter{it.rect.top>header.bottom && it.text.lowercase() in setOf("timp","time","sumă","suma","amount")}.minOfOrNull{it.rect.top} ?: (n.h*.74).toInt()
    return n.labels.filter{currency.matches(it.text) && it.rect.centerY() in header.bottom until bottom &&
      it.rect.centerX()<payout.centerX() && it.rect.width()>=20}.groupBy{it.text}.mapNotNull{(pair,labels)->
      val rect=labels.map{it.rect}.distinct().singleOrNull() ?: return@mapNotNull null
      val percentages=n.labels.filter{it.rect.centerY() in header.bottom until bottom &&
        kotlin.math.abs(it.rect.centerY()-rect.centerY())<=maxOf(it.rect.height(),rect.height())/2 &&
        it.rect.centerX()>rect.centerX() && it.rect.centerX()>=payout.left &&
        Regex("""\d{1,3}\s*%""").matches(it.text)}.map{it.text.replace(" ","")}.distinct()
      if(percentages.singleOrNull()=="92%")pair to rect else null
    }.toMap()
  }
  private fun navTap(target:Rect,overlay:Rect):Boolean{
    if(overlay.contains(target.centerX(),target.centerY()))return false
    val path=Path().apply{moveTo(target.exactCenterX(),target.exactCenterY())}
    return try{dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path,0,85)).build(),null,null)}catch(_:Throwable){false}
  }
  internal fun rotate(pair:String?,rotation:VisionRotation639,overlay:Rect,now:Long):String{
    if(!rotation.canAct(now))return "ROTAȚIE • AȘTEPT"
    val a=navSnapshot(true) ?: return "ROT BLOCATĂ: CONT QT DEMO"
    if(locked())return "ROT PAUZĂ: ORDIN ANTERIOR"
    if(position(a)!=0)return "ROT BLOCATĂ: ZERO ORDINE NECITIT"
    val menu=a.labels.any{it.text.equals("Valute",true)||it.text.equals("Currencies",true)}
    val options=if(menu)rows(a)else emptyMap()
    val next=if(menu)rotation.choose(options.keys.toList())else null
    val target=if(menu)options[next]else pair?.let{selector(a,it)}
    if(target==null)return if(menu)"LISTĂ 92% • FĂRĂ PERECHE NOUĂ" else "SELECTOR NECONFIRMAT"
    val b=navSnapshot() ?: return "ROTAȚIE BLOCATĂ"
    val second=if(menu)rows(b)[next]else pair?.let{selector(b,it)}
    if(a.pkg!=b.pkg || a.windowId!=b.windowId || second!=target)return "SELECTOR SCHIMBAT"
    rotation.action(now)
    if(!navTap(target,overlay))return "ROTAȚIE NECONFIRMATĂ"
    if(next!=null)rotation.selected(next,now)
    return if(next!=null)"CONFIRM "+next else "LISTĂ VALUTE"
  }
  private fun headerBalance(ls:List<Label>,w:Int,h:Int):Long?{
    val account=ls.filter{it.rect.centerY()<h*.16 && Regex("""(?i)\bQT\s*Demo\b""").containsMatchIn(it.text)}
    if(account.isEmpty())return null
    val cash=Regex("""^[$]\s*(\d{1,3}(?:,\d{3})+|\d+)\.(\d{2})$""")
    return ls.filter{it.rect.centerY()<h*.16 && it.rect.centerX()>w*.35 &&
      account.any{a->kotlin.math.abs(a.rect.centerY()-it.rect.centerY())<h*.065}}
      .mapNotNull{cash.matchEntire(it.text)?.let{m->
        (m.groupValues[1].replace(",","")+m.groupValues[2]).toLongOrNull()}}.distinct().singleOrNull()
  }
  private val store get()=getSharedPreferences("vision_demo_pilot",MODE_PRIVATE)
  private var cycle:VisionCycle640?=null
  internal fun locked()=store.getBoolean("attempted",false)
  private fun position(n:Nav):Int?{
    val p=Regex("""(?i)^(?:open (?:positions|trades)|poziții deschise|pozitii deschise|tranzacții deschise|tranzactii deschise)\s*:\s*(\d{1,4})$""")
    val q=Regex("""(?i)^(\d{1,4})\s+(?:open (?:positions|trades)|poziții deschise|pozitii deschise|tranzacții deschise|tranzactii deschise)$""")
    return n.labels.mapNotNull{(p.matchEntire(it.text) ?: q.matchEntire(it.text))?.groupValues?.get(1)?.toIntOrNull()}.distinct().singleOrNull()
  }
  internal fun monitor(now:Long):String{
    if(!locked())return "AUTO DEMO • AȘTEPT SEMNAL"
    val c=cycle ?: return "ORDIN NECONFIRMAT • SESIUNE ÎNTRERUPTĂ"
    val n=navSnapshot(true) ?: return "PAUZĂ • CONT NECONFIRMAT"
    if(n.pkg!=store.getString("pkg",null))return "PAUZĂ • BROKER SCHIMBAT"
    val pair=n.labels.filter{it.rect.centerY()<n.h*.23 && currency.matches(it.text)}.map{it.text}.distinct().singleOrNull()
      ?: return "PAUZĂ • PERECHE NECITITĂ"
    val bal=headerBalance(n.labels,n.w,n.h) ?: return "PAUZĂ • SOLD NECITIT"
    val count=position(n) ?: return "PAUZĂ • NUMĂR ORDINE NECITIT"
    return when(c.sample(VisionCycle640.Sample(pair,now,count,bal))){
      VisionCycle640.State.WAIT_OPEN -> "AȘTEPT CONFIRMARE ORDIN"
      VisionCycle640.State.ACTIVE -> "TRADE ACTIV • ROTAȚIE PAUZĂ"
      VisionCycle640.State.WAIT_CLOSE -> "VERIFIC ÎNCHIDEREA"
      VisionCycle640.State.UNKNOWN -> "ORDIN NECONFIRMAT • FĂRĂ REARMARE"
      VisionCycle640.State.CLOSED -> {
        if(store.edit().putBoolean("attempted",false).commit()){cycle=null;"ÎNCHIS CONFIRMAT • AUTO REARMAT"}
        else "BLOCAT • MEMORIE"
      }
    }
  }
  internal fun submit(signal:VisionDemoExecutionM5.Signal,overlay:Rect):String{
    val store=getSharedPreferences("vision_demo_pilot",MODE_PRIVATE)
    if(store.getBoolean("attempted",false))return "BLOCAT: ORDIN ANTERIOR NECONFIRMAT"
    if(SystemClock.elapsedRealtime()-signal.captured !in 0L..2000L)return "BLOCAT: SEMNAL VECHI"
    val a=verify(signal.pair,signal.side) ?: return "BLOCAT: DEMO / MIZĂ / TIMP / ZERO ORDINE NECONFIRMAT"
    val b=verify(signal.pair,signal.side) ?: return "BLOCAT: GRAFIC SCHIMBAT"
    if(a!=b || overlay.contains(b.target.centerX(),b.target.centerY()))return "BLOCAT: ȚINTĂ NECONFIRMATĂ"
    if(SystemClock.elapsedRealtime()-signal.captured !in 0L..2000L)return "BLOCAT: SEMNAL EXPIRAT"
    if(!store.edit().putBoolean("attempted",true).putString("pair",signal.pair).putString("side",signal.side.name).putString("pkg",b.pkg).commit())return "BLOCAT: MEMORIE"
    cycle=VisionCycle640(signal.pair,b.balance,SystemClock.elapsedRealtime())
    val root=rootInActiveWindow ?: return "GEST NECONFIRMAT • OPRIT"
    if(root.packageName?.toString()!=b.pkg || root.windowId!=b.windowId || verify(signal.pair,signal.side)!=b)return "GEST NECONFIRMAT • OPRIT"
    val path=Path().apply{moveTo(b.target.exactCenterX(),b.target.exactCenterY())}
    return try{
      if(dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path,0,85)).build(),null,null))
        "GEST QT DEMO "+signal.side.name+" TRANSMIS • VERIFICĂ ORDINUL"
      else "GEST RESPINS • OPRIT"
    }catch(_:Throwable){"GEST NECONFIRMAT • OPRIT"}
  }
}
