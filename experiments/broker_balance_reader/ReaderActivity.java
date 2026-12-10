package com.scalpatlas.balancereader;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.widget.*;
import android.graphics.Color;
import java.util.*;

public final class ReaderActivity extends Activity {
    private TextView result, chosen;
    private static final int[] DEMO_AMOUNTS_CENTS={109,228,475,992,2070,4320,9016,18816,39268,81950};
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(24*getResources().getDisplayMetrics().density); l.setPadding(p,p,p,p);
        TextView title=new TextView(this); title.setText("SCALP ATLAS • SOLD DEMO"); title.setTextSize(24); l.addView(title);
        TextView help=new TextView(this); help.setText("Alege aplicația Pocket Option instalată. Activează serviciul de citire. Deschide aplicația pe QT Demo USD, apoi revino aici. Citim doar zona soldului din dreapta sus. Fără Chrome, fără apăsări și fără transmiterea datelor."); help.setTextSize(16); l.addView(help);
        chosen=new TextView(this); l.addView(chosen);
        Button pick=new Button(this); pick.setText("Alege aplicația Pocket Option"); pick.setOnClickListener(v->choose()); l.addView(pick);
        Button settings=new Button(this); settings.setText("Activează citirea în setări"); settings.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))); l.addView(settings);
        Button open=new Button(this); open.setText("Deschide Pocket Option"); open.setOnClickListener(v->{
            String pkg=getSharedPreferences("reader",MODE_PRIVATE).getString("broker","");
            Intent launch=pkg.isEmpty()?null:getPackageManager().getLaunchIntentForPackage(pkg);
            if(launch!=null)startActivity(launch);else Toast.makeText(this,"Alege întâi aplicația.",Toast.LENGTH_SHORT).show();
        }); l.addView(open);
        result=new TextView(this); result.setTextSize(25); l.addView(result);
        Button refresh=new Button(this); refresh.setText("Verifică ultima citire"); refresh.setOnClickListener(v->show()); l.addView(refresh);
        Button clear=new Button(this); clear.setText("Șterge citirea"); clear.setOnClickListener(v->{BalanceReadService.latest=new BalanceReadService.Snapshot(null,0);show();}); l.addView(clear);
        TextView heading=new TextView(this); heading.setText("10 SUME INDEPENDENTE • QT DEMO"); heading.setTextSize(20); heading.setPadding(0,p,0,8); l.addView(heading);
        TextView note=new TextView(this); note.setText("Valori experimentale salvate. Doar afișare; nu modifică suma din broker și nu execută ordine."); l.addView(note);
        long total=0;
        for(int i=0;i<DEMO_AMOUNTS_CENTS.length;i++){
            int cents=DEMO_AMOUNTS_CENTS[i]; total+=cents;
            TextView row=new TextView(this);
            row.setText(String.format(Locale.US,"%02d     %d.%02d USD",i+1,cents/100,cents%100));
            row.setTextSize(18); row.setPadding(0,8,0,8); l.addView(row);
        }
        TextView sum=new TextView(this); sum.setText(String.format(Locale.US,"Totalul celor 10 valori: %d.%02d USD",total/100,total%100)); sum.setTextSize(16); l.addView(sum);
        ScrollView scroll=new ScrollView(this); scroll.addView(l); setContentView(scroll);
    }
    private void choose(){
        Intent query=new Intent(Intent.ACTION_MAIN); query.addCategory(Intent.CATEGORY_LAUNCHER);
        ArrayList<String> names=new ArrayList<>(), packages=new ArrayList<>();
        for(ResolveInfo ri:getPackageManager().queryIntentActivities(query,0)){
            String name=ri.loadLabel(getPackageManager()).toString();
            String pkg=ri.activityInfo.packageName;
            if(name.toLowerCase(Locale.ROOT).replaceAll("[^a-z]","").contains("pocketoption") && !packages.contains(pkg)){
                names.add(name+" ("+pkg+")"); packages.add(pkg);
            }
        }
        if(names.isEmpty()){new AlertDialog.Builder(this).setMessage("Nu am găsit o aplicație cu numele Pocket Option. Nu folosim Chrome.").setPositiveButton("OK",null).show();return;}
        new AlertDialog.Builder(this).setTitle("Confirmă aplicația instalată")
            .setItems(names.toArray(new String[0]),(d,i)->{
                getSharedPreferences("reader",MODE_PRIVATE).edit().putString("broker",packages.get(i)).apply();
                BalanceReadService.latest=new BalanceReadService.Snapshot(null,0);show();
            }).setNegativeButton("Anulează",null).show();
    }
    @Override protected void onResume(){super.onResume();show();}
    private void show(){
        String pkg=getSharedPreferences("reader",MODE_PRIVATE).getString("broker","");
        chosen.setText(pkg.isEmpty()?"Aplicație neselectată":"Aplicație: "+pkg);
        BalanceReadService.Snapshot s=BalanceReadService.latest;
        long age=SystemClock.elapsedRealtime()-s.time;
        if(!BalanceReadService.connected || s.amount==null || age<0 || age>30000){
            result.setText("SOLD NECONFIRMAT"); result.setTextColor(Color.DKGRAY);
        } else {
            result.setText(s.amount.toPlainString()+" USD\nUltima citire: acum "+age/1000+" sec."); result.setTextColor(Color.rgb(0,110,60));
        }
    }
}
