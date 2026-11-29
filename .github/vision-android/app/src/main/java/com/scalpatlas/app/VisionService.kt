package com.scalpatlas.app

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.*
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.*
import android.os.*
import android.view.*
import android.widget.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/** Independent screen-only calibration service. No accessibility or network control. */
class VisionService:Service(){
  private val main=Handler(Looper.getMainLooper())
  private val thread=HandlerThread("VisionCapture")
  private val recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
  private var projection:MediaProjection?=null
  private var display:VirtualDisplay?=null
  private var reader:ImageReader?=null
  private var panel:LinearLayout?=null
  private var label:TextView?=null
  private var wm:WindowManager?=null
  @Volatile private var stopped=false
  private var busy=false
  private var last=0L
  private val bridge=VisionLiveBridgeM5()
  private var auto=false
  private var pilotDone=false
  private val rotation=VisionRotation639()
  private var selecting=false
  private var quietAt=0L
  private var quietFirst=0L
  private var quietKey=""
  private var externalPauseUntil=0L
  private fun overlayRect():Rect{val v=panel;val p=IntArray(2);v?.getLocationOnScreen(p);return Rect(p[0],p[1],p[0]+(v?.width ?: 0),p[1]+(v?.height ?: 0))}
  override fun onBind(intent:Intent?)=null
  override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
    if(projection!=null)return START_NOT_STICKY
    auto=intent?.getBooleanExtra("auto",false)==true
    val nm=getSystemService(NotificationManager::class.java) ?: run { stopSelf();return START_NOT_STICKY }
    nm.createNotificationChannel(NotificationChannel("vision","Scalp Atlas",NotificationManager.IMPORTANCE_LOW))
    val notice=Notification.Builder(this,"vision").setSmallIcon(android.R.drawable.ic_menu_view)
      .setContentTitle("Scalp Atlas • calibrare").setContentText("Observator fără comenzi").setOngoing(true).build()
    if(Build.VERSION.SDK_INT>=29)startForeground(638,notice,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
    else startForeground(638,notice)
    try{
      @Suppress("DEPRECATION")
      val data=if(Build.VERSION.SDK_INT>=33)intent?.getParcelableExtra("data",Intent::class.java)
        else intent?.getParcelableExtra<Intent>("data")
      if(data==null){stopSelf();return START_NOT_STICKY}
      val manager=getSystemService(MediaProjectionManager::class.java) ?: run { stopSelf();return START_NOT_STICKY }
      val p=manager.getMediaProjection(intent?.getIntExtra("code",0) ?: 0,data) ?: run { stopSelf();return START_NOT_STICKY }
      projection=p
      p.registerCallback(object:MediaProjection.Callback(){override fun onStop(){stopSelf()}},main)
      wm=getSystemService(WindowManager::class.java)
      val metrics=android.util.DisplayMetrics()
      @Suppress("DEPRECATION")
      wm!!.defaultDisplay.getRealMetrics(metrics)
      makePanel()
      thread.start()
      val handler=Handler(thread.looper)
      val images=ImageReader.newInstance(metrics.widthPixels,metrics.heightPixels,PixelFormat.RGBA_8888,2)
      reader=images
      display=p.createVirtualDisplay("VisionM5",metrics.widthPixels,metrics.heightPixels,metrics.densityDpi,
        DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,images.surface,null,handler)
      images.setOnImageAvailableListener({source->
        val image=try{source.acquireLatestImage()}catch(_:Exception){null} ?: return@setOnImageAvailableListener
        val now=SystemClock.elapsedRealtime()
        if(stopped || busy || now-last<1500L){image.close();return@setOnImageAvailableListener}
        last=now
        val bitmap=try{
          val plane=image.planes[0];val raw=Bitmap.createBitmap(plane.rowStride/plane.pixelStride,image.height,Bitmap.Config.ARGB_8888)
          raw.copyPixelsFromBuffer(plane.buffer)
          val crop=Bitmap.createBitmap(raw,0,0,image.width,image.height)
          if(raw!==crop)raw.recycle()
          crop
        }catch(_:Throwable){null}finally{image.close()}
        if(bitmap==null)return@setOnImageAvailableListener
        busy=true
        try{
          recognizer.process(InputImage.fromBitmap(bitmap,0))
            .addOnSuccessListener{result->
              if(stopped)return@addOnSuccessListener
              try{
                val touch=VisionDemoTouch.active
                val wasLocked=pilotDone
                val monitor=if(auto && touch!=null)touch.monitor(SystemClock.elapsedRealtime()) else ""
                pilotDone=auto && (touch?.locked() ?: true)
                if(wasLocked && !pilotDone){bridge.invalidate();rotation.invalidate();selecting=false}
                val lines=result.textBlocks.flatMap{it.lines}
                val compact=result.text.uppercase(java.util.Locale.ROOT).replace(Regex("\\s+"),"")
                val h=bitmap.height
                val header=lines.filter{(it.boundingBox?.centerY() ?: h)<h*.12}.sortedBy{it.boundingBox?.left ?: 0}.joinToString(" "){it.text}
                  .uppercase(java.util.Locale.ROOT).replace(Regex("\\s+"),"")
                val native=touch?.readChart()
                val ocrReal=compact.contains("QTREAL")
                val demo=VisionHeader644.account(header.contains("QTDEMO"),ocrReal,native!=null)
                val m5=lines.any{it.text.trim().equals("M5",true) && (it.boundingBox?.centerY() ?: 0) in (h*.19).toInt()..(h*.74).toInt()}
                val percentages=lines.filter{val y=it.boundingBox?.centerY() ?: 0;y in (h*.77).toInt()..(h*.845).toInt()}
                  .flatMap{Regex("""(?<!\d)(\d{1,3})\s*%""").findAll(it.text).mapNotNull{m->m.groupValues[1].toIntOrNull()}.toList()}.distinct()
                val displayedPayout=VisionHeader644.payout(percentages.singleOrNull(),native?.payout)
                val payout=displayedPayout==92
                val ocrPair=lines.filter{val box=it.boundingBox;box!=null && box.centerY() in (h*.12).toInt()..(h*.20).toInt() && box.centerX()<bitmap.width*.65}
                  .mapNotNull{Regex("""[A-Z]{3}/[A-Z]{3}(?: OTC)?""").find(it.text)?.value}.distinct().singleOrNull()
                val pair=VisionHeader644.pair(ocrPair,native?.pair)
                val covered=compact.contains("CALCULATOR") || compact.contains("TRANZACȚIIFINALIZATE") || compact.contains("TRADEACTIV")
                if(!demo || !m5 || !payout || covered)bridge.invalidate()
                val menu=native?.menu==true || lines.any{it.text.trim().equals("Valute",true)||it.text.trim().equals("Currencies",true)}
                val rotationChart=m5 || native?.chart==true
                val visualLabels=lines.mapNotNull{l->l.boundingBox?.let{b->RotationEvidence645.VisualLabel(l.text,b.left.toFloat()/bitmap.width,b.top.toFloat()/h,b.right.toFloat()/bitmap.width,b.bottom.toFloat()/h)}}
                val hint=RotationEvidence645.readPositionHint(visualLabels)
                val badge=RotationEvidence645.bluePositionBadge(bitmap.width,h,bitmap::getPixel)
                val marker=visualLabels.any{it.top>=.19 && it.bottom<=.69 && Regex("""(?:[$]\s*\d|\d\s*USD)""",RegexOption.IGNORE_CASE).containsMatchIn(it.text)}
                val positive=badge || marker || hint.positive!=null || native?.positive==true || (native?.count ?: 0)>0
                if(positive){externalPauseUntil=now+315000L;quietAt=0;quietFirst=0}
                if(!menu){
                  val safe=demo && !covered && native?.chart==true && RotationEvidence645.quiet(hint.tabSeen || native.footer,positive,marker,native.balance,native.stake,native.count)
                  if(safe && now>=externalPauseUntil && !pilotDone){
                    val key=pair.toString()+"|"+native?.balance+"|"+native?.stake
                    if(key!=quietKey || quietAt>0 && now-quietAt>5000L){quietKey=key;quietFirst=now;quietAt=0}
                    if(quietFirst==0L)quietFirst=now
                    if(now-quietFirst>=1500L)quietAt=now
                  }else {quietAt=0;quietFirst=0;quietKey=""}
                }else if(!demo || positive || pilotDone){quietAt=0;quietFirst=0}
                if(!demo || ocrReal){quietAt=0;quietFirst=0;quietKey=""}
                val canRotate=auto && !pilotDone && now>=externalPauseUntil
                if(!selecting && (!demo || !rotationChart || covered || pair==null || displayedPayout==null)){
                  if(compact.contains("QTREAL") || covered)rotation.invalidate() else rotation.missed(now)
                }
                val remaining=if(demo && rotationChart && !covered && !menu && pair!=null && displayedPayout!=null)
                  rotation.confirmed(pair,now,displayedPayout) else null
                fun rotationLine():String{
                  if(!canRotate)return "ROT PAUZĂ"
                  if(pair==null || displayedPayout==null)return "ROT: PERECHE/PAYOUT NECITIT"
                  if(native==null)return "ROT: ANTET ACCESIBILITATE NECITIT"
                  if(!RotationEvidence645.canNavigate(pilotDone,native.count,positive,quietAt,now,false))return "ROT: VERIFIC GRAFIC LIBER"
                  if(remaining==0L && SystemClock.elapsedRealtime()-now in 0L..2500L){
                    bridge.invalidate()
                    val msg=touch?.rotate(pair,rotation,overlayRect(),now,quietAt) ?: "ACCESIBILITATE OPRITĂ"
                    selecting=msg=="LISTĂ VALUTE"
                    return msg
                  }
                  return "ROT "+((remaining ?: 30000L)+999L)/1000L+"s · "+rotation.count()+"/10"
                }
                val text=when{
                  auto && pilotDone -> monitor.ifBlank{"PAUZĂ • ACCESIBILITATE SA"}
                  demo && menu && selecting && canRotate -> VisionDemoTouch.active?.rotate(null,rotation,overlayRect(),now,quietAt) ?: "ACCESIBILITATE SA OPRITĂ"
                  !demo -> if(ocrReal)"QT REAL • STOP" else "QT DEMO NECITIT • OCR/ACC"
                  covered -> "GRAFIC ACOPERIT"
                  !m5 -> if(native?.chart==true)"M5 NECITIT • "+rotationLine() else "M5 / GRAFIC NECITIT"
                  !payout -> "PAYOUT "+(displayedPayout?.toString() ?: "?")+"%\n"+rotationLine()
                  else -> {
                    val c=VisionCalibrationM5.scan(bitmap.width,bitmap.height,bitmap::getPixel)
                    if(c==null){bridge.invalidate();"LUMÂNĂRI NECONFIRMATE\n"+rotationLine()}
                    else {
                      fun color(k:VisionObserverM5.Candle)=if(k.color==VisionObserverM5.Color.GREEN)"VERDE" else "ROȘU"
                      val p1=c.previous;val p2=c.current
                      val labels=lines.mapNotNull{l->l.boundingBox?.let{VisionChartProofM5.Label(l.text,it.centerX(),it.centerY())}}
                      val dayStart=System.currentTimeMillis()/86400000L*86400L
                      val proof=VisionChartProofM5.read(labels,bitmap.width,h,c,dayStart)
                      if(proof==null){
                        bridge.invalidate()
                        "CANDIDATE: "+color(p1)+" / "+color(p2)+"\nCorp: "+p1.body+" / "+p2.body+" px\nANCORĂ / PREȚ NECONFIRMAT\n"+rotationLine()
                      }else{
                        val status=bridge.onFrame(VisionLiveBridgeM5.Chart(proof.pair,proof.brokerSecond,now,
                          true,false,true,92,true,proof.scaleKey,c.previousX,c.currentX,c.halfWidth,
                          (h*.20).toInt(),(h*.70).toInt(),true,proof.ticks,proof.decimals),bitmap.width,h,bitmap::getPixel,trackVirtual=!auto)
                        selecting=false
                        val stats=status.stats
                        val signal=status.confirmed
                        val command=if(auto && !pilotDone && !positive && now>=externalPauseUntil && signal!=null){
                          val v=panel;val pos=IntArray(2);v?.getLocationOnScreen(pos)
                          val overlay=Rect(pos[0],pos[1],pos[0]+(v?.width ?: 0),pos[1]+(v?.height ?: 0))
                          val result=if(native==null || native.pair!=signal.pair || native.payout!=92 || native.count!=0)
                            "ORDIN BLOCAT: DATE NATIVE NECONFIRMATE"
                          else VisionDemoTouch.active?.submit(signal,overlay) ?: "ACCESIBILITATE SA OPRITĂ"
                          pilotDone=VisionDemoTouch.active?.locked() ?: true
                          result
                        }else if(auto && pilotDone)"TRADE ACTIV • AȘTEPT ÎNCHIDEREA" else if(auto)"AUTO DEMO • AȘTEPT SEMNAL" else "VIRTUAL · FĂRĂ APĂSARE"
                        val rot=if(signal!=null || pilotDone)"ROTAȚIE PAUZĂ" else rotationLine()
                        status.message+"\n"+rot+"\n"+color(p1)+" / "+color(p2)+"\nW "+stats.wins+" L "+stats.losses+" D "+stats.draws+" ? "+stats.unknown+"\n"+command
                      }
                    }
                  }
                }
                main.post{if(!stopped)label?.text=text}
              }catch(_:Throwable){main.post{if(!stopped)label?.text="CADRU NECITIT"}}
            }.addOnFailureListener{main.post{if(!stopped)label?.text="OCR NECITIT"}}
            .addOnCompleteListener{bitmap.recycle();handler.post{busy=false}}
        }catch(_:Throwable){bitmap.recycle();busy=false}
      },handler)
    }catch(_:Throwable){stopSelf()}
    return START_NOT_STICKY
  }
  private fun makePanel(){
    val root=LinearLayout(this).apply{
      orientation=LinearLayout.VERTICAL;setPadding(12,8,12,8);setBackgroundColor(Color.rgb(28,39,53))
    }
    root.orientation=LinearLayout.HORIZONTAL
    label=TextView(this).apply{text="AȘTEPT GRAFICUL";setTextColor(Color.WHITE);textSize=10f;maxLines=3;ellipsize=android.text.TextUtils.TruncateAt.END}
    root.addView(label,LinearLayout.LayoutParams(0,-1,1f))
    root.addView(Button(this).apply{text="STOP";textSize=10f;setOnClickListener{stopSelf()}},LinearLayout.LayoutParams((resources.displayMetrics.density*60).toInt(),-1))
    val params=WindowManager.LayoutParams((resources.displayMetrics.density*220).toInt(),(resources.displayMetrics.density*46).toInt(),
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT)
    params.gravity=Gravity.BOTTOM or Gravity.END
    params.y=0
    wm!!.addView(root,params);panel=root
  }
  override fun onDestroy(){
    stopped=true
    try{panel?.let{wm?.removeView(it)}}catch(_:Throwable){}
    try{display?.release();reader?.close();projection?.stop();recognizer.close()}catch(_:Throwable){}
    thread.quitSafely();super.onDestroy()
  }
}
