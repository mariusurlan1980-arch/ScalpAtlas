package ro.atlasone.demo;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.graphics.*;
import android.hardware.HardwareBuffer;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.view.accessibility.*;
import java.util.*;
import java.util.regex.*;

public final class AtlasService extends AccessibilityService {
    public static volatile String message="Robot oprit • activează accesibilitatea";
    private SharedPreferences prefs;
    private final Handler h=new Handler(Looper.getMainLooper());
    private boolean running, capturePending;
    private long pairSince,tradeEnd,rotationRequested,lastCapture,stableFrameAt;
    private String pair="", lastSignalPair="", lastStatus="";
    private Rules.Side lastSignal=Rules.Side.NONE;
    private ClipRecorder recorder;
    private ToneGenerator tone;
    private final Set<String> visited=new HashSet<>();
    private static final Pattern PAIR=Pattern.compile("(?i)^([A-Z]{3})\\s*/\\s*([A-Z]{3})(?:\\s*\\(?OTC\\)?)?$");
    private static final Pattern BUY=Pattern.compile("(?i)^(?:BUY|CUMPĂRAȚI|CUMPARATI|CUMPĂRĂ|CUMPARA|UP|HIGHER)(?:\\s*\\+?\\s*\\d{1,3}%)?$");
    private static final Pattern SELL=Pattern.compile("(?i)^(?:SELL|VINDEȚI|VINDETI|VINDE|DOWN|LOWER)(?:\\s*\\+?\\s*\\d{1,3}%)?$");
    private static final Pattern PERCENT=Pattern.compile("(?<![\\d.])(?:\\+\\s*)?(\\d{1,3})\\s*%");
    private static final Pattern ACTIVE=Pattern.compile("(?i)^(?:poziții deschise|pozitii deschise|tranzacții deschise|tranzactii deschise|open trades|open positions)\\s*[:(]?\\s*([1-9]\\d*)\\)?$");
    private static final Pattern EXPIRY=Pattern.compile("(?i)^(?:00:03:00|0:03:00|3\\s*(?:min|minute)|180\\s*(?:s|sec))$");
    private static final Pattern M5=Pattern.compile("(?i)^(?:M5|5\\s*(?:m|min))$");
    private static final Pattern LIST=Pattern.compile("(?i)^(?:Valute|Monede|Currencies|Currency|Instrumente|Assets)$");
    private final Runnable loop=new Runnable(){@Override public void run(){try{tick();}catch(Exception e){set("BLOCAT • "+e.getClass().getSimpleName());}finally{if(running)h.postDelayed(this,450);}}};
    @Override protected void onServiceConnected(){
        super.onServiceConnected();prefs=getSharedPreferences("atlas",MODE_PRIVATE);
        // Never start automatically after service restart. Persist prior expiry.
        prefs.edit().putBoolean("enabled",false).apply();
        tradeEnd=prefs.getLong("holdUntil",0);pairSince=SystemClock.elapsedRealtime();
        running=true;try{tone=new ToneGenerator(AudioManager.STREAM_MUSIC,65);}catch(Exception ignored){}
        set("Pregătit • pornește din ATLAS ONE");h.post(loop);
    }
    private void set(String s){message=s;lastStatus=s;}
    @Override public void onAccessibilityEvent(AccessibilityEvent e){}
    @Override public void onInterrupt(){stopRobot("Oprit");}
    @Override public void onDestroy(){running=false;h.removeCallbacksAndMessages(null);stopRobot("Serviciu oprit");if(tone!=null)tone.release();super.onDestroy();}
    private void stopRobot(String s){if(prefs!=null)prefs.edit().putBoolean("enabled",false).apply();if(recorder!=null){recorder.finish(true);recorder=null;}set(s);}
    private static class Label {
        final AccessibilityNodeInfo n;final String value;final Rect r;
        Label(AccessibilityNodeInfo n,String value,Rect r){this.n=n;this.value=value;this.r=r;}
    }
    private class Screen {
        String pkg="";int window=-1,w,h;boolean demo,m5,expiry,active,list;
        String pair="";Label pairNode,buy,sell;int payout=-1;List<Label> labels=new ArrayList<>();
    }
    private Screen read(){
        Screen s=new Screen();AccessibilityNodeInfo root=getRootInActiveWindow();if(root==null)return s;
        s.pkg=root.getPackageName()==null?"":root.getPackageName().toString();s.window=root.getWindowId();
        if(!Rules.allowedPackage(s.pkg))return s;
        android.util.DisplayMetrics dm=new android.util.DisplayMetrics();
        ((WindowManager)getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);s.w=dm.widthPixels;s.h=dm.heightPixels;
        if(s.w<300||s.h<600||s.w>s.h)return s;
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(root);int count=0;boolean incomplete=false;
        while(!q.isEmpty()){
            if(++count>650){incomplete=true;break;}
            AccessibilityNodeInfo n=q.remove();Rect r=new Rect();n.getBoundsInScreen(r);
            if(n.isVisibleToUser()&&s.pkg.contentEquals(n.getPackageName()==null?"":n.getPackageName())&&r.width()>0&&r.height()>0&&r.left>=0&&r.top>=0&&r.right<=s.w&&r.bottom<=s.h){
                Set<String> vals=new HashSet<>();if(n.getText()!=null)vals.add(norm(n.getText().toString()));if(n.getContentDescription()!=null)vals.add(norm(n.getContentDescription().toString()));
                for(String v:vals)if(!v.isEmpty()&&v.length()<=160)s.labels.add(new Label(n,v,new Rect(r)));
            }
            if(n.getChildCount()>100){incomplete=true;break;}
            for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}
        }
        if(incomplete)return s;
        List<String> all=new ArrayList<>(),header=new ArrayList<>();
        for(Label l:s.labels){all.add(l.value);if(l.r.centerY()<s.h*.28)header.add(l.value);}
        s.demo=Rules.demo(s.pkg,header,all);if(!s.demo)return s;
        List<Label> pairs=new ArrayList<>(),buys=new ArrayList<>(),sells=new ArrayList<>();
        for(Label l:s.labels){
            int y=l.r.centerY();
            if(y<s.h*.32&&PAIR.matcher(l.value).matches()&&l.r.width()<s.w*.75)pairs.add(l);
            if(y<s.h*.70&&M5.matcher(l.value).matches())s.m5=true;
            if(y>s.h*.48&&y<s.h*.87&&EXPIRY.matcher(l.value).matches()&&l.r.centerX()>s.w*.30)s.expiry=true;
            if(y>s.h*.48&&y<s.h*.94&&BUY.matcher(l.value).matches())buys.add(l);
            if(y>s.h*.48&&y<s.h*.94&&SELL.matcher(l.value).matches())sells.add(l);
            if(LIST.matcher(l.value).matches()&&y<s.h*.65)s.list=true;
            if(ACTIVE.matcher(l.value).matches())s.active=true;
        }
        // Positive badge next to the broker's bottom trade tab blocks entry.
        for(Label t:s.labels)if(t.r.centerY()>s.h*.83&&t.value.matches("(?i)^(?:Tranzacții|Tranzactii|Transactions|Trades)$"))
            for(Label n:s.labels)if(n.value.matches("^[1-9]$")&&n.r.width()<=s.w*.08&&n.r.height()<=s.h*.045&&Math.abs(n.r.centerX()-t.r.centerX())<s.w*.14&&Math.abs(n.r.centerY()-t.r.centerY())<s.h*.06)s.active=true;
        s.pairNode=unique(pairs);if(s.pairNode!=null)s.pair=normPair(s.pairNode.value);
        s.buy=unique(buys);s.sell=unique(sells);
        if(s.buy!=null&&s.sell!=null){
            // Exact payout on each independent action control or its clickable ancestor.
            AccessibilityNodeInfo bn=clickable(s.buy.n,s),sn=clickable(s.sell.n,s);
            Rect br=new Rect(),sr=new Rect();
            if(bn!=null&&sn!=null){
                bn.getBoundsInScreen(br);sn.getBoundsInScreen(sr);
                if(!bn.equals(sn)&&!Rect.intersects(br,sr)){
                    int bp=buttonPayout(s.buy,s),sp=buttonPayout(s.sell,s);
                    if(bp==sp&&bp>=0)s.payout=bp;
                }
            }
        }
        return s;
    }
    private static String norm(String x){return x.trim().replaceAll("\\s+"," ");}
    private static String normPair(String x){return norm(x).toUpperCase(Locale.ROOT).replaceAll("\\s*/\\s*","/").replace("(","").replace(")","");}
    private Label unique(List<Label> ls){Label a=null;for(Label l:ls){if(a==null)a=l;else if(!a.value.equalsIgnoreCase(l.value)||Math.abs(a.r.centerX()-l.r.centerX())>8||Math.abs(a.r.centerY()-l.r.centerY())>8)return null;}return a;}
    private int buttonPayout(Label label,Screen s){
        AccessibilityNodeInfo target=clickable(label.n,s);if(target==null)return -1;
        Rect bounds=new Rect();target.getBoundsInScreen(bounds);Set<Integer> nums=new HashSet<>();
        for(Label l:s.labels)if(bounds.contains(l.r.centerX(),l.r.centerY())){
            Matcher m=PERCENT.matcher(l.value);while(m.find())nums.add(Integer.parseInt(m.group(1)));
        }
        return nums.size()==1?nums.iterator().next():-1;
    }
    private AccessibilityNodeInfo clickable(AccessibilityNodeInfo n,Screen s){
        for(int i=0;i<4&&n!=null;i++,n=n.getParent()){
            Rect b=new Rect();n.getBoundsInScreen(b);
            if(b.width()>s.w*.85||b.height()>s.h*.20||b.width()<2||b.height()<2)return null;
            if(n.isClickable()&&n.isEnabled()&&n.isVisibleToUser()&&safeSubtree(n))return n;
        }return null;
    }
    private boolean safeSubtree(AccessibilityNodeInfo n){
        ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(n);int c=0;
        boolean buy=false,sell=false;
        while(!q.isEmpty()){
            if(++c>80)return false;AccessibilityNodeInfo a=q.remove();
            for(CharSequence t:new CharSequence[]{a.getText(),a.getContentDescription()})if(t!=null){
                if(Rules.DEMO.matcher(t).find()||Rules.REAL.matcher(t).find())return false;
                buy|=BUY.matcher(norm(t.toString())).matches();sell|=SELL.matcher(norm(t.toString())).matches();
                if(buy&&sell)return false;
            }
            for(int j=0;j<a.getChildCount();j++){AccessibilityNodeInfo x=a.getChild(j);if(x!=null)q.add(x);}
        }return true;
    }
    private boolean same(Screen a,Screen b){return a.demo&&b.demo&&a.pkg.equals(b.pkg)&&a.window==b.window&&a.pair.equals(b.pair);}
    private boolean allowedNow(){String a=Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);return prefs.getBoolean("enabled",false)&&(a==null||!a.toLowerCase(Locale.ROOT).contains("scalpatlas"));}
    private boolean orderReady(Screen s){return !s.list&&s.buy!=null&&s.sell!=null&&!s.pair.isEmpty()&&Rules.canOrder(s.demo,s.m5,s.expiry,s.payout,s.active||System.currentTimeMillis()<tradeEnd,true);}
    private void tick(){
        long wall=System.currentTimeMillis(),mono=SystemClock.elapsedRealtime();
        if(recorder!=null&&wall>=tradeEnd){String result=recorder.finish(true);recorder=null;set(result+" • 3 MIN");pairSince=mono;}
        if(!allowedNow()){if(recorder!=null){recorder.finish(true);recorder=null;}set("OPRIT • SA trebuie oprit");return;}
        Screen s=read();
        if(!s.demo){if(recorder!=null){recorder.finish(true);recorder=null;}set("BLOCAT • QT DEMO NECONFIRMAT");lastSignal=Rules.Side.NONE;return;}
        if(wall<tradeEnd){
            set("DEMO • "+(recorder==null?"PAUZĂ":"REC")+" "+((tradeEnd-wall+999)/1000)+" s");
            if(recorder!=null&&mono-lastCapture>=500)capture(s,true);
            return;
        }
        if(s.active){set("DEMO • POZIȚIE ACTIVĂ");return;}
        if(s.list&&rotationRequested>0){rotateList(s);return;}
        if(s.pair.isEmpty()||s.list){set("DEMO • deschide graficul");return;}
        if(!s.pair.equals(pair)){pair=s.pair;visited.add(pair);pairSince=mono;lastSignal=Rules.Side.NONE;rotationRequested=0;}
        if(Rules.rotate(mono-pairSince,false)){
            if(rotationRequested!=0&&mono-rotationRequested<5_000){set("DEMO • ROTAȚIE");return;}
            Screen fresh=read();
            if(same(s,fresh)&&fresh.pairNode!=null&&!fresh.list){
                AccessibilityNodeInfo n=clickable(fresh.pairNode.n,fresh);
                if(n!=null&&allowedNow()&&n.performAction(AccessibilityNodeInfo.ACTION_CLICK)){rotationRequested=mono;set("DEMO • ROTAȚIE");return;}
            }
            set("DEMO • selector pereche necitit");pairSince=mono;return;
        }
        if(!orderReady(s)){set("DEMO • verifică M5, 3 min, payout ≥92%");lastSignal=Rules.Side.NONE;return;}
        set("DEMO • "+pair+" • "+((Rules.ROTATION_MS-(mono-pairSince)+999)/1000)+" s");
        if(mono-lastCapture>=650)capture(s,false);
    }
    private void rotateList(Screen s){
        Screen f=read();if(!f.demo||!f.list||!f.pkg.equals(s.pkg)||f.window!=s.window||!allowedNow()){set("BLOCAT • selector neconfirmat");return;}
        Label selected=null;List<Label> rows=new ArrayList<>();
        for(Label l:f.labels)if(PAIR.matcher(l.value).matches()&&l.r.centerY()>f.h*.16&&l.r.centerY()<f.h*.92&&!normPair(l.value).equals(pair))rows.add(l);
        rows.sort(Comparator.comparingInt(a->a.r.top));
        for(Label l:rows)if(!visited.contains(normPair(l.value))){selected=l;break;}
        if(selected==null&&!rows.isEmpty()){visited.clear();visited.add(pair);selected=rows.get(0);}
        if(selected!=null){
            AccessibilityNodeInfo target=clickable(selected.n,f);
            if(target!=null&&allowedNow()&&target.performAction(AccessibilityNodeInfo.ACTION_CLICK)){rotationRequested=0;pairSince=SystemClock.elapsedRealtime();set("DEMO • pereche nouă");return;}
        }
        set("DEMO • lista nu poate fi rotită în siguranță");
    }
    private void capture(Screen original,boolean record){
        if(capturePending)return;capturePending=true;lastCapture=SystemClock.elapsedRealtime();
        try {takeScreenshot(Display.DEFAULT_DISPLAY,getMainExecutor(),new TakeScreenshotCallback(){
            @Override public void onSuccess(ScreenshotResult result){
                capturePending=false;HardwareBuffer hb=result.getHardwareBuffer();Bitmap frame=null;
                try{
                    Screen fresh=read();
                    if(!allowedNow()||!same(original,fresh)){
                        if(record&&recorder!=null){recorder.finish(true);recorder=null;}return;
                    }
                    Bitmap hardware=Bitmap.wrapHardwareBuffer(hb,result.getColorSpace());
                    if(hardware==null)return;
                    frame=hardware.copy(Bitmap.Config.ARGB_8888,false);hardware.recycle();
                    if(frame==null)return;
                    if(record){if(recorder!=null&&!recorder.frame(frame,System.currentTimeMillis())){recorder.finish(false);recorder=null;set("DEMO • REC EROARE");}return;}
                    if(!orderReady(fresh))return;
                    Rules.Side side=detect(frame,fresh);
                    long now=SystemClock.elapsedRealtime();
                    if(side==Rules.Side.NONE){lastSignal=side;return;}
                    // Two adjacent samples keep transient single pixels from becoming orders.
                    if(side==lastSignal&&fresh.pair.equals(lastSignalPair)&&now-stableFrameAt<1600)execute(fresh,frame,side);
                    else{lastSignal=side;lastSignalPair=fresh.pair;stableFrameAt=now;}
                }catch(Exception e){set("DEMO • captură indisponibilă");}finally{if(frame!=null)frame.recycle();hb.close();}
            }
            @Override public void onFailure(int error){capturePending=false;lastSignal=Rules.Side.NONE;set("DEMO • captură indisponibilă ("+error+")");}
        });}catch(Exception e){capturePending=false;set("DEMO • captură indisponibilă");}
    }
    private Rules.Side detect(Bitmap bmp,Screen s){
        // Narrow crop: excludes payout controls, right price scale, top account selector.
        if(bmp.getWidth()!=s.w||bmp.getHeight()!=s.h)return Rules.Side.NONE;
        int left=(int)(s.w*.045),right=(int)(s.w*.88),top=(int)(s.h*.20);
        int bottom=Math.min((int)(s.h*.67),Math.min(s.buy.r.top,s.sell.r.top)-s.h/18);
        if(bottom-top<80)return Rules.Side.NONE;
        int w=right-left,hh=bottom-top;int[] p=new int[w*hh];bmp.getPixels(p,0,w,left,top,w,hh);
        return Rules.signal(CandleReader.read(p,w,hh));
    }
    private void execute(Screen s,Bitmap frame,Rules.Side side){
        Screen f=read();if(!same(s,f)||!allowedNow()||!orderReady(f)||recorder!=null)return;
        Label label=side==Rules.Side.BUY?f.buy:f.sell;AccessibilityNodeInfo target=clickable(label.n,f);if(target==null){set("DEMO • buton neconfirmat");return;}
        ClipRecorder r=new ClipRecorder(this);
        if(!r.start(frame.getWidth(),frame.getHeight())||!r.frame(frame,System.currentTimeMillis())){r.finish(false);set("DEMO • REC indisponibil, fără intrare");return;}
        // Recheck immediately after recorder preparation. Never use a cached tap coordinate.
        Screen latest=read();if(!same(f,latest)||!orderReady(latest)||!allowedNow()){r.finish(false);return;}
        label=side==Rules.Side.BUY?latest.buy:latest.sell;target=clickable(label.n,latest);
        if(target==null){r.finish(false);return;}
        long end=System.currentTimeMillis()+Rules.TRADE_MS;
        // A crash or uncertain click must not allow a second order before expiry.
        if(!prefs.edit().putLong("holdUntil",end).commit()){r.finish(false);return;}
        tradeEnd=end;recorder=r;
        boolean dispatched=target.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        if(dispatched){if(tone!=null&&prefs.getBoolean("beep",true))tone.startTone(ToneGenerator.TONE_PROP_BEEP,220);set("DEMO • "+side+" • REC");}
        else {set("DEMO • apăsare neconfirmată • pauză 3 min");}
        lastSignal=Rules.Side.NONE;
    }
}
