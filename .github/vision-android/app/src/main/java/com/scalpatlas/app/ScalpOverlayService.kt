package com.scalpatlas.livealerts

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.view.*
import android.widget.LinearLayout
import android.widget.TextView
import android.app.Notification

/** 60-second rotation and opt-in guarded QT Demo entry; no stake edits. */
class ScalpOverlayService : Service() {
  companion object {
    const val ACTION_START = "com.scalpatlas.app.START_OVERLAY"
    const val ACTION_STOP = "com.scalpatlas.app.STOP_OVERLAY"
    const val EXTRA_RESULT_CODE = "resultCode"
    const val EXTRA_RESULT_DATA = "resultData"
    private const val CHANNEL = "scalp_atlas_overlay"
    private const val NOTIFICATION = 4816
    private const val DWELL_MS = 60_000L
    private const val SELECT_CONFIRM_MS = 2_000L
  }

  private val handler = Handler(Looper.getMainLooper())
  private lateinit var wm: WindowManager
  private var projection: MediaProjection? = null
  private var panel: LinearLayout? = null
  private var status: TextView? = null
  private var pairLabel:TextView?=null
  private var clockLabel:TextView?=null
  private var autoLabel:TextView?=null
  private var progress:android.widget.ProgressBar?=null
  private var selectorGuardUntil=0L
  private var liveStatus: TextView? = null
  private var liveReader: LivePageObserver637? = null
  private var liveEye: LiveWatchEye637? = null
  private var eyeDetail: TextView? = null
  private var eyeHealth = 1
  private var eyeFrameAt = 0L
  private var eyeStartedAt = 0L
  private var eyeMessage = "Aștept prima citire LIVE"
  private var eyeFailed = false
  private val eyeWatchdog = object: Runnable {
    override fun run() {
      if(stopped || panel==null)return
      refreshEye(); refreshPanel()
      handler.postDelayed(this,250L)
    }
  }
  private fun refreshEye() {
    val now=SystemClock.elapsedRealtime()
    val age=if(eyeFrameAt>0L) (now-eyeFrameAt).coerceAtLeast(0L) else -1L
    val stale=if(eyeFrameAt>0L) age>5_000L else now-eyeStartedAt>5_000L
    val state=if(eyeFailed || stale) 0 else eyeHealth
    liveEye?.setReadingState(state)
    if(eyeDetail?.visibility==View.VISIBLE){
      val name=when(state){2->"LIVE ACTIV";1->"VERIFICARE";else->"LIVE INDISPONIBIL"}
      val detail=if(eyeFailed)"Cititorul nu a pornit" else if(stale)"Nu există citiri recente" else eyeMessage
      eyeDetail?.text=name+" • "+(if(age>=0L) "ultima citire "+age/1000+" s" else "fără cadru")+"\n"+detail
    }
  }
  private val tradePause=TradePause637()
  private var autoEnabled=false
  private val attemptStore get()=getSharedPreferences("sa647_demo_order",MODE_PRIVATE)
  private var cycle:com.scalpatlas.app.VisionCycle640?=null
  private var attemptAt=0L
  private var orderPair=""
  private var orderPkg=""
  private var quietKey=""
  private var quietAt=0L
  private var recoveryKey=""
  private var recoveryFirst=0L
  private var recoveryLast=0L
  private val consumed=mutableSetOf<String>()
  private fun pending()=attemptStore.getBoolean("attempted",false)
  private fun clearAttempt():Boolean {
    if(!attemptStore.edit().putBoolean("attempted",false).remove("attemptAt651").remove("boot651").remove("legacy654").commit())return false
    cycle=null;orderPair="";orderPkg="";quietAt=0L;recoveryFirst=0L;recoveryLast=0L
    return true
  }
  private fun shock(f:LivePageObserver637.ShockFrame647):String?{
    if(stopped || Looper.myLooper()!=handler.looper)return null
    val now=SystemClock.elapsedRealtime()
    // No full native-tree scans for ordinary frames without an entry or pending order.
    if(now-f.at !in 0L..2_500L){quietAt=0L;recoveryFirst=0L;recoveryLast=0L;return "CADRU EXPIRAT"}
    if((pending() || f.signal!=null) && !TouchTestService.demoFxAccountInForeground()){
      quietAt=0L;recoveryFirst=0L;recoveryLast=0L;return "AȘTEPT QT DEMO"
    }
    if(pending()){
      val c=cycle
      if(c!=null && f.pair==orderPair && f.pkg==orderPkg && f.count!=null && f.balance!=null){
        if(c.sample(com.scalpatlas.app.VisionCycle640.Sample(f.pair,f.at,f.count,f.balance))==com.scalpatlas.app.VisionCycle640.State.CLOSED){
          if(clearAttempt()){tradePause.settle();return "ÎNCHIS • REIAU ROTAȚIA"}
        }
      }
      // An uncertain attempt cannot authorize another trade. Rotation resumes
      // only after the independent five-minute position protection releases.
      if(c==null || c.tick(now)==com.scalpatlas.app.VisionCycle640.State.UNKNOWN){
        autoEnabled=false
        val key=f.pkg+"|"+f.pair+"|"+f.balance
        if(f.count==0 && f.clear && f.recoveryClear){
          if(key!=recoveryKey || f.at-recoveryLast !in 1L..3_500L){recoveryKey=key;recoveryFirst=f.at}
          recoveryLast=f.at
          if(now-attemptAt>=315_000L && f.at-recoveryFirst>=15_000L && !tradePause.isLocked()){
            if(clearAttempt())return "AUTO OPRIT • REPORNEȘTE SA"
          }
        }else {recoveryFirst=0L;recoveryLast=0L}
        return "ORDIN INCERT • AUTO OPRIT"
      }
      return "TRADE • VERIFIC ÎNCHIDEREA"
    }
    if(!autoEnabled)return "AUTO • OPRIT"
    val key=f.pkg+"|"+f.pair+"|"+f.balance+"|"+f.stake
    val stable=f.clear && f.count==0 && quietKey==key && f.at-quietAt in 1000L..3500L
    if(f.clear && f.count==0){quietKey=key;quietAt=f.at}else quietAt=0L
    val signal=f.signal ?: return null
    val balance=f.balance ?: return "SOLD NECITIT"
    val stake=f.stake?.takeIf{it>0L && it<=balance} ?: return "MIZĂ NECITITĂ / SOLD INSUFICIENT"
    if(!stable || tradePause.isLocked() || cleanAccountReads<2)return "AȘTEPT GRAFIC LIBER"
    if(pendingPair!=null || pair!=f.pair || now<selectorGuardUntil || TouchTestService.fxListVisible(false))return "ROTAȚIE ÎN CURS"
    val id=signal.pair+"|"+signal.candleId
    if(id in consumed)return "SEMNAL FOLOSIT"
    val result=TouchTestService.sendShock647(signal,balance,stake,bounds()){
      val at=SystemClock.elapsedRealtime()
      if(!attemptStore.edit().putBoolean("attempted",true).putLong("attemptAt651",at).remove("boot651").commit())false
      else {
        consumed.add(id);attemptAt=at;orderPair=f.pair;orderPkg=f.pkg
        cycle=com.scalpatlas.app.VisionCycle640(f.pair,balance,at,stake)
        true
      }
    }
    if(pending())observeTrade(SystemClock.elapsedRealtime(),true,false)
    return result
  }
  private var wasTradePaused=false
  private var latestPositionFrame=0L
  private var latestQuietFrame=0L
  private var navQuietFirst=0L
  private var navQuietLast=0L
  private fun observeNavQuiet(at:Long,clear:Boolean){
    if(!clear){navQuietFirst=0L;navQuietLast=0L;return}
    if(navQuietLast==0L || at-navQuietLast !in 1L..4500L)navQuietFirst=at
    navQuietLast=at
  }
  private fun navConfirmed(now:Long)=navQuietFirst>0L && navQuietLast-navQuietFirst>=1000L && now-navQuietLast in 0L..4500L && !tradePause.isLocked()
  private fun observeTrade(at:Long,positive:Boolean,quiet:Boolean=false){
    if(at<latestPositionFrame && !positive)return
    latestPositionFrame=maxOf(at,latestPositionFrame)
    latestQuietFrame=if(!positive && quiet)at else 0L
    tradePause.observe(at,positive,quiet)
  }
  private var stopped = false
  private var pair: String? = null
  private val rotationClock=com.scalpatlas.app.RotationClock670(DWELL_MS)
  private val deadline get()=rotationClock.deadline
  private var pendingPair: String? = null
  private var pendingUntil = 0L
  private var pendingPhysicalRetry = false
  private var pendingChartReads = 0
  private val selectorOpen678=com.scalpatlas.app.SelectorOpenGate678(2_000L)
  private var forward = true
  private var reversed = false
  private var cleanAccountReads = 0
  private val visited = linkedSetOf<String>()
  private val rejected = mutableSetOf<String>()
  private val scrollHistory = mutableSetOf<List<String>>()
  private val eligible = mutableSetOf<String>()
  private val views = mutableSetOf<List<String>>()

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      getSystemService(NotificationManager::class.java).createNotificationChannel(
        NotificationChannel(CHANNEL,"Scalp Atlas Rotație",NotificationManager.IMPORTANCE_LOW))
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      stopSelf()
      return START_NOT_STICKY
    }
    if (intent?.action != ACTION_START || projection != null) return START_NOT_STICKY
    autoEnabled=intent.getBooleanExtra("auto647",false) && !pending()
    if(pending()){attemptAt=SystemClock.elapsedRealtime();observeTrade(attemptAt,true,false)}
    val stopIntent = Intent(this,ScalpOverlayService::class.java).apply { action = ACTION_STOP }
    val stop = PendingIntent.getService(this,4827,stopIntent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val notification = Notification.Builder(this,CHANNEL)
      .setSmallIcon(android.R.drawable.ic_menu_rotate)
      .setContentTitle("Scalp Atlas • Rotație")
      .setContentText("60 secunde • QT Demo • 92%")
      .addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,android.R.drawable.ic_menu_close_clear_cancel),"Oprește",stop).build())
      .setOngoing(true).build()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
      startForeground(NOTIFICATION,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
    else startForeground(NOTIFICATION,notification)
    val code = intent.getIntExtra(EXTRA_RESULT_CODE,0)
    @Suppress("DEPRECATION")
    val data = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(EXTRA_RESULT_DATA,Intent::class.java)
      else intent.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
    if (code == 0 || data == null) { stopSelf(); return START_NOT_STICKY }
    try {
      // Explicit Android consent is used for the independent local reader.
      val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
      val p = manager.getMediaProjection(code,data) ?: run { stopSelf(); return START_NOT_STICKY }
      projection = p
      p.registerCallback(object : MediaProjection.Callback() {
        override fun onStop() { stopSelf() }
      },handler)
      createPanel()
      eyeStartedAt=SystemClock.elapsedRealtime()
      handler.post(eyeWatchdog)
      // Failure of the independent reader never stops the rotation loop.
      try {
        liveReader=LivePageObserver637(this,handler,
          render={value -> handler.post{ if(!stopped)liveStatus?.text=value }},
          health={state,at,detail -> handler.post{
            if(!stopped && projection===p && at>=eyeFrameAt){
              eyeHealth=state;eyeFrameAt=at;eyeMessage=detail;refreshEye()
            }
          }},
          position={at,positive,quiet ->
            if(Looper.myLooper()==handler.looper){
              if(!stopped && projection===p)observeTrade(at,positive,quiet)
            }else handler.post{if(!stopped && projection===p)observeTrade(at,positive,quiet)}
          },
          navigationQuiet={at,clear -> if(!stopped && projection===p)observeNavQuiet(at,clear)},
          settlement={handler.post{if(!stopped && projection===p)tradePause.settle()}},
          brokerTiming={at,expiry ->
            if(!stopped && projection===p && Looper.myLooper()==handler.looper)
              tradePause.synchronizeExpiry(at,expiry)
          },
          stakeReadback={_,_,_,_,_,_,_,_,_->},
          applyStake={_,_,_,_,_-> "DEZACTIVAT" },shock={f -> shock(f)},
          orderPending={pending() || !autoEnabled}).also{it.start(p)}
      }catch(_:Throwable){liveReader?.close();liveReader=null;liveStatus?.text="LIVE INDISPONIBIL";eyeFailed=true;refreshEye()}
      handler.post(loop)
    } catch (_: Throwable) { stopSelf() }
    return START_NOT_STICKY
  }

  private fun dp(n: Int): Int = (n * resources.displayMetrics.density + .5f).toInt()

  private fun createPanel() {
    val root = LinearLayout(this).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(5),dp(2),dp(5),dp(3))
      background = GradientDrawable().apply {
        setColor(Color.rgb(67,85,115))
        cornerRadius = dp(11).toFloat()
        setStroke(dp(1),Color.rgb(120,135,156))
      }
    }
    val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    val title = TextView(this).apply {
      text = "SCALP ATLAS"
      setTextColor(Color.WHITE)
      textSize = 10f
      maxLines=1
    }
    val close = TextView(this).apply {
      text = "×"; textSize = 19f; gravity = Gravity.CENTER
      setTextColor(Color.WHITE)
      contentDescription = "Oprește rotația"
      setOnClickListener { stopSelf() }
    }
    header.addView(title,LinearLayout.LayoutParams(0,dp(16),1f))
    header.addView(close,LinearLayout.LayoutParams(dp(23),dp(16)))
    root.addView(header)
    fun centered(value:String,size:Float)=TextView(this).apply{
      text=value;textSize=size;setTextColor(Color.WHITE);gravity=Gravity.CENTER;maxLines=1
    }
    pairLabel=title
    clockLabel=centered("--:--",20f).apply{typeface=android.graphics.Typeface.MONOSPACE}.also{root.addView(it)}
    progress=android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{
      max=60;progress=0
      progressTintList=android.content.res.ColorStateList.valueOf(Color.WHITE)
      progressBackgroundTintList=android.content.res.ColorStateList.valueOf(Color.rgb(120,135,156))
    }.also{root.addView(it,LinearLayout.LayoutParams(-1,dp(2)))}
    val label = TextView(this).apply {
      text = "AȘTEPT GRAFICUL"
      textSize = 10f
      maxLines=1
      ellipsize=android.text.TextUtils.TruncateAt.END
      gravity = Gravity.CENTER
      setTextColor(Color.WHITE)
      setPadding(dp(2),dp(2),dp(2),dp(2))
      background = GradientDrawable().apply { setColor(Color.rgb(50,64,88)); cornerRadius=dp(5).toFloat() }
    }
    root.addView(label,LinearLayout.LayoutParams(-1,-2))
    val liveLabel=TextView(this).apply {
      text="LIVE • VERIFIC";textSize=9.5f
      maxLines=2
      ellipsize=android.text.TextUtils.TruncateAt.END
      setTextColor(Color.WHITE);gravity=Gravity.CENTER
    }
    val liveRow=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
    val detail=TextView(this).apply {
      textSize=10f;setTextColor(Color.WHITE);visibility=View.GONE
    }
    val eye=LiveWatchEye637(this).apply {
      isClickable=true
      isFocusable=true
      setOnClickListener {
        detail.visibility=if(detail.visibility==View.VISIBLE) View.GONE else View.VISIBLE
        refreshEye()
        if(detail.visibility==View.VISIBLE)handler.postDelayed({
          detail.visibility=View.GONE
        },8_000L)
      }
    }
    liveRow.addView(eye,LinearLayout.LayoutParams(dp(29),dp(20)))
    val liveColumn=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    autoLabel=centered("AUTO OPRIT",10f).also{liveColumn.addView(it)}
    liveColumn.addView(liveLabel,LinearLayout.LayoutParams(-1,-2))
    liveRow.addView(liveColumn,LinearLayout.LayoutParams(0,-2,1f))
    root.addView(liveRow,LinearLayout.LayoutParams(-1,-2))
    // Compact footer: account and payout are part of the auto label.
    root.addView(detail,LinearLayout.LayoutParams(-1,-2))
    liveStatus=liveLabel;liveEye=eye;eyeDetail=detail
    val params = WindowManager.LayoutParams(dp(154),-2,
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
      PixelFormat.TRANSLUCENT)
    params.gravity = Gravity.BOTTOM or Gravity.END
    val display = android.util.DisplayMetrics()
    @Suppress("DEPRECATION")
    wm.defaultDisplay.getRealMetrics(display)
    // Bottom-right anchor follows the measured panel height, rather than a
    // fixed top coordinate that can cover the broker's action buttons.
    params.x = dp(6)
    params.y = 0
    var startX=0; var startY=0; var touchX=0f; var touchY=0f
    val drag = View.OnTouchListener { _, event ->
      when(event.actionMasked) {
        MotionEvent.ACTION_DOWN -> { startX=params.x; startY=params.y; touchX=event.rawX; touchY=event.rawY; true }
        MotionEvent.ACTION_MOVE -> {
          params.x=(startX-(event.rawX-touchX).toInt()).coerceIn(0,(display.widthPixels-root.width).coerceAtLeast(0))
          params.y=(startY-(event.rawY-touchY).toInt()).coerceIn(0,(display.heightPixels-root.height-dp(48)).coerceAtLeast(0))
          try { wm.updateViewLayout(root,params) } catch (_: Throwable) {}
          true
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> true
        else -> false
      }
    }
    title.setOnTouchListener(drag); label.setOnTouchListener(drag);clockLabel?.setOnTouchListener(drag)
    panel=root; status=label; wm.addView(root,params)
  }

  private fun refreshPanel(){
    val now=SystemClock.elapsedRealtime()
    val secs=rotationClock.seconds(now).coerceIn(0L,60L)
    val timer=if(tradePause.isLocked())"PAUZĂ" else if(pair==null)"--:--" else String.format(java.util.Locale.ROOT,"%02d:%02d",secs/60L,secs%60L)
    fun update(v:TextView?,value:String){if(v!=null && v.text.toString()!=value)v.text=value}
    update(clockLabel,timer)
    update(pairLabel,pair?.let{it+" · "+visited.size+"/10"} ?: "AȘTEPT PERECHEA")
    update(autoLabel,if(autoEnabled)"AUTO · DEMO · 92%" else "AUTO OPRIT · DEMO")
    progress?.progress=if(tradePause.isLocked())0 else secs.toInt()
  }
  private fun say(value: String) { status?.let{if(it.text.toString()!=value)it.text=value} }
  private fun bounds(): Rect {
    val v=panel ?: return Rect()
    val xy=IntArray(2); v.getLocationOnScreen(xy)
    return Rect(xy[0],xy[1],xy[0]+v.width,xy[1]+v.height)
  }

  private val loop=object: Runnable {
    override fun run() {
      if (stopped || projection == null || panel == null) return
      val next = try {
        val now=SystemClock.elapsedRealtime()
        // No broker tree traversals or candle computations on countdown ticks.
        // Native account/position checks remain mandatory at navigation time.
        val seconds=rotationClock.seconds(now)
        if(seconds>0L && pair!=null && pendingPair==null && !tradePause.isLocked() && !wasTradePaused){
          say("ROTAȚIE ACTIVĂ")
          minOf(500L,(deadline-now).coerceAtLeast(1L))
        }else rotate()
      } catch (e: Throwable) {
        say("ROTAȚIE • "+e.javaClass.simpleName); 1_000L
      }
      if (!stopped) handler.postDelayed(this,next.coerceIn(1L,3000L))
    }
  }

  private fun rotate(): Long {
    if (!TouchTestService.ready()) {
      cleanAccountReads=0; say("AȘTEPT ACCESIBILITATE"); return 2_000L
    }
    // A confirmed REAL account stops the service; ambiguous accounts remain read-only.
    if (TouchTestService.realFxAccountVisible()) {
      stopped=true;stopSelf();return 2_000L
    }
    if (!TouchTestService.demoFxAccountInForeground()) {
      cleanAccountReads=0; say("AȘTEPT QT DEMO"); return 2_000L
    }
    if (cleanAccountReads < 2) {
      cleanAccountReads++; say("VERIFIC QT DEMO"); return 1_000L
    }
    val now=SystemClock.elapsedRealtime()
    // Check on every rotation tick, before any selector action.
    val openSnapshot=TouchTestService.readLiveSnapshot637(readOnlyAnyPayout=true)
    if((openSnapshot?.openCount ?: 0)>0 || (openSnapshot==null && TouchTestService.positiveOpenBadge637()!=null))
      observeTrade(now,true)
    val protection=tradePause.remaining(now)
    if(protection!=null){
      wasTradePaused=true
      val sec=(protection+999L)/1000L
      say(if(!tradePause.brokerClockKnown()) "TRADE ACTIV • TIMP NECONFIRMAT"
        else if(sec>0L) "TRADE ACTIV • "+String.format(java.util.Locale.ROOT,"%02d:%02d",sec/60L,sec%60L)
        else "AȘTEPT ÎNCHIDEREA CONFIRMATĂ")
      return 500L
    }
    if(wasTradePaused){
      wasTradePaused=false;rotationClock.clear();pendingPair=null;pendingChartReads=0;pendingPhysicalRetry=false;selectorOpen678.reset()
      say("ÎNCHIDERE CONFIRMATĂ • REIAU ROTAȚIA")
      return 500L
    }
    // Only selector actions require fresh position evidence. The native
    // chart clock must not depend on the OCR/strategy reader starting first.
    val listVisible=TouchTestService.fxListVisible(false)
    if(selectorOpen678.waitForList(SystemClock.elapsedRealtime(),listVisible)){
      say("AȘTEPT DESCHIDEREA LISTEI");return 250L
    }
    if (listVisible) {
      if(!com.scalpatlas.app.RotationFrameGate677.fresh(SystemClock.elapsedRealtime(),latestPositionFrame)){
        say("LISTĂ • AȘTEPT CADRU LIVE");return 500L
      }
      val requested=pendingPair
      if (requested != null) {
        if (now < pendingUntil) return 250L
        // The list is still open: the click did not confirm in two seconds.
        // Never repeat the same click blindly; move to another verified row.
        rejected.add(requested)
        pendingPair=null; pendingPhysicalRetry=false; pendingChartReads=0
      }
      if (visited.size >= 10) {
        val previous=pair
        visited.clear(); rejected.clear(); eligible.clear(); views.clear(); scrollHistory.clear()
        previous?.let { rejected.add(it) }; reversed=false; forward=true
      }
      val result=TouchTestService.navigateOpenFxList(visited+rejected,true,forward,bounds(),
        scrollHistory=scrollHistory,observedEligible=eligible,observedViewports=views,realAccount=false)
      if (result.pair != null) {
        pendingPair=result.pair; pendingUntil=SystemClock.elapsedRealtime()+SELECT_CONFIRM_MS
        pendingPhysicalRetry=false; pendingChartReads=0
        say("2 S • VERIFIC "+result.pair); return 250L
      }
      if (result.rejectedPair != null) {
        rejected.add(result.rejectedPair); say(result.message); return 1_000L
      }
      if (result.scrolled) return 750L
      if (result.endOfList) {
        if (!reversed) { reversed=true; forward=!forward; scrollHistory.clear(); return 500L }
        // Recycle only after a full two-direction sweep. Never claim ten
        // distinct pairs if the broker made fewer available.
        val last=pair
        visited.clear(); rejected.clear(); scrollHistory.clear(); eligible.clear(); views.clear()
        last?.let { rejected.add(it) }; forward=true; reversed=false
        if (TouchTestService.fxListVisible(false)) TouchTestService.closeVisibleFxList506(false)
        say("REIAU LISTA 92%"); return 2_000L
      }
      say(result.message); return 2_000L
    }
    val current=openSnapshot?.pair
    if (current == null) { say("AȘTEPT GRAFICUL QT DEMO"); return 2_000L }
    val payout=openSnapshot.payout
    val eligiblePair=TouchTestService.isPreferredFxPair517(current) && payout==92
    // Reject a non-eligible chart before startup MG can hold rotation.
    // A fresh, independently quiet chart is still mandatory for navigation.
    if(!eligiblePair && !navConfirmed(SystemClock.elapsedRealtime())){
      say("AȘTEPT GRAFIC LIBER • PAYOUT "+payout+"%");return 500L
    }
    var selectedConfirmed=false
    val requested=pendingPair
    if (requested != null) {
      if (current==requested && eligiblePair) {
        pendingChartReads++
        if (pendingChartReads<2) {
          say("CONFIRM GRAFIC "+current); return 250L
        }
        selectedConfirmed=true
      } else {
        pendingChartReads=0
        if (now < pendingUntil) {
          say("AȘTEPT GRAFIC "+requested); return 250L
        }
        rejected.add(requested)
      }
      pendingPair=null; pendingPhysicalRetry=false; pendingChartReads=0; selectorOpen678.reset()
    }
    if (current != pair || deadline==0L) {
      pair=current
      if (eligiblePair) {
        // The complete 60 seconds begin ONLY after the selected chart is confirmed.
        visited.add(current); rotationClock.start(current,SystemClock.elapsedRealtime())
      } else rotationClock.expire(current,SystemClock.elapsedRealtime())
      selectorOpen678.reset()
      scrollHistory.clear(); forward=true; reversed=false
      refreshPanel()
    }
    val remaining=deadline-SystemClock.elapsedRealtime()
    if (eligiblePair && remaining>0L) {
      say("ROTAȚIE ACTIVĂ")
      return minOf(1_000L,remaining)
    }
    // A fresh clear chart is required immediately before opening the selector.
    if(!com.scalpatlas.app.RotationFrameGate677.fresh(SystemClock.elapsedRealtime(),latestPositionFrame)){
      say("0 S • CADRU LIVE ÎNTÂRZIAT");return 500L
    }
    if(!navConfirmed(SystemClock.elapsedRealtime())){
      say("0 S • AȘTEPT GRAFIC LIBER"); return 500L
    }
    // No trading controls or history actions are reachable from this controller.
    say("0 S • SCHIMB PERECHEA")
    val index=selectorOpen678.begin(SystemClock.elapsedRealtime())
    if(index==null){
      say("SELECTOR NEDESCHIS • 2 ÎNCERCĂRI");return 2_000L
    }
    val opened=TouchTestService.reopenFxList(current,bounds(),false,false,alternateClickable519=(index==1))
    val sentAt=SystemClock.elapsedRealtime()
    selectorOpen678.dispatched(opened,sentAt)
    if(opened){selectorGuardUntil=sentAt+2_000L;observeNavQuiet(now,false)}
    say(TouchTestService.selectorMessage673)
    return if (opened) 250L else 1_000L
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    if (projection == null) stopSelf()
  }
  override fun onDestroy() {
    stopped=true; handler.removeCallbacksAndMessages(null)
    try { panel?.let { wm.removeView(it) } } catch (_: Throwable) {}
    liveReader?.close();liveReader=null;liveStatus=null
    liveEye=null;eyeDetail=null
    panel=null; status=null;pairLabel=null;clockLabel=null;autoLabel=null;progress=null
    try { projection?.stop() } catch (_: Throwable) {}
    projection=null
    super.onDestroy()
  }
}
