package com.scalpatlas.app;
import java.util.*;
public final class Atlas25CoreTest {
    static int checks=0;
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;System.out.println("PASS "+name);}
    static int y(boolean buy,int v){return buy?240-v:v;}
    static Atlas25Core.Bar bar(boolean buy,int x,int open,int close,int upper,int lower) {
        int a=y(buy,open),b=y(buy,close),t=y(buy,Math.min(open,close)-upper),u=y(buy,Math.max(open,close)+lower);
        return new Atlas25Core.Bar(x,Math.min(t,u),Math.max(t,u),a>b?1:-1,Math.min(a,b),Math.max(a,b));
    }
    static void paint(int[] p,int w,Atlas25Core.Bar b){
        int c=b.side>0?0xff14d56a:0xffe83437;
        for(int j=b.top;j<=b.bottom;j++)p[j*w+b.x]=c;
        for(int j=b.bodyTop;j<=b.bodyBottom;j++)for(int x=b.x-3;x<=b.x+3;x++)p[j*w+x]=c;
    }
    // Mirror the user's screenshot: prior directional red, one green
    // pullback, isolated red with lower wick, next red breaks its close.
    static Atlas25Core.LiveBody picture(boolean buy,int progress,int variant){
        int w=500,h=240;
        int[] p=new int[w*h];
        paint(p,w,bar(buy,220,72,108,3,6));
        paint(p,w,bar(buy,240,108,128,3,5));
        paint(p,w,bar(buy,260,128,120,2,2));
        if(variant==1) // #3, not #2: preceding reference is not isolated
            paint(p,w,bar(buy,260,105,120,2,2));
        paint(p,w,bar(buy,280,120,151,3,variant==2?0:8));
        if(variant==3) { // live wrong colour
            paint(p,w,bar(buy,300,151,147,0,0));
            return Atlas25Core.findEarlyCandleCross800(p,w,h,y(buy,147),450);
        }
        int start=variant==4?159:151;
        int x=variant==5?330:300;
        if(variant==6){ // reference fails to extend prior direction
            Arrays.fill(p,0);
            paint(p,w,bar(buy,220,72,108,3,6));
            paint(p,w,bar(buy,240,108,157,3,5));
            paint(p,w,bar(buy,260,157,120,2,2));
            paint(p,w,bar(buy,280,120,151,3,8));
        }
        paint(p,w,bar(buy,x,start,start+progress,0,0));
        return Atlas25Core.findEarlyCandleCross800(p,w,h,y(buy,start+progress),450);
    }
    static Atlas25Core.LiveBody staircase(boolean buy,int closed,int progress,boolean missingWick){
        int w=500,h=240;
        int[] p=new int[w*h];
        paint(p,w,bar(buy,220,72,108,3,6));
        paint(p,w,bar(buy,240,108,95,2,2));
        int opening=95,ending=125;
        for(int i=0;i<closed;i++){
            paint(p,w,bar(buy,260+i*20,opening,ending,3,(missingWick&&i==closed-1)?0:8));
            opening=ending;ending+=15;
        }
        paint(p,w,bar(buy,260+closed*20,opening,opening+progress,0,0));
        return Atlas25Core.findEarlyCandleCross800(p,w,h,y(buy,opening+progress),450);
    }
    static Atlas25Core.CrossTracker799 tracker(){return new Atlas25Core.CrossTracker799();}
    static boolean noSetup(Atlas25Core.LiveBody body){return body==null||body.dynamic==null;}

    static Atlas25Core.DelayedTracker802 pending(boolean buy,int closed) {
        var t=new Atlas25Core.DelayedTracker802();
        check(t.observe("DEMO",1,1,1000,staircase(buy,closed,1,false))==null,"no order on baseline");
        check(t.observe("DEMO",1,1,1500,staircase(buy,closed,4,false))==null&&t.waiting(),"early crossing starts delay");
        return t;
    }
    static void delayTests() {
        for(boolean buy:new boolean[]{false,true})for(int closed=1;closed<=4;closed++){
            String label=(buy?"BUY":"SELL")+" L"+(closed+1);
            var t=pending(buy,closed);
            var continued=staircase(buy,closed,12,false);
            check(continued!=null&&continued.dynamic==null&&continued.continuation802!=null&&continued.continuation802.rejected,label+" same level remains valid past early zone");
            for(long tick=2500;tick<=15500;tick+=1000)
                check(t.observe("DEMO",1,1,tick,continued)==null,label+" waits at "+(tick-1500));
            check(t.observe("DEMO",1,1,16499,continued)==null,label+" no order at 14999ms");
            var entry=t.observe("DEMO",1,1,16500,continued);
            check(entry!=null&&entry.tick==16500&&entry.side.equals(buy?"BUY":"SELL")&&!t.waiting(),label+" fresh order after 15000ms");
            check(t.observe("DEMO",1,1,17500,continued)==null,label+" no duplicate");
            t=pending(buy,closed);
            check(t.observe("DEMO",1,1,2500,null)==null&&!t.waiting(),label+" unreadable or unsafe context cancels");
            t=pending(buy,closed);
            check(t.observe("OTHER",1,1,2500,continued)==null&&!t.waiting(),label+" pair switch cancels");
            t=pending(buy,closed);
            check(t.observe("DEMO",1,2,2500,continued)==null&&!t.waiting(),label+" chart generation change cancels");
            t=pending(buy,closed);
            check(t.observe("DEMO",2,1,2500,continued)==null&&!t.waiting(),label+" epoch change cancels");
            t=pending(buy,closed);
            check(t.observe("DEMO",1,1,4501,continued)==null&&!t.waiting(),label+" stale frame cancels");
            t=pending(buy,closed);
            check(t.observe("DEMO",1,1,2500,staircase(buy,closed,1,false))==null&&!t.waiting(),label+" lost cross cancels");
            t=pending(buy,closed);
            check(t.observe("DEMO",1,1,2500,staircase(!buy,closed,4,false))==null&&!t.waiting(),label+" direction change cancels");
            t=pending(buy,closed);
            check(t.observe("DEMO",1,1,2500,staircase(buy,closed+1,4,false))==null&&!t.waiting(),label+" next candle cancels");
            t=new Atlas25Core.DelayedTracker802();
            check(t.observe("DEMO",1,1,1000,continued)==null&&t.observe("DEMO",1,1,2000,continued)==null&&!t.waiting(),label+" late-only observation never arms");
        }
    }

    static Atlas25Core.LiveBody twoPicture803(boolean buy,boolean large,boolean third,boolean wrongColor){
        int w=500,h=240;
        int[] p=new int[w*h];
        paint(p,w,bar(buy,180,90,105,2,2));
        paint(p,w,bar(buy,200,105,90,2,2));
        paint(p,w,bar(buy,220,90,105,2,2));
        paint(p,w,bar(buy,240,105,120,2,2));
        paint(p,w,bar(buy,260,120,third?135:105,2,2));
        int opening=third?135:105,ending=opening+(large?40:15);
        paint(p,w,bar(buy,280,opening,ending,2,2));
        int close=ending+(wrongColor?-4:4);
        paint(p,w,bar(buy,300,ending,close,0,0));
        return Atlas25Core.findEarlyCandleCross800(p,w,h,y(buy,close),450);
    }
    static void twoTests803(){
        for(boolean buy:new boolean[]{false,true}){
            String side=buy?"BUY":"SELL";
            var b=twoPicture803(buy,false,false,false);
            check(b!=null&&b.two803!=null,side+" L1 moderate L2 same colour");
            check(twoPicture803(buy,true,false,false).two803==null,side+" long L1 blocked");
            check(twoPicture803(buy,false,true,false).two803==null,side+" third candle blocked");
            check(twoPicture803(buy,false,false,true).two803==null,side+" opposite L2 blocked");
            var t=new Atlas25Core.TwoTracker803();
            check(t.observe("DEMO",1,1,1000,b,6000)==null&&t.waiting(),side+" waits at 6s");
            check(t.observe("DEMO",1,1,2000,b,7000)==null&&t.waiting(),side+" waits at 7s");
            var e=t.observe("DEMO",1,1,3000,b,8000);
            check(e!=null&&e.side.equals(side)&&e.tick==3000&&!t.waiting(),side+" emits at 8s");
            check(t.observe("DEMO",1,1,4000,b,9000)==null,side+" no duplicate");
            t=new Atlas25Core.TwoTracker803();
            check(t.observe("DEMO",1,1,1000,b,8000)==null&&t.observe("DEMO",1,1,2000,b,9000)==null,side+" late first sight never enters");
            t=new Atlas25Core.TwoTracker803();
            t.observe("DEMO",1,1,1000,b,7000);
            check(t.observe("OTHER",1,1,2000,b,8000)==null,side+" rotation invalidates old signal");
            t=new Atlas25Core.TwoTracker803();
            t.observe("DEMO",1,1,1000,b,7000);
            check(t.observe("DEMO",1,1,2000,null,8000)==null&&!t.waiting(),side+" invalid context cancels");
            t=new Atlas25Core.TwoTracker803();
            t.observe("DEMO",1,1,1000,b,7000);
            check(t.observe("DEMO",1,1,2000,b,-1)==null&&!t.waiting(),side+" unreadable timer cancels");
            t=new Atlas25Core.TwoTracker803();
            t.observe("DEMO",1,1,1000,b,7000);
            check(t.observe("DEMO",1,1,4000,b,10000)==null&&!t.waiting(),side+" expired entry window");
        }
        check(Atlas25Core.CandleClock803.parseRemaining("M5\n04:52")==292,"broker M5 04:52 = 8s");
        check(Atlas25Core.CandleClock803.parseRemaining("M5\n5:00")==300,"new candle countdown");
        check(Atlas25Core.CandleClock803.parseRemaining("M10\n04:52")==null,"not M5");
        check(Atlas25Core.CandleClock803.parseRemaining("M5\n04:52\n03:00")==null,"ambiguous timer");
        var c=new Atlas25Core.CandleClock803();
        c.observe("DEMO",1,1000,294);
        check(c.ageMs("DEMO",1,1000)<0,"one read insufficient");
        c.observe("DEMO",1,2000,293);
        check(c.ageMs("DEMO",1,3000)==8000,"two timer readings anchor 8s");
        check(c.ageMs("DEMO",2,3000)<0,"generation mismatch");
        check(c.ageMs("DEMO",1,4001)<0,"stale timer expires");
        c.observe("DEMO",1,3000,300);
        check(c.ageMs("DEMO",1,3000)<0,"new countdown needs fresh proof");
    }
    public static void main(String[] args) {
        twoTests803();
        delayTests();
        for(boolean buy:new boolean[]{false,true}){
            String side=buy?"BUY":"SELL";
            for(int closed=1;closed<=4;closed++){
                var near=staircase(buy,closed,1,false);
                var crossed=staircase(buy,closed,4,false);
                int number=closed+1;
                check(near!=null&&near.dynamic!=null&&near.dynamic.ordinal==number,side+" candle "+number+" identified at level");
                check(crossed!=null&&crossed.dynamic!=null&&crossed.dynamic.rejected&&crossed.dynamic.ordinal==number,side+" candle "+number+" early body crossing");
                var tr=tracker();
                check(tr.observe("DEMO",1,1,1000,near)==null,side+" candle "+number+" no entry before crossing");
                var signal=tr.observe("DEMO",1,1,1500,crossed);
                check(signal!=null&&signal.side.equals(side),side+" candle "+number+" eligible for one early entry");
                check(tr.observe("DEMO",1,1,2000,near)==null&&tr.observe("DEMO",1,1,2500,crossed)==null,side+" candle "+number+" duplicate blocked");
                check(noSetup(staircase(buy,closed,4,true)),side+" candle "+number+" preceding wick missing");
                check(noSetup(staircase(buy,closed,20,false)),side+" candle "+number+" late crossing rejected");
            }
            check(noSetup(staircase(buy,5,4,false)),side+" candle 6 rejected");
            int w=500,h=240;
            int[] p1=new int[w*h];
            paint(p1,w,bar(buy,220,72,108,3,6));
            paint(p1,w,bar(buy,240,108,128,3,5));
            paint(p1,w,bar(buy,260,128,120,2,2));
            paint(p1,w,bar(buy,280,120,151,3,8));
            var first=Atlas25Core.findEarlyCandleCross800(p1,w,h,y(buy,151),450);
            check(first!=null&&first.referenceWatch799&&first.dynamic==null,side+" candle 1 watch only, never entry");
            var firstTracker=tracker();
            check(firstTracker.observe("PAIR",1,1,1000,first)==null&&firstTracker.observe("PAIR",1,1,1500,first)==null,side+" candle 1 cannot order");
            Atlas25Core.LiveBody at=picture(buy,1,0),cross=picture(buy,4,0);
            check(at!=null&&at.dynamic!=null&&!at.dynamic.rejected,side+" candle 2 at reference body level");
            check(cross!=null&&cross.dynamic!=null&&cross.dynamic.rejected,side+" candle 2 crosses level, without wick on candle 2");
            check(Math.abs(cross.dynamic.level-y(buy,151))<.1,side+" level equals reference body close, not wick");
            Atlas25Core.CrossTracker799 t=tracker();
            check(t.observe("PAIR",1,1,1000,at)==null,side+" baseline alone does not enter");
            var e=t.observe("PAIR",1,1,1500,cross);
            check(e!=null&&e.side.equals(side),side+" live crossing triggers once");
            check(t.observe("PAIR",1,1,2000,at)==null&&t.observe("PAIR",1,1,2500,cross)==null,side+" no duplicate");
            for(int v=1;v<=6;v++)check(noSetup(picture(buy,4,v)),side+" rejects "+switch(v){case 1->"no isolated sequence start";case 2->"missing reference wick";case 3->"different colour";case 4->"gap across level";case 5->"missing adjacent candle";default->"trend not continued";});
            check(noSetup(picture(buy,15,0)),side+" late entry rejected");
            t=tracker();check(t.observe("PAIR",1,1,1000,cross)==null&&t.observe("PAIR",1,1,1500,cross)==null,side+" static post-cross rejected");
            t=tracker();check(t.observe("PAIR",1,1,1000,at)==null&&t.observe("PAIR",1,1,3501,cross)==null,side+" stale frame rejected");
            t=tracker();check(t.observe("PAIR",1,1,1000,at)==null&&t.observe("OTHER",2,2,1500,cross)==null,side+" pair switch invalidates evidence");
            t=tracker();check(t.observe("PAIR",1,1,1000,at)==null&&t.observe("PAIR",1,1,1500,null)==null&&t.observe("PAIR",1,1,2000,cross)==null,side+" unreadable frame invalidates evidence");
            t=tracker();check(t.observe("PAIR",1,1,1000,picture(buy,5,0))==null&&t.observe("PAIR",1,1,1500,picture(buy,6,0))==null,side+" first sight already too far rejected");
            t=tracker();check(t.observe("PAIR",1,1,1000,cross)==null&&t.observe("PAIR",1,1,1500,at)==null,side+" reversal not continuation");
        }
        check(Atlas25Core.keepWatching(12000,12000,11900,true),"watch fresh setup");
        check(!Atlas25Core.keepWatching(16000,12000,11900,true),"watch stale setup rejected");
        check(!Atlas25Core.keepWatching(12000,12000,11900,false),"watch changed pair rejected");
        check(!Atlas25Core.keepWatching(72000,12000,71900,true),"watch bounded to 60s");
        System.out.println("TOTAL SA800 checks "+checks);
    }
}
