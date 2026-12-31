package com.scalpatlas.app;
import java.util.*;

public final class StructureCore808Test {
    static int checks;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;System.out.println("PASS "+name);}
    static int y(boolean buy,int v){return buy?240-v:v;}
    static Atlas25Core.Bar bar(boolean buy,int x,int o,int c,int low,int high){
        int a=y(buy,o),b=y(buy,c),l=y(buy,low),h=y(buy,high);
        return new Atlas25Core.Bar(x,Math.min(l,h),Math.max(l,h),a>b?1:-1,Math.min(a,b),Math.max(a,b));
    }
    static List<Atlas25Core.Bar> trend(boolean buy){
        int[][] b={{50,62,47,64},{62,58,56,71},{58,80,56,82},{80,95,78,97},{95,113,93,115}};
        var v=new ArrayList<Atlas25Core.Bar>();
        for(int i=0;i<b.length;i++)v.add(bar(buy,220+20*i,b[i][0],b[i][1],b[i][2],b[i][3]));
        return v;
    }
    static Atlas25Core.LiveBody picture(boolean buy,List<Atlas25Core.Bar> series,int x,int o,int c,int low,int high){
        int w=500,h=240; int[] p=new int[w*h];
        for(var a:series)ImpulseCore804Test.paint(p,w,a);
        ImpulseCore804Test.paint(p,w,bar(buy,x,o,c,low,high));
        return Atlas25Core.findStructureFrame808(p,w,h,y(buy,c),450);
    }
    static boolean has(Atlas25Core.LiveBody b){return b!=null&&b.structure808!=null;}
    static boolean confirms(Atlas25Core.LiveBody b){return has(b)&&b.structure808.confirmable;}
    public static void main(String[] args){
        for(boolean buy:new boolean[]{true,false}){
            String side=buy?"BUY":"SELL";int d=buy?1:-1;
            var bars=trend(buy);
            var prior=picture(buy,bars,320,113,94,88,114);
            var cross=picture(buy,bars,320,113,100,88,114);
            var late=picture(buy,bars,320,113,108,88,114);
            check(has(prior)&&!confirms(prior),side+" real optical trend + live pullback held");
            check(confirms(cross)&&cross.structure808.side==d,side+" optical recovery");
            check(cross.side==-d,side+" confirmation can occur while candle is STILL opposite color");
            var t=new StructureCore808.Tracker();
            check(t.observe("PAIR",1,1,1000,prior)==null&&t.waiting(),side+" retreat never enters");
            var entry=t.observe("PAIR",1,1,2000,cross);
            check(entry!=null&&entry.side.equals(side),side+" fresh structural level cross");
            check(t.observe("PAIR",1,1,3000,late)==null,side+" no duplicate");
            t=new StructureCore808.Tracker();
            check(t.observe("PAIR",1,1,1000,cross)==null&&t.observe("PAIR",1,1,2000,late)==null,side+" cannot chase already crossed level");
            t=new StructureCore808.Tracker();
            check(t.observe("PAIR",1,1,1000,prior)==null&&t.observe("PAIR",1,1,2000,prior)==null,side+" stationary not entry");
            t=new StructureCore808.Tracker();
            check(t.observe("PAIR",1,1,1000,prior)==null&&t.observe("PAIR",1,1,4001,cross)==null,side+" stale denied");
            t=new StructureCore808.Tracker();
            check(t.observe("PAIR",1,1,1000,prior)==null&&t.observe("OTHER",2,2,2000,cross)==null,side+" pair/epoch reset");
            t=new StructureCore808.Tracker();
            check(t.observe("PAIR",1,1,1000,prior)==null&&t.observe("PAIR",1,1,2000,null)==null&&!t.waiting(),side+" unreadable clears watch");
            var closed=new ArrayList<>(bars);closed.add(bar(buy,320,113,94,88,114));
            prior=picture(buy,closed,340,94,95,92,99);
            cross=picture(buy,closed,340,94,100,92,104);
            check(has(prior)&&confirms(cross),side+" closed pullback alternative");
            t=new StructureCore808.Tracker();
            check(t.observe("PAIR",1,1,1000,prior)==null&&t.observe("PAIR",1,1,2000,cross)!=null,side+" closed pullback recovery cross");
            // Shallower correction (12 pixels of the 59-pixel impulse, about 20%).
            // Two observed frames must show recovery, still leaving room to prior high.
            var shallowPrior=picture(buy,bars,320,113,104,103,114);
            var shallowCross=picture(buy,bars,320,113,108,103,114);
            check(has(shallowPrior)&&!confirms(shallowPrior),side+" shallow correction watch");
            check(confirms(shallowCross),side+" shallow recovery eligible");
            t=new StructureCore808.Tracker();
            check(t.observe("PAIR",1,1,1000,shallowPrior)==null&&t.observe("PAIR",1,1,2000,shallowCross)!=null,side+" fresh shallow recovery");
            var insufficient=picture(buy,bars,320,113,110,108,114);
            check(!has(insufficient),side+" insufficient pullback");
            check(insufficient!=null&&insufficient.structureReason812.equals("RETRAGERE PREA MICĂ"),side+" precise shallow rejection");
            var excessive=picture(buy,bars,320,113,103,65,114);
            check(excessive!=null&&excessive.structureReason812.equals("RETRAGERE PREA ADÂNCĂ"),side+" precise deep rejection");
            check(late!=null&&!has(late)&&late.structureReason812.startsWith("INTRARE TÂRZIE"),side+" late entry rejection diagnosis");
            t=new StructureCore808.Tracker();
            check(t.observe("PAIR",1,1,1000,shallowPrior)==null&&t.reason().equals("AȘTEPT DOUĂ CADRE NOI"),side+" first frame diagnosis");
            check(t.observe("PAIR",1,1,2000,shallowCross)!=null&&t.reason().equals("CONTINUARE CONFIRMATĂ"),side+" entry diagnosis");
            check(!has(picture(buy,bars,320,113,103,65,114)),side+" broken/deep structure");
            check(!has(picture(buy,bars,320,113,113,88,119)),side+" already at prior peak");
            check(!has(picture(buy,bars,350,113,103,88,114)),side+" missing candle");
            var flat=new ArrayList<Atlas25Core.Bar>();
            for(int i=0;i<5;i++)flat.add(bar(buy,220+20*i,98,100,92,105));
            check(!has(picture(buy,flat,320,100,103,88,114)),side+" lateral range excluded");
        }
        check(StructureCore808.SCAN_MS==60000&&StructureCore808.ANALYSIS_MS==1000,"60-second scan and 1-second optical cadence");
        check(StructureCore808.keepWatching(60000,60000,59900,true),"fresh watch stays");
        check(!StructureCore808.keepWatching(300000,60000,299900,true),"bounded total dwell");
        check(!StructureCore808.keepWatching(60000,60000,50000,true),"stale watch rotates");
        check(!StructureCore808.keepWatching(60000,60000,59900,false),"different identity rotates");
        System.out.println("TOTAL SA812 checks "+checks);
    }
}
