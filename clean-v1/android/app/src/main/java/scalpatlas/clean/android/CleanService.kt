package scalpatlas.clean.android

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.Bitmap
import android.view.Display as AndroidDisplay
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import scalpatlas.clean.*

/** Independent Android transport; explicitly armed QT Demo only. */
class CleanService:AccessibilityService(){
    companion object {
        @Volatile private var connected:CleanService?=null
        @Volatile var overlayState="Serviciu Android neconectat"
            private set
        fun requestOverlay():Boolean {
            val svc=connected?:return false
            return svc.ui.post{ if(!svc.closed)svc.ensurePanel() }
        }
    }
    private var panelRequestedAt=0L
    private val ui=Handler(Looper.getMainLooper())
    private lateinit var thread:HandlerThread
    private lateinit var worker:Handler
    private lateinit var wm:WindowManager
    private var panel:LinearLayout?=null
    private var clock:TextView?=null
    private var status:TextView?=null
    private var autoButton:Button?=null
    private var motor=Engine()
    private var orderDispatchAttempted=false
    @Volatile private var enabled=false
    @Volatile private var autoOrders=false
    private val journal by lazy { getSharedPreferences("clean_order_guard",MODE_PRIVATE) }
    @Volatile private var closed=false
    @Volatile private var realStop=false
    @Volatile private var realEventPending=false
    @Volatile private var demoReads=0
    private var lastDemoRead=0L
    private var startButton:Button?=null
    @Volatile private var diagnostic="Nicio citire validă"
    private data class Display(val output:Output,val detail:String,val at:Long)
    @Volatile private var latest=Display(Output(null,"CITIRE"),"",0L)
    private data class Optical(val pair:String,val at:Long,val candleId:String?,val stake:Long?,val colours:CandleReader.Reading?)
    @Volatile private var optical:Optical?=null
    private var screenshotPending=false
    private var lastScreenshot=0L
    private val allowed=setOf("com.pocketoption.broker","com.potradeweb")
    private val real=Regex("""(?i)\bQT\s*Real\b""")
    private val account=Regex("""(?i)\bQT\s*(?:Demo|Real)\b""")
    private val pairs=Regex("""(?i)\b[A-Z]{3}\s*/\s*[A-Z]{3}(?:\s*\(?\s*OTC\s*\)?)?""")
    private data class Read(val root:AccessibilityNodeInfo,val view:BrokerView,val nodes:Map<Int,AccessibilityNodeInfo>,val w:Int,val h:Int,val labels:List<Label>)
    override fun onServiceConnected(){
        super.onServiceConnected()
        wm=getSystemService(WINDOW_SERVICE) as WindowManager
        realStop=journal.getBoolean("real_stop",false)
        if(journal.getBoolean("locked",false))motor.restoreOrderLock(SystemClock.elapsedRealtime(),journal.getBoolean("seen",false))
        closed=false;enabled=false;autoOrders=false
        ui.removeCallbacksAndMessages(null)
        if(::worker.isInitialized)worker.removeCallbacksAndMessages(null)
        if(!::thread.isInitialized||!thread.isAlive){
            thread=HandlerThread("CleanBrokerReader");thread.start()
        }
        worker=Handler(thread.looper)
        connected=this
        overlayState="Serviciu conectat · pregătesc macheta"
        worker.post(scan)
        ui.postDelayed(paint,500L)
    }
    private fun ensurePanel(){
        if(closed)return
        if(panel?.isAttachedToWindow==true){overlayState="Machetă atașată";return}
        val now=SystemClock.elapsedRealtime()
        if(panel!=null && now-panelRequestedAt<2500L)return
        if(panel==null && panelRequestedAt!=0L && now-panelRequestedAt<1000L)return
        panelRequestedAt=now
        enabled=false;autoOrders=false
        panel?.let{try{wm.removeView(it)}catch(_:Exception){}}
        panel=null
        try{createPanel()}catch(e:Exception){
            overlayState="Eroare suprapunere: "+e.javaClass.simpleName
            android.util.Log.e("ScalpAtlasClean","Accessibility overlay creation failed",e)
            clock=null;status=null;startButton=null;autoButton=null
        }
    }
    private fun createPanel(){
        val root=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL;setPadding(4,2,4,2);setBackgroundColor(Color.rgb(42,57,79))
        }
        fun label(s:String,size:Float)=TextView(this).apply{text=s;textSize=size;setTextColor(Color.WHITE);gravity=Gravity.CENTER}
        root.addView(label("◉  SCALP ATLAS CLEAN",9f).apply{
            setTextColor(Color.rgb(108,192,255))
            setOnLongClickListener{
                val clipboard=getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Clean V1 diagnostic",diagnostic))
                android.widget.Toast.makeText(this@CleanService,"Diagnostic copiat",android.widget.Toast.LENGTH_SHORT).show()
                true
            }
        })
        clock=label("--:--",16f).also{root.addView(it)}
        status=label("CITIRE",9f).also{it.maxLines=2;it.ellipsize=android.text.TextUtils.TruncateAt.END;root.addView(it)}
        val controls=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        fun compactButton()=Button(this).apply{textSize=10f;minHeight=0;minimumHeight=0;minWidth=0;minimumWidth=0;setPadding(0,0,0,0);layoutParams=LinearLayout.LayoutParams(0,(resources.displayMetrics.density*30).toInt(),1f)}
        controls.addView(compactButton().apply{
            text="START"
            startButton=this
            setOnClickListener{
                if(enabled){enabled=false;autoOrders=false;autoButton?.text="AUTO OFF";text="START"}
                else{
                    worker.post{
                        val fresh=read()?.view?.frame
                        if(fresh?.account!=Account.DEMO||fresh.screen!=Screen.CHART||demoReads<2||
                            SystemClock.elapsedRealtime()-lastDemoRead>2000L||realEventPending||closed)return@post
                        if(realStop){
                            if(!journal.edit().putBoolean("real_stop",false).commit())return@post
                            realStop=false
                        }
                        if(!motor.orderLocked()&&!journal.getBoolean("locked",false))motor=Engine()
                        // Do not discard restored or uncertain orders.
                        enabled=true;autoOrders=false;ui.post{autoButton?.text="AUTO OFF";text="STOP"}
                    }
                }
            }
        })
        controls.addView(compactButton().apply{
            text="AUTO OFF"
            autoButton=this
            setOnClickListener{
                if(!enabled||realStop||closed){autoOrders=false;text="AUTO OFF"}
                else{autoOrders=!autoOrders;text=if(autoOrders)"AUTO ON" else "AUTO OFF"}
            }
        })
        controls.addView(compactButton().apply{text="×";setOnClickListener{enabled=false;autoOrders=false;disableSelf()}})
        root.addView(controls)
        val width=(resources.displayMetrics.density*160).toInt()
        val params=WindowManager.LayoutParams(width,-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT)
        params.gravity=Gravity.BOTTOM or Gravity.END
        val nav=resources.getIdentifier("navigation_bar_height","dimen","android")
        params.y=if(nav>0)resources.getDimensionPixelSize(nav)else (resources.displayMetrics.density*40).toInt()
        root.addOnAttachStateChangeListener(object:android.view.View.OnAttachStateChangeListener{
            override fun onViewAttachedToWindow(v:android.view.View){overlayState="Machetă atașată"}
            override fun onViewDetachedFromWindow(v:android.view.View){overlayState="Machetă detașată"}
        })
        wm.addView(root,params);panel=root
    }
    private val paint=object:Runnable{
        override fun run(){
            if(closed)return
            ensurePanel()
            val d=latest
            val seconds=d.output.seconds?.let{(it-((SystemClock.elapsedRealtime()-d.at).coerceAtLeast(0)/1000).toInt()).coerceAtLeast(0)}
            clock?.text=if(realStop)"OPRIT" else seconds?.let{String.format(java.util.Locale.ROOT,"%02d:%02d",it/60,it%60)}?:"--:--"
            status?.text=(if(realStop)if(demoReads>=2)"DEMO CONFIRMAT · START" else "REAL · OPRIT" else d.output.status)+"\n"+d.detail
            if(!enabled){startButton?.text="START";autoButton?.text="AUTO OFF"}
            ui.postDelayed(this,250L)
        }
    }
    // Screenshots are processed locally; no captured image is saved or sent.
    private fun sampleCandles(frame:Frame){
        val now=SystemClock.elapsedRealtime()
        val pair=frame.pair?:return
        if(closed||realStop||frame.account!=Account.DEMO||frame.screen!=Screen.CHART||frame.payout!=92||
            screenshotPending||now-lastScreenshot<1500L)return
        screenshotPending=true;lastScreenshot=now
        try{
            takeScreenshot(AndroidDisplay.DEFAULT_DISPLAY,{task->worker.post(task)},object:TakeScreenshotCallback{
                override fun onSuccess(result:ScreenshotResult){
                    val buffer=result.hardwareBuffer
                    var copy:Bitmap?=null
                    try{
                        if(closed||realStop)return
                        val wrapped=Bitmap.wrapHardwareBuffer(buffer,result.colorSpace)?:return
                        try{copy=wrapped.copy(Bitmap.Config.ARGB_8888,false)}finally{wrapped.recycle()}
                        val bmp=copy?:return
                        val fresh=read()?.view?.frame?:return
                        val age=SystemClock.uptimeMillis()-result.timestamp
                        if(age !in 0L..2000L)return
                        val captured=SystemClock.elapsedRealtime()-age
                        if(fresh.account!=Account.DEMO||fresh.screen!=Screen.CHART||fresh.pair!=pair||
                            fresh.payout!=92||fresh.candleId!=frame.candleId||fresh.stakeCents!=frame.stakeCents)return
                        val pixels=IntArray(bmp.width*bmp.height)
                        bmp.getPixels(pixels,0,bmp.width,0,0,bmp.width,bmp.height)
                        val colours=CandleReader.read(bmp.width,bmp.height){x,y->pixels[y*bmp.width+x]}
                        optical=Optical(pair,captured,fresh.candleId,fresh.stakeCents,colours)
                    }catch(_:Exception){optical=null}
                    finally{copy?.recycle();buffer.close();screenshotPending=false}
                }
                override fun onFailure(errorCode:Int){optical=null;screenshotPending=false}
            })
        }catch(_:Exception){optical=null;screenshotPending=false}
    }
    private fun read():Read?{
        val at=SystemClock.elapsedRealtime()
        val root=rootInActiveWindow ?: return null
        val pkg=root.packageName?.toString() ?: return null
        if(pkg !in allowed)return null
        val m=android.util.DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(m)
        val w=m.widthPixels;val h=m.heightPixels
        if(w<300||h<600)return null
        val labels=mutableListOf<Label>();val nodes=mutableMapOf<Int,AccessibilityNodeInfo>()
        val q=ArrayDeque<AccessibilityNodeInfo>();q.add(root)
        var id=0
        while(q.isNotEmpty()&&id<450){
            val n=q.removeFirst();id++
            if(n.packageName?.toString()==pkg && n.isVisibleToUser){
                val b=Rect();n.getBoundsInScreen(b)
                if(!b.isEmpty){
                    val baseValues=listOfNotNull(n.text,n.contentDescription).map{it.toString().trim()}.filter{it.isNotEmpty()}.distinct()
                    val state=if(android.os.Build.VERSION.SDK_INT>=30)n.stateDescription?.toString()?.trim() else null
                    val positionState=state?.let{value->baseValues.mapNotNull{BrokerReader.explicitPositionState(it,value)}}.orEmpty()
                    val values=(baseValues+positionState).distinct()
                    if(values.isNotEmpty()){
                        nodes[id]=n
                        values.forEach{labels.add(Label(id,it,b.left.toFloat()/w,b.top.toFloat()/h,b.right.toFloat()/w,b.bottom.toFloat()/h))}
                    }
                }
            }
            if(n.childCount>40)return null
            for(i in 0 until n.childCount)n.getChild(i)?.let(q::addLast)
        }
        if(q.isNotEmpty()||rootInActiveWindow!=root)return null
        val view=BrokerReader.read(pkg,at,labels)
        val scroll=if(view.frame.screen==Screen.CURRENCIES)scrollNode(root,view,nodes,w,h)else null
        val actions=scroll?.actionList?.map{it.id}.orEmpty()
        return Read(root,view.copy(frame=view.frame.copy(
            listCanScrollForward=AccessibilityNodeInfo.ACTION_SCROLL_FORWARD in actions,
            listCanScrollBackward=AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD in actions)),nodes,w,h,labels)
    }
    // Only the common, bounded scrollable ancestor of the verified currency rows.
    private fun scrollNode(root:AccessibilityNodeInfo,view:BrokerView,nodes:Map<Int,AccessibilityNodeInfo>,w:Int,h:Int):AccessibilityNodeInfo?{
        val rows=view.rowIds.values.flatten().mapNotNull{nodes[it]}.distinct()
        if(rows.size<2)return null
        return generateSequence(rows.first()){it.parent}.take(7).firstOrNull{candidate->
            val b=Rect();candidate.getBoundsInScreen(b)
            candidate.isVisibleToUser&&candidate.isEnabled&&candidate.isScrollable&&
                candidate.packageName==root.packageName&&candidate.windowId==root.windowId&&
                b.left>=0&&b.right<=w&&b.top>=h*.25f&&b.bottom<=h*.85f&&
                rows.all{row->generateSequence(row){it.parent}.take(7).any{it==candidate}}
        }
    }
    // Opt-in, local-only diagnostic: no balance, stake, account identifiers,
    // arbitrary labels or screenshot are exported.
    private fun report(r:Read):String{
        val f=r.view.frame
        val evidence=r.labels.mapNotNull{label->
            val kind=BrokerReader.positionEvidence(label.text)?:return@mapNotNull null
            val node=r.nodes[label.id]?:return@mapNotNull null
            fun pos(n:Float)=(100*n).toInt()
            "$kind [${pos(label.left)},${pos(label.top)},${pos(label.right)},${pos(label.bottom)}] click=${node.isClickable}"
        }.distinct().take(20)
        val nativeSelectors=r.view.selectorIds.count{id->
            generateSequence(r.nodes[id]){it.parent}.take(5).any{it.isClickable&&it.actionList.any{a->a.id==AccessibilityNodeInfo.ACTION_CLICK}}
        }
        return (listOf("CLEAN V1 DIAGNOSTIC","account=${f.account} screen=${f.screen} positions=${f.position}",
            "payout=${f.payout?:-1} M5=${f.fiveMinute}","selectorLabels=${r.view.selectorIds.size} clickablePaths=$nativeSelectors",
            "buyLabels=${r.view.buyIds.size} sellLabels=${r.view.sellIds.size}","positionEvidence=${evidence.size}")+evidence).joinToString("\n")
    }
    private fun withOptical(f:Frame,now:Long):Frame{
        val o=optical?.takeIf{it.pair==f.pair&&it.candleId!=null&&it.candleId==f.candleId&&
            it.stake==f.stakeCents&&now-it.at in 0L..2000L}?:return f
        val c=o.colours?:return f
        return f.copy(previous=c.previous,current=c.current,opticalAt=o.at)
    }
    private fun stopReal(){
        realStop=true;enabled=false;autoOrders=false;optical=null
        journal.edit().putBoolean("real_stop",true).commit()
    }
    private fun persistLock():Boolean{
        val locked=motor.orderLocked()
        val seen=locked&&motor.orderWasSeen()
        if(journal.getBoolean("locked",false)==locked&&journal.getBoolean("seen",false)==seen)return true
        return journal.edit().putBoolean("locked",locked).putBoolean("seen",seen).commit()
    }
    // Only dispatch a native control on a newly read, verified Demo screen.
    // Never infer a click target from fixed screen coordinates.
    private fun dispatch(action:Action,original:Frame):Boolean{
        if(closed||realStop||realEventPending||!enabled)return false
        val r=read() ?: return false
        val f=r.view.frame
        if(f.account==Account.REAL){stopReal();return false}
        if(f.account!=Account.DEMO||f.position!=Position.FREE||SystemClock.elapsedRealtime()-f.at !in 0L..2000L)return false
        if(action is Action.Order)return dispatchOrder(action,original,r)
        if(action is Action.ScrollCurrencies){
            if(f.screen!=Screen.CURRENCIES||f.quotes!=original.quotes)return false
            val target=scrollNode(r.root,r.view,r.nodes,r.w,r.h)?:return false
            val id=if(action.forward)AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            val before=Rect();target.getBoundsInScreen(before)
            if(!target.refresh()||!target.isEnabled||!target.isVisibleToUser||!target.isScrollable||target.actionList.none{it.id==id})return false
            val after=Rect();target.getBoundsInScreen(after)
            if(before!=after||rootInActiveWindow!=r.root||realStop||realEventPending||!enabled||closed||SystemClock.elapsedRealtime()-f.at !in 0L..2000L)return false
            return target.performAction(id)
        }
        val ids=when(action){
            Action.OpenCurrencies->{
                if(f.screen!=Screen.CHART||f.pair!=original.pair||f.payout!=original.payout)return false
                r.view.selectorIds
            }
            is Action.Select->{
                if(f.screen!=Screen.CURRENCIES||f.quotes.filter{it.pair==action.pair}.let{it.isEmpty()||it.any{q->q.payout!=92}})return false
                r.view.rowIds[action.pair].orEmpty()
            }
            is Action.Order,is Action.ScrollCurrencies->return false
        }
        val wanted=when(action){Action.OpenCurrencies->original.pair;is Action.Select->action.pair;else->null}?:return false
        fun isolated(n:AccessibilityNodeInfo):Boolean{
            val q=ArrayDeque<AccessibilityNodeInfo>();q.add(n);var count=0
            val names=mutableSetOf<String>()
            while(q.isNotEmpty()){
                if(++count>45)return false
                val v=q.removeFirst()
                for(text in listOfNotNull(v.text,v.contentDescription)){
                    val s=text.toString()
                    if(account.containsMatchIn(s)||Regex("""(?i)\b(?:BUY|SELL|CUMPĂRAȚI|VINDEȚI)\b""").containsMatchIn(s))return false
                    BrokerReader.pairNames(s).forEach{names.add(it)}
                }
                if(v.childCount>40)return false
                for(i in 0 until v.childCount)v.getChild(i)?.let(q::addLast)
            }
            return names==setOf(wanted)
        }
        val candidates=ids.flatMap{id->
            generateSequence(r.nodes[id]){it.parent}.take(5).filter{n->
                val b=Rect();n.getBoundsInScreen(b)
                val region=when(action){
                    Action.OpenCurrencies->b.left>=0&&b.right<=r.w*.52f&&b.top>=r.h*.115f&&b.bottom<=r.h*.25f
                    is Action.Select->b.left>=0&&b.right<=r.w&&b.top>=r.h*.25f&&b.bottom<=r.h*.75f
                    else->false
                }
                n.isVisibleToUser&&n.isEnabled&&n.isClickable&&n.packageName==r.root.packageName&&n.windowId==r.root.windowId&&
                n.actionList.any{it.id==AccessibilityNodeInfo.ACTION_CLICK}&&region&&b.height()<=r.h*.075f&&isolated(n)
            }.toList()
        }.distinct()
        val target=candidates.maxByOrNull{n->val b=Rect();n.getBoundsInScreen(b);b.width().toLong()*b.height()}?:return false
        val before=Rect();target.getBoundsInScreen(before)
        if(!target.refresh()||!target.isEnabled||!target.isVisibleToUser||!isolated(target))return false
        val after=Rect();target.getBoundsInScreen(after)
        if(before!=after||rootInActiveWindow!=r.root||realStop||realEventPending||!enabled||SystemClock.elapsedRealtime()-f.at !in 0L..2000L)return false
        return target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }
    private fun dispatchOrder(action:Action.Order,original:Frame,r:Read):Boolean{
        orderDispatchAttempted=false
        if(!autoOrders||!journal.getBoolean("locked",false))return false
        val f=withOptical(r.view.frame,SystemClock.elapsedRealtime())
        val wantedColour=if(action.side==Side.BUY)Colour.GREEN else Colour.RED
        if(f.account!=Account.DEMO||f.position!=Position.FREE||f.screen!=Screen.CHART||
            f.pair!=action.pair||f.candleId!=action.candleId||f.payout!=92||!f.fiveMinute||
            f.stakeCents==null||f.stakeCents!=original.stakeCents||
            f.previous!=wantedColour||f.current!=wantedColour||f.opticalAt!=original.opticalAt)return false
        val ids=if(action.side==Side.BUY)r.view.buyIds else r.view.sellIds
        fun isolated(n:AccessibilityNodeInfo):Boolean{
            val q=ArrayDeque<AccessibilityNodeInfo>();q.add(n);var count=0
            val sides=mutableSetOf<Side>()
            while(q.isNotEmpty()){
                val v=q.removeFirst();if(++count>32||v.childCount>32)return false
                for(value in listOfNotNull(v.text,v.contentDescription)){
                    val text=value.toString().trim()
                    if(account.containsMatchIn(text)||BrokerReader.pairNames(text).isNotEmpty())return false
                    val side=BrokerReader.side(text)
                    if(side!=null)sides.add(side)
                    else if(text!="92%"&&text.isNotEmpty())return false
                }
                for(i in 0 until v.childCount)v.getChild(i)?.let(q::addLast)
            }
            return sides==setOf(action.side)
        }
        val candidates=ids.flatMap{id->generateSequence(r.nodes[id]){it.parent}.take(5).filter{n->
            val b=Rect();n.getBoundsInScreen(b)
            val horizontal=if(action.side==Side.BUY)b.left>=r.w*.02f&&b.right<=r.w*.50f
                else b.left>=r.w*.50f&&b.right<=r.w*.98f
            horizontal&&b.top>=r.h*.755f&&b.bottom<=r.h*.85f&&b.height()<=r.h*.08f&&
                n.isVisibleToUser&&n.isEnabled&&n.isClickable&&n.packageName==r.root.packageName&&
                n.windowId==r.root.windowId&&n.actionList.any{it.id==AccessibilityNodeInfo.ACTION_CLICK}&&isolated(n)
        }.toList()}.distinct()
        val target=candidates.maxByOrNull{n->val b=Rect();n.getBoundsInScreen(b);b.width().toLong()*b.height()}?:return false
        val before=Rect();target.getBoundsInScreen(before)
        if(!target.refresh()||!target.isVisibleToUser||!target.isEnabled||!isolated(target))return false
        val after=Rect();target.getBoundsInScreen(after)
        val latestFrame=read()?.view?.frame?:return false
        val now=SystemClock.elapsedRealtime()
        if(latestFrame.account==Account.REAL){stopReal();return false}
        if(before!=after||rootInActiveWindow!=r.root||closed||realStop||realEventPending||!enabled||!autoOrders||
            latestFrame.account!=Account.DEMO||latestFrame.position!=Position.FREE||latestFrame.screen!=Screen.CHART||
            latestFrame.pair!=f.pair||latestFrame.payout!=92||latestFrame.stakeCents!=f.stakeCents||
            !latestFrame.fiveMinute||latestFrame.candleId!=f.candleId||
            now-latestFrame.at !in 0L..2000L||now-(f.opticalAt?:return false) !in 0L..2000L)return false
        orderDispatchAttempted=true
        return target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }
    private val scan=object:Runnable{
        override fun run(){
            if(closed)return
            try{
                val r=read()
                if(r!=null){
                    val f=r.view.frame
                    diagnostic=report(r)
                    val now=SystemClock.elapsedRealtime()
                    if(f.account==Account.REAL){demoReads=0;stopReal()}
                    else if(f.account==Account.DEMO&&f.screen==Screen.CHART&&now-f.at in 0L..2000L){
                        if(now-lastDemoRead>2000L)demoReads=0
                        if(demoReads==0||now-lastDemoRead>=250L){demoReads=(demoReads+1).coerceAtMost(2);lastDemoRead=now}
                        if(demoReads>=2)realEventPending=false
                    }else{demoReads=0;lastDemoRead=0L}
                    val enriched=withOptical(f,now)
                    val out=if((enabled||motor.orderLocked())&&!realStop&&!realEventPending)motor.observe(enriched,now,enabled&&autoOrders)
                        else Output(null,"CITIRE · ROTAȚIE OPRITĂ")
                    val a=out.action
                    val stored=persistLock()
                    orderDispatchAttempted=false
                    val accepted=a==null||(stored&&dispatch(a,enriched))
                    if(!accepted&&a!=null){
                        if(a is Action.Order&&!orderDispatchAttempted){
                            motor.rejectedBeforeOrderDispatch(a)
                            persistLock()
                        }else motor.rejected(a)
                    }
                    if(f.account!=Account.DEMO||f.screen!=Screen.CHART)optical=null
                    if(a==null&&f.account==Account.DEMO&&f.screen==Screen.CHART)sampleCandles(f)
                    val observed=optical?.takeIf{it.pair==f.pair&&now-it.at in 0L..3000L}?.colours
                    val colours=observed?.let{reading->
                        fun name(c:Colour)=when(c){Colour.GREEN->"VERDE";Colour.RED->"ROȘU";else->"?"}
                        name(reading.previous)+" + "+name(reading.current)
                    }?:"NECONFIRMATE"
                    latest=Display(if(accepted)out else Output(out.seconds,if(a is Action.Order&&orderDispatchAttempted)"ORDIN INCERT · BLOCAT" else "ACȚIUNE RESPINSĂ"),r.view.detail+" · CULORI: "+colours,now)
                }else {demoReads=0;lastDemoRead=0L;diagnostic="BROKER NECONFIRMAT";latest=Display(Output(null,"BROKER NECONFIRMAT"),"",SystemClock.elapsedRealtime())}
            }catch(e:Exception){latest=Display(Output(null,"CITIRE EȘUATĂ"),e.javaClass.simpleName,SystemClock.elapsedRealtime())}
            if(!closed)worker.postDelayed(this,350L)
        }
    }
    override fun onAccessibilityEvent(event:AccessibilityEvent?){
        if(event?.packageName?.toString() in allowed &&
            (event?.text.orEmpty()+listOfNotNull(event?.contentDescription)).any{real.containsMatchIn(it.toString())}){
            // Event text can refer to an unselected account option.
            // Stop all actions immediately; only a verified header is persistent.
            realEventPending=true;enabled=false;autoOrders=false
            if(::worker.isInitialized)worker.post{demoReads=0;lastDemoRead=0L;optical=null}
        }
    }
    override fun onInterrupt(){enabled=false;autoOrders=false}
    override fun onDestroy(){
        closed=true;enabled=false;ui.removeCallbacksAndMessages(null)
        if(connected===this){connected=null;overlayState="Serviciu Android oprit"}
        if(::worker.isInitialized){worker.removeCallbacksAndMessages(null);thread.quitSafely()}
        panel?.let{try{wm.removeView(it)}catch(_:Exception){}}
        panel=null;clock=null;status=null;startButton=null;autoButton=null
        super.onDestroy()
    }
}
