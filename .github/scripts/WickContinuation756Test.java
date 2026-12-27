package com.scalpatlas.app;
import java.util.*;
import java.math.BigDecimal;
public final class WickContinuation756Test {
    static int checks=0;
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);checks++;System.out.println("PASS "+label);}
    static List<CandleForceCore.Bar> series(boolean buy) {
        ArrayList<CandleForceCore.Bar> out=new ArrayList<>();
        for(int i=0;i<3;i++){int y=buy?100-i*15:45+i*15;out.add(new CandleForceCore.Bar(205+i*20,y-2,y+12,buy?1:-1,y,y+8));}
        return out;
    }
    static CandleForceCore.LiveBody body(boolean buy,boolean good){
        List<CandleForceCore.Bar> bars=series(buy);
        int open=buy?62:87,close=buy?58:91;
        CandleForceCore.Bar last=new CandleForceCore.Bar(265,buy?(good?45:55):85,buy?64:(good?105:94),buy?1:-1,Math.min(open,close),Math.max(open,close));
        CandleForceCore.DynamicLevel d=CandleForceCore.wickContinuation756(bars,last,open,close,220);
        return new CandleForceCore.LiveBody(buy?1:-1,265,7,open,close,220,d);
    }
    static void paint(int[] p,int w,int x,int top,int bottom,int bt,int bb,int color){
        for(int y=top;y<=bottom;y++)p[y*w+x]=color;
        for(int y=bt;y<=bb;y++)for(int j=x-3;j<=x+3;j++)p[y*w+j]=color;
    }
    static CandleForceCore.LiveBody frame(boolean buy){
        int w=400,h=220;int[] p=new int[w*h];
        int color=buy?0xff14d56a:0xffe83437;
        for(CandleForceCore.Bar b:series(buy))paint(p,w,b.x,b.top,b.bottom,b.bodyTop,b.bodyBottom,color);
        if(buy)paint(p,w,265,45,64,58,62,color);else paint(p,w,265,85,105,87,91,color);
        return CandleForceCore.findLiveBody(p,w,h,buy?58:91,350,true,true);
    }
    public static void main(String[] args) {
        check(body(true,true).dynamic!=null,"green long upper wick in uptrend");
        check(body(false,true).dynamic!=null,"red long lower wick in downtrend");
        check(body(true,false).dynamic==null&&body(false,false).dynamic==null,"short wick rejected");
        CandleForceCore.LiveBody u=frame(true),d=frame(false);
        check(u!=null&&u.dynamic!=null&&u.dynamic.side==1,"pixel chart BUY");
        check(d!=null&&d.dynamic!=null&&d.dynamic.side==-1,"pixel chart SELL");
        check(CandleForceCore.wickContinuation756(series(false),new CandleForceCore.Bar(265,45,64,1,58,62),62,58,220)==null,"green against downtrend rejected");
        check(CandleForceCore.wickContinuation756(series(true),new CandleForceCore.Bar(265,85,105,-1,87,91),87,91,220)==null,"red against uptrend rejected");
        int[] thin=new int[400*220];
        for(CandleForceCore.Bar b:series(true))paint(thin,400,b.x,b.top,b.bottom,b.bodyTop,b.bodyBottom,0xff14d56a);
        paint(thin,400,265,50,62,60,61,0xff14d56a);
        CandleForceCore.LiveBody thinBody=CandleForceCore.findLiveBody(thin,400,220,60,350,true,true);
        check(thinBody!=null&&thinBody.width==7&&thinBody.dynamic!=null,"two-pixel live body with long wick remains readable");
        check(CandleForceCore.findLiveBody(thin,400,220,100,350,true,true)==null,"badge mismatch still rejects");
        CandleForceCore.WickTracker756 t=new CandleForceCore.WickTracker756();
        check(t.observe("EUR/USD",1,1,1000,u)==null,"first frame only");
        CandleForceCore.LiveEntry e=t.observe("EUR/USD",1,1,1500,u);
        check(e!=null&&e.side.equals("BUY"),"two fresh frames BUY");
        check(t.observe("EUR/USD",1,1,2000,u)==null&&t.observe("EUR/USD",1,1,2500,u)==null,"no duplicate candle");
        check(t.observe("USD/JPY",2,3,3000,d)==null,"pair boundary clears evidence");
        e=t.observe("USD/JPY",2,3,3500,d);
        check(e!=null&&e.side.equals("SELL"),"two fresh frames SELL");
        t.reset();check(t.observe("USD/JPY",2,3,4000,d)==null,"reset");
        check(t.observe("USD/JPY",2,3,7000,d)==null,"stale frame rejected");
        CandleForceCore core=new CandleForceCore(true,true,true);core.observeOnly756();
        for(int i=0;i<6;i++)core.ingestLive("EUR/USD",1,10000+i*500,1000+i*500,new BigDecimal("1.12345"),92,-1,-1,0,u);
        check(core.takeLiveEntry("EUR/USD",1,3500)==null,"old OCR strategy disabled");
        System.out.println("TOTAL SA756 checks "+checks);
    }
}
