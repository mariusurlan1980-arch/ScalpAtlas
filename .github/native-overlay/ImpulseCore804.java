package com.scalpatlas.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Optical, read-only IRC model. Geometry is measured in screen pixels,
 * not inferred broker quote values. No Android, order, account or stake access. */
public final class ImpulseCore804 {
    public static final long SCAN_MS=60_000L, ANALYSIS_MS=1_000L, FRESH_MS=2_500L;
    public static final class Setup {
        public final int side, anchorX, lastClosedX;
        public final double level, barrier, typical, retraceFloor;
        public final boolean confirmable;
        public final double livePrice;
        Setup(int side,int anchorX,int lastClosedX,double level,double barrier,double typical,
              double retraceFloor,boolean confirmable,double livePrice){
            this.side=side;this.anchorX=anchorX;this.lastClosedX=lastClosedX;this.level=level;this.barrier=barrier;
            this.typical=typical;this.retraceFloor=retraceFloor;this.confirmable=confirmable;this.livePrice=livePrice;
        }
    }
    private static double q(int side,double y){return -side*y;}
    private static double open(int side,Atlas25Core.Bar b){return q(side,b.side>0?b.bodyBottom:b.bodyTop);}
    private static double close(int side,Atlas25Core.Bar b){return q(side,b.side>0?b.bodyTop:b.bodyBottom);}
    private static double high(int side,Atlas25Core.Bar b){return q(side,side>0?b.top:b.bottom);}
    private static double low(int side,Atlas25Core.Bar b){return q(side,side>0?b.bottom:b.top);}
    private static int height(Atlas25Core.Bar b){return b.bodyBottom-b.bodyTop+1;}
    private static boolean adjacent(Atlas25Core.Bar a,Atlas25Core.Bar b,int gap){
        int dx=b.x-a.x;return dx>=.65*gap&&dx<=1.5*gap;
    }

    /** A dominant impulse is a recent run of at least two directionally
     * progressing closed candles, followed by up to three short actual
     * pullback/consolidation bars. An unfinished pullback is watch-only. */
    static Setup detect(List<Atlas25Core.Bar> bars, Atlas25Core.Bar live,int chartHeight) {
        if(bars==null||live==null||live.side==0||bars.size()<5||chartHeight<100)return null;
        int n=bars.size(),gap=live.x-bars.get(n-1).x;
        if(gap<3)return null;
        // Nearby visible bars must stand at consistent candle spacing.
        int contiguous=n-1;
        Atlas25Core.Bar next=live;
        while(contiguous>=0 && n-contiguous<=24 && adjacent(bars.get(contiguous),next,gap)){
            next=bars.get(contiguous);contiguous--;
        }
        contiguous++;
        if(n-contiguous<5)return null;
        int[] sizes=new int[Math.min(12,n-contiguous)];
        for(int i=0;i<sizes.length;i++)sizes[i]=height(bars.get(n-1-i));
        Arrays.sort(sizes);
        double typical=Math.max(3,sizes[sizes.length/2]);
        Setup best=null;
        // Prefer most recent valid formation; if both directions fit,
        // refuse the ambiguous trend rather than arbitrarily selecting it.
        for(int side:new int[]{1,-1}){
            Setup candidate=null;
            for(int pull=1;pull<=3;pull++){
                if(n-pull-2<contiguous)continue;
                Setup s=pattern(bars,live,side,pull,contiguous,typical,gap);
                if(s!=null){candidate=s;break;}
            }
            if(candidate==null)candidate=pattern(bars,live,side,0,contiguous,typical,gap);
            if(candidate!=null){if(best!=null)return null;best=candidate;}
        }
        return best;
    }

    private static Setup pattern(List<Atlas25Core.Bar> bars,Atlas25Core.Bar live,int side,
            int pull,int firstReadable,double body,int gap){
        int n=bars.size(),end=n-pull-1;
        if(end-1<firstReadable)return null;
        Atlas25Core.Bar endBar=bars.get(end);
        if(endBar.side!=side||height(endBar)<body*.45)return null;
        int start=end;
        // Extend backward only along the dominant, progressing impulse.
        while(start>firstReadable && end-start<4){
            Atlas25Core.Bar a=bars.get(start-1),b=bars.get(start);
            if(a.side!=side||height(a)<body*.45||close(side,b)-close(side,a)<1||
                !adjacent(a,b,gap))break;
            start--;
        }
        if(end-start+1<2)return null;
        double impulseStart=open(side,bars.get(start)),peak=Double.NEGATIVE_INFINITY;
        for(int i=start;i<=end;i++)peak=Math.max(peak,high(side,bars.get(i)));
        double impulse=close(side,endBar)-impulseStart;
        if(impulse<Math.max(7,body*1.35))return null;
        // A short correction must not erase the impulse or create a new peak.
        double floor=peak, pullHigh=Double.NEGATIVE_INFINITY;
        if(pull==0){
            if(live.side==side && height(live)>body*.45)return null;
            floor=low(side,live);pullHigh=high(side,live);
        }else{
            for(int i=end+1;i<n;i++){
                Atlas25Core.Bar b=bars.get(i);
                if(b.side==side && height(b)>body*.50)return null;
                floor=Math.min(floor,low(side,b));pullHigh=Math.max(pullHigh,high(side,b));
            }
        }
        double depth=peak-floor;
        if(depth<Math.max(2,body*.10)||depth>impulse*.65||pullHigh>peak+Math.max(2,body*.12))return null;
        if(floor<=impulseStart+impulse*.20)return null;
        // A prior closed opposite-color body or small consolidation provides
        // a real micro level. Crossing its midpoint is earlier than waiting
        // until the prior impulse high/low breaks.
        Atlas25Core.Bar ref=pull==0?live:bars.get(n-1);
        double level=Math.max(close(side,ref),(open(side,ref)+close(side,ref))/2.0);
        // Nearest visible swing high/low in the entry direction; the impulse
        // extreme is always a known conservative resistance/support.
        double barrier=peak;
        for(int i=firstReadable+1;i<end;i++){
            double h=high(side,bars.get(i));
            if(h>level+1 && h>=high(side,bars.get(i-1)) && h>=high(side,bars.get(i+1)))
                barrier=Math.min(barrier,h);
        }
        double minimumRoom=Math.max(4,body*.35);
        if(barrier-level<minimumRoom)return null;
        double price=close(side,live),nowLow=low(side,live);
        if(nowLow<floor-Math.max(2,body*.10)||peak-nowLow>impulse*.65)return null;
        if(barrier-price<minimumRoom)return null;
        double maxEarly=Math.max(3,body*.30);
        if(price-level>maxEarly)return null;
        if(live.side==side&&height(live)>Math.max(5,body*.80))return null;
        // For a completed pullback only; developing pullback can hold the pair
        // but cannot submit an order. No fixed second or candle-close timer.
        return new Setup(side,endBar.x,ref.x,level,barrier,body,floor,pull>0,price);
    }

    /** A setup can remain watched past 60 seconds only while it is still
     * freshly visible, same chart/identity and neither confirmed nor invalid. */
    public static boolean keepWatching(long now,long deadline,long observed,boolean sameSetup){
        return sameSetup&&observed>0&&now>=deadline&&now>=observed&&now-observed<=FRESH_MS;
    }

    public static final class Tracker {
        private String pair="";
        private long epoch=-1,generation=-1,previousAt=-1,issuedAt=-1;
        private int issuedAnchor=-10000,issuedReference=-10000;
        private Atlas25Core.LiveBody previous=null;
        private boolean waiting;
        public synchronized boolean waiting(){return waiting;}
        public synchronized Atlas25Core.LiveEntry observe(String p,long e,long g,long tick,Atlas25Core.LiveBody b){
            if(p==null||p.isEmpty()){reset();pair="";return null;}
            if(!p.equals(pair)||epoch!=e||generation!=g){reset();pair=p;epoch=e;generation=g;}
            if(b==null||b.impulse804==null){previous=null;previousAt=-1;waiting=false;return null;}
            Setup s=b.impulse804;
            if(issuedAt>=0&&tick-issuedAt<300000&&Math.abs(issuedAnchor-s.anchorX)<=3&&
                Math.abs(issuedReference-s.lastClosedX)<=3){waiting=false;return null;}
            if(tick<=previousAt)return null;
            var prior=previous;long delta=tick-previousAt;
            previous=b;previousAt=tick;waiting=true;
            if(prior==null||delta<500||delta>FRESH_MS||!s.confirmable||b.side!=s.side)return null;
            Setup a=prior.impulse804;
            if(a==null||!a.confirmable||a.side!=s.side||prior.chartHeight!=b.chartHeight||
                Math.abs(a.anchorX-s.anchorX)>2||Math.abs(a.lastClosedX-s.lastClosedX)>2||
                Math.abs(a.level-s.level)>Math.max(1,s.typical*.08)||
                Math.abs(prior.x-b.x)>2||Math.abs(prior.open-b.open)>2)return null;
            double near=Math.max(1,s.typical*.10),step=Math.max(1,s.typical*.04);
            // Observed transition from at/just before level to fresh
            // continuation through it, not starting late on an extended bar.
            if(a.livePrice>a.level+near||s.livePrice<s.level+step||
                s.livePrice-a.livePrice<step)return null;
            issuedAt=tick;issuedAnchor=s.anchorX;issuedReference=s.lastClosedX;waiting=false;
            return new Atlas25Core.LiveEntry(p,s.side>0?"BUY":"SELL",e,tick);
        }
        private void reset(){previous=null;previousAt=issuedAt=-1;issuedAnchor=issuedReference=-10000;waiting=false;}
    }
}
