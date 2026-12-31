package com.scalpatlas.app;

import java.util.Arrays;
import java.util.List;

/** SA811 ATLAS IRC EARLY: direction from price structure, not a candle-color sequence.
 * All quantities are optical chart pixels, normalized to the candidate direction.
 * No broker, stake, Android or order permissions. */
public final class StructureCore808 {
    public static final long SCAN_MS=60_000L, ANALYSIS_MS=1_000L,
        FRESH_MS=2_500L, WATCH_MS=300_000L;
    // Experimental Demo parameters: more admissible pullbacks, earlier recovery.
    static final double MIN_PULL=.18, MAX_PULL=.67, RECOVER=.30, MAX_RECOVER=.60;
    public static final class Setup {
        public final int side, anchorX, liveX;
        public final double peak, floor, level, price, typical;
        public final boolean confirmable;
        Setup(int side,int anchorX,int liveX,double peak,double floor,double level,
              double price,double typical,boolean confirmable) {
            this.side=side;this.anchorX=anchorX;this.liveX=liveX;
            this.peak=peak;this.floor=floor;this.level=level;this.price=price;
            this.typical=typical;this.confirmable=confirmable;
        }
    }
    private static double q(int side,double y){return -side*y;}
    private static double hi(int d,Atlas25Core.Bar b){return q(d,d>0?b.top:b.bottom);}
    private static double lo(int d,Atlas25Core.Bar b){return q(d,d>0?b.bottom:b.top);}
    // Colour decodes the close's screen coordinate only; no color filter.
    private static double close(int d,Atlas25Core.Bar b){return q(d,b.side>0?b.bodyTop:b.bodyBottom);}
    private static double mid(int d,Atlas25Core.Bar b){return (hi(d,b)+lo(d,b))*.5;}
    private static boolean adjacent(Atlas25Core.Bar a,Atlas25Core.Bar b,int gap){
        int dx=b.x-a.x;return dx>=gap*.65&&dx<=gap*1.50;
    }
    private static boolean readable(Atlas25Core.Bar b,int h){
        return b!=null&&b.side!=0&&b.top>0&&b.bottom<h-1&&b.top<=b.bodyTop&&
            b.bodyTop<=b.bodyBottom&&b.bodyBottom<=b.bottom&&b.bottom-b.top<=h*.55;
    }

    static Setup detect(List<Atlas25Core.Bar> bars,Atlas25Core.Bar live,int height){
        if(bars==null||bars.size()<5||height<100||!readable(live,height))return null;
        int n=bars.size(),gap=live.x-bars.get(n-1).x;
        if(gap<3)return null;
        int first=n;
        Atlas25Core.Bar next=live;
        while(first>0&&n-first<16&&readable(bars.get(first-1),height)&&adjacent(bars.get(first-1),next,gap)){
            next=bars.get(--first);
        }
        if(n-first<5)return null;
        int[] ranges=new int[Math.min(10,n-first)];
        for(int i=0;i<ranges.length;i++){
            Atlas25Core.Bar b=bars.get(n-1-i);ranges[i]=b.bottom-b.top+1;
        }
        Arrays.sort(ranges);
        double typical=Math.max(4,ranges[ranges.length/2]);
        Setup best=null;
        for(int d:new int[]{1,-1}){
            Setup candidate=null;
            // Impulse can be followed by one to three closed pullback bars,
            // or by a pullback developing inside the current candle.
            for(int pull=0;pull<=3;pull++){
                int end=n-1-pull;
                if(end-4<first)continue;
                candidate=pattern(bars,live,d,end,typical);
                if(candidate!=null)break;
            }
            if(candidate!=null){if(best!=null)return null;best=candidate;}
        }
        return best;
    }

    private static Setup pattern(List<Atlas25Core.Bar> bars,Atlas25Core.Bar live,int d,int end,double typical){
        int n=bars.size(),start=end-2;
        Atlas25Core.Bar a=bars.get(end-4),b=bars.get(end-3),
            c=bars.get(start),e=bars.get(end),prev=bars.get(end-1);
        double eps=Math.max(1,typical*.06);
        // Dominant trend: late highs AND lows displaced beyond earlier
        // highs/lows, positive center slope, and non-choppy net progress.
        double earlyHi=Math.max(hi(d,a),hi(d,b)), earlyLo=Math.min(lo(d,a),lo(d,b));
        double lateHi=Math.max(hi(d,prev),hi(d,e)), lateLo=Math.min(lo(d,prev),lo(d,e));
        if(lateHi-earlyHi<typical*.45||lateLo-earlyLo<typical*.25)return null;
        double travel=0;int advances=0;
        for(int i=end-3;i<=end;i++){
            double delta=mid(d,bars.get(i))-mid(d,bars.get(i-1));
            travel+=Math.abs(delta);if(delta>eps)advances++;
        }
        double net=mid(d,e)-mid(d,a);
        if(advances<2||net<typical*.75||travel<=0||net/travel<.50)return null;
        // A genuine recent impulse: directional highs/lows and close advance.
        double impulseStart=lo(d,c),peak=hi(d,e),amp=peak-impulseStart;
        if(amp<Math.max(8,typical*1.25)||hi(d,e)<hi(d,prev)||
            lo(d,e)<lo(d,prev)-eps||hi(d,prev)<hi(d,c)-eps||
            mid(d,e)-mid(d,c)<typical*.65||peak-close(d,e)>typical*.65)return null;
        double floor=lo(d,live),pullHigh=Double.NEGATIVE_INFINITY;
        for(int i=end+1;i<n;i++){
            Atlas25Core.Bar p=bars.get(i);
            floor=Math.min(floor,lo(d,p));pullHigh=Math.max(pullHigh,hi(d,p));
        }
        double price=close(d,live),depth=peak-floor;
        // Allow a real 18–67% correction, including shallower pullbacks.
        // Noise, breaks of the impulse origin or prior peak still invalidate.
        if(depth<Math.max(Math.max(4,typical*.25),amp*MIN_PULL)||depth>amp*MAX_PULL||floor<=impulseStart||
            pullHigh>peak+eps||hi(d,live)>peak+eps)return null;
        double level=floor+depth*RECOVER,room=Math.max(Math.max(2,typical*.30),depth*(1-MAX_RECOVER));
        if(price>peak-room)return null; // leave meaningful room before the previous extreme
        boolean confirmable=price>=level+eps && price<=floor+depth*MAX_RECOVER;
        return new Setup(d,e.x,live.x,peak,floor,level,price,typical,confirmable);
    }

    public static boolean keepWatching(long now,long deadline,long observed,boolean sameSetup){
        return sameSetup&&observed>0&&now>=deadline&&now-deadline<WATCH_MS-SCAN_MS&&
            now>=observed&&now-observed<=FRESH_MS;
    }

    public static final class Tracker {
        private String pair="";
        private long epoch=-1,generation=-1,previousAt=-1,issuedAt=-1;
        private int issuedAnchor=-10000,issuedSide;
        private Setup previous;
        private boolean waiting;
        public synchronized boolean waiting(){return waiting;}

        public synchronized Atlas25Core.LiveEntry observe(String p,long e,long g,long tick,Atlas25Core.LiveBody b){
            if(p==null||p.isEmpty()){reset();pair="";return null;}
            if(!p.equals(pair)||epoch!=e||generation!=g){reset();pair=p;epoch=e;generation=g;}
            Setup s=b==null?null:b.structure808;
            if(s==null){previous=null;previousAt=-1;waiting=false;return null;}
            if(tick<=previousAt)return null;
            if(issuedAt>=0&&tick>=issuedAt&&tick-issuedAt<WATCH_MS&&issuedSide==s.side&&
                Math.abs(issuedAnchor-s.anchorX)<=3){waiting=false;return null;}
            Setup a=previous;long delta=tick-previousAt;
            previous=s;previousAt=tick;waiting=true;
            if(a==null||delta<500||delta>FRESH_MS||!s.confirmable||a.side!=s.side||
                Math.abs(a.anchorX-s.anchorX)>2||Math.abs(a.liveX-s.liveX)>2||
                Math.abs(a.peak-s.peak)>2||Math.abs(a.floor-s.floor)>2||
                Math.abs(a.level-s.level)>2)return null;
            double eps=Math.max(1,s.typical*.06);
            // Early recovery on two fresh frames. Accept a one-epsilon band
            // around the threshold to tolerate pixel rounding, not a late chase.
            // No signal if the prior frame was already confirmable or if price stalls.
            if(a.confirmable||a.price>a.level+eps||s.price<s.level+eps||s.price-a.price<eps)return null;
            issuedAt=tick;issuedAnchor=s.anchorX;issuedSide=s.side;waiting=false;
            return new Atlas25Core.LiveEntry(p,s.side>0?"BUY":"SELL",e,tick);
        }
        private void reset(){previous=null;previousAt=issuedAt=-1;issuedAnchor=-10000;issuedSide=0;waiting=false;}
    }
}
