package com.scalpatlas.app;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
public final class DynamicReversalTest {
  static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
  static List<CandleForceCore.Bar> series(boolean sell){
    int[][] y={{125,150},{100,120},{115,145},{95,120},{110,145},{100,120},{105,130},{100,120}};
    List<CandleForceCore.Bar> bars=new ArrayList<>();
    for(int i=0;i<y.length;i++)bars.add(new CandleForceCore.Bar(35+15*i,sell?220-y[i][1]:y[i][0],sell?220-y[i][0]:y[i][1]));
    return bars;
  }
  static CandleForceCore.DynamicLevel context(boolean sell,int extreme,int open,int close){
    return CandleForceCore.localReversal(series(sell),new CandleForceCore.Bar(155,sell?220-extreme:Math.min(open,close),sell?220-Math.min(open,close):extreme),sell?220-open:open,sell?220-close:close,220);
  }
  static void optical(boolean sell){
    int w=240,h=220;
    int[] pixels=new int[w*h];
    int color=sell?0xffef3322:0xff23cf51;
    for(CandleForceCore.Bar b:series(sell)){
      for(int y=b.top;y<=b.bottom;y++)pixels[y*w+b.x]=color;
      for(int y=b.top+2;y<=b.bottom-2;y++)for(int x=b.x-3;x<=b.x+4;x++)pixels[y*w+x]=color;
    }
    int open=sell?92:128,close=sell?96:124,extreme=sell?90:130;
    for(int y=Math.min(extreme,close);y<=Math.max(extreme,close);y++)pixels[y*w+155]=color;
    for(int y=Math.min(open,close);y<=Math.max(open,close);y++)for(int x=152;x<=159;x++)pixels[y*w+x]=color;
    CandleForceCore.LiveBody b=CandleForceCore.findLiveBody(pixels,w,h,close,180);
    check(b!=null&&b.dynamic!=null&&b.dynamic.rejected&&b.dynamic.side==(sell?-1:1),"same-frame pixel wick/local pivot");
  }
  static void run(boolean sell){
    CandleForceCore core=new CandleForceCore(true,true);
    CandleForceCore.DynamicLevel d=context(sell,130,128,124);
    check(d!=null&&d.rejected&&d.side==(sell?-1:1),"local pivot without staircase");
    check(context(sell,165,165,160)==null,"break rejected");
    check(context(sell,95,95,90)==null,"far rejected");
    CandleForceCore.DynamicLevel noWick=context(sell,130,130,124);
    check(noWick!=null&&!noWick.rejected,"touch without wick is watch only");
    CandleForceCore noWickCore=new CandleForceCore(true,true);
    for(int i=0;i<6;i++){
      long tick=1000+i*1000;
      int close=124-i;
      CandleForceCore.DynamicLevel level=context(sell,130,130,close);
      noWickCore.ingestLive("TEST",1,100000+tick,tick,new BigDecimal("1.23456"),92,299-i,-1,-1,
        new CandleForceCore.LiveBody(sell?-1:1,155,8,sell?90:130,sell?220-close:close,220,level));
      check(noWickCore.takeLiveEntry("TEST",1,tick)==null,"no wick no entry");
    }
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
  static void stillOppositeColor(boolean sell){
    CandleForceCore core=new CandleForceCore(true,true);
    int open=120;
    for(int i=0;i<6;i++){
      long tick=1000+i*1000;
      // BUY while body remains red, or SELL while body remains green:
      // close moves away from the contacted extreme after wick formation.
      int close=new int[]{127,127,125,125,123,122}[i];
      CandleForceCore.DynamicLevel level=context(sell,130,open,close);
      check(level!=null&&level.rejected,"opposite color direction evidence");
      core.ingestLive("TEST",1,100000+tick,tick,new BigDecimal("1.23456"),92,299-i,-1,-1,
        new CandleForceCore.LiveBody(sell?1:-1,155,8,sell?220-open:open,sell?220-close:close,220,level));
      CandleForceCore.LiveEntry e=core.takeLiveEntry("TEST",1,tick);
      if(i<4)check(e==null,"no premature opposite-color entry");
      if(i==4)check(e!=null&&e.side.equals(sell?"SELL":"BUY"),"wick retreat, not body color");
      if(i==5)check(e==null,"one entry");
    }
  }
  public static void main(String[] args){
    run(false);run(true);optical(false);optical(true);stillOppositeColor(false);stillOppositeColor(true);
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
    System.out.println("PASS local pivot BUY/SELL without staircase, wick, early confirmation, broken/far level, no double order");
  }
}
