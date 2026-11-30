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

/** Independent rotation, live reader and guarded QT Demo stake edit. No orders. */
class ScalpOverlayService : Service() {
  companion object {
    const val ACTION_START = "com.scalpatlas.app.START_OVERLAY"
    const val ACTION_STOP = "com.scalpatlas.app.STOP_OVERLAY"
    const val EXTRA_RESULT_CODE = "resultCode"
    const val EXTRA_RESULT_DATA = "resultData"
    private const val CHANNEL = "scalp_atlas_overlay"
    private const val NOTIFICATION = 4816
    private const val DWELL_MS = 30_000L
  }

  private val handler = Handler(Looper.getMainLooper())
  private lateinit var wm: WindowManager
  private var projection: MediaProjection? = null
  private var panel: LinearLayout? = null
  private var status: TextView? = null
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
      refreshEye()
      handler.postDelayed(this,500L)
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
      eyeDetail?.text=name+" • "+(if(age>=0L) "ultima citire "+age/1000+" s" else "fără cadru")+"\n"+detail+"\n"+(liveReader?.diagnostics661() ?: "Fără date")
    }
  }
  private val tradePause=TradePause637()
  private var auto647=false
  private val orderStore647 get()=getSharedPreferences("sa647_demo_order",MODE_PRIVATE)
  private var cycle647:com.scalpatlas.app.VisionCycle640?=null
  private var orderPair647=""
  private var orderPkg647=""
  private val consumed647=mutableSetOf<String>()
  private var lastQuietKey647=""
  private var lastQuietAt647=0L
  private val recovery650=com.scalpatlas.app.VisionRecovery650()
  private fun boot651():Int=try{android.provider.Settings.Global.getInt(contentResolver,"boot_count",-1)}catch(_:Throwable){-1}
  private var lastPersistedPositive652=0L
  private var restoredLegacy653=false
  private var observedPositive653=false
  private var scanOnly653=false
  private fun restoreRecovery651(now:Long){
    val boot=boot651()
    val saved=orderStore647.getLong("attemptAt651",-1L)
    val sameBoot=boot>=0 && orderStore647.getInt("boot651",-2)==boot
    val attempted=orderStore647.getBoolean("attempted",false)
    restoredLegacy653=attempted && (saved<0L || orderStore647.getBoolean("legacy654",false))
    observedPositive653=false;scanOnly653=false
    val modified=try{java.io.File(applicationInfo.dataDir,"shared_prefs/sa647_demo_order.xml").lastModified()}catch(_:Throwable){0L}
    val legacyAge=if(saved<0L && orderStore647.getBoolean("attempted",false))
      com.scalpatlas.app.legacyAttempt652(now,System.currentTimeMillis(),modified) else null
    val known=if(sameBoot && saved in 1L..now)saved else legacyAge
    val baseline=known ?: now
    // Save the first conservative observation even for migrated old records.
    // Restarting the overlay must not start this same safety window again.
    if(attempted && boot>=0){
      orderStore647.edit().putLong("attemptAt651",baseline).putInt("boot651",boot)
        .putBoolean("legacy654",restoredLegacy653).commit()
    }
    recovery650.begin(now,baseline,legacy=restoredLegacy653)
  }
  private var recoveryPair650=""
  private var recoveryPkg650=""
  private var recoveryBalance650:Long?=null
  private var recoveryOpticalFooter654=false
  private fun resetRecovery650(){
    recovery650.invalidate();recoveryPair650="";recoveryPkg650="";recoveryBalance650=null;recoveryOpticalFooter654=false
  }
  private fun observeRecovery650(f:LivePageObserver637.ShockFrame647){
    if(!f.recoveryClear || f.count!=0 || f.balance==null || f.stake!=109L ||
      (orderPair647.isNotBlank() && orderPair647!=f.pair) ||
      (orderPkg647.isNotBlank() && orderPkg647!=f.pkg)){
      resetRecovery650();return
    }
    val key=f.pkg+"|"+f.pair+"|"+f.balance
    recovery650.observe(f.at,key,true,f.recoveryExplicitZero)
    recoveryPair650=f.pair;recoveryPkg650=f.pkg;recoveryBalance650=f.balance
    recoveryOpticalFooter654=f.recoveryOpticalFooter
  }
  private fun automaticRecovery650(now:Long):Boolean{
    val c=cycle647
    if(!auto647 || !orderStore647.getBoolean("attempted",false) ||
      (c!=null && c.state!=com.scalpatlas.app.VisionCycle640.State.UNKNOWN) ||
      !TouchTestService.demoFxAccountInForeground() ||
      TouchTestService.realFxAccountVisible() || TouchTestService.realFxAccountInForeground() ||
      TouchTestService.fxListVisible(false) ||
      TouchTestService.readVisibleFxPair(false)!=recoveryPair650 ||
      TouchTestService.positiveOpenBadge637()!=null)return false
    val snap=TouchTestService.readLiveSnapshot637() ?: return false
    val checkedAt=SystemClock.elapsedRealtime()
    if(!recovery650.ready(checkedAt,snap.openCount==0) || snap.pkg!=recoveryPkg650 || (snap.openCount ?: 0)>0 ||
      (snap.openCount==null && !snap.tradesFooterSeen && !recoveryOpticalFooter654) ||
      (snap.balance!=null && snap.balance!=recoveryBalance650) ||
      (snap.stake!=null && snap.stake!=109L) || snap.payout!=92)return false
    if(!TouchTestService.demoFxAccountInForeground() || TouchTestService.realFxAccountVisible() ||
      TouchTestService.realFxAccountInForeground() ||
      TouchTestService.readVisibleFxPair(false)!=recoveryPair650)return false
    if(!recovery650.ready(SystemClock.elapsedRealtime(),snap.openCount==0))return false
    if(!orderStore647.edit().putBoolean("attempted",false).remove("attemptAt651").remove("boot651").remove("legacy654").commit())return false
    cycle647=null;orderPair647="";orderPkg647="";lastQuietAt647=0L;lastQuietKey647=""
    resetRecovery650();tradePause.settle()
    scanOnly653=false;restoredLegacy653=false
    deadline=0L;pendingPair=null;pendingChartReads=0;pendingPhysicalRetry=false
    say("GRAFIC LIBER • REIAU ROTAȚIA")
    liveStatus?.text="DEMO • REARMARE AUTOMATĂ"
    return true
  }
  private fun shock647(f:LivePageObserver637.ShockFrame647):String?{
    if(stopped || Looper.myLooper()!=handler.looper)return "ORDINE • CONTROL INDISPONIBIL"
    if(!auto647)return "AUTO DEMO • DEZACTIVAT"
    if(TouchTestService.realFxAccountVisible() || TouchTestService.realFxAccountInForeground()){
      auto647=false;stopped=true;stopSelf();return "REAL • OPRIT"
    }
    val now=SystemClock.elapsedRealtime()
    val pending=orderStore647.getBoolean("attempted",false)
    if(!com.scalpatlas.app.FrameGate655.fresh(now,f.at,pending)){
      return if(pending)"RECUPERARE • CADRU ÎNTÂRZIAT" else if(f.signal!=null)"SEMNAL EXPIRAT • RECONFIRM" else null
    }
    if(!TouchTestService.demoFxAccountInForeground() || TouchTestService.realFxAccountVisible()){
      resetRecovery650();lastQuietAt647=0L;return "AȘTEPT QT DEMO"
    }
    if(orderStore647.getBoolean("attempted",false)){
      observeRecovery650(f)
      cycle647?.tick(now)
      if((cycle647==null || cycle647?.state==com.scalpatlas.app.VisionCycle640.State.UNKNOWN) && automaticRecovery650(now))return "DEMO • REARMAT • AȘTEPT ȘOC NOU"
      val c=cycle647 ?: return if(scanOnly653)"ANALIZĂ LIVE • ORDINE ÎN PAUZĂ" else "ORDIN VECHI • RECUPERARE AUTOMATĂ"
      if(f.pkg!=orderPkg647 || f.pair!=orderPair647)return "ORDIN • PERECHE NECONFIRMATĂ"
      val count=f.count ?: return "ORDIN • POZIȚIE NECITITĂ"
      val balance=f.balance ?: return "ORDIN • SOLD NECITIT"
      return when(c.sample(com.scalpatlas.app.VisionCycle640.Sample(f.pair,f.at,count,balance))){
        com.scalpatlas.app.VisionCycle640.State.CLOSED -> if(orderStore647.edit().putBoolean("attempted",false).remove("attemptAt651").remove("boot651").remove("legacy654").commit()){
          tradePause.settle();cycle647=null;lastQuietAt647=0L;"ÎNCHIS CONFIRMAT • REARMARE"
        }else "ORDIN • MEMORIE BLOCATĂ"
        com.scalpatlas.app.VisionCycle640.State.UNKNOWN -> "ORDIN INCERT • VERIFIC GRAFICUL"
        com.scalpatlas.app.VisionCycle640.State.WAIT_OPEN -> "VERIFIC DEBIT / ORDIN"
        com.scalpatlas.app.VisionCycle640.State.ACTIVE -> "TRADE ACTIV • PAUZĂ"
        com.scalpatlas.app.VisionCycle640.State.WAIT_CLOSE -> "VERIFIC ÎNCHIDEREA"
      }
    }
    val key=f.pair+"|"+f.pkg+"|"+f.balance
    val stable=f.clear && f.count==0 && key==lastQuietKey647 && f.at-lastQuietAt647 in 1000L..3500L
    if(f.clear && f.count==0){lastQuietKey647=key;lastQuietAt647=f.at}else lastQuietAt647=0L
    val signal=f.signal ?: return null
    if(now-signal.captured !in 0L..2_000L)return "SEMNAL EXPIRAT • RECONFIRM"
    val balance=f.balance ?: return "ȘOC • SOLD NECITIT"
    if(!stable)return "SEMNAL • GRAFIC NESTABIL"
    if(f.stake!=109L)return "SEMNAL • MIZĂ NECONFIRMATĂ"
    if(tradePause.isLocked())return "SEMNAL • TRADE ACTIV"
    if(pendingPair!=null || pair!=f.pair || deadline-now<2500L || TouchTestService.fxListVisible(false))return "SEMNAL • ROTAȚIE ÎN CURS"
    val id=signal.pair+"|"+signal.candleId
    if(id in consumed647)return "ȘOC • SEMNAL FOLOSIT"
    val outcome=TouchTestService.sendShock647(signal,balance,bounds()){
      if(!orderStore647.edit().putBoolean("attempted",true).putLong("attemptAt651",SystemClock.elapsedRealtime()).putInt("boot651",boot651()).putBoolean("legacy654",false).commit())false
      else {
        consumed647.add(id);orderPair647=f.pair;orderPkg647=f.pkg
        scanOnly653=false;restoredLegacy653=false
        cycle647=com.scalpatlas.app.VisionCycle640(f.pair,balance,SystemClock.elapsedRealtime())
        recovery650.begin(SystemClock.elapsedRealtime());resetRecovery650();true
      }
    }
    // Only an explicit dispatch rejection may clear the attempt automatically.
    if(outcome=="GEST RESPINS • PAUZĂ"){
      if(orderStore647.edit().putBoolean("attempted",false).remove("attemptAt651").remove("boot651").remove("legacy654").commit()){
        cycle647=null;orderPair647="";orderPkg647="";lastQuietAt647=0L
        resetRecovery650()
        return "GEST RESPINS • REIAU ROTAȚIA"
      }
    }
    if(orderStore647.getBoolean("attempted",false))observeTrade(SystemClock.elapsedRealtime(),true,false)
    return outcome
  }
  private var wasTradePaused=false
  private var latestPositionFrame=0L
  private var latestQuietFrame=0L
  private fun observeTrade(at:Long,positive:Boolean,quiet:Boolean=false){
    if(at<latestPositionFrame && !positive)return
    latestPositionFrame=maxOf(at,latestPositionFrame)
    latestQuietFrame=if(!positive && quiet)at else 0L
    tradePause.observe(at,positive,quiet)
    if(orderStore647.getBoolean("attempted",false)){
      if(positive){
        observedPositive653=true;scanOnly653=false
        recovery650.positive(at);resetRecovery650()
        if(lastPersistedPositive652==0L || at-lastPersistedPositive652>=5_000L){
          if(orderStore647.edit().putLong("attemptAt651",at).putInt("boot651",boot651()).commit())
            lastPersistedPositive652=at
        }
      }
      else if(!quiet)resetRecovery650()
    }
  }
  private var stopped = false
  private var pair: String? = null
  private var deadline = 0L
  private var pendingPair: String? = null
  private var pendingUntil = 0L
  private var pendingPhysicalRetry = false
  private var pendingChartReads = 0
  private var selectorAttempts = 0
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
    auto647=intent.getBooleanExtra("auto647",false)
    restoreRecovery651(SystemClock.elapsedRealtime())
    val stopIntent = Intent(this,ScalpOverlayService::class.java).apply { action = ACTION_STOP }
    val stop = PendingIntent.getService(this,4827,stopIntent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val notification = Notification.Builder(this,CHANNEL)
      .setSmallIcon(android.R.drawable.ic_menu_rotate)
      .setContentTitle("Scalp Atlas • Rotație")
      .setContentText("30 secunde • QT Demo • 92%")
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
          settlement={handler.post{if(!stopped && projection===p)tradePause.settle()}},
          brokerTiming={at,expiry ->
            if(!stopped && projection===p && Looper.myLooper()==handler.looper)
              tradePause.synchronizeExpiry(at,expiry)
          },
          stakeReadback={_,_,_,_,_,_,_,_,_->},
          applyStake={_,_,_,_,_-> "DEZACTIVAT" },shock={f->shock647(f)},
          orderPending={orderStore647.getBoolean("attempted",false)}).also{it.start(p)}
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
        setColor(Color.rgb(248,249,252))
        cornerRadius = dp(11).toFloat()
        setStroke(dp(2),Color.rgb(117,83,189))
      }
    }
    val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    val title = TextView(this).apply {
      text = "ROTAȚIE • QT DEMO"
      setTextColor(Color.rgb(35,46,69))
      textSize = 10f
      maxLines=1
    }
    val close = TextView(this).apply {
      text = "×"; textSize = 19f; gravity = Gravity.CENTER
      setTextColor(Color.rgb(35,46,69))
      contentDescription = "Oprește rotația"
      setOnClickListener { stopSelf() }
    }
    header.addView(title,LinearLayout.LayoutParams(0,dp(21),1f))
    header.addView(close,LinearLayout.LayoutParams(dp(23),dp(21)))
    root.addView(header)
    val label = TextView(this).apply {
      text = "AȘTEPT GRAFICUL"
      textSize = 10f
      maxLines=2
      ellipsize=android.text.TextUtils.TruncateAt.END
      gravity = Gravity.CENTER
      setTextColor(Color.WHITE)
      setPadding(dp(2),dp(2),dp(2),dp(2))
      background = GradientDrawable().apply { setColor(Color.rgb(67,85,115)); cornerRadius=dp(9).toFloat() }
    }
    root.addView(label,LinearLayout.LayoutParams(-1,-2))
    val liveLabel=TextView(this).apply {
      text="LIVE • VERIFIC";textSize=9.5f
      maxLines=2
      ellipsize=android.text.TextUtils.TruncateAt.END
      setTextColor(Color.rgb(35,46,69));gravity=Gravity.CENTER
    }
    val liveRow=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
    val detail=TextView(this).apply {
      textSize=10f;setTextColor(Color.rgb(35,46,69));visibility=View.GONE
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
    liveRow.addView(eye,LinearLayout.LayoutParams(dp(34),dp(24)))
    liveRow.addView(liveLabel,LinearLayout.LayoutParams(0,-2,1f))
    root.addView(liveRow,LinearLayout.LayoutParams(-1,-2))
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
    params.y = dp(6)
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
    title.setOnTouchListener(drag); label.setOnTouchListener(drag)
    panel=root; status=label; wm.addView(root,params)
  }

  private fun say(value: String) { status?.text=value }
  private fun bounds(): Rect {
    val v=panel ?: return Rect()
    val xy=IntArray(2); v.getLocationOnScreen(xy)
    return Rect(xy[0],xy[1],xy[0]+v.width,xy[1]+v.height)
  }

  private val loop=object: Runnable {
    override fun run() {
      if (stopped || projection == null || panel == null) return
      val next = try { rotate() } catch (_: Throwable) {
        say("REVERIFIC SELECTORUL"); 3_000L
      }
      if (!stopped) handler.postDelayed(this,next)
    }
  }

  private fun rotate(): Long {
    if (!TouchTestService.ready()) {
      resetRecovery650();scanOnly653=false;cleanAccountReads=0; say("AȘTEPT ACCESIBILITATE"); return 2_000L
    }
    // A confirmed REAL account stops the service; ambiguous accounts remain read-only.
    if (TouchTestService.realFxAccountInForeground() || TouchTestService.realFxAccountVisible()) {
      resetRecovery650();auto647=false;stopped=true;stopSelf();return 2_000L
    }
    if (!TouchTestService.demoFxAccountInForeground()) {
      resetRecovery650();scanOnly653=false;cleanAccountReads=0; say("AȘTEPT QT DEMO"); return 2_000L
    }
    if (cleanAccountReads < 2) {
      cleanAccountReads++; say("VERIFIC QT DEMO"); return 1_000L
    }
    val now=SystemClock.elapsedRealtime()
    // Check on every rotation tick, before any selector action.
    val openSnapshot=TouchTestService.readLiveSnapshot637()
    if(TouchTestService.positiveOpenBadge637()!=null || (openSnapshot?.openCount ?: 0)>0)
      observeTrade(now,true)
    if(orderStore647.getBoolean("attempted",false)){
      cycle647?.tick(now)
      val recoverable=cycle647==null || cycle647?.state==com.scalpatlas.app.VisionCycle640.State.UNKNOWN
      if(recoverable && automaticRecovery650(now))return 500L
      // Give recovery a stationary chart once the safety window has elapsed.
      // Do not keep invalidating the evidence by rotating to another pair.
      if(recoverable && recovery650.remainingProtection(now)==0L &&
        !TouchTestService.fxListVisible(false) && !tradePause.isLocked()){
        val quiet=(recovery650.remainingQuiet(now)+999L)/1000L
        say(if(quiet>0L) "REARMARE • VERIFIC "+quiet+" S" else "REARMARE • VERIFIC FINAL")
        return 500L
      }
      val freshQuiet=latestQuietFrame>0L && now-latestQuietFrame in 0L..2_000L
      val stableQuiet=recovery650.remainingQuiet(now)==0L
      if(com.scalpatlas.app.RotationGate653.orphanScan(restoredLegacy653,cycle647==null,
          observedPositive653,tradePause.isLocked(),stableQuiet,freshQuiet)){
        scanOnly653=true
      }
      // Only the restored orphan can enter read-only scanning. The attempted
      // bit stays set; shock647 cannot reach sendShock647 in this mode.
      val canContinueScan=scanOnly653 && restoredLegacy653 && cycle647==null &&
        !observedPositive653 && !tradePause.isLocked() &&
        (freshQuiet || TouchTestService.fxListVisible(false))
      if(!canContinueScan){
        if(recoverable){
          val quiet=(recovery650.remainingQuiet(now)+999L)/1000L
          val protection=(recovery650.remainingProtection(now)+999L)/1000L
          say(if(quiet>0L) "GRAFIC LIBER • VERIFIC "+quiet+" S"
            else if(protection>0L) "ORDIN INCERT • PROTECȚIE "+protection+" S"
            else "RECUPERARE • VERIFIC FINAL")
        }else say("AUTO DEMO • ORDIN ÎN VERIFICARE")
        return 500L
      }
      liveStatus?.text="ANALIZĂ LIVE • ORDINE ÎN PAUZĂ"
    }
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
      wasTradePaused=false;deadline=0L;pendingPair=null;pendingChartReads=0;pendingPhysicalRetry=false
      say("ÎNCHIDERE CONFIRMATĂ • REIAU ROTAȚIA")
      return 500L
    }
    // No new selector actions while LIVE has not supplied a recent position frame.
    if(latestPositionFrame==0L || now-latestPositionFrame>3_500L){
      say("AȘTEPT VERIFICAREA TRADE");return 500L
    }
    if (TouchTestService.fxListVisible(false)) {
      val requested=pendingPair
      if (requested != null) {
        if (now < pendingUntil) return 750L
        // ACTION_CLICK may report success while the currency selector remains open.
        // Retry the SAME verified 92% row once via the guarded row gesture.
        if (!pendingPhysicalRetry) {
          pendingPhysicalRetry=true
          val retry=TouchTestService.navigateOpenFxList(emptySet(),false,forward,bounds(),
            onlyPair=requested,realAccount=false)
          if (retry.pair==requested) {
            pendingUntil=now+8_000L
            say("RECONFIRM "+requested)
            return 1_250L
          }
        }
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
        pendingPair=result.pair; pendingUntil=now+8_000L
        pendingPhysicalRetry=false; pendingChartReads=0
        say("VERIFIC "+result.pair); return 1_250L
      }
      if (result.rejectedPair != null) {
        rejected.add(result.rejectedPair); return 500L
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
        deadline=0L; say("REIAU LISTA 92%"); return 2_000L
      }
      say(result.message); return 2_000L
    }
    val current=TouchTestService.readVisibleFxPair(false)
    if (current == null) { say("AȘTEPT GRAFICUL QT DEMO"); return 2_000L }
    val payout=TouchTestService.readFxChartPayout(current,false)
    if (payout == null) {
      // A temporarily missing quote is not a signal to reopen the selector.
      pendingChartReads=0
      say("PAYOUT NECITIT"); return 2_000L
    }
    val eligiblePair=TouchTestService.isPreferredFxPair517(current) && payout==92
    // Reject a non-eligible chart before startup MG can hold rotation.
    // A fresh, independently quiet chart is still mandatory for navigation.
    if(!eligiblePair && (latestQuietFrame==0L || now-latestQuietFrame !in 0L..3_000L)){
      say("AȘTEPT GRAFIC LIBER • PAYOUT "+payout+"%");return 500L
    }
    var selectedConfirmed=false
    val requested=pendingPair
    if (requested != null) {
      if (current==requested && eligiblePair) {
        pendingChartReads++
        if (pendingChartReads<2) {
          say("CONFIRM GRAFIC "+current); return 1_000L
        }
        selectedConfirmed=true
      } else {
        pendingChartReads=0
        if (now < pendingUntil) {
          say("AȘTEPT GRAFIC "+requested); return 750L
        }
        rejected.add(requested)
      }
      pendingPair=null; pendingPhysicalRetry=false; pendingChartReads=0; selectorAttempts=0
    }
    if (selectedConfirmed || current != pair || deadline==0L) {
      pair=current
      if (eligiblePair) {
        // The complete 30 seconds begin ONLY after the selected chart is confirmed.
        visited.add(current); deadline=now+DWELL_MS
      } else deadline=now
      selectorAttempts=0
      scrollHistory.clear(); forward=true; reversed=false
    }
    val remaining=deadline-now
    if (eligiblePair && remaining>0L) {
      say(current+" • "+((remaining+999)/1000)+" S • "+visited.size+"/10")
      return minOf(1_000L,remaining)
    }
    // No trading controls or history actions are reachable from this controller.
    if(scanOnly653 && orderStore647.getBoolean("attempted",false) &&
      (latestQuietFrame==0L || now-latestQuietFrame !in 0L..2_000L ||
        recovery650.remainingQuiet(now)!=0L)){
      say("ROTAȚIE • VERIFIC GRAFIC LIBER");return 500L
    }
    say("ROTAȚIE • VALUTE 92%")
    val opened=when(selectorAttempts++ % 3) {
      0 -> TouchTestService.reopenFxList(current,bounds(),false,false)
      1 -> TouchTestService.reopenFxList(current,bounds(),false,false,alternateClickable519=true)
      else -> TouchTestService.tapVerifiedDemoFxSelector515(current,bounds())
    }
    if(!opened)say("SELECTOR NATIV NECONFIRMAT")
    return if (opened) 1_000L else 3_000L
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    if (projection == null) stopSelf()
  }
  override fun onDestroy() {
    stopped=true; handler.removeCallbacksAndMessages(null)
    try { panel?.let { wm.removeView(it) } } catch (_: Throwable) {}
    liveReader?.close();liveReader=null;liveStatus=null
    liveEye=null;eyeDetail=null
    panel=null; status=null
    try { projection?.stop() } catch (_: Throwable) {}
    projection=null
    super.onDestroy()
  }
}
