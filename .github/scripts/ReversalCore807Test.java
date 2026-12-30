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
        int[][] b={{30,40,28,44},{40,52,37,55},{52,47,44,55},
            {47,63,45,65},{63,78,60,80},{78,89,75,92},{89,100,86,103}};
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
    static Atlas25Core.LiveBody frame(boolean buy,List<Atlas25Core.Bar> bars,int c,int hi){
        return picture(buy,bars,260,100,c,99,hi);
    }
    static Atlas25Core.LiveEntry take(ReversalCore807.Tracker t,long tick,Atlas25Core.LiveBody b){
        return t.observe("PAIR",1,1,tick,b);
    }
    static ReversalCore807.Tracker seed(Atlas25Core.LiveBody peak,Atlas25Core.LiveBody trough){
        var t=new ReversalCore807.Tracker();
        take(t,1000,peak);take(t,2000,trough);
        return t;
    }
    public static void main(String[] args){
        for(boolean buy:new boolean[]{true,false}){
            String side=buy?"BUY":"SELL";var bars=trend(buy);
            var peak=frame(buy,bars,110,110);
            var shallow=frame(buy,bars,106,110);
            var trough=frame(buy,bars,105,110);
            var recover1=frame(buy,bars,106,110);
            var recover2=frame(buy,bars,107,110);
            check(has(peak)&&has(trough)&&has(recover2),side+" trend and all states optically recognized");
            check(trough.reversal807.side==(buy?1:-1),side+" mirrors direction");
            var t=new ReversalCore807.Tracker();
            check(take(t,1000,peak)==null&&t.waiting(),side+" peak observed no entry");
            check(take(t,2000,trough)==null&&t.waiting(),side+" exactly 50% retracement no entry");
            check(take(t,3000,recover1)==null,side+" first recovery observation no entry");
            var entry=take(t,4000,recover2);
            check(entry!=null&&entry.side.equals(side),side+" approved 100→110→105→106→107 mirrored path");
            check(take(t,5000,frame(buy,bars,108,110))==null,side+" same candle no duplicate");
            t=new ReversalCore807.Tracker();
            take(t,1000,peak);take(t,2000,shallow);take(t,3000,recover2);
            check(take(t,4000,frame(buy,bars,108,110))==null,side+" 40% retracement rejected");
            t=new ReversalCore807.Tracker();
            take(t,1000,trough);take(t,2000,recover1);
            check(take(t,3000,recover2)==null,side+" preexisting wick without observed impulse rejected");
            t=seed(peak,trough);take(t,3000,recover1);
            check(take(t,4000,recover1)==null,side+" flat second recovery rejected");
            t=seed(peak,trough);take(t,3000,recover1);take(t,4000,trough);
            check(take(t,5000,recover1)==null&&take(t,6000,recover2)!=null,side+" new recovery requires two advances");
            t=seed(peak,trough);take(t,3000,recover1);
            check(take(t,6001,recover2)==null,side+" stale frames rejected");
            t=seed(peak,trough);take(t,3000,recover1);
            check(t.observe("OTHER",2,2,4000,recover2)==null,side+" pair epoch change clears state");
            t=seed(peak,trough);take(t,3000,recover1);take(t,4000,null);
            check(take(t,5000,recover2)==null,side+" dropped chart frame clears state");
            t=seed(peak,trough);take(t,3000,recover1);
            check(take(t,4000,peak)==null,side+" no entry at old high/low");
            t=seed(peak,trough);take(t,3000,recover1);
            check(take(t,4000,frame(buy,bars,111,111))==null,side+" no chase through old high/low");
            t=new ReversalCore807.Tracker();take(t,1000,peak);take(t,3000,shallow);
            take(t,5000,shallow);take(t,7000,trough);
            take(t,8000,recover1);
            check(take(t,9000,recover2)==null,side+" slow pullback past five seconds rejected");
            t=seed(peak,frame(buy,bars,104,110));
            check(take(t,3000,trough)==null&&take(t,4000,recover1)!=null,side+" deeper than 50% allowed while within candle");
            t=seed(peak,trough);take(t,3000,recover1);
            check(take(t,4000,picture(buy,bars,260,100,98,97,110))==null,side+" opposite live color rejected");
            var counter=trend(!buy);
            check(!has(frame(buy,counter,110,110)),side+" against dominant trend rejected");
            var flat=new ArrayList<Atlas25Core.Bar>();for(int i=0;i<7;i++)flat.add(bar(buy,120+20*i,99,100,97,102));
            check(!has(frame(buy,flat,110,110)),side+" flat trend rejected");
            check(!has(frame(buy,bars.subList(3,bars.size()),110,110)),side+" insufficient closed context rejected");
            var missing=new ArrayList<>(bars);missing.remove(3);
            check(!has(frame(buy,missing,110,110)),side+" unreadable trend gap rejected");
            t=seed(peak,trough);take(t,3000,recover1);
            var next=new ArrayList<>(bars);next.add(bar(buy,260,100,107,99,110));
            check(take(t,4000,picture(buy,next,280,107,110,106,111))==null,side+" new candle resets incomplete setup");
            t=seed(peak,trough);take(t,3000,recover1);
            check(take(t,4000,picture(buy,bars,260,103,109,102,112))==null,side+" changed open resets incomplete setup");
        }
        check(ReversalCore807.SCAN_MS==10000&&ReversalCore807.ANALYSIS_MS==1000,"existing scan and cadence unchanged");
        check(ReversalCore807.keepWatching(10000,10000,9900,true),"fresh watch held");
        check(!ReversalCore807.keepWatching(300000,10000,299900,true),"existing maximum dwell retained");
        check(!ReversalCore807.keepWatching(10000,10000,6000,true),"stale watch rotates");
        System.out.println("TOTAL SA809 checks "+checks);
    }
}
