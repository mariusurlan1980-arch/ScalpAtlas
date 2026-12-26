package com.scalpatlas.app;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class RapidPullbackTest {
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
    static List<CandleForceCore.Bar> bars(boolean sell,boolean flat){
        List<CandleForceCore.Bar> list=new ArrayList<>();
        for(int i=0;i<6;i++){
            int top=flat?100:160-i*10,bottom=top+20;
            list.add(new CandleForceCore.Bar(35+15*i,sell?260-bottom:top,sell?260-top:bottom));
        }
        return list;
    }
    static CandleForceCore.LiveBody body(boolean sell,int close,boolean flat){
        int open=110, top=100,bottom=Math.max(open,close);
        int a=sell?260-bottom:top,z=sell?260-top:bottom;
        int o=sell?260-open:open,c=sell?260-close:close;
        CandleForceCore.DynamicLevel d=CandleForceCore.rapidPullback(bars(sell,flat),new CandleForceCore.Bar(125,a,z),o,c,260);
        return new CandleForceCore.LiveBody(c<o?1:-1,125,8,o,c,260,d);
    }
    static boolean signal(boolean sell,int payout,boolean flat,boolean resumed,boolean stale){
        CandleForceCore core=new CandleForceCore(true,true,true);
        int[] closes=resumed?new int[]{113,112,111,110}:new int[]{111,113,115,117};
        int count=0;
        for(int i=0;i<closes.length;i++){
            long tick=1000+i*(stale?3000:1000);
            BigDecimal price=BigDecimal.valueOf(123456+(sell?1:-1)*(resumed?-i:i),5);
            core.ingestLive("TEST",1,100000+tick,tick,price,payout,200-i*(stale?3:1),-1,-1,body(sell,closes[i],flat));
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
    public static void main(String[] args){
        for(boolean sell:new boolean[]{false,true}){
            check(signal(sell,92,false,false,false),"trend pullback");
            check(signal(sell,95,false,false,false),"payout above minimum");
            check(!signal(sell,91,false,false,false),"payout below minimum");
            check(!signal(sell,92,true,false,false),"flat trend blocked");
            check(!signal(sell,92,false,true,false),"already resumed blocked");
            check(!signal(sell,92,false,false,true),"stale samples blocked");
            check(body(sell,135,false).dynamic==null,"oversize pullback blocked");
            check(body(sell,102,false).dynamic==null,"noise blocked");
        }
        System.out.println("PASS rapid BUY/SELL retracement, flat/resumed/stale rejection, payout and single-use entry");
    }
}
