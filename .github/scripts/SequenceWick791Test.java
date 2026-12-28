package com.scalpatlas.app;
import java.util.*;
public final class SequenceWick791Test {
    static int checks;
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);checks++;}
    static int y(boolean buy,int v){return buy?v:220-v;}
    static CandleForceCore.Bar bar(boolean buy,int x,int top,int bottom,int bt,int bb){
        return new CandleForceCore.Bar(x,Math.min(y(buy,top),y(buy,bottom)),Math.max(y(buy,top),y(buy,bottom)),buy?1:-1,Math.min(y(buy,bt),y(buy,bb)),Math.max(y(buy,bt),y(buy,bb)));
    }
    static List<CandleForceCore.Bar> series(boolean buy,int n){
        List<CandleForceCore.Bar> bars=new ArrayList<>();
        for(int i=0;i<n;i++){int c=160-i*13;bars.add(bar(buy,210+i*20,c-10,c+5,c-4,c+5));}
        return bars;
    }
    static CandleForceCore.LiveBody body(boolean buy,int n,int wick){
        int c=160-n*13,x=210+n*20,open=c+5,close=c-4;
        CandleForceCore.Bar b=bar(buy,x,close-wick,open,close,open);
        return new CandleForceCore.LiveBody(buy?1:-1,x,7,y(buy,open),y(buy,close),220,CandleForceCore.sequenceWick791(series(buy,n),b,y(buy,open),y(buy,close),220));
    }
    static void paint(int[] p,int w,CandleForceCore.Bar b){
        int color=b.side>0?0xff14d56a:0xffe83437;
        for(int j=b.top;j<=b.bottom;j++)p[j*w+b.x]=color;
        for(int j=b.bodyTop;j<=b.bodyBottom;j++)for(int x=b.x-3;x<=b.x+3;x++)p[j*w+x]=color;
    }
    static CandleForceCore.LiveBody pixel(boolean buy,int n,int wick){
        int w=500,h=220;int[] p=new int[w*h];
        for(CandleForceCore.Bar b:series(buy,n))paint(p,w,b);
        int c=160-n*13;
        paint(p,w,bar(buy,210+n*20,c-4-wick,c+5,c-4,c+5));
        return CandleForceCore.findSequenceWick791(p,w,h,y(buy,c-4),450);
    }
    public static void main(String[] args){
        for(boolean buy:new boolean[]{true,false}){
            String side=buy?"BUY":"SELL";
            check(body(buy,0,10).dynamic==null,side+" #1 reference");
            check(body(buy,5,10).dynamic==null,side+" #6 blocked");
            check(body(buy,6,10).dynamic==null,side+" #7 blocked");
            for(int n=1;n<=4;n++){
                CandleForceCore.SequenceTracker791 t=new CandleForceCore.SequenceTracker791();
                CandleForceCore.LiveBody a=body(buy,n,9),b=body(buy,n,10);
                check(a.dynamic!=null&&!a.dynamic.rejected&&a.dynamic.sequence791==n+1,side+" wick below body");
                check(b.dynamic!=null&&b.dynamic.rejected&&b.dynamic.sequence791==n+1,side+" wick equals body");
                check(t.observe("EUR/USD",1,1,1000,a)==null,side+" no premature signal");
                CandleForceCore.LiveEntry e=t.observe("EUR/USD",1,1,1500,b);
                check(e!=null&&e.side.equals(side),side+" immediate entry #"+(n+1));
                t.reset();
                check(t.observe("EUR/USD",2,4,2000,b)==null,side+" no repetition after reset/rotation");
                check(t.observe("USD/JPY",2,4,2000,b)!=null,side+" independent pair");
                check(t.observe("EUR/USD",2,4,301501,b)!=null,side+" later sequence allowed");
                CandleForceCore.LiveBody p=pixel(buy,n,10);
                check(p!=null&&p.dynamic!=null&&p.dynamic.rejected&&p.dynamic.sequence791==n+1,side+" pixel exact ratio");
                check(pixel(buy,n,9).dynamic!=null&&!pixel(buy,n,9).dynamic.rejected,side+" pixel short wick");
                check(body(buy,n,12).dynamic.rejected,side+" long wick allowed");
            }
            int open=100,close=91;
            CandleForceCore.Bar live=bar(buy,270,81,100,91,100);
            check(CandleForceCore.sequenceWick791(series(!buy,3),live,y(buy,open),y(buy,close),220)==null,side+" opposite color is new reference");
            check(CandleForceCore.sequenceWick791(series(buy,1),bar(buy,270,81,100,91,100),y(buy,open),y(buy,close),220)==null,side+" excessive gap");
        }
        System.out.println("PASS SA791: "+checks+" checks, sequence 2–5, wick 1:1, immediate and deduplicated.");
    }
}
