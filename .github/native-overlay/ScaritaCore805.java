package com.scalpatlas.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Read-only pixel geometry. No broker or Android dependency. A signed
 * price axis makes BUY and SELL exact mirrors. No assumed market prices. */
public final class ScaritaCore805 {
    public static final long SCAN_MS=10_000L, ANALYSIS_MS=1_000L, FRESH_MS=2_500L, WATCH_MS=300_000L;
    public static final class Setup {
        public final int side, anchorX, secondX, liveX, scale, touchX, ordinal;
        public final double line, slope, tolerance, price, wick, room, body, low, open;
        public final boolean warning, confirmable;
        Setup(int side,int a,int b,int x,int scale,double line,double slope,double tol,
              double price,double wick,double room,double body,double low,double open,
              boolean warning,boolean confirmable,int touchX,int ordinal){
            this.side=side;anchorX=a;secondX=b;liveX=x;this.scale=scale;this.line=line;
            this.slope=slope;tolerance=tol;this.price=price;this.wick=wick;this.room=room;
            this.body=body;this.low=low;this.open=open;this.warning=warning;this.confirmable=confirmable;this.touchX=touchX;this.ordinal=ordinal;
        }
    }
    private static double q(int s,double y){return -s*y;}
    private static double low(int s,Atlas25Core.Bar b){return q(s,s>0?b.bottom:b.top);}
    private static double high(int s,Atlas25Core.Bar b){return q(s,s>0?b.top:b.bottom);}
    private static double close(int s,Atlas25Core.Bar b){return q(s,b.side>0?b.bodyTop:b.bodyBottom);}
    private static double open(int s,Atlas25Core.Bar b){return q(s,b.side>0?b.bodyBottom:b.bodyTop);}
    private static double mid(int s,Atlas25Core.Bar b){return q(s,b.bodyCenter());}
    private static int height(Atlas25Core.Bar b){return b.bodyBottom-b.bodyTop+1;}
    private static boolean adjacent(Atlas25Core.Bar a,Atlas25Core.Bar b,int gap){
        double dx=b.x-a.x;return dx>=gap*.65&&dx<=gap*1.5;
    }
    /** A local trend is established by two actual confirmed wick extrema,
     * not by a broad trend average or a fixed count of consecutive candles.
     * Each subsequent DISTINCT retest can qualify after a departure. */
    static Setup detect(List<Atlas25Core.Bar> bars,Atlas25Core.Bar live,int chartHeight) {
        if(bars==null||live==null||live.side==0||bars.size()<4||chartHeight<100)return null;
        int n=bars.size(),gap=live.x-bars.get(n-1).x;
        if(gap<3)return null;
        int first=n-1;Atlas25Core.Bar next=live;
        while(first>=0&&n-first<=32&&adjacent(bars.get(first),next,gap)){next=bars.get(first);first--;}
        first++;
        // Only optically present bars establish geometry. There is no 7-bar
        // rule. A gap before the two anchors does not affect a local line.
        if(n-first<4)return null;
        int[] heights=new int[Math.min(n-first,14)];
        for(int i=0;i<heights.length;i++)heights[i]=height(bars.get(n-1-i));
        Arrays.sort(heights); double body=Math.max(3,heights[heights.length/2]);
        Setup best=null;
        for(int s:new int[]{1,-1}){
            Setup sideBest=null;double bestScore=Double.POSITIVE_INFINITY;
            ArrayList<Integer> pivots=new ArrayList<>();
            for(int i=first;i<n-1;i++){
                Atlas25Core.Bar v=bars.get(i), following=bars.get(i+1);
                double l=low(s,v);boolean bounce=following.side==s&&close(s,following)>close(s,v);
                boolean prior=i>first&&(l<=low(s,bars.get(i-1))||
                    (v.side==-s&&bounce));
                // At the visible edge only a genuine opposing-color candle
                // followed by a confirmed return can be a pivot.
                if(i==first)prior=v.side==-s&&bounce;
                if(prior&&l<low(s,following)&&close(s,following)-l>=Math.max(2,body*.12))pivots.add(i);
            }
            for(int j=1;j<pivots.size();j++)for(int k=0;k<j;k++){
                int a=pivots.get(k),b=pivots.get(j),span=b-a;
                if(span<2||span>28)continue;
                Atlas25Core.Bar A=bars.get(a),B=bars.get(b);
                double rise=low(s,B)-low(s,A);
                if(rise<Math.max(1.5,body*.12)||rise>span*body*1.3)continue;
                double slope=rise/(B.x-A.x),tol=Math.max(2,body*.24);
                double line=low(s,B)+slope*(live.x-B.x);
                double excursion=Math.max(3,body*.35);
                boolean valid=true,departed=false,between=false;
                double barrier=Double.POSITIVE_INFINITY,peak=Double.NEGATIVE_INFINITY;
                int ordinal=2,lastTouch=B.x;
                boolean priorTouch=false;int priorTouchX=-1;
                // Two confirmed pivots separated by an actual excursion, then
                // a distinct departure/retest. Consecutive candles contacting
                // support count as ONE touch, never multiple signals.
                for(int i=a+1;i<n;i++){
                    Atlas25Core.Bar v=bars.get(i);
                    double at=low(s,A)+slope*(v.x-A.x);
                    double l=low(s,v),c=close(s,v),hi=high(s,v);
                    if(i<b&&hi-at>=excursion)between=true;
                    if(c<at-tol*2.0||l<at-Math.max(body*1.8,tol*5)){valid=false;break;}
                    if(i<=b)continue;
                    peak=Math.max(peak,hi);
                    if(l>at+tol&&hi-at>=excursion){departed=true;priorTouch=false;}
                    else if(departed&&l<=at+tol){
                        ordinal++;lastTouch=v.x;priorTouch=true;priorTouchX=v.x;departed=false;
                    }else if(priorTouch&&l<=at+tol)priorTouchX=v.x;
                    if(c-at>=Math.max(excursion,tol*1.5)){departed=true;priorTouch=false;}
                }
                if(!valid||!between||!Double.isFinite(peak))continue;
                double l=low(s,live),p=close(s,live),o=open(s,live),wick=Math.min(p,o)-l;
                boolean liveTouch=l<=line+tol&&l>=line-Math.max(body*1.8,tol*5);
                boolean recentClosedTouch=priorTouch&&priorTouchX>=0&&live.x-priorTouchX<=gap*1.5;
                // Third or later touch, not entry on the first two anchors.
                if(!((departed&&liveTouch)||(recentClosedTouch&&ordinal>=3)))continue;
                int touch=departed&&liveTouch?live.x:lastTouch;
                int touchOrdinal=departed&&liveTouch?ordinal+1:ordinal;
                if(p<line-Math.max(body*1.8,tol*5)||p-line>Math.max(tol*2.7,body*.72))continue;
                // Nearest visible swing in the direction of recovery, plus
                // previous impulse high/low. No guessed barrier.
                barrier=peak;
                for(int i=first+1;i<n-1;i++){
                    double h=high(s,bars.get(i));
                    if(h>line+tol&&h>=high(s,bars.get(i-1))&&h>=high(s,bars.get(i+1)))barrier=Math.min(barrier,h);
                }
                double room=barrier-p;
                if(peak-line<excursion||room<Math.max(3,body*.30))continue;
                boolean warn=l<line-tol||(recentClosedTouch&&low(s,bars.get(n-1))<line-slope*gap-tol);
                // Rejection may be on the live candle or on the immediately
                // previous closed pullback, followed by live directional return.
                boolean rejection=wick>=Math.max(1,body*.08)||recentClosedTouch;
                boolean confirm=live.side==s&&rejection&&p>=line+Math.max(1,tol*.30)&&height(live)<=Math.max(5,body*.90);
                Setup candidate=new Setup(s,A.x,B.x,live.x,span>=5?2:1,line,slope,tol,p,wick,room,body,l,o,warn,confirm,touch,touchOrdinal);
                double distance=Math.abs(Math.min(l,line)-line);
                // Prefer a line with more demonstrated contacts and actual
                // earlier anchors; do not rebuild it at every later retest.
                double score=distance/tol-touchOrdinal*.40-span*.015;
                if(sideBest==null||score<bestScore){sideBest=candidate;bestScore=score;}
            }
            if(sideBest!=null){
                if(best!=null)return null; // competing local directions => no order
                best=sideBest;
            }
        }
        return best;
    }
    public static boolean keepWatching(long now,long deadline,long observed,boolean sameSetup){
        return sameSetup&&observed>0&&now>=deadline&&now-deadline<WATCH_MS-SCAN_MS&&now>=observed&&now-observed<=FRESH_MS;
    }
    public static final class Tracker {
        private String pair="";
        private long epoch=-1,generation=-1,previousAt=-1,issuedAt=-1;
        private int issuedX=-10000,issuedLive=-10000;
        private Setup previous;
        private boolean waiting;
        public synchronized boolean waiting(){return waiting;}
        public synchronized Atlas25Core.LiveEntry observe(String p,long e,long g,long tick,Atlas25Core.LiveBody b){
            if(p==null||p.isEmpty()){reset();pair="";return null;}
            if(!p.equals(pair)||epoch!=e||generation!=g){reset();pair=p;epoch=e;generation=g;}
            Setup s=b==null?null:b.scarita805;
            if(s==null){previous=null;previousAt=-1;waiting=false;return null;}
            if(issuedAt>=0&&tick-issuedAt<WATCH_MS&&(Math.abs(issuedX-s.touchX)<=3||Math.abs(issuedLive-s.liveX)<=3)){waiting=false;return null;}
            if(tick<=previousAt)return null;
            Setup a=previous;long delta=tick-previousAt;
            previous=s;previousAt=tick;waiting=true;
            if(a==null||delta<500||delta>FRESH_MS||!s.confirmable||a.side!=s.side||
                Math.abs(a.anchorX-s.anchorX)>2||Math.abs(a.secondX-s.secondX)>2||
                Math.abs(a.liveX-s.liveX)>2||Math.abs(a.touchX-s.touchX)>3||Math.abs(a.line-s.line)>Math.max(1,s.tolerance*.4)||
                Math.abs(a.open-s.open)>2)return null;
            // A temporary penetration is a WATCH, not an order. Confirm only
            // subsequent upward/downward recovery from the line on fresh frames.
            double step=Math.max(1,s.body*.05);
            if(a.price-a.low>Math.max(a.tolerance*2.5,a.body*.65)||s.price-a.price<step)return null;
            issuedX=s.touchX;issuedLive=s.liveX;issuedAt=tick;waiting=false;
            return new Atlas25Core.LiveEntry(p,s.side>0?"BUY":"SELL",e,tick);
        }
        private void reset(){previous=null;previousAt=issuedAt=-1;issuedX=issuedLive=-10000;waiting=false;}
    }
}
