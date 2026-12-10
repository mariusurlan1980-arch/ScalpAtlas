package com.scalpatlas.balancereader;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.widget.*;
import android.graphics.Color;
public final class ReaderActivity extends Activity {
    private TextView result;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(24*getResources().getDisplayMetrics().density); l.setPadding(p,p,p,p);
        TextView title=new TextView(this); title.setText("SCALP ATLAS • SOLD DEMO"); title.setTextSize(24); l.addView(title);
        TextView help=new TextView(this); help.setText("Activează serviciul de citire. Deschide Pocket Option în Chrome, cu bara de adresă vizibilă și QT Demo USD selectat. Revino aici. Modulul nu apasă butoane, nu trimite date și nu modifică mize."); help.setTextSize(16); l.addView(help);
        Button settings=new Button(this); settings.setText("Activează citirea în setări"); settings.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))); l.addView(settings);
        result=new TextView(this); result.setTextSize(25); l.addView(result);
        Button refresh=new Button(this); refresh.setText("Verifică ultima citire"); refresh.setOnClickListener(v->show()); l.addView(refresh);
        Button clear=new Button(this); clear.setText("Șterge citirea"); clear.setOnClickListener(v->{BalanceReadService.latest=new BalanceReadService.Snapshot(null,0);show();}); l.addView(clear);
        setContentView(l);
    }
    @Override protected void onResume(){super.onResume();show();}
    private void show(){
        BalanceReadService.Snapshot s=BalanceReadService.latest;
        long age=SystemClock.elapsedRealtime()-s.time;
        if(!BalanceReadService.connected || s.amount==null || age<0 || age>30000){
            result.setText("SOLD NECONFIRMAT"); result.setTextColor(Color.DKGRAY);
        } else {
            result.setText(s.amount.toPlainString()+" USD\nUltima citire: acum "+age/1000+" sec."); result.setTextColor(Color.rgb(0,110,60));
        }
    }
}
