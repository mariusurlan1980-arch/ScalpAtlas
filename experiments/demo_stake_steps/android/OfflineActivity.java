package com.scalpatlas.offlinecheck;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.widget.*;
import android.view.View;

public final class OfflineActivity extends Activity {
    private TextView result;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int p = (int)(24 * getResources().getDisplayMetrics().density);
        layout.setPadding(p,p,p,p);
        TextView title = new TextView(this);
        title.setText("SCALP ATLAS • TEST OFFLINE");
        title.setTextSize(24);
        layout.addView(title);
        TextView info = new TextView(this);
        info.setText("Date fictive. Nu citește brokerul, nu modifică mize și nu execută tranzacții. Sold inițial simulat: 1.000,00 USD.");
        info.setTextSize(16);
        layout.addView(info);
        result = new TextView(this);
        result.setTextSize(24);
        result.setText("Alege o situație de test");
        add(layout,"Câștig confirmat",100100,300,true);
        add(layout,"Pierdere confirmată",99891,300,true);
        add(layout,"Tranzacție încă deschisă",99891,120,false);
        add(layout,"Expirare fără confirmare",99891,300,false);
        add(layout,"Egalitate confirmată",100000,300,true);
        layout.addView(result);
        setContentView(layout);
    }
    private void add(LinearLayout layout,String label,long after,long elapsed,boolean settled) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(v -> {
            String answer = OfflineBalanceCheck.classify(100000,after,109,elapsed,true,true,settled).name();
            result.setText(answer);
            result.setTextColor("WIN".equals(answer)?Color.rgb(0,120,50):"LOSS".equals(answer)?Color.RED:Color.DKGRAY);
        });
        layout.addView(b);
    }
}
