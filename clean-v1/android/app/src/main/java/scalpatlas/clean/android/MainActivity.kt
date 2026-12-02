package scalpatlas.clean.android
import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.provider.Settings
import android.widget.*
class MainActivity:Activity(){
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,32,24,24)}
        box.addView(TextView(this).apply{text="SCALP ATLAS CLEAN V1\nExclusiv QT Demo · 92%";textSize=24f})
        box.addView(TextView(this).apply{text="Etapă internă: rotație și ordine QT Demo. AUTO BUY/SELL pornește dezactivat. Activează accesibilitatea numai pentru test.";textSize=16f})
        box.addView(Button(this).apply{text="Accesibilitate";setOnClickListener{startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}})
        val status=TextView(this).apply{textSize=16f}
        box.addView(status)
        fun refresh(){status.text=CleanService.overlayState}
        box.addView(Button(this).apply{text="REFĂ SUPRAPUNEREA";setOnClickListener{
            if(!CleanService.requestOverlay()) status.text="Serviciul Android nu este conectat"
            else {status.text="Verific macheta";status.postDelayed({refresh()},1500L)}
        }})
        refresh()
        status.postDelayed({refresh()},1500L)
        setContentView(box)
    }
}