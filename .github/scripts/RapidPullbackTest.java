package com.scalpatlas.app;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class RapidPullbackTest {
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
    static List<CandleForceCore.Bar> bars(boolean sell,boolean flat,int count){
        List<CandleForceCore.Bar> list=new ArrayList<>();
        for(int i=0;i<count;i++){
            int top=flat?110:110+(count-1-i)*10,bottom=top+20;
            list.add(new CandleForceCore.Bar(200-15*(count-i),sell?260-bottom:top,sell?260-top:bottom));
        }
        return list;
    }
    static CandleForceCore.LiveBody body(boolean sell,int close,boolean flat,int count){
        int open=110, top=100,bottom=Math.max(open,close);
        int a=sell?260-bottom:top,z=sell?260-top:bottom;
        int o=sell?260-open:open,c=sell?260-close:close;
        CandleForceCore.DynamicLevel d=CandleForceCore.rapidPullback(bars(sell,flat,count),new CandleForceCore.Bar(200,a,z),o,c,260);
        return new CandleForceCore.LiveBody(c<o?1:-1,200,8,o,c,260,d);
    }
    static boolean signal(boolean sell,int payout,boolean flat,boolean resumed,boolean stale,int bars){
        CandleForceCore core=new CandleForceCore(true,true,true);
        int[] closes=resumed?new int[]{113,112,111,110}:new int[]{111,113,115,117};
        int count=0;
        for(int i=0;i<closes.length;i++){
            long tick=1000+i*(stale?3000:1000);
            BigDecimal price=BigDecimal.valueOf(123456+(sell?1:-1)*(resumed?-i:i),5);
            core.ingestLive("TEST",1,100000+tick,tick,price,payout,200-i*(stale?3:1),-1,-1,body(sell,closes[i],flat,bars));
            CandleForceCore.LiveEntry e=core.takeLiveEntry("TEST",1,tick);
            if(e!=null){
                check(i==3,"entry after fresh pullback samples, before candle close");
                check(e.side.equals(sell?"SELL":"BUY"),"direction matches trend");
                check(core.takeLiveEntry("TEST",1,tick)==null,"no replay");
                count++;
            }
        }
        check(count<=1,"one entry");
        return count==1;
    }
    static void rect(int[] px,int w,int x,int y1,int y2,int half,int color){
        for(int y=y1;y<=y2;y++)for(int x1=x-half;x1<=x+half;x1++)px[y*w+x1]=color;
    }
    static void testOptical(boolean sell){
        int w=340,h=260;
        int[] px=new int[w*h];
        int trendColor=sell?0xffdd3333:0xff20bd60,liveColor=sell?0xff20bd60:0xffdd3333;
        for(CandleForceCore.Bar bar:bars(sell,false,2))
            rect(px,w,bar.x,bar.top,bar.bottom,4,trendColor);
        int open=sell?150:110,close=sell?143:117;
        rect(px,w,200,Math.min(open,close),Math.max(open,close),4,liveColor);
        rect(px,w,200,sell?150:100,sell?160:110,0,liveColor);
        CandleForceCore.LiveBody b=CandleForceCore.findLiveBody(px,w,h,close,300,true);
        check(b!=null && b.dynamic!=null && b.dynamic.side==(sell?-1:1),"optical two-bar trend + live pullback");
        check(b.rotationRun744==(sell?-2:2),"optical chart rotation ignores opposing live candle");
    }
    static void rotation744(){
        CandleForceCore.Bar live=new CandleForceCore.Bar(200,100,120,-1);
        for(int dir:new int[]{1,-1})for(int count:new int[]{2,3,4,5,8}){
            List<CandleForceCore.Bar> series=new ArrayList<>();
            for(int i=0;i<count;i++)series.add(new CandleForceCore.Bar(200-15*(count-i),100,120,dir));
            int run=CandleForceCore.rotationRun744(series,live);
            check(run==dir*count,"rotation count "+count);
            check(CandleForceCore.rotationWatchMs744(run)==Math.min(5,count)*60000L,"bounded watch");
        }
        List<CandleForceCore.Bar> pair=new ArrayList<>();
        pair.add(new CandleForceCore.Bar(170,100,120,1));
        pair.add(new CandleForceCore.Bar(185,100,120,-1));
        check(CandleForceCore.rotationRun744(pair,live)==0,"mixed colors: skip");
        check(CandleForceCore.rotationWatchMs744(0)==0,"no watch");
        pair.set(0,new CandleForceCore.Bar(140,100,120,-1));
        check(CandleForceCore.rotationRun744(pair,live)==Integer.MIN_VALUE,"missing candle: unread");
        check(CandleForceCore.rotationWatchMs744(Integer.MIN_VALUE)==0,"unknown not a signal");
        pair.remove(0);
        check(CandleForceCore.rotationRun744(pair,live)==Integer.MIN_VALUE,"only one closed");
    }
    static CandleForceCore.LiveBody wickBody763(boolean sell,int low,int close,boolean flat,int count){
        int open=110, top=100,bottom=low;
        int a=sell?260-bottom:top,z=sell?260-top:bottom;
        int o=sell?260-open:open,c=sell?260-close:close;
        CandleForceCore.DynamicLevel d=CandleForceCore.rapidWick763(bars(sell,flat,count),new CandleForceCore.Bar(200,a,z),o,c,260);
        return new CandleForceCore.LiveBody(c<o?1:-1,200,8,o,c,260,d);
    }
    static void testWick763(boolean sell){
        CandleForceCore.LiveBody before=wickBody763(sell,117,117,false,2);
        CandleForceCore.LiveBody rejected=wickBody763(sell,117,114,false,2);
        check(before.dynamic!=null&&!before.dynamic.rejected,"still retracing: watch only");
        check(rejected.dynamic!=null&&rejected.dynamic.rejected,"correct rejecting wick");
        check(wickBody763(sell,117,105,false,2).dynamic==null,"already far from extreme");
        check(wickBody763(sell,117,114,true,2).dynamic==null,"no trend");
        for(int payout:new int[]{91,92,95}){
            CandleForceCore core=new CandleForceCore(true,true,true,true);
            int[] lows={114,117,117,117}, closes={114,117,114,113}, quotes={0,-1,1,2};
            int signals=0;
            for(int i=0;i<closes.length;i++){
                long tick=1000+i*500;
                BigDecimal price=BigDecimal.valueOf(123456+(sell?-1:1)*quotes[i],5);
                core.ingestLive("TEST",1,100000+tick,tick,price,payout,-1,-1,-1,wickBody763(sell,lows[i],closes[i],false,2));
                CandleForceCore.LiveEntry e=core.takeLiveEntry("TEST",1,tick);
                if(e!=null){
                    check(i==2,"no entry until actual rejecting wick");
                    check(e.side.equals(sell?"SELL":"BUY"),"direction");
                    check(core.takeLiveEntry("TEST",1,tick)==null,"no replay");
                    signals++;
                }
            }
            check(signals==(payout>=92?1:0),"payout and single-use wick");
        }
        // Opposite numerical movement, even with a visible wick, cannot signal.
        CandleForceCore wrong=new CandleForceCore(true,true,true,true);
        wrong.ingestLive("TEST",1,1000,1000,new BigDecimal("1.23456"),92,-1,-1,-1,before);
        wrong.ingestLive("TEST",1,1500,1500,new BigDecimal(sell?"1.23457":"1.23455"),92,-1,-1,-1,rejected);
        check(wrong.takeLiveEntry("TEST",1,1500)==null,"price contradiction rejected");
        CandleForceCore stale=new CandleForceCore(true,true,true,true);
        stale.ingestLive("TEST",1,1000,1000,new BigDecimal("1.23456"),92,-1,-1,-1,before);
        stale.ingestLive("TEST",1,4500,4500,new BigDecimal(sell?"1.23455":"1.23457"),92,-1,-1,-1,rejected);
        check(stale.takeLiveEntry("TEST",1,4500)==null,"stale frame rejected");
    }
    public static void main(String[] args){
        rotation744();
        for(boolean sell:new boolean[]{false,true}){
            testOptical(sell);
            testWick763(sell);
            for(int count:new int[]{2,3,6,9}){
                check(signal(sell,92,false,false,false,count),"trend pullback "+count);
                check(signal(sell,95,false,false,false,count),"payout above minimum "+count);
                check(!signal(sell,91,false,false,false,count),"payout below minimum");
                check(!signal(sell,92,true,false,false,count),"flat trend blocked");
                check(!signal(sell,92,false,true,false,count),"already resumed blocked");
                check(!signal(sell,92,false,false,true,count),"stale samples blocked");
                check(body(sell,135,false,count).dynamic==null,"oversize pullback blocked");
                check(body(sell,102,false,count).dynamic==null,"noise blocked");
            }
            check(!signal(sell,92,false,false,false,1),"one closed bar insufficient");
            List<CandleForceCore.Bar> two=bars(sell,false,2);
            int open=sell?150:110, close=sell?143:117;
            int top=sell?143:100,bottom=sell?160:117;
            CandleForceCore.Bar live=new CandleForceCore.Bar(200,top,bottom);
            // Older opposite-direction movement must not require six bars.
            two.add(0,new CandleForceCore.Bar(155,sell?140:100,sell?160:120));
            check(CandleForceCore.rapidPullback(two,live,open,close,260)!=null,"recent two after opposite bar");
            check(CandleForceCore.rapidPullback(two,new CandleForceCore.Bar(245,top,bottom),open,close,260)==null,"missing candle gap blocked");
            List<CandleForceCore.Bar> noise=new ArrayList<>();
            noise.add(new CandleForceCore.Bar(170,110,130));
            noise.add(new CandleForceCore.Bar(185,sell?111:109,sell?131:129));
            check(CandleForceCore.rapidPullback(noise,live,open,close,260)==null,"tiny directional drift blocked");
        }
        System.out.println("PASS SA763 rejecting wick BUY/SELL: no ongoing pullback, no chasing; two fresh samples, payout and single-use.");
        System.out.println("PASS SA739 rapid BUY/SELL: 2, 3, 6, 9 closed bars; one/flat/noise/gaps/stale rejected; payout and single-use entry");
    }
}
