package com.scalpatlas.app;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.regex.Pattern;

/** Offline quote observer: no Android, broker or order dependencies. */
public final class CandleForceCore {
    public static final long MAX_GAP_MS = 2500, HORIZON_MS = 180000;
    private static final int MAX_ROWS = 30000;
    // Timer continuity is distinct from strict quote-window continuity.
    private static final long MAX_TIMER_RECOVERY_MS = 6000;
    private static final Pattern DECIMAL = Pattern.compile("[0-9]{1,6}[.,][0-9]{2,9}");
    private final ArrayDeque<Q> history = new ArrayDeque<>();
    private final ArrayList<Pending> pending = new ArrayList<>();
    private final ArrayList<String> rows = new ArrayList<>();
    private String pair = "", lastStatus = "CF • AȘTEPT PREȚ";
    private long identity = -1, nextBaseline = -1;
    private final boolean pressureMode;
    private final boolean dynamicMode;
    private final boolean rapidMode;
    private final boolean rapidWickMode763;
    private boolean opticalOnly756=false;
    public synchronized void observeOnly756(){opticalOnly756=true;freshEntry=null;resetLive();}
    private int opticalSide=0;
    private long opticalAt=-1;
    private boolean pressureIssued=false;
    // Single-use typed notification; the core never submits a broker gesture.
    public static final class LiveEntry {
        public final String instrument,side;
        public final long epoch,tick;
        LiveEntry(String instrument,String side,long epoch,long tick){
            this.instrument=instrument;this.side=side;this.epoch=epoch;this.tick=tick;
        }
    }
    private LiveEntry freshEntry;
    public synchronized LiveEntry takeLiveEntry(String instrument,long epoch,long tick){
        LiveEntry e=freshEntry;
        freshEntry=null;
        return e!=null&&e.instrument.equals(instrument)&&e.epoch==epoch&&e.tick==tick?e:null;
    }

    public synchronized void rejectLiveEntry(LiveEntry entry) {
        if(entry==null||entry.epoch!=identity||!entry.instrument.equals(pair))return;
        for(int i=pending.size()-1;i>=0;i--){
            Pending candidate=pending.get(i);
            if(candidate.entry.tick!=entry.tick)continue;
            event("RESULT",candidate.entry,pair,candidate.side,"UNKNOWN",
                "VIRTUAL_LIVE;HORIZON_S=180;NO_GESTURE");
            pending.remove(i);unknown++;
            pressureIssued=false;resetLive();
        }
    }

    public CandleForceCore(){this(false);}
    public CandleForceCore(boolean pressureMode){this(pressureMode,false);}
    public CandleForceCore(boolean pressureMode,boolean dynamicMode){this(pressureMode,dynamicMode,false);}
    public CandleForceCore(boolean pressureMode,boolean dynamicMode,boolean rapidMode){this(pressureMode,dynamicMode,rapidMode,false);}
    public CandleForceCore(boolean pressureMode,boolean dynamicMode,boolean rapidMode,boolean rapidWickMode763){
        this.pressureMode=pressureMode;this.dynamicMode=dynamicMode;this.rapidMode=rapidMode;this.rapidWickMode763=rapidWickMode763;
    }
    public synchronized long pressureUntil(String instrument,long epoch,long tick) {
        if(!pressureMode || !sampleAlive(instrument,epoch,tick) || pending.isEmpty())return 0;
        return pending.get(pending.size()-1).entry.tick+HORIZON_MS+MAX_GAP_MS;
    }
    // SA723: use only the rightmost filled body in the same capture as the quote.
    // These are screen coordinates, not order-flow volume or broker OHLC.
    public static final long LIVE_SAMPLE_MS=250L;
    public static final long LIVE_SCAN_MS=10000L,LIVE_WATCH_MS=60000L;
    private long livePotentialAt=-1L;
    /** One bounded watch extension, based on fresh early body growth; never an entry. */
    public synchronized long liveWatchDeadline(String instrument,long epoch,long tick,long initialDeadline) {
        if(!pressureMode||pressureIssued||!sampleReady(instrument,epoch,tick)||
            livePotentialAt<initialDeadline-LIVE_SCAN_MS||livePotentialAt>initialDeadline||
            livePotentialAt<0||tick-livePotentialAt<0||tick-livePotentialAt>MAX_GAP_MS)return 0L;
        return initialDeadline+(LIVE_WATCH_MS-LIVE_SCAN_MS);
    }
    public static final class LiveBody {
        public final int side,x,width,open,close,chartHeight;
        public final DynamicLevel dynamic;
        // Scan only: signed count of consecutive closed bodies; MIN_VALUE = unreadable.
        public final int rotationRun744;
        public LiveBody(int side,int x,int width,int open,int close,int chartHeight) {
            this(side,x,width,open,close,chartHeight,null,Integer.MIN_VALUE);
        }
        LiveBody(int side,int x,int width,int open,int close,int chartHeight,DynamicLevel dynamic) {
            this(side,x,width,open,close,chartHeight,dynamic,Integer.MIN_VALUE);
        }
        LiveBody(int side,int x,int width,int open,int close,int chartHeight,DynamicLevel dynamic,int run) {
            this.side=side;this.x=x;this.width=width;this.open=open;this.close=close;this.chartHeight=chartHeight;this.dynamic=dynamic;this.rotationRun744=run;
        }
        double size(){return Math.abs(open-close)/(double)chartHeight;}
    }
    private static int candleColor(int c) {
        int r=(c>>>16)&255,g=(c>>>8)&255,b=c&255;
        return g>=78&&g>r*1.38&&g>b*1.15&&g-r>34?1:
            r>=95&&r>g*1.42&&r>b*1.25&&r-g>34?-1:0;
    }
    /** Crop ends above sentiment/buttons; reject the last group if not a body.
     * The filled close must line up with the live price badge, never fall back
     * to an earlier viable candle. No previous candle values are read. */
    public static LiveBody findLiveBody(int[] px,int w,int h,int badgeY,int rightLimit) {
        return findLiveBody(px,w,h,badgeY,rightLimit,false,false);
    }
    public static LiveBody findLiveBody(int[] px,int w,int h,int badgeY,int rightLimit,boolean rapid) {
        return findLiveBody(px,w,h,badgeY,rightLimit,rapid,false);
    }
    public static LiveBody findLiveBody(int[] px,int w,int h,int badgeY,int rightLimit,boolean rapid,boolean wick756) {
        return findLiveBody(px,w,h,badgeY,rightLimit,rapid,wick756,false);
    }
    public static LiveBody findLiveBody(int[] px,int w,int h,int badgeY,int rightLimit,boolean rapid,boolean wick756,boolean rapidWick763) {
        return findLiveBody(px,w,h,badgeY,rightLimit,rapid,wick756,rapidWick763,false);
    }
    public static LiveBody findDynamicWickBody780(int[] px,int w,int h,int badgeY,int rightLimit) {
        return findLiveBody(px,w,h,badgeY,rightLimit,true,true,false,true);
    }
    public static LiveBody findSequenceWick791(int[] px,int w,int h,int badgeY,int rightLimit) {
        return findLiveBody(px,w,h,badgeY,rightLimit,true,true,false,false,true);
    }
    private static LiveBody findLiveBody(int[] px,int w,int h,int badgeY,int rightLimit,boolean rapid,boolean wick756,boolean rapidWick763,boolean dynamicWick780) {
        return findLiveBody(px,w,h,badgeY,rightLimit,rapid,wick756,rapidWick763,dynamicWick780,false);
    }
    private static LiveBody findLiveBody(int[] px,int w,int h,int badgeY,int rightLimit,boolean rapid,boolean wick756,boolean rapidWick763,boolean dynamicWick780,boolean sequence791) {
        if(px==null||w<240||h<100||px.length!=w*h)return null;
        int left=(int)(w*.40), right=Math.min((int)(w*.91),rightLimit);
        if(right<=left)return null;
        int start=-1,end=-1,side=0,lastStart=-1,lastEnd=-1,lastSide=0;
        for(int x=left;x<=right;x++){
            int green=0,red=0;
            if(x<right)for(int y=0;y<h;y++){
                int c=candleColor(px[y*w+x]);if(c>0)green++;else if(c<0)red++;
            }
            int minPixels=(wick756||rapidWick763)?2:3;
            int dir=green>=minPixels&&green>2*red?1:red>=minPixels&&red>2*green?-1:0;
            if(dir==0||dir!=side){
                if(start>=0){lastStart=start;lastEnd=end;lastSide=side;start=-1;}
            }
            if(dir!=0){if(start<0)start=x;end=x;side=dir;}
        }
        if(lastStart<0)return null;
        int width=lastEnd-lastStart+1;
        if(width<Math.max(3,(int)(w*.005))||width>Math.max(18,(int)(w*.065))||
            lastEnd>=right-1)return null;
        int first=-1,last=-1,run=0,best=0,bestTop=-1,bestBottom=-1;
        for(int y=0;y<h;y++){
            int n=0;
            for(int x=lastStart;x<=lastEnd;x++)if(candleColor(px[y*w+x])==lastSide)n++;
            if(n>=Math.ceil(width*.8)){
                if(run==0)first=y;
                last=y;run++;
                if(run>best){best=run;bestTop=first;bestBottom=last;}
            }else run=0;
        }
        if(best<((wick756||rapidWick763)?2:4)||best>h*.35||bestTop<=0||bestBottom>=h-1)return null;
        int close=lastSide>0?bestTop:bestBottom, open=lastSide>0?bestBottom:bestTop;
        if(Math.abs(close-badgeY)>Math.max(5,h*.025))return null;
        int x=(lastStart+lastEnd)/2;
        ArrayList<Bar> bars=readClosedBars744(px,w,h,lastStart,lastEnd);
        Bar live=readBar(px,w,h,lastStart,lastEnd,lastSide,(wick756||rapidWick763)?2:3);
        DynamicLevel level=live==null?null:sequence791?sequenceWick791(bars,live,open,close,h):dynamicWick780?dynamicWick780(bars,live,open,close,h):rapidWick763?rapidWick763(bars,live,open,close,h):wick756?wickContinuation756(bars,live,open,close,h):rapid?rapidPullback(bars,live,open,close,h):localReversal(bars,live,open,close,h);
        return new LiveBody(lastSide,x,width,open,close,h,level,rotationRun744(bars,live));
    }

    /** Screen Y increases downwards. A zone is a recent, already-confirmed
     * local extreme of closed candles; no staircase or trend is required. */
    public static final class DynamicLevel {
        public final int side;
        public final double level, tolerance, distance;
        public final boolean rejected;
        public final int sequence791;
        DynamicLevel(int side,double level,double tolerance,double distance,boolean rejected){
            this(side,level,tolerance,distance,rejected,0);
        }
        DynamicLevel(int side,double level,double tolerance,double distance,boolean rejected,int sequence791){
            this.side=side;this.level=level;this.tolerance=tolerance;this.distance=distance;this.rejected=rejected;this.sequence791=sequence791;
        }
    }
    static final class Bar {
        final int x,top,bottom,side,bodyTop,bodyBottom;
        Bar(int x,int top,int bottom){this(x,top,bottom,0);}
        Bar(int x,int top,int bottom,int side){this(x,top,bottom,side,top,bottom);}
        Bar(int x,int top,int bottom,int side,int bodyTop,int bodyBottom){this.x=x;this.top=top;this.bottom=bottom;this.side=side;this.bodyTop=bodyTop;this.bodyBottom=bodyBottom;}
        double bodyCenter(){return (bodyTop+bodyBottom)/2d;}
    }
    static DynamicLevel localReversal(java.util.List<Bar> bars,Bar live,int open,int close,int h) {
        if(bars.size()<4||h<=0||live==null||live.bottom<=live.top||
           open<live.top||open>live.bottom||close<live.top||close>live.bottom)return null;
        int from=Math.max(0,bars.size()-24);
        Bar high=null,low=null;
        ArrayList<Integer> ranges=new ArrayList<>(),spaces=new ArrayList<>();
        for(int i=from;i<bars.size();i++){
            Bar b=bars.get(i);if(b.bottom<=b.top)return null;
            ranges.add(b.bottom-b.top);
            if(i>from){int dx=b.x-bars.get(i-1).x;if(dx<=0)return null;spaces.add(dx);}
            if(i==from||i==bars.size()-1)continue;
            Bar a=bars.get(i-1),z=bars.get(i+1);
            if(b.top<a.top&&b.top<z.top)high=b;
            if(b.bottom>a.bottom&&b.bottom>z.bottom)low=b;
        }
        java.util.Collections.sort(ranges);java.util.Collections.sort(spaces);
        double typical=ranges.get(ranges.size()/2),spacing=spaces.get(spaces.size()/2);
        int nearest=live.x-bars.get(bars.size()-1).x;
        if(typical<3||spacing<3||nearest<=0||nearest>2.0*spacing)return null;
        for(int dx:spaces)if(dx>2.1*spacing)return null;
        DynamicLevel buy=touchLocalPivot(low,1,live,open,close,typical,spacing,h);
        DynamicLevel sell=touchLocalPivot(high,-1,live,open,close,typical,spacing,h);
        // If both levels were contacted on this same candle, the order of
        // intrabar extremes is unknown. Do not select a direction by hindsight.
        if(buy!=null&&sell!=null)return null;
        return buy!=null?buy:sell;
    }
    private static DynamicLevel touchLocalPivot(Bar pivot,int side,Bar live,int open,int close,
        double typical,double spacing,int h){
        if(pivot==null||live.x-pivot.x<=0||live.x-pivot.x>8*spacing)return null;
        double level=side>0?pivot.bottom:pivot.top,tol=Math.max(3,typical*.35);
        if(level<0||level>=h)return null;
        int extreme=side>0?live.bottom:live.top;
        double distance=side*(level-extreme);
        // Touch without breaking through the zone.
        if(distance < -tol || distance > tol)return null;
        double openDistance=side*(level-open),closeDistance=side*(level-close);
        if(openDistance < -tol||openDistance>typical*1.25||
           closeDistance < -tol||closeDistance>typical*1.25)return null;
        int wick=side>0?live.bottom-Math.max(open,close):Math.min(open,close)-live.top;
        // A visible rejecting wick plus return away from the contacted extreme.
        // For BUY, extreme is the bottom (larger Y), so extreme-close > 0;
        // for SELL, extreme is top (smaller Y), so -(extreme-close) > 0.
        boolean rejected=wick>=Math.max(2,typical*.05)&&side*(extreme-close)>=Math.max(2,typical*.08);
        return new DynamicLevel(side,level,tol,distance,rejected);
    }
    private static ArrayList<Bar> readClosedBars744(int[] px,int w,int h,int liveStart,int liveEnd) {
        ArrayList<Bar> bars=new ArrayList<>();
        int start=-1,end=-1,dir=0;
        int liveWidth=liveEnd-liveStart+1;
        for(int x=(int)(w*.06);x<=liveStart;x++){
            int green=0,red=0;
            if(x<liveStart)for(int y=0;y<h;y++){
                int color=candleColor(px[y*w+x]);if(color>0)green++;else if(color<0)red++;
            }
            int next=green>=3&&green>2*red?1:red>=3&&red>2*green?-1:0;
            if(start>=0&&(next==0||next!=dir)){
                int width=end-start+1;
                if(width>=Math.max(3,liveWidth*.55)&&width<=liveWidth*1.7){
                    Bar b=readBar(px,w,h,start,end,dir);
                    if(b!=null)bars.add(b);
                }
                start=-1;
            }
            if(next!=0){if(start<0)start=x;end=x;dir=next;}
        }
        return bars;
    }
    // Navigation evidence only. Two latest CLOSED bodies must be consecutive
    // and share a color. Never uses the live body color or authorizes orders.
    static int rotationRun744(java.util.List<Bar> bars,Bar live) {
        if(live==null||bars.size()<2)return Integer.MIN_VALUE;
        int n=bars.size();
        Bar last=bars.get(n-1), prev=bars.get(n-2);
        int gap=live.x-last.x, prior=last.x-prev.x;
        if(gap<3||prior<.65*gap||prior>1.5*gap||last.side==0||prev.side==0)return Integer.MIN_VALUE;
        if(last.side!=prev.side)return 0;
        int count=2;
        for(int i=n-3;i>=0;i--){
            Bar a=bars.get(i),b=bars.get(i+1);
            int dx=b.x-a.x;
            if(a.side!=last.side||dx<.65*gap||dx>1.5*gap)break;
            count++;
        }
        return count*last.side;
    }
    public static long rotationWatchMs744(int run) {
        if(run==Integer.MIN_VALUE||Math.abs(run)<2)return 0;
        return Math.min(5,Math.abs(run))*60000L;
    }
    // SA739: the latest two closed bars must establish a direction. Extend
    // backwards through the contiguous directional run, without a fixed count.
    // The current close must be moving into a moderate retracement.
    private static int rapidDirection739(Bar a,Bar b){
        if(a.bottom<=a.top||b.bottom<=b.top||b.x<=a.x)return 0;
        if(b.top<a.top&&b.bottom<a.bottom)return 1;
        if(b.top>a.top&&b.bottom>a.bottom)return -1;
        return 0;
    }
    static DynamicLevel rapidPullback(java.util.List<Bar> bars,Bar live,int open,int close,int h) {
        if(bars.size()<2||live==null||h<=0||live.bottom<=live.top||
           open<live.top||open>live.bottom||close<live.top||close>live.bottom)return null;
        int n=bars.size(), start=n-2;
        Bar last=bars.get(n-1), previous=bars.get(n-2);
        int trend=rapidDirection739(previous,last);
        int recentSpacing=last.x-previous.x;
        if(trend==0||recentSpacing<3)return null;
        while(start>0){
            Bar a=bars.get(start-1),b=bars.get(start);
            int gap=b.x-a.x;
            if(rapidDirection739(a,b)!=trend||gap<.55*recentSpacing||gap>1.8*recentSpacing)break;
            start--;
        }
        ArrayList<Integer> ranges=new ArrayList<>(), gaps=new ArrayList<>();
        for(int i=start;i<n;i++){
            Bar b=bars.get(i);if(b.bottom<=b.top)return null;
            ranges.add(b.bottom-b.top);
            if(i>start)gaps.add(b.x-bars.get(i-1).x);
        }
        java.util.Collections.sort(ranges);java.util.Collections.sort(gaps);
        double typical=ranges.get(ranges.size()/2),spacing=gaps.get(gaps.size()/2);
        Bar first=bars.get(start);
        int nearest=live.x-last.x;
        if(typical<4||spacing<3||nearest<.55*spacing||nearest>1.8*spacing)return null;
        for(int dx:gaps)if(dx>1.8*spacing||dx<.55*spacing)return null;
        double move=((first.top+first.bottom)-(last.top+last.bottom))/2d;
        // Two clearly displaced bars qualify; longer runs also qualify.
        // Keep a minimum displacement to reject almost-flat pixel noise.
        double minMove=typical*Math.min(1.25,Math.max(.35,.25*(n-start-1)));
        if(trend*move<minMove)return null;
        int extreme=trend>0?live.top:live.bottom;
        double depth=trend*(close-extreme);
        // Screen coordinates: BUY lower means larger Y; SELL higher means smaller Y.
        // Exclude shallow noise, oversize countertrend candles, and already resumed moves.
        if(depth<Math.max(3,typical*.35)||depth>typical*1.20)return null;
        if(trend>0&&close>last.bottom+typical*.20 || trend<0&&close<last.top-typical*.20)return null;
        return new DynamicLevel(trend,extreme,typical,depth,true);
    }
    // SA763: the old rapid engine entered while price was still moving
    // counter-trend. Retain its recent trend and bounded pullback geometry,
    // but measure the true counter-trend extremum (SELL upper wick / BUY lower).
    // Watch unconfirmed pullbacks; a fresh rejection near that extremum is
    // the only signal. Never chase a candle that has already resumed far away.
    static DynamicLevel rapidWick763(java.util.List<Bar> bars,Bar live,int open,int close,int h) {
        if(bars.size()<2||live==null||open<live.top||open>live.bottom||close<live.top||close>live.bottom)return null;
        int n=bars.size(),side=rapidDirection739(bars.get(n-2),bars.get(n-1));
        if(side==0)return null;
        int extreme=side>0?live.bottom:live.top;
        DynamicLevel base=rapidPullback(bars,live,open,extreme,h);
        if(base==null||base.side!=side)return null;
        double departure=side*(extreme-close);
        int wick=side>0?live.bottom-Math.max(open,close):Math.min(open,close)-live.top;
        double minWick=Math.max(2,base.tolerance*.05);
        double maxDeparture=Math.max(4,base.distance*.40);
        if(departure>maxDeparture)return null;
        return new DynamicLevel(side,extreme,base.tolerance,base.distance,wick>=minWick&&departure>=minWick);
    }
    private boolean rapidWickSignal763(Q q,LiveBody b,boolean boundaryUnsafe){
        liveNote="";livePotentialAt=-1L;
        if(boundaryUnsafe||q.payout<92||q.payout>100||b==null||b.dynamic==null||
           b.chartHeight<=0||b.width<3){resetLive();liveNote="RAPID_WICK_WAIT_TREND_PULLBACK_OR_GATE";return false;}
        LiveSample p=live.peekLast();
        if(p!=null&&(p.b.dynamic.side!=b.dynamic.side||q.tick<=p.q.tick||
            q.tick-p.q.tick>MAX_GAP_MS||b.chartHeight!=p.b.chartHeight||
            Math.abs(b.x-p.b.x)>2||Math.abs(b.width-p.b.width)>2||
            Math.abs(b.open-p.b.open)>2||Math.abs(b.dynamic.level-p.b.dynamic.level)>2)){
            resetLive();p=null;
        }
        live.clear();live.addLast(new LiveSample(q,b));
        int side=b.dynamic.side;
        // Two independent fresh frames of the same candle, the latest visibly
        // rejecting the extreme and price now moving WITH the prior trend.
        boolean accepted=p!=null&&q.tick-p.q.tick>=250&&b.dynamic.rejected&&
            side*(p.b.close-b.close)>=1&&q.p.compareTo(p.q.p)*side>0;
        liveNote="RAPID_WICK_SIDE="+side+";DEPTH="+fmt(b.dynamic.distance)+
            ";WICK="+b.dynamic.rejected+";RESUMED="+accepted;
        return accepted;
    }
    private boolean rapidSignal(Q q,LiveBody b,boolean boundaryUnsafe){
        liveNote="";livePotentialAt=-1L;
        if(boundaryUnsafe||q.payout<92||q.payout>100||b==null||b.dynamic==null||
           b.chartHeight<=0||b.width<3||!b.dynamic.rejected){
            resetLive();liveNote="RAPID_WAIT_TREND_PULLBACK_OR_GATE";return false;
        }
        LiveSample p=live.peekLast();
        if(p!=null&&(p.b.dynamic.side!=b.dynamic.side||q.tick<=p.q.tick||
            q.tick-p.q.tick>MAX_GAP_MS||b.chartHeight!=p.b.chartHeight||
            Math.abs(b.x-p.b.x)>2||Math.abs(b.width-p.b.width)>2||
            Math.abs(b.open-p.b.open)>2||Math.abs(b.dynamic.level-p.b.dynamic.level)>2||
            b.dynamic.side*(b.close-p.b.close)<0||q.p.compareTo(p.q.p)*b.dynamic.side>0)){
            resetLive();p=null;
        }
        live.addLast(new LiveSample(q,b));
        while(!live.isEmpty()&&q.tick-live.peekFirst().q.tick>2500)live.removeFirst();
        LiveSample first=live.peekFirst();
        int side=b.dynamic.side;
        boolean accepted=live.size()>=3&&q.tick-first.q.tick>=500&&
            side*(b.close-first.b.close)>=Math.max(2,b.dynamic.tolerance*.08)&&
            q.p.compareTo(first.q.p)*side<0;
        liveNote="RAPID_TREND="+side+";DEPTH="+fmt(b.dynamic.distance)+";SAMPLES="+live.size();
        return accepted;
    }
    // SA756: the latest three closed bodies establish direction; only the
    // live candle with a long wick in the direction of that trend is a signal.
    static DynamicLevel wickContinuation756(java.util.List<Bar> bars,Bar live,int open,int close,int h) {
        if(bars.size()<3||live==null||h<=0||live.side==0||live.top<0||live.bottom>=h)return null;
        int n=bars.size();
        Bar a=bars.get(n-3),b=bars.get(n-2),c=bars.get(n-1);
        int d1=b.x-a.x,d2=c.x-b.x,d3=live.x-c.x;
        int min=Math.min(d1,Math.min(d2,d3)),max=Math.max(d1,Math.max(d2,d3));
        if(min<3||max>1.8*min)return null;
        int side=live.side;
        if(side>0 && !(a.bodyCenter()>b.bodyCenter()&&b.bodyCenter()>c.bodyCenter()))return null;
        if(side<0 && !(a.bodyCenter()<b.bodyCenter()&&b.bodyCenter()<c.bodyCenter()))return null;
        if(side>0&&close>=open||side<0&&close<=open)return null;
        int body=Math.abs(open-close)+1;
        int upper=Math.min(open,close)-live.top,lower=live.bottom-Math.max(open,close);
        if(body<2||upper<0||lower<0)return null;
        int wick=side>0?upper:lower,opposite=side>0?lower:upper;
        if(wick<2*body||opposite>body)return null;
        return new DynamicLevel(side,side>0?live.top:live.bottom,body,wick,true);
    }
    // One fresh optical signal; no numeric price OCR and no timer countdown
    // dependence. The separate executor still verifies M5, 180s, Demo, payout
    // and position state immediately before the single gesture.
    public static final class WickTracker756 {
        private String pair="";
        private long epoch=-1,generation=-1,previousAt=-1,issuedAt=-1;
        private int x=-10000,open=-10000,side=0,count=0,issuedX=-10000,issuedOpen=-10000;
        private void clearSample(){previousAt=-1;count=0;side=0;}
        public synchronized void reset(){clearSample();pair="";epoch=-1;generation=-1;issuedAt=-1;issuedX=-10000;issuedOpen=-10000;}
        public synchronized LiveEntry observe(String instrument,long e,long g,long tick,LiveBody b) {
            if(instrument==null||instrument.isEmpty()){reset();return null;}
            if(!instrument.equals(pair)||epoch!=e||generation!=g){reset();pair=instrument;epoch=e;generation=g;}
            if(b==null||b.dynamic==null||!b.dynamic.rejected||b.side!=b.dynamic.side){clearSample();return null;}
            if(issuedAt>=0&&tick-issuedAt<300000&&Math.abs(issuedX-b.x)<=3&&Math.abs(issuedOpen-b.open)<=3)return null;
            boolean same=previousAt>=0&&tick-previousAt>=250&&tick-previousAt<=2000&&
                side==b.side&&Math.abs(x-b.x)<=3&&Math.abs(open-b.open)<=3;
            if(previousAt>=0&&tick-previousAt<250)return null;
            count=same?count+1:1;
            x=b.x;open=b.open;side=b.side;previousAt=tick;
            if(count<2)return null;
            issuedX=x;issuedOpen=open;issuedAt=tick;
            clearSample();
            return new LiveEntry(instrument,b.side>0?"BUY":"SELL",e,tick);
        }
    }

    // SA780: direction and channel are estimated only from already closed
    // candles. No fixed seven-candle sequence, edge contact or long-wick ratio.
    // A geometrically valid body without a wick is still a valid baseline.
    static DynamicLevel dynamicWick780(java.util.List<Bar> bars,Bar live,int open,int close,int h) {
        if(bars.size()<2||live==null||h<=0||live.side==0||live.top<0||live.bottom>=h||
           live.top>Math.min(open,close)||live.bottom<Math.max(open,close)||
           live.side*(open-close)<=0)return null;
        int n=bars.size(),side=live.side,start=n-2;
        Bar last=bars.get(n-1),prev=bars.get(n-2);
        int spacing=last.x-prev.x,gap=live.x-last.x;
        if(spacing<3||gap<.65*spacing||gap>1.5*spacing||last.side!=side||prev.side!=side||
           side*(prev.bodyCenter()-last.bodyCenter())<1)return null;
        while(start>Math.max(0,n-6)){
            Bar a=bars.get(start-1),b=bars.get(start);
            int dx=b.x-a.x;
            if(a.side!=side||dx<.65*spacing||dx>1.5*spacing||
                side*(a.bodyCenter()-b.bodyCenter())<1)break;
            start--;
        }
        ArrayList<Integer> sizes=new ArrayList<>();
        double sx=0,sy=0,sxx=0,sxy=0;int count=n-start;
        for(int i=start;i<n;i++){
            Bar b=bars.get(i);if(b.bodyBottom<b.bodyTop||b.top>b.bodyTop||b.bottom<b.bodyBottom)return null;
            sizes.add(b.bodyBottom-b.bodyTop+1);
            double x=b.x-last.x,y=b.bodyCenter();
            sx+=x;sy+=y;sxx+=x*x;sxy+=x*y;
        }
        java.util.Collections.sort(sizes);
        double typical=sizes.get(sizes.size()/2),den=count*sxx-sx*sx;
        if(typical<3||den<=0)return null;
        double slope=(count*sxy-sx*sy)/den,intercept=(sy-slope*sx)/count;
        if(-side*slope*spacing<Math.max(1.0,typical*.10))return null;
        double upper=Double.POSITIVE_INFINITY,lower=Double.NEGATIVE_INFINITY;
        for(int i=start;i<n;i++){
            Bar b=bars.get(i);double center=intercept+slope*(b.x-last.x);
            upper=Math.min(upper,b.top-center);lower=Math.max(lower,b.bottom-center);
        }
        // Small symmetric optical tolerance, not an edge-entry requirement.
        double center=intercept+slope*gap,margin=Math.max(2,typical*.25);
        if(live.top<center+upper-margin||live.bottom>center+lower+margin)return null;
        int extremum=side>0?live.top:live.bottom;
        int wick=side*(close-extremum);
        if(wick<0)return null;
        return new DynamicLevel(side,extremum,typical,wick,wick>=Math.max(3,typical*.15));
    }
    // A fresh retreat must be measured on the same live candle, not inferred
    // from an already existing wick. One observation pair, no rebound delay.
    public static final class WickTracker780 {
        private String pair="";
        private long epoch=-1,generation=-1,previousAt=-1,issuedAt=-1;
        private int issuedX=-10000,issuedOpen=-10000;
        private LiveBody previous=null;
        private void clearSample(){previous=null;previousAt=-1;}
        public synchronized void reset(){clearSample();pair="";epoch=-1;generation=-1;issuedAt=-1;issuedX=-10000;issuedOpen=-10000;}
        public synchronized LiveEntry observe(String instrument,long e,long g,long tick,LiveBody b) {
            if(instrument==null||instrument.isEmpty()){reset();return null;}
            if(!instrument.equals(pair)||epoch!=e||generation!=g){reset();pair=instrument;epoch=e;generation=g;}
            if(b==null||b.dynamic==null||b.side!=b.dynamic.side){clearSample();return null;}
            if(issuedAt>=0&&tick-issuedAt<300000&&Math.abs(issuedX-b.x)<=3&&Math.abs(issuedOpen-b.open)<=3)return null;
            if(previousAt>=0&&tick-previousAt<250){if(tick<previousAt)clearSample();return null;}
            LiveBody p=previous;long elapsed=tick-previousAt;
            previous=b;previousAt=tick;
            if(p==null||elapsed>2000||p.side!=b.side||p.chartHeight!=b.chartHeight||
               Math.abs(p.x-b.x)>2||Math.abs(p.width-b.width)>2||Math.abs(p.open-b.open)>2||
               Math.abs(p.dynamic.level-b.dynamic.level)>Math.max(2,b.dynamic.tolerance*.12))return null;
            double delta=Math.max(2,b.dynamic.tolerance*.12);
            if(!b.dynamic.rejected||b.side*(b.close-p.close)<delta||
               b.dynamic.distance-p.dynamic.distance<delta)return null;
            issuedX=b.x;issuedOpen=b.open;issuedAt=tick;clearSample();
            return new LiveEntry(instrument,b.side>0?"BUY":"SELL",e,tick);
        }
    }

    // SA791: first directional candle is a reference. Only live #2–5,
    // with an upper BUY / lower SELL wick at least as long as its filled body.
    // No channel, rebound, close-of-candle or numeric quote requirement.
    static DynamicLevel sequenceWick791(java.util.List<Bar> bars,Bar live,int open,int close,int h) {
        if(live==null||h<=0||live.side==0||live.top<=0||live.bottom>=h-1||
           live.top>Math.min(open,close)||live.bottom<Math.max(open,close)||
           live.side*(open-close)<=0||bars.isEmpty())return null;
        int side=live.side,n=bars.size(),count=1;
        Bar newer=live;
        int spacing=live.x-bars.get(n-1).x;
        if(spacing<3||spacing>h*.25)return null;
        for(int i=n-1;i>=0;i--){
            Bar older=bars.get(i);
            int dx=newer.x-older.x;
            if(dx<.65*spacing||dx>1.5*spacing)return null; // unreadable gap, not a new reference
            if(older.side!=side||side*(older.bodyCenter()-newer.bodyCenter())<=0)break;
            count++;
            if(count>5)return null;
            newer=older;
        }
        if(count<2)return null;
        int body=Math.abs(open-close)+1;
        int wick=side>0?Math.min(open,close)-live.top:live.bottom-Math.max(open,close);
        if(body<2||wick<0)return null;
        return new DynamicLevel(side,side>0?live.top:live.bottom,body,wick,wick>=body,count);
    }
    // A qualified live optical frame can signal immediately. Keep per-pair
    // deduplication through chart rotation, invalid frames and position pause.
    public static final class SequenceTracker791 {
        private static final class Seen791 {
            final long tick; final int x,open,side,index;
            Seen791(long t,LiveBody b){tick=t;x=b.x;open=b.open;side=b.side;index=b.dynamic.sequence791;}
        }
        private final java.util.Map<String,java.util.List<Seen791>> sent=new java.util.HashMap<>();
        public synchronized void reset(){ /* intentionally retain recent signals */ }
        public synchronized LiveEntry observe(String instrument,long e,long g,long tick,LiveBody b) {
            if(instrument==null||instrument.isEmpty()||tick<0||b==null||b.dynamic==null||
               b.side!=b.dynamic.side||!b.dynamic.rejected||
               b.dynamic.sequence791<2||b.dynamic.sequence791>5)return null;
            java.util.List<Seen791> recent=sent.computeIfAbsent(instrument,k->new java.util.ArrayList<>());
            recent.removeIf(x->tick-x.tick>=300000L);
            for(Seen791 a:recent){
                if(a.side==b.side&&a.index==b.dynamic.sequence791)return null;
                if(Math.abs(a.x-b.x)<=3&&Math.abs(a.open-b.open)<=3)return null;
            }
            recent.add(new Seen791(tick,b));
            return new LiveEntry(instrument,b.side>0?"BUY":"SELL",e,tick);
        }
    }

    private static Bar readBar(int[] px,int w,int h,int start,int end,int side) {
        return readBar(px,w,h,start,end,side,3);
    }
    private static Bar readBar(int[] px,int w,int h,int start,int end,int side,int minFilled) {
        int top=h,bottom=-1,filled=0,run=0,best=0,bt=-1,bb=-1;
        int width=end-start+1;
        for(int y=0;y<h;y++){
            int n=0;
            for(int x=start;x<=end;x++)if(candleColor(px[y*w+x])==side)n++;
            if(n>0){top=Math.min(top,y);bottom=y;}
            if(n>=Math.ceil(width*.75)){filled++;run++;if(run>best){best=run;bb=y;bt=y-run+1;}}else run=0;
        }
        if(top<=0||bottom>=h-1||bottom-top<3||bottom-top>h*.55||filled<minFilled)return null;
        return new Bar((start+end)/2,top,bottom,side,bt,bb);
    }

    private static final class LiveSample {
        final Q q;final LiveBody b;
        LiveSample(Q q,LiveBody b){this.q=q;this.b=b;}
    }
    private final ArrayDeque<LiveSample> live=new ArrayDeque<>();
    private String liveNote="";
    private void resetLive(){live.clear();liveNote="";livePotentialAt=-1L;}
    // SA728: four fresh frames, directional body expansion only. No acceleration,
    // previous candles, sentiment, or absolute body-size filter. Experimental Demo.
    // Reversal uses actual close displacement away from the contacted pivot,
    // including the initial retreat while the body retains its original color.
    private double signalProgress(LiveBody b) {
        return dynamicMode && b.dynamic!=null ? -b.dynamic.side*b.close/(double)b.chartHeight : b.size();
    }
    private boolean liveSignal(Q q,LiveBody b,boolean boundaryUnsafe,boolean earlyConfirmed) {
        if(rapidWickMode763)return rapidWickSignal763(q,b,boundaryUnsafe);
        if(rapidMode)return rapidSignal(q,b,boundaryUnsafe);
        liveNote="";livePotentialAt=-1L;
        // The caller independently verifies the M5 chart and Demo identity.
        // Missing timer OCR is not itself a new candle. A known boundary,
        // contradictory countdown, or changed optical anchor still resets.
        if((dynamicMode?(q.payout<92||q.payout>100):q.payout!=92)||boundaryUnsafe){
            resetLive();liveNote="LIVE_EVIDENCE_UNCONFIRMED;LIVE_GATE="+
                ((q.payout<92||q.payout>100||(!dynamicMode&&q.payout!=92))?"PAYOUT":"M5_BOUNDARY");return false;
        }
        LiveSample prev=live.peekLast();
        if(b==null){
            // No fabricated sample, no entry from an unreadable frame.
            // Retain only a short gap to a real, compatible next body.
            if(prev!=null&&q.tick-prev.q.tick>MAX_GAP_MS)resetLive();
            liveNote="LIVE_EVIDENCE_UNCONFIRMED;LIVE_GATE=BODY_UNREADABLE;N="+live.size();
            return false;
        }
        if(b.side==0||b.chartHeight<=0||b.width<3||(b.open-b.close)*b.side<=0){
            resetLive();liveNote="LIVE_EVIDENCE_UNCONFIRMED;LIVE_GATE=BODY_INVALID";return false;
        }
        if(dynamicMode){
            if(b.dynamic==null){resetLive();liveNote="DYNAMIC_NO_LOCAL_PIVOT_OR_TOUCH";return false;}
            // A touched zone arms WATCH; only a rejecting wick and departure can confirm.
            if(!b.dynamic.rejected||!earlyConfirmed){
                resetLive();livePotentialAt=q.tick;
                liveNote="DYNAMIC_WATCH;EARLY="+earlyConfirmed+";WICK="+b.dynamic.rejected+";SIDE="+b.dynamic.side;
                return false;
            }
            if(prev!=null&&(prev.b.dynamic==null||prev.b.dynamic.side!=b.dynamic.side||
                Math.abs(prev.b.dynamic.level-b.dynamic.level)>Math.max(2,b.dynamic.tolerance*.5))){
                resetLive();prev=null;
            }
        }
        if(prev!=null&&(q.tick<=prev.q.tick||q.tick-prev.q.tick>MAX_GAP_MS||
            (!dynamicMode&&b.side!=prev.b.side)||b.chartHeight!=prev.b.chartHeight||
            Math.abs(b.x-prev.b.x)>2||Math.abs(b.width-prev.b.width)>2||
            Math.abs(b.open-prev.b.open)>2||signalProgress(b)+1d/b.chartHeight<signalProgress(prev.b))){
            resetLive();
        }
        live.addLast(new LiveSample(q,b));
        if(dynamicMode)livePotentialAt=q.tick;
        while(!live.isEmpty()&&q.tick-live.peekFirst().q.tick>5000)live.removeFirst();
        LiveSample first=live.peekFirst();
        long span=q.tick-first.q.tick;
        // Less strict than the entry: just enough fresh, directional expansion
        // to retain the chart. The entry thresholds below remain unchanged.
        if(live.size()>=2&&span>=500&&prev!=null&&live.contains(prev)&&
            signalProgress(b)-signalProgress(first.b)>=.003&&signalProgress(b)>signalProgress(prev.b))
            livePotentialAt=q.tick;
        if(live.size()<4||span<2000){liveNote="LIVE_WAIT_SAMPLES;N="+live.size()+";SPAN_MS="+span;return false;}
        LiveSample mid=first,previous=first;
        double path=0;int rising=0,steps=0;
        for(LiveSample v:live){
            if(v.q.tick<=first.q.tick+span/2)mid=v;
            if(v==first)continue;
            double d=signalProgress(v.b)-signalProgress(previous.b);
            path+=Math.abs(d);
            if(d>0)rising++;
            // Repeated same-price frames are not declines. Require at least
            // two actual advances, so a single one-frame jump cannot fire.
            if(!dynamicMode||d!=0)steps++;
            previous=v;
        }
        if(mid==first||mid.q.tick==q.tick){liveNote="LIVE_WAIT_MIDPOINT";return false;}
        double v1=(signalProgress(mid.b)-signalProgress(first.b))*1000/(mid.q.tick-first.q.tick);
        double v2=(signalProgress(b)-signalProgress(mid.b))*1000/(q.tick-mid.q.tick);
        double accel=(v2-v1)*2000/span;
        double net=signalProgress(b)-signalProgress(first.b),continuity=path>0?net/path:0;
        liveNote="LIVE_V_EARLY="+fmt(v1)+";LIVE_V_LATE="+fmt(v2)+";LIVE_ACCEL="+fmt(accel)+
            ";LIVE_CONT="+fmt(continuity)+";LIVE_BODY="+fmt(b.size())+";N="+live.size()+";SPAN_MS="+span;
        // The newest close must continue moving away from the contacted extreme. Use a single
        // pressure rule: >=1.2% of chart height net growth across 2–5 s,
        // at least 2/3 growing steps, with >=80% directional continuity.
        // Price OCR is retained for frame alignment and outcome logging only.
        boolean accepted=net>=(dynamicMode?Math.max(.004,2d/b.chartHeight):.012)&&continuity>=.80&&(!dynamicMode||rising>=2)&&rising>=Math.ceil(steps*2.0/3.0)&&
            prev!=null&&live.contains(prev)&&signalProgress(b)>signalProgress(prev.b);
        liveNote+=";LIVE_NET="+fmt(net)+";LIVE_RISING="+rising+"/"+steps+
            ";LIVE_GATE="+(accepted?"PRESSURE":"INSUFFICIENT_GROWTH");
        if(dynamicMode)liveNote+=";DYNAMIC_LEVEL="+fmt(b.dynamic.level)+";DYNAMIC_SIDE="+b.dynamic.side;
        return accepted;
    }
    private BigDecimal observedOpen = null;
    private int lastTimer = -1;
    private long lastTimerTick = -1, lastTimerChangeTick = -1;
    private boolean timerConfirmed = false;
    private int wins=0, losses=0, ties=0, unknown=0, quotes=0;
    private final java.util.HashMap<String,Long> diagnosticAt = new java.util.HashMap<>();

    static final class Q {
        final long wall, tick; final BigDecimal p; final int payout, left;
        Q(long wall,long tick,BigDecimal p,int payout,int left) {
            this.wall=wall; this.tick=tick; this.p=p;this.payout=payout;this.left=left;
        }
    }
    static final class Pending {
        final Q entry; final int side; final long horizon;
        Pending(Q entry,int side){this(entry,side,HORIZON_MS);}
        Pending(Q entry,int side,long horizon){this.entry=entry;this.side=side;this.horizon=horizon;}
    }
    public static BigDecimal parsePrice(String raw) {
        if(raw==null) return null;
        final String s=raw.replaceAll("[\\s\\p{Zs}]+","");
        if(!DECIMAL.matcher(s).matches()) return null;
        try {
            BigDecimal p=new BigDecimal(s.replace(',','.'));
            return p.signum()>0 ? p : null;
        } catch(NumberFormatException e){return null;}
    }
    public static int parseCountdown(String raw) {
        if(raw==null) return -1;
        raw=raw.replaceAll("[\\s\\p{Zs}]+","");
        if(!raw.matches("[0-5]?[0-9]:[0-5][0-9]")) return -1;
        String[] parts=raw.split(":");
        int n=Integer.parseInt(parts[0])*60+Integer.parseInt(parts[1]);
        return n<=300?n:-1;
    }
    /** Locate the wide saturated sentiment strip below the chart, not a candle.
     * Caller supplies only the lower chart band. Require at least three rows.
     */
    public static int sentimentStripTop(int[] pixels,int w,int h) {
        if(w<240||h<3||pixels==null||pixels.length!=w*h)return -1;
        int runRows=0;
        for(int y=0;y<h;y++){
            int total=0,run=0,best=0;
            for(int x=(int)(w*.10);x<(int)(w*.92);x++){
                int c=pixels[y*w+x],r=(c>>>16)&255,g=(c>>>8)&255,b=c&255;
                boolean colored=(g>=78&&g>r*1.38&&g>b*1.15&&g-r>34)||
                    (r>=95&&r>g*1.42&&r>b*1.25&&r-g>34);
                if(colored){total++;best=Math.max(best,++run);}else run=0;
            }
            if(total>=w*.42&&best>=w*.18){
                if(++runRows>=3)return y-2;
            }else runRows=0;
        }
        return -1;
    }
    /** A colored active-price badge is different from an ordinary grey axis label. */
    public static boolean isBlue(int r,int g,int b) {
        return r>=27 && r<=125 && g>=52 && g<=170 && b>=85 && b<=215
                && g-r>=7 && b-r>=23 && b-g>=7;
    }
    /** Locate the horizontal extent of the solid quote badge within its detected row band. */
    public static int[] findBadgeSpan(int[] pixels,int width,int height) {
        if(width<1 || height<1 || pixels==null || pixels.length!=width*height) return null;
        int left=-1,right=-1,supported=0;
        for(int x=0;x<width;x++) {
            int blue=0;
            for(int y=0;y<height;y++) {
                int c=pixels[y*width+x];
                if(isBlue((c>>>16)&255,(c>>>8)&255,c&255)) blue++;
            }
            if(blue*100>=height*35) {
                if(left<0)left=x;
                right=x+1;supported++;
            }
        }
        if(left<0 || right-left<8 || supported*100<(right-left)*50) return null;
        return new int[]{left,right};
    }
    /** Result of the geometry scan; no score is silently converted into a price. */
    public static final class BadgeDetection {
        public final int left,top,right,bottom,bands,candidates;
        BadgeDetection(int l,int t,int r,int b,int bands,int candidates) {
            left=l;top=t;right=r;bottom=b;this.bands=bands;this.candidates=candidates;
        }
        public boolean found(){return candidates==1 && right>left && bottom>top;}
    }
    /**
     * Scan a right-chart ROI in absolute screen coordinates. Unlike SA714, the
     * badge need not touch the frame edge: letterboxed Android captures and
     * broker insets are allowed. A line or two competing badges fail closed.
     */
    public static BadgeDetection findQuoteBadge(int[] argb,int roiW,int roiH,
            int xOffset,int yOffset,int frameW,int frameH) {
        if(argb==null||roiW<1||roiH<1||argb.length!=roiW*roiH||
                frameW<240||frameH<450)return new BadgeDetection(0,0,0,0,0,0);
        int minRow=Math.max(9,(int)(frameW*.047));
        int minHeight=Math.max(6,(int)(frameH*.007));
        int maxHeight=Math.max(minHeight+1,(int)(frameH*.041));
        int bridge=Math.max(2,(int)(frameH*.008));
        ArrayList<int[]> bands=new ArrayList<>();
        int first=-1,last=-1,goodRows=0;
        for(int y=0;y<roiH;y++){
            int blue=0;
            for(int x=0;x<roiW;x++){
                int c=argb[y*roiW+x];
                if(isBlue((c>>>16)&255,(c>>>8)&255,c&255))blue++;
            }
            if(blue<minRow)continue;
            if(first<0||y-last>bridge){
                if(first>=0)bands.add(new int[]{first,last+1,goodRows});
                first=y;goodRows=0;
            }
            last=y;goodRows++;
        }
        if(first>=0)bands.add(new int[]{first,last+1,goodRows});
        int[] accepted=null;int n=0;
        for(int[] band:bands){
            int bh=band[1]-band[0];
            if(bh<minHeight||bh>maxHeight||band[2]*100<bh*35)continue;
            int[] strip=new int[roiW*bh];
            System.arraycopy(argb,band[0]*roiW,strip,0,strip.length);
            int[] span=findBadgeSpan(strip,roiW,bh);
            if(span==null)continue;
            int bw=span[1]-span[0],x1=xOffset+span[0],x2=xOffset+span[1];
            // Permit side insets; reject chart interior and long horizontal lines.
            if(bw<Math.max(12,(int)(frameW*.052))||bw>frameW*.29||
                    x1<frameW*.63||x2<frameW*.83)continue;
            int fill=0;
            for(int y=0;y<bh;y++)for(int x=span[0];x<span[1];x++){
                int c=strip[y*roiW+x];
                if(isBlue((c>>>16)&255,(c>>>8)&255,c&255))fill++;
            }
            if(fill*100<bw*bh*34)continue;
            n++;
            accepted=new int[]{x1,yOffset+band[0],x2,yOffset+band[1]};
        }
        if(n!=1)return new BadgeDetection(0,0,0,0,bands.size(),n);
        return new BadgeDetection(accepted[0],accepted[1],accepted[2],accepted[3],bands.size(),n);
    }
    /** Two OCR renderings of one label: if both parse but disagree, reject. */
    public static BigDecimal agreePrice(String original,String contrast) {
        BigDecimal a=parsePrice(original),b=parsePrice(contrast);
        if(a!=null&&b!=null&&!a.equals(b))return null;
        return a!=null?a:b;
    }
    /** Transform bright text to dark ink without guessing any glyphs. */
    public static int contrastInk(int argb,boolean price) {
        int value=Math.min((argb>>>16)&255,Math.min((argb>>>8)&255,argb&255));
        int low=price?100:38, high=price?200:150;
        int darkness=Math.max(0,Math.min(255,(value-low)*255/(high-low)));
        int ink=255-darkness;
        return 0xff000000|(ink<<16)|(ink<<8)|ink;
    }
    private static String fmt(double x) {
        return Double.isFinite(x)? String.format(Locale.US,"%.6f",x):"";
    }
    private static String csv(String s) { return "\"" + s.replace("\"","\"\"") + "\""; }
    private void row(String value) {
        if(rows.size()<MAX_ROWS) rows.add(value);
    }
    private static double bps(BigDecimal value,BigDecimal base) {
        return value.divide(base,16,java.math.RoundingMode.HALF_UP).doubleValue()*10000;
    }
    private static final class W {
        double velocity, persistence, pullback, rebound;
        W(double v,double p,double d,double r){velocity=v;persistence=p;pullback=d;rebound=r;}
    }
    // Causal lookback: last observed quote at/before target, never interpolated.
    private W window(long now,long span) {
        Q base=null, last=history.peekLast();
        if(last==null || last.tick!=now) return null;
        for(Q q:history) { if(q.tick<=now-span) base=q; else break; }
        if(base==null || now-span-base.tick>MAX_GAP_MS) return null;
        BigDecimal hi=base.p, lo=base.p, prev=base.p, path=BigDecimal.ZERO;
        long lastTick=base.tick;
        for(Q q:history) {
            if(q.tick<=base.tick) continue;
            if(q.tick-lastTick>MAX_GAP_MS) return null;
            path=path.add(q.p.subtract(prev).abs());
            hi=hi.max(q.p); lo=lo.min(q.p);
            prev=q.p; lastTick=q.tick;
        }
        BigDecimal net=last.p.subtract(base.p);
        double persistence=path.signum()==0?0:net.divide(path,12,java.math.RoundingMode.HALF_UP).doubleValue();
        return new W(bps(net,base.p)/((now-base.tick)/1000d),persistence,
                bps(hi.subtract(last.p),base.p),bps(last.p.subtract(lo),base.p));
    }
    private static String[] baseRow(String event,Q q,String pair) {
        String[] r=new String[26];java.util.Arrays.fill(r,"");
        r[0]=event;r[1]=Long.toString(q.wall);r[2]=Long.toString(q.tick);
        r[3]=csv(pair);r[4]=q.payout<0?"":Integer.toString(q.payout);r[5]=q.p.toPlainString();
        return r;
    }
    private static void setWindow(String[] r,int start,W w) {
        if(w==null)return;
        r[start]=fmt(w.velocity);r[start+1]=fmt(w.persistence);
        r[start+2]=fmt(w.pullback);r[start+3]=fmt(w.rebound);
    }
    private void event(String event,Q q,String pair,int side,String outcome,String note) {
        String[] r=baseRow(event,q,pair);
        r[21]=side>0?"BUY":"SELL";r[22]=outcome;r[23]=csv(note);
        row(String.join(",",r));
    }
    // Metadata only: never synthesize a quote.
    public synchronized void diagnostic(String instrument,long wall,long tick,String reason) {
        if(full() || instrument==null || instrument.isEmpty())return;
        Long prior=diagnosticAt.get(reason);
        if(prior!=null && tick-prior<2500)return;
        diagnosticAt.put(reason,tick);
        String[] r=new String[26];java.util.Arrays.fill(r,"");
        r[0]="DIAGNOSTIC";r[1]=Long.toString(wall);r[2]=Long.toString(tick);
        r[3]=csv(instrument);r[23]=csv(reason);
        row(String.join(",",r));
    }
    // Bounded research dwell eligibility: never changes the trading strategy.
    public static final long SAMPLE_MS=65000L, SAMPLE_INTERVAL_MS=300000L;
    public synchronized boolean sampleReady(String instrument,long epoch,long tick) {
        Q last=history.peekLast();
        return !full() && instrument.equals(pair) && epoch==identity && last!=null &&
                (dynamicMode?last.payout>=92&&last.payout<=100:last.payout==92) && (pressureMode || last.left>=0) && tick-last.tick>=0 && tick-last.tick<=MAX_GAP_MS;
    }
    public synchronized boolean sampleAlive(String instrument,long epoch,long tick) {
        Q last=history.peekLast();
        return !full() && instrument.equals(pair) && epoch==identity && last!=null &&
                (dynamicMode?last.payout>=92&&last.payout<=100:last.payout==92) && tick-last.tick>=0 && tick-last.tick<=MAX_TIMER_RECOVERY_MS;
    }
    // Pixel coordinates are not broker OHLC quotes. Preserve existing CSV schema
    // and leave all price/time-based fields empty rather than invent a conversion.
    public synchronized void opticalCandle(String instrument,long wall,long tick,int index,
            boolean forming,double openY,double highY,double lowY,double closeY) {
        if(full() || instrument==null || instrument.isEmpty() || index<0 || index>6 ||
            !Double.isFinite(openY)||!Double.isFinite(highY)||!Double.isFinite(lowY)||!Double.isFinite(closeY)||
            highY<0 || lowY>1 || highY>Math.min(openY,closeY) ||
            lowY<Math.max(openY,closeY) || highY>=lowY)return;
        double body=Math.abs(closeY-openY),range=lowY-highY;
        if(pressureMode && forming && instrument.equals(pair)) {
            opticalSide=closeY<openY?1:closeY>openY?-1:0;
            opticalAt=tick;
        }
        String[] r=new String[26];java.util.Arrays.fill(r,"");
        r[0]="CANDLE_OPTICAL";r[1]=Long.toString(wall);r[2]=Long.toString(tick);
        r[3]=csv(instrument);r[4]="92";
        r[23]=csv("M5_OPTICAL_NORMALIZED_Y_NOT_PRICE;INDEX="+index+
            ";FORMING="+forming+";OPEN_Y="+fmt(openY)+";HIGH_Y="+fmt(highY)+
            ";LOW_Y="+fmt(lowY)+";CLOSE_Y="+fmt(closeY)+";BODY_Y="+fmt(body)+
            ";UPPER_WICK_Y="+fmt(Math.min(openY,closeY)-highY)+
            ";LOWER_WICK_Y="+fmt(lowY-Math.max(openY,closeY))+
            ";BODY_RATIO="+fmt(body/range)+";COLOR="+(closeY<openY?"GREEN":closeY>openY?"RED":"DOJI"));
        row(String.join(",",r));
    }
    public synchronized int rowCount(){return rows.size();}
    private void cutQuoteWindow(String why) {
        if(!history.isEmpty() || !pending.isEmpty()) {
            for(Pending p:pending) {
                unknown++;
                event("RESULT",p.entry,pair,p.side,"UNKNOWN",pressureMode?"VIRTUAL_LIVE;HORIZON_S="+p.horizon/1000+";"+why:why);
            }
        }
        history.clear();pending.clear();resetLive();freshEntry=null;
    }
    public synchronized void invalidate(String why) {
        cutQuoteWindow(why);
        observedOpen=null;nextBaseline=-1;opticalAt=-1;opticalSide=0;pressureIssued=false;
        lastTimer=-1;lastTimerTick=-1;lastTimerChangeTick=-1;timerConfirmed=false;
        lastStatus="CF • "+why;
    }
    public synchronized String ingest(String instrument,long epoch,long wall,long tick,BigDecimal price,int payout,int countdown) {
        return ingest(instrument,epoch,wall,tick,price,payout,countdown,-1,-1);
    }
    public synchronized String ingest(String instrument,long epoch,long wall,long tick,BigDecimal price,int payout,int countdown,int sentimentBuy,long sentimentAgeMs) {
        return ingestLive(instrument,epoch,wall,tick,price,payout,countdown,sentimentBuy,sentimentAgeMs,null);
    }
    public synchronized String ingestLive(String instrument,long epoch,long wall,long tick,BigDecimal price,int payout,int countdown,int sentimentBuy,long sentimentAgeMs,LiveBody bodyNow) {
        freshEntry=null; // never retain a notification beyond its capture
        if(full()) {lastStatus="CF • LIMITĂ CSV • SALVEAZĂ";return lastStatus;}
        if(instrument==null || instrument.isEmpty() || price==null || price.signum()<=0) return lastStatus;
        if(!instrument.equals(pair)||epoch!=identity) {
            invalidate("PERECHE SCHIMBATĂ");
            pair=instrument; identity=epoch;
        }
        Q prev=history.peekLast();
        long gapMs=prev==null?0:tick-prev.tick;
        if(prev!=null && (tick<=prev.tick)) return lastStatus;
        // Decimal precision or a gross OCR jump must not manufacture a signal.
        if(prev!=null && (price.scale()!=prev.p.scale() ||
                price.compareTo(prev.p.multiply(BigDecimal.TEN))>0 ||
                price.multiply(BigDecimal.TEN).compareTo(prev.p)<0)) {
            diagnostic(instrument,wall,tick,"PRICE_FORMAT_CHANGED");
            invalidate("FORMAT PREȚ SCHIMBAT");return lastStatus;
        }
        if(prev!=null && gapMs>MAX_GAP_MS) {
            // Do not settle or evaluate a 60s reference window across a gap.
            // Keep the 60s evaluation schedule, and reconcile a known opening
            // only with a fresh, plausible, same-candle countdown.
            cutQuoteWindow("PAUZĂ DATE");prev=null;opticalAt=-1;opticalSide=0;
            if(gapMs>MAX_TIMER_RECOVERY_MS) {
                observedOpen=null;lastTimer=-1;lastTimerTick=-1;
                lastTimerChangeTick=-1;timerConfirmed=false;
            }
        }
        // Only a temporally plausible broker countdown is usable. Missing OCR is
        // not an M5 rollover; a body is never guessed from wall clock or a 60s window.
        final int rawCountdown=countdown;
        boolean timerInconsistent=false;
        if(countdown>=0 && countdown<=300) {
            if(lastTimer>=0) {
                long timerGap=tick-lastTimerTick;
                boolean rollover=lastTimer<=3 && countdown>=297 && countdown<=300 &&
                    timerGap>0 && timerGap<=MAX_GAP_MS &&
                    Math.abs(lastTimer+300-countdown-timerGap/1000d)<=1.5;
                double seconds=timerGap/1000d;
                boolean sameCandle=timerGap>0 && timerGap<=MAX_TIMER_RECOVERY_MS &&
                    countdown<=lastTimer && Math.abs(lastTimer-countdown-seconds)<=1.25;
                if(rollover) {
                    opticalAt=-1;opticalSide=0;resetLive();
                    // First observed price after the verified M5 boundary,
                    // not the broker's exact OHLC open.
                    if(timerConfirmed) observedOpen=price;
                    else observedOpen=null;
                    timerConfirmed=true;
                } else if(sameCandle) {
                    if(countdown<lastTimer) timerConfirmed=true;
                    else if(lastTimerChangeTick>=0 && tick-lastTimerChangeTick>MAX_GAP_MS) {
                        observedOpen=null;timerConfirmed=false;timerInconsistent=true;
                    }
                } else {
                    observedOpen=null;timerConfirmed=false;timerInconsistent=true;
                }
            }
            if(lastTimer!=countdown) lastTimerChangeTick=tick;
            lastTimer=countdown;lastTimerTick=tick;
        } else {
            if(lastTimerTick<0 || tick-lastTimerTick>MAX_TIMER_RECOVERY_MS) {
                observedOpen=null;lastTimer=-1;lastTimerTick=-1;lastTimerChangeTick=-1;timerConfirmed=false;
            }
        }
        if(!timerConfirmed || timerInconsistent || countdown>300) countdown=-1;
        Q q=new Q(wall,tick,price,payout,countdown);
        history.addLast(q); quotes++;
        while(!history.isEmpty() && tick-history.peekFirst().tick>65000) history.removeFirst();
        W w5=window(tick,5000), w15=window(tick,15000),w30=window(tick,30000);
        W w60=window(tick,60000);
        String body=observedOpen==null||countdown<0?"":fmt(bps(price.subtract(observedOpen),observedOpen));
        double acceleration=Double.NaN;
        if(w5!=null) {
            Q base=null, older=null;
            for(Q v:history) {
                if(v.tick<=tick-10000) older=v;
                if(v.tick<=tick-5000) base=v;
            }
            if(base!=null&&older!=null&&tick-10000-older.tick<=MAX_GAP_MS&&
                    tick-5000-base.tick<=MAX_GAP_MS&&base.tick>older.tick) {
                double old=bps(base.p.subtract(older.p),older.p)/((base.tick-older.tick)/1000d);
                acceleration=(w5.velocity-old)/((tick-base.tick)/1000d);
            }
        }
        String[] r=baseRow("QUOTE",q,pair);
        r[6]=countdown<0?"":Integer.toString(countdown);
        setWindow(r,7,w5);setWindow(r,11,w15);setWindow(r,15,w30);
        r[19]=fmt(acceleration);r[20]=body;
        if(!pressureMode&&sentimentBuy>=0&&sentimentBuy<=100&&sentimentAgeMs>=0&&sentimentAgeMs<=4000){
            r[24]=Integer.toString(sentimentBuy);r[25]=Long.toString(sentimentAgeMs);
        }
        if(pressureMode) {
            // Strictly virtual, using only fresh geometry and the same-frame quote.
            // Preserve raw near-boundary protection even when timer OCR is
            // not confirmed; a short missing read after it stays blocked.
            boolean boundaryUnsafe=timerInconsistent || (rawCountdown>=0&&!timerConfirmed) ||
                (rawCountdown>=0&&rawCountdown<=2) ||
                (rawCountdown<0&&lastTimer>=0&&lastTimerTick>=0&&
                 lastTimer-(tick-lastTimerTick)/1000d<=2);
            boolean earlyConfirmed=timerConfirmed&&lastTimerTick>=0&&tick-lastTimerTick<=MAX_TIMER_RECOVERY_MS&&
                lastTimer-(tick-lastTimerTick)/1000d>=240;
            boolean trigger=!opticalOnly756&&liveSignal(q,bodyNow,boundaryUnsafe,earlyConfirmed)&&!pressureIssued;
            if(countdown<0)liveNote+=";M5_TIMER_OPTIONAL";
            String why=trigger?"VIRTUAL_LIVE_SIGNAL":pressureIssued?"VIRTUAL_LIVE_MONITOR":"WAIT_LIVE_PRESSURE";
            int color=bodyNow==null?0:bodyNow.side;
            int side=dynamicMode&&bodyNow!=null&&bodyNow.dynamic!=null?bodyNow.dynamic.side:color;
            r[23]=csv(why+";COLOR="+(color>0?"GREEN":color<0?"RED":"UNKNOWN")+
                (bodyNow==null?"":";OPTICAL_BODY_Y="+fmt(bodyNow.size())+";OPTICAL_X="+bodyNow.x+
                ";OPTICAL_OPEN_PX="+bodyNow.open+";OPTICAL_CLOSE_PX="+bodyNow.close)+";"+liveNote+";LIVE_POTENTIAL="+(livePotentialAt==tick&&!pressureIssued));
            row(String.join(",",r));
            if(trigger) {
                pressureIssued=true;
                freshEntry=new LiveEntry(pair,side>0?"BUY":"SELL",identity,tick);
                pending.add(new Pending(q,side,HORIZON_MS));
                event("ENTRY",q,pair,side,"","VIRTUAL_LIVE;HORIZON_S=180");
            }
            for(int i=pending.size()-1;i>=0;i--){
                Pending p=pending.get(i);
                long age=tick-p.entry.tick;
                if(age<p.horizon)continue;
                int cmp=q.p.compareTo(p.entry.p)*p.side;
                String result=age>p.horizon+MAX_GAP_MS?"UNKNOWN":cmp>0?"WIN":cmp<0?"LOSS":"TIE";
                if(result.equals("UNKNOWN"))unknown++;else if(cmp>0)wins++;else if(cmp<0)losses++;else ties++;
                event("RESULT",p.entry,pair,p.side,result,"VIRTUAL_LIVE;HORIZON_S="+p.horizon/1000+
                    ";settlement_ms="+tick+";exit="+price.toPlainString());
                pending.remove(i);
            }
            if(!trigger&&pressureIssued&&pending.isEmpty()){pressureIssued=false;resetLive();}
            lastStatus=(rapidMode?"RETRAGERE RAPIDĂ • ":dynamicMode?"ÎNTOARCERE SIMPLĂ • ":"LUMÂNARE VIE • ")+(trigger?(side>0?"BUY":"SELL")+" VIRTUAL":why)+
                " • "+pending.size()+" teste";
            return lastStatus;
        }
        // Diagnostics do not influence the fixed reference rule.
        String reason;
        if(nextBaseline<0 || tick<nextBaseline) reason="WAIT_BASELINE_60S";
        else if(w60==null) reason="NO_CONTINUOUS_60S";
        else if(payout!=92) reason="PAYOUT_NOT_92";
        else if(w60.velocity==0) reason="ZERO_VELOCITY_60S";
        else reason="HYPOTHETICAL_ENTRY";
        long baselineRemaining=nextBaseline<0?60000:Math.max(0,nextBaseline-tick);
        r[23]=csv(reason+
            (gapMs>MAX_GAP_MS?";DATA_GAP_MS="+gapMs+";QUOTE_WINDOW_RESET":"")+
            (countdown<0?";M5_TIMER_UNREADABLE":observedOpen==null?";M5_OPEN_NOT_OBSERVED":";M5_BODY_OBSERVED")+
            (rawCountdown>=0&&countdown<0?(timerInconsistent?";M5_TIMER_INCONSISTENT":";M5_TIMER_CONFIRMING"):"")+
            (reason.equals("WAIT_BASELINE_60S")?";BASELINE_REMAINING_MS="+baselineRemaining:""));
        row(String.join(",",r));
        // Test the same unvalidated 60s reference rule on LIVE observations.
        // Overlapping hypothetical results are not actual trades or executable P&L.
        if(nextBaseline<0) nextBaseline=tick+60000;
        if(tick>=nextBaseline) {
            while(nextBaseline<=tick) nextBaseline+=60000;
            if(w60!=null && payout==92 && w60.velocity!=0) {
                int side=w60.velocity>0?1:-1;
                pending.add(new Pending(q,side));
                event("ENTRY",q,pair,side,"","BASELINE_60S");
            }
        }
        for(int i=pending.size()-1;i>=0;i--) {
            Pending p=pending.get(i);
            long age=tick-p.entry.tick;
            if(age<HORIZON_MS) continue;
            String result;
            if(age>HORIZON_MS+MAX_GAP_MS) {result="UNKNOWN";unknown++;}
            else {
                int cmp=q.p.compareTo(p.entry.p)*p.side;
                result=cmp>0?"WIN":cmp<0?"LOSS":"TIE";
                if(cmp>0)wins++;else if(cmp<0)losses++;else ties++;
            }
            event("RESULT",p.entry,pair,p.side,result,"settlement_ms="+tick+";exit="+price.toPlainString());
            pending.remove(i);
        }
        lastStatus="CF "+price.toPlainString()+" • "+(w5==null?"DATE 5S?":String.format(Locale.US,"%+.3f bp/s",w5.velocity))+
            " • "+(reason.equals("WAIT_BASELINE_60S")?"60s "+((baselineRemaining+999)/1000)+"s":reason)+
            " • W"+wins+"/L"+losses;
        if(rows.size()>=MAX_ROWS) lastStatus="CF • LIMITĂ CSV • SALVEAZĂ";
        return lastStatus;
    }
    public synchronized String status() {return lastStatus;}
    public synchronized boolean full() {return rows.size()>=MAX_ROWS;}
    public synchronized int quoteCount(){return quotes;}
    public synchronized int wins(){return wins;}
    public synchronized int losses(){return losses;}
    public synchronized int unknown(){return unknown;}
    public synchronized String csvSnapshot() {
        StringBuilder s=new StringBuilder("event,utc_epoch_ms,elapsed_ms,instrument,payout,price,m5_seconds_left,"+
            "v5_bps_s,p5,pullback5_bps,rebound5_bps,v15_bps_s,p15,pullback15_bps,rebound15_bps,"+
            "v30_bps_s,p30,pullback30_bps,rebound30_bps,accel_bps_s2,observed_body_bps,side,outcome,note,sentiment_buy_pct,sentiment_age_ms\n");
        for(String row:rows) s.append(row).append('\n');
        return s.toString();
    }
}
