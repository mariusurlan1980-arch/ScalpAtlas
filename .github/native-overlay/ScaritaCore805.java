package com.scalpatlas.app;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Read-only pixel geometry. No broker or Android dependency. A signed
 * price axis makes BUY and SELL exact mirrors. No assumed market prices. */
public final class ScaritaCore805 {
    public static final long SCAN_MS=10_000L, ANALYSIS_MS=1_000L, FRESH_MS=2_500L, WATCH_MS=300_000L;
    public static final class Setup {
        public final int side, anchorX, secondX, liveX, scale;
        public final double line, slope, tolerance, price, wick, room, body, low, open;
        public final boolean warning, confirmable;
        Setup(int side,int a,int b,int x,int scale,double line,double slope,double tol,
              double price,double wick,double room,double body,double low,double open,
              boolean warning,boolean confirmable){
            this.side=side;anchorX=a;secondX=b;liveX=x;this.scale=scale;this.line=line;
            this.slope=slope;tolerance=tol;this.price=price;this.wick=wick;this.room=room;
            this.body=body;this.low=low;this.open=open;this.warning=warning;this.confirmable=confirmable;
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
    private static double mean(List<Atlas25Core.Bar> bs,int from,int to,int s){
        double sum=0;for(int i=from;i<to;i++)sum+=mid(s,bs.get(i));return sum/(to-from);
    }
    static Setup detect(List<Atlas25Core.Bar> bars,Atlas25Core.Bar live,int chartHeight) {
        if(bars==null||live==null||live.side==0||bars.size()<7||chartHeight<100)return null;
        int n=bars.size(),gap=live.x-bars.get(n-1).x;
        if(gap<3)return null;
        int first=n-1;Atlas25Core.Bar next=live;
        while(first>=0&&n-first<=28&&adjacent(bars.get(first),next,gap)){next=bars.get(first);first--;}
        first++;
        if(n-first<7)return null;
        int[] heights=new int[Math.min(n-first,14)];
        for(int i=0;i<heights.length;i++)heights[i]=height(bars.get(n-1-i));
        Arrays.sort(heights); double body=Math.max(3,heights[heights.length/2]);
        // Broad trend: rising/falling groups plus actual positive slope.
        int broad=Math.max(first,n-20), m=n-broad, third=Math.max(2,m/3);
        int trend=0;
        for(int s:new int[]{1,-1}){
            double a=mean(bars,broad,broad+third,s), b=mean(bars,broad+third,n-third,s),
                c=mean(bars,n-third,n,s);
            if(b-a>=body*.30&&c-b>=body*.20&&c-a>=body*1.1)trend=s;
        }
        if(trend==0)return null;
        int s=trend;
        ArrayList<Integer> pivots=new ArrayList<>();
        for(int i=first+1;i<n-1;i++){
            double l=low(s,bars.get(i));
            if((l<=low(s,bars.get(i-1)) || (bars.get(i).side==-s && bars.get(i+1).side==s && close(s,bars.get(i+1))>close(s,bars.get(i)))) && l<low(s,bars.get(i+1)))pivots.add(i);
        }
        Setup best=null;
        // Test broad stair (5+ candle separation) and interior stair
        // (2–4); each line is defined by two actual confirmed wick pivots.
        for(int j=pivots.size()-1;j>=1;j--){
            int b=pivots.get(j);
            if(n-1-b>9)continue;
            for(int k=j-1;k>=0;k--){
                int a=pivots.get(k),span=b-a;
                if(span<2||span>20)continue;
                Atlas25Core.Bar A=bars.get(a),B=bars.get(b);
                double rise=low(s,B)-low(s,A);
                if(rise<Math.max(2,body*.20)||rise>span*body*1.3)continue;
                double slope=rise/(B.x-A.x),tol=Math.max(2,body*.22);
                double line=low(s,B)+slope*(live.x-B.x);
                // Closed bars must not invalidate the line. A live wick may
                // temporarily pierce; only a deep structural break invalidates.
                boolean valid=true; double peak=Double.NEGATIVE_INFINITY;
                for(int i=a+1;i<n;i++){
                    Atlas25Core.Bar v=bars.get(i);double at=low(s,A)+slope*(v.x-A.x);
                    if(close(s,v)<at-tol*1.5||low(s,v)<at-tol*3){valid=false;break;}
                    if(i>=b)peak=Math.max(peak,high(s,v));
                }
                if(!valid)continue;
                double l=low(s,live),p=close(s,live),o=open(s,live);
                double wick=Math.min(p,o)-l;
                // Pullback must touch/approach support, not chase trend.
                if(peak-line<Math.max(4,body*.55)||l>line+tol||l<line-Math.max(body*1.8,tol*5))continue;
                // Prior impulse extreme and older visible swing peaks are
                // conservative resistance/support, never invented room.
                double barrier=peak;
                for(int i=first+1;i<n-1;i++){
                    double h=high(s,bars.get(i));
                    if(h>line+tol&&h>=high(s,bars.get(i-1))&&h>=high(s,bars.get(i+1)))barrier=Math.min(barrier,h);
                }
                double room=barrier-p;
                if(room<Math.max(3,body*.30)||p-line>Math.max(tol*2.7,body*.72))continue;
                boolean warn=l<line-tol;
                boolean confirm=live.side==s&&wick>=Math.max(2,body*.13)&&
                    p>=line+Math.max(1,tol*.35)&&height(live)<=Math.max(5,body*.9);
                Setup candidate=new Setup(s,A.x,B.x,live.x,span>=5?2:1,line,slope,tol,p,wick,room,body,l,o,warn,confirm);
                // Closest credible support/resistance to the observed wick.
                if(best==null||Math.abs(l-line)<Math.abs(best.low-best.line)-.1)best=candidate;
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
        private int issuedX=-10000;
        private Setup previous;
        private boolean waiting;
        public synchronized boolean waiting(){return waiting;}
        public synchronized Atlas25Core.LiveEntry observe(String p,long e,long g,long tick,Atlas25Core.LiveBody b){
            if(p==null||p.isEmpty()){reset();pair="";return null;}
            if(!p.equals(pair)||epoch!=e||generation!=g){reset();pair=p;epoch=e;generation=g;}
            Setup s=b==null?null:b.scarita805;
            if(s==null){previous=null;previousAt=-1;waiting=false;return null;}
            if(issuedAt>=0&&tick-issuedAt<WATCH_MS&&Math.abs(issuedX-s.liveX)<=3){waiting=false;return null;}
            if(tick<=previousAt)return null;
            Setup a=previous;long delta=tick-previousAt;
            previous=s;previousAt=tick;waiting=true;
            if(a==null||delta<500||delta>FRESH_MS||!s.confirmable||a.side!=s.side||
                Math.abs(a.anchorX-s.anchorX)>2||Math.abs(a.secondX-s.secondX)>2||
                Math.abs(a.liveX-s.liveX)>2||Math.abs(a.line-s.line)>Math.max(1,s.tolerance*.4)||
                Math.abs(a.open-s.open)>2)return null;
            // A temporary penetration is a WATCH, not an order. Confirm only
            // subsequent upward/downward recovery from the line on fresh frames.
            double step=Math.max(1,s.body*.05);
            if(a.price>a.line+a.tolerance*.65||s.price-a.price<step)return null;
            issuedX=s.liveX;issuedAt=tick;waiting=false;
            return new Atlas25Core.LiveEntry(p,s.side>0?"BUY":"SELL",e,tick);
        }
        private void reset(){previous=null;previousAt=issuedAt=-1;issuedX=-10000;waiting=false;}
    }
}
