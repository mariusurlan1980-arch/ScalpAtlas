package com.scalpatlas.app;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
public final class DynamicReversalTest {
  static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
  static List<CandleForceCore.Bar> series(boolean sell){
    int[][] y={{145,165},{115,140},{130,155},{95,120},{110,145},{75,100},{95,135},{80,110}};
    List<CandleForceCore.Bar> bars=new ArrayList<>();
    for(int i=0;i<y.length;i++)bars.add(new CandleForceCore.Bar(35+15*i,sell?220-y[i][1]:y[i][0],sell?220-y[i][0]:y[i][1]));
    return bars;
  }
  static CandleForceCore.DynamicLevel context(boolean sell,int extreme,int open,int close){
    return CandleForceCore.staircase(series(sell),new CandleForceCore.Bar(155,sell?220-extreme:close,sell?220-close:extreme),sell?220-open:open,sell?220-close:close,220);
  }
  static void run(boolean sell){
    CandleForceCore core=new CandleForceCore(true,true);
    CandleForceCore.DynamicLevel d=context(sell,130,128,124);
    check(d!=null&&d.side==(sell?-1:1),"staircase side");
    check(context(sell,165,165,160)==null,"break rejected");
    check(context(sell,95,95,90)==null,"far rejected");
    long wall=1000000,t=1000;
    BigDecimal price=new BigDecimal("1.23456");
    // Confirm M5 progression; four/five fresh frames grow away from the level.
    for(int i=0;i<6;i++){
      int close=124-i;
      CandleForceCore.DynamicLevel level=context(sell,130,128,close);
      check(level!=null,"same level");
      core.ingestLive("AUD/USD OTC",1,wall+t,t,price,92,299-i,-1,-1,
        new CandleForceCore.LiveBody(sell?-1:1,155,8,sell?92:128,sell?220-close:close,220,level));
      CandleForceCore.LiveEntry e=core.takeLiveEntry("AUD/USD OTC",1,t);
      if(i<4)check(e==null,"no premature entry");
      if(i==4)check(e!=null&&e.side.equals(sell?"SELL":"BUY"),"confirmed entry");
      if(i==5)check(e==null,"one entry");
      t+=1000;
    }
  }
  public static void main(String[] args){
    run(false);run(true);
    CandleForceCore c=new CandleForceCore(true,true);
    for(int i=0;i<6;i++){
      long tick=1000+i*1000;
      c.ingestLive("TEST",1,100000+tick,tick,new BigDecimal("1.23456"),92,295-i,-1,-1,new CandleForceCore.LiveBody(1,155,8,128,124-i,220));
      check(c.takeLiveEntry("TEST",1,tick)==null,"no structure no trade");
    }
    for(int payout:new int[]{91,92,95}){
      CandleForceCore gated=new CandleForceCore(true,true);
      boolean entered=false;
      for(int i=0;i<6;i++){
        long tick=1000+i*1000;
        int close=124-i;
        gated.ingestLive("TEST",1,100000+tick,tick,new BigDecimal("1.23456"),payout,200-i,-1,-1,
          new CandleForceCore.LiveBody(1,155,8,128,close,220,context(false,130,128,close)));
        entered|=gated.takeLiveEntry("TEST",1,tick)!=null;
      }
      check(!entered,"late candle rejected");
      gated=new CandleForceCore(true,true);
      for(int i=0;i<6;i++){
        long tick=1000+i*1000;
        int close=124-i;
        gated.ingestLive("TEST",1,100000+tick,tick,new BigDecimal("1.23456"),payout,299-i,-1,-1,
          new CandleForceCore.LiveBody(1,155,8,128,close,220,context(false,130,128,close)));
        entered|=gated.takeLiveEntry("TEST",1,tick)!=null;
      }
      check(entered==(payout>=92),"minimum payout");
    }
    System.out.println("PASS dynamic staircase BUY/SELL, early confirmation, broken/far level, no double order");
  }
}
