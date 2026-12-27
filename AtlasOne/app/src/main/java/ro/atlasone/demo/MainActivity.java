package ro.atlasone.demo;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.*;
import android.content.SharedPreferences;

public final class MainActivity extends Activity {
    private final Handler timer=new Handler(Looper.getMainLooper());
    private TextView status; private Button start;
    private SharedPreferences prefs;
    private final Runnable refresh=new Runnable(){public void run(){
        status.setText(AtlasService.message);
        start.setText(prefs.getBoolean("enabled",false)?"OPREȘTE":"PORNEȘTE DEMO");
        timer.postDelayed(this,500);
    }};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences("atlas",MODE_PRIVATE);
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(32,42,32,28);l.setBackgroundColor(Color.rgb(13,23,36));
        TextView title=new TextView(this);title.setText("ATLAS ONE");title.setTextColor(Color.WHITE);title.setTextSize(34);l.addView(title);
        TextView sub=new TextView(this);sub.setText("DEMO  •  M5  •  3 MIN  •  ≥92%");sub.setTextColor(0xff70debc);sub.setTextSize(15);l.addView(sub);
        status=new TextView(this);status.setTextSize(20);status.setTextColor(Color.WHITE);status.setPadding(0,40,0,40);l.addView(status);
        Button access=new Button(this);access.setText("Activează accesibilitatea");access.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));l.addView(access);
        start=new Button(this);start.setOnClickListener(v->{
            if(prefs.getBoolean("enabled",false)){prefs.edit().putBoolean("enabled",false).apply();return;}
            if(checkAnotherService()) {
                Toast.makeText(this,"Oprește serviciul ScalpAtlas înainte de test.",Toast.LENGTH_LONG).show();return;
            }
            new android.app.AlertDialog.Builder(this).setTitle("Pornește exclusiv Demo")
                .setMessage("Închide orice ordin Demo existent și oprește SA. Ecranul brokerului va fi înregistrat local timp de 3 minute la fiecare intrare. Nu porni dacă ești pe Real.")
                .setNegativeButton("Anulează",null).setPositiveButton("Pornește",(d,w)->{
                    prefs.edit().putBoolean("enabled",true).apply();
                    Toast.makeText(this,"Deschide Pocket Option pe QT Demo.",Toast.LENGTH_LONG).show();
                }).show();
        });l.addView(start);
        Switch beep=new Switch(this);beep.setText("Bip la intrare");beep.setTextColor(Color.WHITE);beep.setChecked(prefs.getBoolean("beep",true));beep.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("beep",on).apply());l.addView(beep);
        TextView note=new TextView(this);note.setText("Rotație 60 s · înregistrări în Filme / AtlasOne.\nSA rămâne separat. Nu utiliza simultan cele două servicii.");note.setPadding(0,26,0,0);note.setTextColor(0xffaebfd0);l.addView(note);
        setContentView(l);
    }
    private boolean checkAnotherService(){
        String s=Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return s!=null&&s.toLowerCase(java.util.Locale.ROOT).contains("scalpatlas");
    }
    @Override protected void onResume(){super.onResume();timer.post(refresh);}
    @Override protected void onPause(){timer.removeCallbacks(refresh);super.onPause();}
}
