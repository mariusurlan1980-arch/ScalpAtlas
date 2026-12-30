package com.scalpatlas.app;

import java.util.Arrays;
import java.util.List;

/** ATLAS CONTINUARE: first live candle resuming a verified dominant trend after a fading pullback.
 * Read-only geometry, exact mirror for BUY and SELL; never dispatches an order. */
public final class ReversalCore807 {
    public static final long SCAN_MS=10_000L, ANALYSIS_MS=1_000L,
        FRESH_MS=2_500L, WATCH_MS=300_000L;

    public static final class Setup {
        public final int side, neutralX, liveX;
        public final double open, price, neutralClose, neutralExtreme, typicalBody;
        public final boolean confirmable;
        Setup(int side,int neutralX,int liveX,double open,double price,
              double neutralClose,double neutralExtreme,double typicalBody,boolean confirmable) {
            this.side=side;this.neutralX=neutralX;this.liveX=liveX;
            this.open=open;this.price=price;this.neutralClose=neutralClose;
            this.neutralExtreme=neutralExtreme;this.typicalBody=typicalBody;
            this.confirmable=confirmable;
        }
    }

    private static double open(int side,Atlas25Core.Bar b) {
        return -side*(b.side>0?b.bodyBottom:b.bodyTop);
    }
    private static double close(int side,Atlas25Core.Bar b) {
        return -side*(b.side>0?b.bodyTop:b.bodyBottom);
    }
    private static double extreme(int side,Atlas25Core.Bar b) {
        return -side*(side>0?b.bottom:b.top);
    }
    private static int height(Atlas25Core.Bar b) {return b.bodyBottom-b.bodyTop+1;}
    private static boolean adjacent(Atlas25Core.Bar a,Atlas25Core.Bar b,int gap) {
        return b.x-a.x>=gap*.65&&b.x-a.x<=gap*1.5;
    }

    private static double high(int side,Atlas25Core.Bar b) {
        return -side*(side>0?b.top:b.bottom);
    }
    private static double medianHeight(List<Atlas25Core.Bar> bars,int from,int to) {
        int[] heights=new int[to-from];
        for(int i=from;i<to;i++)heights[i-from]=height(bars.get(i));
        Arrays.sort(heights);
        return Math.max(3,heights[heights.length/2]);
    }

    /** Dominant direction must be visible BEFORE the local correction.
     * Five or more consecutive closed bars; compare directional closes and
     * the two halves' actual highs/lows, not merely candle color. */
    private static boolean dominant(List<Atlas25Core.Bar> bars,int from,int to,int side,
            double body) {
        int n=to-from, mid=from+n/2, favorable=0;
        if(n<5 || bars.get(to-1).side!=side)return false;
        double firstHigh=Double.NEGATIVE_INFINITY,firstLow=Double.POSITIVE_INFINITY;
        double lastHigh=Double.NEGATIVE_INFINITY,lastLow=Double.POSITIVE_INFINITY;
        for(int i=from;i<to;i++){
            Atlas25Core.Bar b=bars.get(i);
            if(i>from&&close(side,b)>close(side,bars.get(i-1)))favorable++;
            if(i<mid){firstHigh=Math.max(firstHigh,high(side,b));firstLow=Math.min(firstLow,extreme(side,b));}
            else {lastHigh=Math.max(lastHigh,high(side,b));lastLow=Math.min(lastLow,extreme(side,b));}
        }
        double step=Math.max(2,body*.20);
        return favorable*5>=3*(n-1)
            &&close(side,bars.get(to-1))-open(side,bars.get(from))>=body*1.5
            &&lastHigh>=firstHigh+step&&lastLow>=firstLow+step;
    }

    static Setup detect(List<Atlas25Core.Bar> bars,Atlas25Core.Bar live,int chartHeight) {
        if(bars==null||live==null||live.side==0||bars.size()<7||chartHeight<100)return null;
        int n=bars.size();
        Atlas25Core.Bar neutral=bars.get(n-1);
        if(neutral.side==0)return null;
        int side=-neutral.side, gap=live.x-neutral.x;
        if(gap<3)return null;

        int contiguous=n-1;
        while(contiguous>0&&n-contiguous<18&&adjacent(bars.get(contiguous-1),bars.get(contiguous),gap))contiguous--;

        // A short counter-direction correction contains the small fading
        // candle from SA807. Its reversal must agree with the older trend;
        // long reversals, flat markets and ambiguous/hidden context fail closed.
        for(int pull=2;pull<=6;pull++) {
            int start=n-pull, from=Math.max(contiguous,start-12);
            if(start-from<5)continue;
            double typical=medianHeight(bars,from,start);
            if(!dominant(bars,from,start,side,typical))continue;
            double peak=high(side,bars.get(start-1)),base=Double.POSITIVE_INFINITY;
            for(int i=from;i<start;i++)base=Math.min(base,extreme(side,bars.get(i)));
            double impulse=peak-base;
            if(impulse<typical*1.5)continue;

            int opposite=0,advances=0;
            double floor=Double.POSITIVE_INFINITY;
            boolean broken=false;
            for(int i=start;i<n;i++){
                Atlas25Core.Bar b=bars.get(i);
                if(b.side==-side)opposite++;
                if(i==start ? close(side,b)<close(side,bars.get(i-1)) :
                    close(side,b)<=close(side,bars.get(i-1)))advances++;
                if(high(side,b)>peak+Math.max(3,typical*.25))broken=true;
                floor=Math.min(floor,extreme(side,b));
            }
            if(broken||opposite*5<pull*3||advances*2<pull)continue;
            double depth=peak-floor;
            if(depth<Math.max(3,typical*.25)||depth>impulse*.65||floor<=base)continue;
            double before=close(side,bars.get(n-2)),nc=close(side,neutral),ne=extreme(side,neutral);
            if(height(neutral)>Math.max(3,typical*.60))continue;
            if(ne>floor+Math.max(2,typical*.22)||nc>before+Math.max(2,typical*.20))continue;

            double o=open(side,live),p=close(side,live),le=extreme(side,live);
            if(Math.abs(o-nc)>Math.max(3,typical*.30))continue;
            if(le<ne-Math.max(3,typical*.45)||peak-le>impulse*.65||le<=base)continue;
            if(height(live)>Math.max(4,typical*.85))continue;
            boolean confirmable=live.side==side&&p-o>=Math.max(2,typical*.06)
                &&p-nc>=Math.max(1,typical*.04);
            return new Setup(side,neutral.x,live.x,o,p,nc,ne,typical,confirmable);
        }
        return null;
    }

    public static boolean keepWatching(long now,long deadline,long observed,boolean sameSetup) {
        return sameSetup&&observed>0&&now>=deadline&&now-deadline<WATCH_MS-SCAN_MS
            &&now>=observed&&now-observed<=FRESH_MS;
    }

    public static final class Tracker {
        private String pair="";
        private long epoch=-1,generation=-1,previousAt=-1,issuedAt=-1;
        private int issuedX=-10000,issuedSide;
        private Setup previous;
        private boolean waiting;
        public synchronized boolean waiting(){return waiting;}

        public synchronized Atlas25Core.LiveEntry observe(String p,long e,long g,long tick,Atlas25Core.LiveBody b) {
            if(p==null||p.isEmpty()){reset();pair="";return null;}
            if(!p.equals(pair)||epoch!=e||generation!=g){reset();pair=p;epoch=e;generation=g;}
            Setup s=b==null?null:b.reversal807;
            if(s==null){previous=null;previousAt=-1;waiting=false;return null;}
            if(tick<=previousAt)return null;
            if(issuedAt>=0&&tick>=issuedAt&&tick-issuedAt<WATCH_MS
                &&issuedSide==s.side&&Math.abs(issuedX-s.liveX)<=3){waiting=false;return null;}
            Setup a=previous;
            long delta=tick-previousAt;
            previous=s;previousAt=tick;waiting=true;
            // On first live continuation candle after a verified pullback: a fresh observation followed
            // by actual movement toward its new color; never wait for candle B.
            if(a==null||delta<500||delta>FRESH_MS||!s.confirmable||a.side!=s.side||
                Math.abs(a.neutralX-s.neutralX)>2||Math.abs(a.liveX-s.liveX)>2||
                Math.abs(a.open-s.open)>2||Math.abs(a.neutralClose-s.neutralClose)>2||
                Math.abs(a.neutralExtreme-s.neutralExtreme)>3||
                s.price-a.price<Math.max(1,s.typicalBody*.035))return null;
            issuedX=s.liveX;issuedSide=s.side;issuedAt=tick;waiting=false;
            return new Atlas25Core.LiveEntry(p,s.side>0?"BUY":"SELL",e,tick);
        }
        private void reset(){previous=null;previousAt=issuedAt=-1;issuedX=-10000;issuedSide=0;waiting=false;}
    }
}
