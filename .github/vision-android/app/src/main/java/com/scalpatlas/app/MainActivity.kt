package com.scalpatlas.app
import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import android.graphics.Color
import com.scalpatlas.livealerts.ScalpOverlayService
import com.scalpatlas.livealerts.TouchTestService
class MainActivity:Activity(){
  private var auto647=false
  override fun onCreate(state:Bundle?){
    super.onCreate(state)
    val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(32,48,32,32);setBackgroundColor(Color.rgb(17,24,39))}
    fun line(s:String,size:Float){root.addView(TextView(this).apply{text=s;textSize=size;setTextColor(Color.WHITE);setPadding(0,12,0,12)})}
    root.addView(ImageView(this).apply{setImageResource(R.drawable.sa_icon);layoutParams=LinearLayout.LayoutParams(140,140)})
    line("SCALP ATLAS · 674",25f)
    line("ROTAȚIE 60 s • QT Demo • 92%",19f)
    line("Rotație automată și BUY/SELL opțional: două lumânări M5 de aceeași culoare. Fără praguri de fitil. Miza aleasă manual în broker, fără modificare automată. QT Demo strict.",15f)
    line(TouchTestService.accessDiagnostic(this),14f)
    root.addView(CheckBox(this).apply{text="ACTIVEAZĂ AUTO DEMO";setTextColor(Color.WHITE);setOnCheckedChangeListener{_,checked->auto647=checked}})
    root.addView(Button(this).apply{text="ACCESIBILITATE SA";setOnClickListener{startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}})
    root.addView(Button(this).apply{text="PORNEȘTE ROTAȚIA";setOnClickListener{
      if(!Settings.canDrawOverlays(this@MainActivity))startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+packageName)))
      else {val mgr=getSystemService(MediaProjectionManager::class.java) ?: return@setOnClickListener;startActivityForResult(mgr.createScreenCaptureIntent(),41)}
    }})
    root.addView(Button(this).apply{text="OPREȘTE";setOnClickListener{stopService(Intent(this@MainActivity,ScalpOverlayService::class.java))}})
    line("Selectează capturarea ecranului complet, apoi deschide QT Demo. Nu deschide contul Real.",14f)
    setContentView(root)
  }
  override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
    super.onActivityResult(requestCode,resultCode,data)
    if(requestCode!=41 || resultCode!=RESULT_OK || data==null)return
    startForegroundService(Intent(this,ScalpOverlayService::class.java).setAction(ScalpOverlayService.ACTION_START).putExtra(ScalpOverlayService.EXTRA_RESULT_CODE,resultCode).putExtra(ScalpOverlayService.EXTRA_RESULT_DATA,data).putExtra("auto647",auto647))
  }
}
