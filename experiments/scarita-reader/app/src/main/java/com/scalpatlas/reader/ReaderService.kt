package com.scalpatlas.reader

import android.app.*
import android.content.Intent
import android.graphics.*
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.ToneGenerator
import android.media.AudioManager
import android.media.projection.*
import android.os.*
import android.util.Base64
import android.view.*
import android.webkit.*
import android.widget.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.scalpatlas.app.ScaritaMotor
import org.json.JSONObject
import java.io.ByteArrayOutputStream

class ReaderService : Service() {
    private val ui = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var panel: LinearLayout? = null
    private var status: TextView? = null
    private var web: WebView? = null
    private var ready = false
    private var busy = false
    private var stopped = false
    private var last = 0L
    private var payout: Int? = null
    private var pair: String? = null
    private var start = 0L
    private var watching = false
    private var lastSignal: String? = null
    private var tone: ToneGenerator? = null
    private val ocr = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val wm get() = getSystemService(WINDOW_SERVICE) as WindowManager
    override fun onBind(intent: Intent?) = null
    @Suppress("DEPRECATION")
    override fun onStartCommand(intent: Intent?, flags: Int, id: Int): Int {
        if (projection != null) return START_NOT_STICKY
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("reader","Analiză locală",NotificationManager.IMPORTANCE_LOW))
        startForeground(12,Notification.Builder(this,"reader")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("Scalp Atlas • captură activă")
            .setContentText("Analiză locală, fără ordine").build())
        val capture = intent?.getParcelableExtra<Intent>("capture") ?: run { stopSelf(); return START_NOT_STICKY }
        try {
            tone = ToneGenerator(AudioManager.STREAM_MUSIC,65)
            val layout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(12,4,4,4)
                setBackgroundColor(Color.rgb(25,34,48))
            }
            status = TextView(this).apply { text="SA • AȘTEPT GRAFIC";textSize=13f;setTextColor(Color.WHITE) }
            layout.addView(status)
            layout.addView(Button(this).apply { text="X";setOnClickListener { stopSelf() } })
            panel = layout
            wm.addView(layout,WindowManager.LayoutParams(-2,-2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT).apply {
                    gravity=Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                })
            web = WebView(this).apply {
                settings.javaScriptEnabled=true
                settings.allowFileAccess=false
                settings.allowContentAccess=false
                settings.blockNetworkLoads=true
                addJavascriptInterface(Bridge(),"AndroidBridge")
                webViewClient=object:WebViewClient(){
                    override fun shouldOverrideUrlLoading(view:WebView?, request:WebResourceRequest?)=true
                }
                loadUrl("file:///android_asset/observer.html")
            }
            val metrics=android.util.DisplayMetrics()
            wm.defaultDisplay.getRealMetrics(metrics)
            val w=metrics.widthPixels;val h=metrics.heightPixels
            val pm=getSystemService(MediaProjectionManager::class.java)
            val p=pm.getMediaProjection(Activity.RESULT_OK,capture) ?: error("No projection")
            projection=p
            p.registerCallback(object:MediaProjection.Callback(){
                override fun onStop(){stopSelf()}
            },ui)
            val ir=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2)
            reader=ir
            ir.setOnImageAvailableListener({ r -> frame(r,w,h) },ui)
            display=p.createVirtualDisplay("ScalpReader",w,h,metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,ir.surface,null,ui)
        }catch(e:Exception){stopSelf()}
        return START_NOT_STICKY
    }
    private fun show(s:String){ status?.text="SA • "+s }
    private fun frame(r:ImageReader,w:Int,h:Int){
        val im=r.acquireLatestImage() ?: return
        val now=SystemClock.elapsedRealtime()
        if(stopped||!ready||busy||now-last<1500){im.close();return}
        busy=true;last=now
        val bitmap=try{
            val p=im.planes[0];val padded=p.rowStride/p.pixelStride
            val b=Bitmap.createBitmap(padded,h,Bitmap.Config.ARGB_8888)
            b.copyPixelsFromBuffer(p.buffer)
            if(padded==w)b else Bitmap.createBitmap(b,0,0,w,h).also{b.recycle()}
        }catch(e:Exception){busy=false;return}finally{im.close()}
        // Mask our own overlay before OCR/candle extraction.
        panel?.let { v ->
            val loc=IntArray(2);v.getLocationOnScreen(loc)
            Canvas(bitmap).drawRect(loc[0].toFloat(),loc[1].toFloat(),(loc[0]+v.width).toFloat(),
                (loc[1]+v.height).toFloat(),Paint().apply{color=Color.BLACK})
        }
        ocr.process(InputImage.fromBitmap(bitmap,0)).addOnSuccessListener{ result ->
            if(stopped){bitmap.recycle();busy=false;return@addOnSuccessListener}
            val lines=result.textBlocks.flatMap{it.lines}.map{it.text}
            val pairRegex=Regex("(?i)\\b[A-Z]{3}\\s*/\\s*[A-Z]{3}\\b")
            val pairs=lines.flatMap{line->pairRegex.findAll(line).map{it.value.replace(" ","").uppercase()}.toList()}.distinct()
            val foundPair=pairs.singleOrNull()
            val pctRegex=Regex("(?<![0-9])([0-9]{1,3})(?:[.,]([0-9]+))?\\s*%")
            val labelled=lines.filter{it.contains(Regex("(?i)payout|profit|venit|randament"))}
            val values=labelled.flatMap{line->pctRegex.findAll(line).map{m->
                if(m.groupValues[2].all{it=='0'})m.groupValues[1].toIntOrNull() else null
            }.toList()}.distinct()
            payout=values.singleOrNull()
            if(foundPair!=pair){pair=foundPair;watching=false;start=now;lastSignal=null}
            if(pair==null||payout!=92){
                show(if(pair==null)"PERECHE NECITITĂ" else if(payout==null)"PAYOUT NECITIT" else "PAYOUT RESPINS • SCHIMBĂ")
                watching=false;start=now;lastSignal=null;bitmap.recycle();busy=false
                return@addOnSuccessListener
            }
            try{
                val top=(h*(if(h>=w) .17 else .06)).toInt()
                val bottom=(h*(if(h>=w) .73 else .90)).toInt()
                val crop=Bitmap.createBitmap(bitmap,0,top,w,bottom-top)
                val width=minOf(720,w)
                val scaled=Bitmap.createScaledBitmap(crop,width,maxOf(1,crop.height*width/w),true)
                val out=ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG,90,out)
                if(scaled!==crop)scaled.recycle()
                crop.recycle()
                val url="data:image/jpeg;base64,"+Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP)
                web?.evaluateJavascript("window.observeV1("+JSONObject.quote(url)+")",null)
                ui.postDelayed({if(busy && last==now){show("CADRU EXPIRAT");stopSelf()}},12000)
            }catch(e:Exception){busy=false;show("GRAFIC NECITIBIL")}finally{bitmap.recycle()}
        }.addOnFailureListener{bitmap.recycle();busy=false;show("OCR NECITIT")}
    }
    inner class Bridge {
        @JavascriptInterface fun postMessage(message:String){
            ui.post {
                if(stopped)return@post
                try{
                    val obj=JSONObject(message)
                    if(obj.optString("type")=="READY"){ready=true;return@post}
                    if(obj.optString("type")!="OBS")return@post
                    busy=false
                    val e=obj.optJSONObject("evidence")
                    val now=SystemClock.elapsedRealtime()
                    if(e!=null&&!watching){watching=true;start=now}
                    val limit=if(watching)300000L else 10000L
                    val remaining=(limit-(now-start)).coerceAtLeast(0L)/1000L
                    if(now-start>=limit){show("SCHIMBĂ PERECHEA");lastSignal=null;return@post}
                    val t=when(e?.optString("trend")){
                        "BUY"->ScaritaMotor.Trend.ASC
                        "SELL"->ScaritaMotor.Trend.DESC
                        else->ScaritaMotor.Trend.NONE
                    }
                    val b=e?.optJSONArray("bodies")
                    val d=ScaritaMotor.detectOptical(t,if(b!=null&&b.length()==3)List(3){b.optDouble(it,Double.NaN)}else emptyList(),
                        e?.optDouble("typicalBody",Double.NaN)?:Double.NaN,payout)
                    val side=d.side
                    if(d.action==ScaritaMotor.Action.OBSERVE_SIGNAL&&side!=null){
                        show("OBS "+side+" • L2")
                        if(lastSignal!=side)tone?.startTone(ToneGenerator.TONE_PROP_BEEP,250)
                        lastSignal=side
                    }else{
                        show(if(watching)"SCĂRIȚĂ • AȘTEPT L2 • "+remaining+"s" else "SCAN • "+remaining+"s")
                        lastSignal=null
                    }
                }catch(e:Exception){busy=false;show("CITIRE NECONFIRMATĂ")}
            }
        }
    }
    override fun onDestroy(){
        stopped=true
        ui.removeCallbacksAndMessages(null)
        try{display?.release()}catch(_:Exception){}
        try{reader?.close()}catch(_:Exception){}
        try{projection?.stop()}catch(_:Exception){}
        try{panel?.let{wm.removeView(it)}}catch(_:Exception){}
        try{web?.removeJavascriptInterface("AndroidBridge");web?.destroy()}catch(_:Exception){}
        try{tone?.release();ocr.close()}catch(_:Exception){}
        super.onDestroy()
    }
}
