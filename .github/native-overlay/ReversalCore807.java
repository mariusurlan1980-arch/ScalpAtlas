package com.scalpatlas.app;

import java.util.Arrays;
import java.util.List;

/** ATLAS RETRAGERE 50%: observed impulse, rapid 50% pullback and two recovery observations within the SAME M5 candle.
 * Read-only geometry, exact mirror for BUY and SELL; never dispatches an order. */
public final class ReversalCore807 {
    public static final long SCAN_MS=10_000L, ANALYSIS_MS=1_000L,
        FRESH_MS=2_500L, WATCH_MS=300_000L;
    public static final long SHOCK_MS=5_000L;

    public static final class Setup {
        public final int side, neutralX, liveX;
        public final double open, price, neutralClose, neutralExtreme, typicalBody, wickPeak;
        public final boolean confirmable;
        Setup(int side,int neutralX,int liveX,double open,double price,
              double neutralClose,double neutralExtreme,double typicalBody,double wickPeak,boolean confirmable) {
            this.side=side;this.neutralX=neutralX;this.liveX=liveX;
            this.open=open;this.price=price;this.neutralClose=neutralClose;
            this.neutralExtreme=neutralExtreme;this.typicalBody=typicalBody;this.wickPeak=wickPeak;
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
        if(bars==null||live==null||live.side==0||bars.size()<5||chartHeight<100)return null;
        int n=bars.size(),side=live.side;
        Atlas25Core.Bar reference=bars.get(n-1);
        int gap=live.x-reference.x;
        if(gap<3)return null;
        int from=n-1;
        while(from>0&&n-from<12&&adjacent(bars.get(from-1),bars.get(from),gap))from--;
        if(n-from<5)return null;
        double typical=medianHeight(bars,from,n);
        // Same dominant closed-candle proof used by SA808. The live candle
        // is not included in the trend classification.
        if(!dominant(bars,from,n,side,typical))return null;
        double o=open(side,live),p=close(side,live),peak=high(side,live);
        double nc=close(side,reference),ne=extreme(side,reference);
        if(Math.abs(o-nc)>Math.max(3,typical*.30))return null;
        if(p<=o||peak<p||peak-o<Math.max(6,typical*.35))return null;
        // A wick is geometry, not timing. Only Tracker can establish the time
        // ordering and emit an entry after separately observed price motion.
        return new Setup(side,reference.x,live.x,o,p,nc,ne,typical,peak,true);
    }

    public static boolean keepWatching(long now,long deadline,long observed,boolean sameSetup) {
        return sameSetup&&observed>0&&now>=deadline&&now-deadline<WATCH_MS-SCAN_MS
            &&now>=observed&&now-observed<=FRESH_MS;
    }

    public static final class Tracker {
        private String pair="";
        private long epoch=-1,generation=-1,previousAt=-1,peakAt=-1,issuedAt=-1;
        private int issuedX=-10000,issuedSide;
        private Setup previous,issued;
        private double peak=Double.NaN,trough=Double.NaN;
        private int advances;
        private boolean waiting;
        private String phase="AȘTEPT IMPULS";
        public synchronized boolean waiting(){return waiting;}
        public synchronized String phase(){return phase;}

        private static boolean same(Setup a,Setup s){
            return a!=null&&s!=null&&a.side==s.side&&Math.abs(a.neutralX-s.neutralX)<=2
                &&Math.abs(a.liveX-s.liveX)<=2&&Math.abs(a.open-s.open)<=1
                &&Math.abs(a.neutralClose-s.neutralClose)<=1&&Math.abs(a.neutralExtreme-s.neutralExtreme)<=2
                &&Math.abs(a.typicalBody-s.typicalBody)<=2;
        }
        private void clearSetup(){
            previous=null;previousAt=peakAt=-1;peak=trough=Double.NaN;advances=0;
            waiting=false;phase="AȘTEPT IMPULS";
        }
        private void observePeak(Setup s,long tick){
            // Do not infer the time of an already-existing wick.
            if(s.wickPeak-s.price<=1){
                peak=s.wickPeak;peakAt=tick;trough=Double.NaN;advances=0;
                waiting=true;phase="AȘTEPT RETRAGERE 50%";
            }
        }

        public synchronized Atlas25Core.LiveEntry observe(String p,long e,long g,long tick,Atlas25Core.LiveBody b) {
            if(p==null||p.isEmpty()){reset();pair="";return null;}
            if(!p.equals(pair)||epoch!=e||generation!=g){reset();pair=p;epoch=e;generation=g;}
            Setup s=b==null?null:b.reversal807;
            if(s==null){clearSetup();return null;}
            if(tick<=previousAt)return null;
            if(issuedAt>=0&&tick>=issuedAt&&tick-issuedAt<WATCH_MS
                &&issuedSide==s.side&&Math.abs(issuedX-s.liveX)<=3&&same(issued,s)){
                waiting=false;phase="SEMNAL DEJA EVALUAT";return null;
            }
            Setup a=previous;long delta=tick-previousAt;
            if(!same(a,s)||delta<500||delta>FRESH_MS){
                clearSetup();previous=s;previousAt=tick;observePeak(s,tick);return null;
            }
            previous=s;previousAt=tick;
            if(!Double.isFinite(peak)){observePeak(s,tick);return null;}
            // A new high/low means a new impulse; never chase the prior peak.
            if(s.price>=peak||s.wickPeak>peak+1){
                clearSetup();previous=s;previousAt=tick;observePeak(s,tick);return null;
            }
            if(s.wickPeak<peak-1){clearSetup();return null;} // chart redraw/scale
            double excursion=peak-s.open;
            if(excursion<=0||s.price<=s.open){clearSetup();return null;}
            if(!Double.isFinite(trough)){
                if(tick-peakAt>SHOCK_MS){clearSetup();return null;}
                waiting=true;phase="AȘTEPT RETRAGERE 50%";
                // At least 50%, while the candle remains in its trend direction.
                if(2*(peak-s.price)>=excursion){
                    trough=s.price;advances=0;phase="RETRAGERE 50% • AȘTEPT REVENIRE";
                }
                return null;
            }
            waiting=true;phase="RETRAGERE 50% • CONFIRM REVENIRE";
            if(s.price<=trough){trough=s.price;advances=0;return null;}
            if(s.price-a.price>=1)advances++;
            else advances=0;
            if(advances<2)return null;
            if(s.price>=peak||s.price<=trough)return null;
            issuedX=s.liveX;issuedSide=s.side;issuedAt=tick;issued=s;
            waiting=false;phase="SEMNAL DEJA EVALUAT";
            return new Atlas25Core.LiveEntry(p,s.side>0?"BUY":"SELL",e,tick);
        }
        private void reset(){clearSetup();issuedAt=-1;issuedX=-10000;issuedSide=0;issued=null;}
    }
}
