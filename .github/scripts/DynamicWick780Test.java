package com.scalpatlas.app;
import java.util.*;
public final class DynamicWick780Test {
    static int checks;
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);checks++;System.out.println("PASS "+label);}
    static int y(boolean buy,int v){return buy?v:220-v;}
    static CandleForceCore.Bar bar(boolean buy,int x,int top,int bottom,int bt,int bb){
        return new CandleForceCore.Bar(x,Math.min(y(buy,top),y(buy,bottom)),Math.max(y(buy,top),y(buy,bottom)),buy?1:-1,Math.min(y(buy,bt),y(buy,bb)),Math.max(y(buy,bt),y(buy,bb)));
    }
    static List<CandleForceCore.Bar> series(boolean buy,int n){
        List<CandleForceCore.Bar> bars=new ArrayList<>();
        for(int i=0;i<n;i++){int c=140-i*10;bars.add(bar(buy,190+i*20,c-18,c+10,c-8,c+10));}
        return bars;
    }
    static CandleForceCore.LiveBody body(boolean buy,int n,int wick,boolean outside){
        List<CandleForceCore.Bar> bars=series(buy,n);
        int c=140-n*10,extreme=c-15,open=c+10,close=extreme+wick;
        if(outside){extreme-=25;close=extreme+wick;}
        int x=190+n*20;
        CandleForceCore.Bar b=bar(buy,x,extreme,open,close,open);
        return new CandleForceCore.LiveBody(buy?1:-1,x,7,y(buy,open),y(buy,close),220,CandleForceCore.dynamicWick780(bars,b,y(buy,open),y(buy,close),220));
    }
    static void paint(int[] p,int w,CandleForceCore.Bar b){
        int color=b.side>0?0xff14d56a:0xffe83437;
        for(int j=b.top;j<=b.bottom;j++)p[j*w+b.x]=color;
        for(int j=b.bodyTop;j<=b.bodyBottom;j++)for(int x=b.x-3;x<=b.x+3;x++)p[j*w+x]=color;
    }
    static CandleForceCore.LiveBody pixel(boolean buy,int wick){
        int w=500,h=220;int[] p=new int[w*h];
        for(CandleForceCore.Bar b:series(buy,4))paint(p,w,b);
        int c=100;paint(p,w,bar(buy,270,c-15,c+10,c-15+wick,c+10));
        return CandleForceCore.findDynamicWickBody780(p,w,h,y(buy,c-15+wick),450);
    }
    public static void main(String[] args){
        for(boolean buy:new boolean[]{true,false}){
            String side=buy?"BUY":"SELL";
            for(int n=2;n<=6;n++){
                CandleForceCore.WickTracker780 t=new CandleForceCore.WickTracker780();
                CandleForceCore.LiveBody a=body(buy,n,0,false),b=body(buy,n,5,false);
                check(a.dynamic!=null&&!a.dynamic.rejected&&b.dynamic!=null&&b.dynamic.rejected,side+" in channel at index "+(n+1));
                check(t.observe("EUR/USD",1,1,1000,a)==null,side+" baseline");
                CandleForceCore.LiveEntry e=t.observe("EUR/USD",1,1,1500,b);
                check(e!=null&&e.side.equals(side),side+" fresh retreat even when wick shorter than body");
                check(t.observe("EUR/USD",1,1,2000,b)==null&&t.observe("EUR/USD",1,1,2500,b)==null,side+" no duplicate");
            }
            CandleForceCore.LiveBody a=pixel(buy,0),b=pixel(buy,5);
            check(a!=null&&a.dynamic!=null&&b!=null&&b.dynamic!=null,side+" pixel frames");
            CandleForceCore.WickTracker780 t=new CandleForceCore.WickTracker780();
            check(t.observe("EUR/USD",1,1,1000,a)==null&&t.observe("EUR/USD",1,1,1500,b)!=null,side+" pixel retreat");
            check(body(buy,4,5,true).dynamic==null,side+" outside channel rejected");
            t.reset();check(t.observe("EUR/USD",1,1,1000,b)==null&&t.observe("EUR/USD",1,1,1500,b)==null,side+" static wick rejected");
            t.reset();check(t.observe("EUR/USD",1,1,1000,a)==null&&t.observe("USD/JPY",2,2,1500,b)==null,side+" rotation resets evidence");
            t.reset();check(t.observe("EUR/USD",1,1,1000,a)==null&&t.observe("EUR/USD",1,1,3501,b)==null,side+" stale frames rejected");
            t.reset();check(t.observe("EUR/USD",1,1,1000,a)==null&&t.observe("EUR/USD",1,1,1500,null)==null&&t.observe("EUR/USD",1,1,2000,b)==null,side+" missing identity or capture breaks continuity");
            t.reset();check(t.observe("EUR/USD",1,1,1000,a)==null&&t.observe("EUR/USD",1,1,1500,body(buy,4,1,false))==null,side+" single pixel noise rejected");
        }
        check(CandleForceCore.dynamicWick780(series(false,4),bar(true,270,85,110,90,110),110,90,220)==null,"opposing trend rejected");
        System.out.println("TOTAL SA780 checks "+checks);
    }
}
