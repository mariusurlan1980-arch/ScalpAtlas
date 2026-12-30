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
    static List<Atlas25Core.Bar> trend(boolean buy){
        int[][] b={{180,158,150,185},{158,168,152,172},{168,141,137,172},
            {141,123,116,146},{123,132,121,138},{132,108,104,138},{108,83,77,112},
            {83,81,73,88}};
        var v=new ArrayList<Atlas25Core.Bar>();
        for(int i=0;i<b.length;i++)v.add(bar(buy,120+20*i,b[i][0],b[i][1],b[i][2],b[i][3]));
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
            var old=picture(buy,bars,280,81,78,76,83);
            var early=picture(buy,bars,280,81,85,76,86);
            var advancing=picture(buy,bars,280,81,89,76,91);
            check(has(old)&&!confirms(old),side+" prior trend + small final candle: watch");
            check(confirms(early)&&confirms(advancing),side+" first opposite-color live candle recognized from chart pixels");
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
            check(!has(picture(buy,bars,280,81,111,76,113)),side+" late elongated live candle rejected");
            check(!has(picture(buy,bars,280,81,85,50,86)),side+" deep break rejected");
            check(!has(picture(buy,bars,310,81,85,76,86)),side+" missing adjacent candle rejected");
            var second=new ArrayList<>(bars);second.add(bar(buy,280,81,96,76,97));
            check(!has(picture(buy,second,300,96,101,94,102)),side+" second opposite-color candle is not entry A");
            var noNeutral=new ArrayList<>(bars);noNeutral.set(noNeutral.size()-1,bar(buy,260,83,60,57,88));
            check(!has(picture(buy,noNeutral,280,60,65,56,66)),side+" no small final prior-color candle");
            var flat=new ArrayList<Atlas25Core.Bar>();for(int i=0;i<8;i++)flat.add(bar(buy,120+20*i,85,81,79,87));
            check(!has(picture(buy,flat,280,81,85,76,86)),side+" flat chart rejected");
        }
        check(ReversalCore807.SCAN_MS==10000&&ReversalCore807.ANALYSIS_MS==1000,"SA805 scan and cadence unchanged");
        check(ReversalCore807.keepWatching(10000,10000,9900,true),"fresh watch held");
        check(!ReversalCore807.keepWatching(300000,10000,299900,true),"existing maximum dwell retained");
        check(!ReversalCore807.keepWatching(10000,10000,6000,true),"stale watch rotates");
        System.out.println("TOTAL SA807 checks "+checks);
    }
}
