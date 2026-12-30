package com.scalpatlas.app;
import java.util.*;
public final class ReversalCore807Test {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;System.out.println("PASS "+name);}
    static int y(boolean buy,int v){return buy?240-v:v;}
    static Atlas25Core.Bar bar(boolean buy,int x,int o,int c,int low,int high){
        int a=y(buy,o),b=y(buy,c),l=y(buy,low),h=y(buy,high);
        return new Atlas25Core.Bar(x,Math.min(l,h),Math.max(l,h),a>b?1:-1,Math.min(a,b),Math.max(a,b));
    }
    static List<Atlas25Core.Bar> againstTrend(boolean buy){
        int[][] b={{180,158,150,185},{158,168,152,172},{168,141,137,172},
            {141,123,116,146},{123,132,121,138},{132,108,104,138},{108,83,77,112},
            {83,81,73,88}};
        var v=new ArrayList<Atlas25Core.Bar>();
        for(int i=0;i<b.length;i++)v.add(bar(buy,120+20*i,b[i][0],b[i][1],b[i][2],b[i][3]));
        return v;
    }
    static List<Atlas25Core.Bar> trend(boolean buy){
        int[][] b={{40,55,37,59},{55,72,52,75},{72,65,61,75},
            {65,84,62,88},{84,108,80,111},{108,130,104,134},{130,151,126,154},
            {151,133,130,154},{133,117,112,136},{117,115,110,120}};
        var v=new ArrayList<Atlas25Core.Bar>();
        for(int i=0;i<b.length;i++)v.add(bar(buy,70+20*i,b[i][0],b[i][1],b[i][2],b[i][3]));
        return v;
    }
    static Atlas25Core.LiveBody picture(boolean buy,List<Atlas25Core.Bar> series,int x,int o,int c,int low,int high){
        int w=500,h=240;int[] p=new int[w*h];
        for(var a:series)ImpulseCore804Test.paint(p,w,a);
        ImpulseCore804Test.paint(p,w,bar(buy,x,o,c,low,high));
        return Atlas25Core.findReversalFrame807(p,w,h,y(buy,c),450);
    }
    static boolean has(Atlas25Core.LiveBody b){return b!=null&&b.reversal807!=null;}
    static boolean confirms(Atlas25Core.LiveBody b){return has(b)&&b.reversal807.confirmable;}
    public static void main(String[] args){
        for(boolean buy:new boolean[]{true,false}){
            String side=buy?"BUY":"SELL";
            var bars=trend(buy);
            var old=picture(buy,bars,270,115,112,110,117);
            var early=picture(buy,bars,270,115,119,110,120);
            var advancing=picture(buy,bars,270,115,123,110,125);
            check(has(old)&&!confirms(old),side+" dominant trend and fading pullback: watch");
            check(confirms(early)&&confirms(advancing),side+" first trend-aligned live candle recognized from chart pixels");
            check(early.reversal807.side==(buy?1:-1),side+" orientation");
            var t=new ReversalCore807.Tracker();
            check(t.observe("PAIR",1,1,1000,old)==null&&t.waiting(),side+" old color never emits an order");
            var entry=t.observe("PAIR",1,1,2000,early);
            check(entry!=null&&entry.side.equals(side),side+" confirmed first candle on color change");
            check(t.observe("PAIR",1,1,3000,advancing)==null,side+" one entry per same candle");
            t=new ReversalCore807.Tracker();
            check(t.observe("PAIR",1,1,1000,early)==null&&
                t.observe("PAIR",1,1,2000,advancing)!=null,side+" already visible first candle needs second fresh moving frame");
            t=new ReversalCore807.Tracker();
            check(t.observe("PAIR",1,1,1000,early)==null&&t.observe("PAIR",1,1,2000,early)==null,side+" stationary not confirmation");
            t=new ReversalCore807.Tracker();
            check(t.observe("PAIR",1,1,1000,early)==null&&t.observe("PAIR",1,1,4000,advancing)==null,side+" stale frames rejected");
            t=new ReversalCore807.Tracker();
            check(t.observe("PAIR",1,1,1000,early)==null&&t.observe("OTHER",2,2,2000,advancing)==null,side+" pair/epoch change resets");
            t=new ReversalCore807.Tracker();
            check(t.observe("PAIR",1,1,1000,early)==null&&t.observe("PAIR",1,1,2000,null)==null&&!t.waiting(),side+" missing image clears watch");
            check(!has(picture(buy,bars,270,115,146,110,149)),side+" late elongated live candle rejected");
            check(!has(picture(buy,bars,270,115,119,68,120)),side+" deep break rejected");
            check(!has(picture(buy,bars,300,115,119,110,120)),side+" missing adjacent candle rejected");
            var second=new ArrayList<>(bars);second.add(bar(buy,270,115,128,110,129));
            check(!has(picture(buy,second,290,128,133,126,134)),side+" second opposite-color candle is not entry A");
            var noNeutral=new ArrayList<>(bars);noNeutral.set(noNeutral.size()-1,bar(buy,250,117,93,91,120));
            check(!has(picture(buy,noNeutral,270,93,98,90,100)),side+" no small final prior-color candle");
            var flat=new ArrayList<Atlas25Core.Bar>();for(int i=0;i<10;i++)flat.add(bar(buy,70+20*i,119,115,110,123));
            check(!has(picture(buy,flat,270,115,119,110,120)),side+" flat chart rejected");
            var oldReversal=againstTrend(buy);
            check(!has(picture(buy,oldReversal,280,81,85,76,86)),side+" SA807 opposite-dominant-trend trade now blocked");
            check(!has(picture(buy,bars.subList(4,bars.size()),270,115,119,110,120)),side+" insufficient dominant context rejected");
            var broken=new ArrayList<>(bars);
            broken.remove(4);
            check(!has(picture(buy,broken,270,115,119,110,120)),side+" missing trend candle rejected");
            var deep=new ArrayList<>(bars);
            deep.set(8,bar(buy,230,133,70,65,136));
            deep.set(9,bar(buy,250,70,68,64,73));
            check(!has(picture(buy,deep,270,68,72,64,74)),side+" correction destroys too much trend rejected");

        }
        check(ReversalCore807.SCAN_MS==10000&&ReversalCore807.ANALYSIS_MS==1000,"SA805 scan and cadence unchanged");
        check(ReversalCore807.keepWatching(10000,10000,9900,true),"fresh watch held");
        check(!ReversalCore807.keepWatching(300000,10000,299900,true),"existing maximum dwell retained");
        check(!ReversalCore807.keepWatching(10000,10000,6000,true),"stale watch rotates");
        System.out.println("TOTAL SA807 checks "+checks);
    }
}
