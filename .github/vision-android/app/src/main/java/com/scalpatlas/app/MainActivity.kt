package com.scalpatlas.app

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import android.graphics.Color

class MainActivity:Activity(){
  private var autoRequested=false
  override fun onCreate(state:Bundle?){
    super.onCreate(state)
    val root=LinearLayout(this).apply{
      orientation=LinearLayout.VERTICAL;setPadding(32,48,32,32);setBackgroundColor(Color.rgb(17,24,39))
    }
    fun line(s:String,size:Float){root.addView(TextView(this).apply{text=s;textSize=size;setTextColor(Color.WHITE);setPadding(0,12,0,12)})}
    root.addView(ImageView(this).apply{setImageResource(R.drawable.sa_icon);layoutParams=LinearLayout.LayoutParams(140,140);contentDescription="Sigla SA"})
    line("SCALP ATLAS · 639",25f)
    line("Calibrare vizuală • numai QT Demo",17f)
    line("Pilot experimental: o singură apăsare automată în QT Demo, numai la semnal confirmat. Rotație 30 s pe pereche 92%. După o probă transmisă, se oprește până la verificare.",15f)
    val auto=CheckBox(this).apply{text="ACTIVEAZĂ O PROBĂ AUTO DEMO";setTextColor(Color.WHITE)}
    root.addView(auto)
    root.addView(Button(this).apply{text="ACCESIBILITATE SA";setOnClickListener{startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}})
    auto.setOnCheckedChangeListener{_,checked->autoRequested=checked}
    root.addView(Button(this).apply{text="PORNEȘTE OBSERVAREA";setOnClickListener{
      if(!Settings.canDrawOverlays(this@MainActivity)){
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+packageName)))
      }else{
        val mgr=getSystemService(MediaProjectionManager::class.java) ?: return@setOnClickListener
        startActivityForResult(mgr.createScreenCaptureIntent(),41)
      }
    }})
    root.addView(Button(this).apply{text="OPREȘTE";setOnClickListener{stopService(Intent(this@MainActivity,VisionService::class.java))}})
    line("Acordă capturarea ecranului complet, apoi deschide graficul M5 în QT Demo. Lasă graficul fără indicatori și fără meniuri.",14f)
    setContentView(root)
  }
  override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
    super.onActivityResult(requestCode,resultCode,data)
    if(requestCode!=41 || resultCode!=RESULT_OK || data==null)return
    startForegroundService(Intent(this,VisionService::class.java).putExtra("code",resultCode).putExtra("data",data).putExtra("auto",autoRequested))
  }
}
