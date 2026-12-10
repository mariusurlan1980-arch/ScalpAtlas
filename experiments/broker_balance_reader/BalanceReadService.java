package com.scalpatlas.balancereader;
import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.os.SystemClock;
import java.math.BigDecimal;
import java.net.URI;
import java.util.*;
public final class BalanceReadService extends AccessibilityService {
    static volatile Snapshot latest=new Snapshot(null,0);
    static volatile boolean connected=false;
    static final class Snapshot {
        final BigDecimal amount; final long time;
        Snapshot(BigDecimal amount,long time){this.amount=amount;this.time=time;}
    }
    private static boolean verifiedOrigin(String value){
        try {
            String s=value.trim();
            URI uri=new URI(s.contains("://")?s:"https://"+s);
            String host=uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme()) && uri.getUserInfo()==null
                && host!=null && (host.equalsIgnoreCase("pocketoption.com") || host.toLowerCase(Locale.ROOT).endsWith(".pocketoption.com"));
        } catch(Exception e){return false;}
    }
    @Override protected void onServiceConnected(){ connected=true; latest=new Snapshot(null,0); }
    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        if(event==null || !"com.android.chrome".contentEquals(event.getPackageName()==null?"":event.getPackageName())) return;
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null) {latest=new Snapshot(null,0);return;}
        if(!"com.android.chrome".contentEquals(root.getPackageName()==null?"":root.getPackageName())) {root.recycle();latest=new Snapshot(null,0);return;}
        ArrayList<String> labels=new ArrayList<>();
        boolean origin=false;
        ArrayDeque<AccessibilityNodeInfo> queue=new ArrayDeque<>();
        queue.add(root);
        int examined=0;
        try {
            while(!queue.isEmpty() && examined++<1500){
                AccessibilityNodeInfo n=queue.removeFirst();
                try {
                    if(!n.isVisibleToUser()) continue;
                    CharSequence text=n.getText();
                    String id=n.getViewIdResourceName();
                    if("com.android.chrome:id/url_bar".equals(id) && text!=null) origin=!n.isFocused() && verifiedOrigin(text.toString());
                    if(!n.isEditable() && !"com.android.chrome:id/url_bar".equals(id)){
                        CharSequence value=text!=null?text:n.getContentDescription();
                        if(value!=null && value.length()<=100){
                            String clean=value.toString().trim();
                            if(!clean.isEmpty()) labels.add(clean);
                        }
                    }
                    for(int i=n.getChildCount()-1;i>=0;i--){
                        AccessibilityNodeInfo child=n.getChild(i); if(child!=null) queue.addFirst(child);
                    }
                } finally {n.recycle();}
            }
            BigDecimal amount=origin && queue.isEmpty()?DemoBalanceParser.read(labels):null;
            latest=new Snapshot(amount,amount==null?0:SystemClock.elapsedRealtime());
        } catch(RuntimeException e){latest=new Snapshot(null,0);}
        finally {while(!queue.isEmpty()) queue.removeFirst().recycle();}
    }
    @Override public void onInterrupt(){latest=new Snapshot(null,0);}
    @Override public void onDestroy(){connected=false;latest=new Snapshot(null,0);super.onDestroy();}
}
