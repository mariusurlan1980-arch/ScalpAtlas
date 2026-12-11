package com.scalpatlas.reader
import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32,48,32,32)
        }
        root.addView(TextView(this).apply {
            text = "SCALP ATLAS • SCĂRIȚĂ V1.1\n\nAnaliză vizuală locală. Nu trimite ordine.\nDeschide graficul după pornirea capturii."
            textSize = 21f
        })
        root.addView(Button(this).apply {
            text = "Permite macheta"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + packageName)))
            }
        })
        root.addView(Button(this).apply {
            text = "Pornește analiza"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    Toast.makeText(this@MainActivity,"Permite mai întâi macheta",Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val pm = getSystemService(MediaProjectionManager::class.java)
                startActivityForResult(pm.createScreenCaptureIntent(), 42)
            }
        })
        root.addView(Button(this).apply {
            text = "Oprește analiza"
            setOnClickListener { stopService(Intent(this@MainActivity, ReaderService::class.java)) }
        })
        setContentView(root)
    }
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode == 42 && resultCode == RESULT_OK && data != null) {
            startForegroundService(Intent(this,ReaderService::class.java).putExtra("capture",data))
            moveTaskToBack(true)
        }
    }
}
