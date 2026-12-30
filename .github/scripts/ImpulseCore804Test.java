package com.scalpatlas.app;
import java.util.*;
public final class ImpulseCore804Test {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;System.out.println("PASS "+name);}
    static int y(boolean buy,int v){return buy?240-v:v;}
    static Atlas25Core.Bar bar(boolean buy,int x,int open,int close,int upper,int lower){
        int a=y(buy,open),b=y(buy,close),t=y(buy,Math.min(open,close)-upper),u=y(buy,Math.max(open,close)+lower);
        return new Atlas25Core.Bar(x,Math.min(t,u),Math.max(t,u),a>b?1:-1,Math.min(a,b),Math.max(a,b));
    }
    static void paint(int[] p,int w,Atlas25Core.Bar b){
        int c=b.side>0?0xff14d56a:0xffe83437;
        for(int j=b.top;j<=b.bottom;j++)p[j*w+b.x]=c;
        for(int j=b.bodyTop;j<=b.bodyBottom;j++)for(int x=b.x-3;x<=b.x+3;x++)p[j*w+x]=c;
    }
    static List<Atlas25Core.Bar> series(boolean buy,int variant){
        List<Atlas25Core.Bar> b=new ArrayList<>();
        b.add(bar(buy,140,70,80,3,5)); // nearby prior barrier for variant 4
        b.add(bar(buy,160,80,65,3,variant==4?71:3));
        b.add(bar(buy,180,65,76,3,3));
        b.add(bar(buy,200,76,103,3,4));
        b.add(bar(buy,220,103,131,3,4));
        b.add(bar(buy,240,131,155,3,7));
        if(variant==1)b.add(bar(buy,260,155,87,3,2)); // excessive reversal
        else if(variant==2)b.add(bar(buy,260,147,149,2,2)); // compact consolidation
        else if(variant==3){} // the pullback is not closed yet
        else b.add(bar(buy,260,155,140,4,2));
        return b;
    }
    static Atlas25Core.LiveBody picture(boolean buy,int o,int c,int variant){
        int w=500,h=240;
        int[] p=new int[w*h];
        var b=series(buy,variant);
        for(var a:b)paint(p,w,a);
        int x=variant==3?260:280;
        if(variant==5)x+=30;
        paint(p,w,bar(buy,x,o,c,0,0));
        return Atlas25Core.findImpulseFrame804(p,w,h,y(buy,c),450);
    }
    static boolean setup(Atlas25Core.LiveBody b){return b!=null&&b.impulse804!=null;}
    static Atlas25Core.LiveBody direct(boolean buy,int o,int c,int variant){
        var b=series(buy,variant);
        int x=variant==3?260:280;
        if(variant==5)x+=30;
        var live=bar(buy,x,o,c,0,0);
        var s=ImpulseCore804.detect(b,live,240);
        return new Atlas25Core.LiveBody(live.side,x,7,y(buy,o),y(buy,c),240,null,0,false,null,null,s);
    }
    public static void main(String[] args){
        for(boolean buy:new boolean[]{false,true}){
            String side=buy?"BUY":"SELL";
            Atlas25Core.LiveBody a=picture(buy,140,147,0),b=picture(buy,140,150,0);
            check(setup(a)&&setup(b),side+" impulse and short pullback recognized from pixels");
            check(a.impulse804.confirmable&&b.impulse804.confirmable,side+" completed pullback");
            check(b.impulse804.side==(buy?1:-1),side+" dominant direction");
            check(b.impulse804.barrier-b.impulse804.livePrice>=4,side+" sufficient known room");
            var t=new ImpulseCore804.Tracker();
            check(t.observe("PAIR",1,1,1000,a)==null,side+" single frame cannot enter");
            var e=t.observe("PAIR",1,1,2000,b);
            check(e!=null&&e.side.equals(side),side+" early dynamic crossing emits once");
            check(t.observe("PAIR",1,1,3000,a)==null&&t.observe("PAIR",1,1,4000,b)==null,side+" duplicate blocked");
            check(!setup(picture(buy,87,151,1)),side+" deep reversal rejected");
            check(!setup(picture(buy,140,161,0)),side+" consumed candle / insufficient space rejected");
            check(!setup(picture(buy,140,158,0)),side+" late crossing rejected");
            var cons=picture(buy,149,151,2);
            check(setup(cons)&&cons.impulse804.confirmable,side+" compact consolidation");
            var watch=picture(buy,155,140,3);
            check(setup(watch)&&!watch.impulse804.confirmable,side+" developing pullback watch only");
            t=new ImpulseCore804.Tracker();check(t.observe("PAIR",1,1,1000,watch)==null&&t.waiting()&&
              t.observe("PAIR",1,1,2000,watch)==null,side+" no order in retracement");
            var barrier=direct(buy,140,150,4);check(!setup(barrier),side+" nearby prior barrier blocks");
            check(!setup(picture(buy,140,150,5)),side+" missing adjacent candle blocks");
            t=new ImpulseCore804.Tracker();check(t.observe("PAIR",1,1,1000,a)==null&&
              t.observe("PAIR",1,1,4000,b)==null,side+" stale frames blocked");
            t=new ImpulseCore804.Tracker();check(t.observe("PAIR",1,1,1000,a)==null&&
              t.observe("OTHER",2,2,2000,b)==null,side+" pair/generation switch blocks");
            t=new ImpulseCore804.Tracker();check(t.observe("PAIR",1,1,1000,b)==null&&
              t.observe("PAIR",1,1,2000,b)==null,side+" static signal blocked");
            t=new ImpulseCore804.Tracker();check(t.observe("PAIR",1,1,1000,a)==null&&t.waiting()&&
              t.observe("PAIR",1,1,2000,null)==null&&!t.waiting(),side+" invalidated setup stops hold");
        }
        check(ImpulseCore804.SCAN_MS==60000L&&ImpulseCore804.ANALYSIS_MS==1000L,"requested scan & analysis cadence");
        check(ImpulseCore804.keepWatching(60000,60000,59800,true),"potential held at rotation deadline");
        check(ImpulseCore804.keepWatching(190000,60000,189800,true),"fresh potential held until invalidation");
        check(!ImpulseCore804.keepWatching(190000,60000,180000,true),"stale potential not held");
        check(!ImpulseCore804.keepWatching(60000,60000,59900,false),"invalidated potential rotates");
        System.out.println("TOTAL SA804 IRC checks "+checks);
    }
}
