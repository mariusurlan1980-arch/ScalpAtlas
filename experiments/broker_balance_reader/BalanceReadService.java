package com.scalpatlas.balancereader;
import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.os.SystemClock;
import java.math.BigDecimal;
import java.util.*;

public final class BalanceReadService extends AccessibilityService {
    static volatile Snapshot latest=new Snapshot(null,0);
    static volatile boolean connected=false;
    static final class Snapshot {
        final BigDecimal amount; final long time;
        Snapshot(BigDecimal amount,long time){this.amount=amount;this.time=time;}
    }
    private SharedPreferences prefs;
    private String selected="";
    private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->{
        if("broker".equals(k)) configure();
    };
    private void configure(){
        selected=prefs.getString("broker","");
        latest=new Snapshot(null,0);
        AccessibilityServiceInfo info=getServiceInfo();
        if(info!=null){
            info.packageNames=new String[]{selected.isEmpty()?getPackageName():selected};
            setServiceInfo(info);
        }
    }
    @Override protected void onServiceConnected(){
        prefs=getSharedPreferences("reader",MODE_PRIVATE);
        prefs.registerOnSharedPreferenceChangeListener(listener);
        configure(); connected=true;
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        if(event==null || selected.isEmpty() || !selected.contentEquals(event.getPackageName()==null?"":event.getPackageName())) return;
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null){latest=new Snapshot(null,0);return;}
        if(!selected.contentEquals(root.getPackageName()==null?"":root.getPackageName())){root.recycle();latest=new Snapshot(null,0);return;}
        DisplayMetrics dm=new DisplayMetrics();
        ((WindowManager)getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
        if(dm.widthPixels>=dm.heightPixels){root.recycle();latest=new Snapshot(null,0);return;}
        // Header only: derived from 686x1536 portrait screenshot.
        Rect region=new Rect((int)(dm.widthPixels*.54),(int)(dm.heightPixels*.045),
            (int)(dm.widthPixels*.83),(int)(dm.heightPixels*.108));
        ArrayList<HeaderPart> parts=new ArrayList<>();
        ArrayDeque<AccessibilityNodeInfo> queue=new ArrayDeque<>();
        queue.add(root);
        int examined=0;
        try {
            while(!queue.isEmpty() && examined++<1500){
                AccessibilityNodeInfo n=queue.removeFirst();
                try {
                    if(!n.isVisibleToUser()) continue;
                    Rect bounds=new Rect(); n.getBoundsInScreen(bounds);
                    if(!Rect.intersects(region,bounds)) continue;
                    if(!n.isEditable() && region.contains(bounds) && !bounds.isEmpty()){
                        CharSequence value=n.getText()!=null?n.getText():n.getContentDescription();
                        if(value!=null && value.length()<=100){
                            String clean=value.toString().trim().replaceAll("\\s+"," ");
                            if(!clean.isEmpty()) parts.add(new HeaderPart(clean,bounds));
                        }
                    }
                    for(int i=n.getChildCount()-1;i>=0;i--){
                        AccessibilityNodeInfo child=n.getChild(i); if(child!=null) queue.addFirst(child);
                    }
                } finally {n.recycle();}
            }
            BigDecimal amount=queue.isEmpty()?parseHeader(parts,dm.heightPixels):null;
            latest=new Snapshot(amount,amount==null?0:SystemClock.elapsedRealtime());
        } catch(RuntimeException e){latest=new Snapshot(null,0);}
        finally {while(!queue.isEmpty()) queue.removeFirst().recycle();}
    }
    private static final class HeaderPart {
        final String text; final Rect bounds;
        HeaderPart(String t,Rect b){text=t;bounds=b;}
    }
    private static BigDecimal parseHeader(ArrayList<HeaderPart> parts,int height){
        // Reject account ambiguity, never treat a standalone amount as a balance.
        for(HeaderPart p:parts) if(p.text.toLowerCase(Locale.ROOT).contains("real")) return null;
        Set<BigDecimal> values=new HashSet<>();
        for(HeaderPart p:parts){
            BigDecimal v=DemoBalanceParser.read(Collections.singletonList(p.text));
            if(v!=null) values.add(v);
            if(!p.text.matches("(?i)QT\\s+Demo(?:\\s+USD)?")) continue;
            boolean usd=p.text.toUpperCase(Locale.ROOT).endsWith("USD");
            for(HeaderPart q:parts) if(q.text.equalsIgnoreCase("USD") &&
                Math.abs(q.bounds.centerY()-p.bounds.centerY())<height*.009 &&
                q.bounds.centerX()>p.bounds.centerX()) usd=true;
            if(!usd) continue;
            for(HeaderPart q:parts){
                if(q.bounds.centerY()<=p.bounds.centerY() || q.bounds.centerY()-p.bounds.centerY()>height*.045) continue;
                v=DemoBalanceParser.read(Arrays.asList("QT Demo USD",q.text));
                if(v!=null) values.add(v);
            }
        }
        return values.size()==1?values.iterator().next():null;
    }
    @Override public void onInterrupt(){latest=new Snapshot(null,0);}
    @Override public void onDestroy(){
        if(prefs!=null)prefs.unregisterOnSharedPreferenceChangeListener(listener);
        connected=false;latest=new Snapshot(null,0);super.onDestroy();
    }
}
