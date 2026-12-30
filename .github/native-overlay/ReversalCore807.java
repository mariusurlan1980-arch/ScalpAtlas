package com.scalpatlas.app;

import java.util.Arrays;
import java.util.List;

/** ATLAS INVERSARE A: first live candle against a fading prior trend.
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

    static Setup detect(List<Atlas25Core.Bar> bars,Atlas25Core.Bar live,int chartHeight) {
        if(bars==null||live==null||live.side==0||bars.size()<5||chartHeight<100)return null;
        int n=bars.size();
        Atlas25Core.Bar neutral=bars.get(n-1);
        if(neutral.side==0)return null;
        int side=-neutral.side, gap=live.x-neutral.x;
        if(gap<3)return null;

        // Adaptive window: at least four readable trend candles, with up to 12
        // previous consecutive candles, not a compulsory seven-candle pattern.
        int first=n-1;
        while(first>0&&n-1-first<12&&adjacent(bars.get(first-1),bars.get(first),gap))first--;
        for(int start=Math.max(first,n-13);start<=n-5;start++) {
            int m=n-1-start;
            int[] heights=new int[m];int opposite=0,advances=0;
            double priorExtreme=Double.POSITIVE_INFINITY;
            for(int i=start;i<n-1;i++){
                Atlas25Core.Bar b=bars.get(i);
                if(b.side==-side)opposite++;
                if(i>start&&close(side,b)<close(side,bars.get(i-1)))advances++;
                heights[i-start]=height(b);
                priorExtreme=Math.min(priorExtreme,extreme(side,b));
            }
            Arrays.sort(heights);
            double typical=Math.max(3,heights[m/2]);
            double before=close(side,bars.get(n-2)), nc=close(side,neutral), ne=extreme(side,neutral);
            double movement=open(side,bars.get(start))-before;

            // Clear prior decline (BUY) or rise (SELL), with loss of momentum
            // on a small last candle of the old direction near the extreme.
            if(opposite*5<m*3||advances*2<m-1||movement<typical*1.4)continue;
            if(height(neutral)>Math.max(3,typical*.50))continue;
            if(ne>priorExtreme+Math.max(2,typical*.22))continue;
            if(nc>before+Math.max(2,typical*.20))continue;

            double o=open(side,live),p=close(side,live),le=extreme(side,live);
            if(Math.abs(o-nc)>Math.max(3,typical*.30))continue;
            if(le<ne-Math.max(3,typical*.45))continue;
            // Do not chase an already elongated live candle. The last
            // closed candle must still be the small opposite-color candle.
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
            // On first visible reversal candle: a fresh observation followed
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
