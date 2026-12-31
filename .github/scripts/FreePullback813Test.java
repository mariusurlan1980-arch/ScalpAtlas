package com.scalpatlas.app;
import java.util.ArrayList;
import java.util.List;
public final class FreePullback813Test {
  static int checks=0;
  static void check(boolean b,String s){if(!b)throw new AssertionError(s);checks++;System.out.println("PASS "+s);}
  static Atlas25Core.Bar bar(int x,int high,int low,int side,int open,int close){
    return new Atlas25Core.Bar(x,high,low,side,Math.min(open,close),Math.max(open,close));
  }
  static List<Atlas25Core.Bar> series(boolean sell){
    List<Atlas25Core.Bar> r=new ArrayList<>();
    for(int i=0;i<5;i++){
      Atlas25Core.Bar b=bar(100+i*10,230-12*i,256-12*i,1,250-12*i,236-12*i);
      r.add(sell?mirror(b):b);
    }return r;
  }
  static Atlas25Core.Bar mirror(Atlas25Core.Bar b){return bar(b.x,400-b.bottom,400-b.top,-b.side,400-(b.side>0?b.bodyBottom:b.bodyTop),400-(b.side>0?b.bodyTop:b.bodyBottom));}
  static Atlas25Core.LiveBody frame(List<Atlas25Core.Bar> bars, Atlas25Core.Bar live){
    StructureCore808.Inspection i=StructureCore808.inspectFree813(bars,live,400);
    return new Atlas25Core.LiveBody(live.side,live.x,5,live.side>0?live.bodyBottom:live.bodyTop,
      live.side>0?live.bodyTop:live.bodyBottom,400,null,0,false,null,null,null,null,null,i.setup,i.reason);
  }
  static Atlas25Core.LiveBody buy(int close){return frame(series(false),bar(150,152,195,1,188,close));}
  static Atlas25Core.LiveBody sell(int close){return frame(series(true),mirror(bar(150,152,195,1,188,close)));}
  static Atlas25Core.LiveEntry obs(StructureCore808.FreeTracker813 tr,long t,Atlas25Core.LiveBody b){return tr.observe("DEMO",1,2,t,b);}
  public static void main(String[] args){
    StructureCore808.FreeTracker813 tr=new StructureCore808.FreeTracker813();
    check(obs(tr,1000,buy(154))==null,"one frame never enters");
    Atlas25Core.LiveEntry e=obs(tr,2000,buy(158));
    check(e!=null&&"BUY".equals(e.side),"buy during same green candle retracement");
    check(obs(tr,3000,buy(163))==null,"no duplicate");
    tr=new StructureCore808.FreeTracker813();obs(tr,1000,sell(154));e=obs(tr,2000,sell(158));
    check(e!=null&&"SELL".equals(e.side),"sell during same red candle retracement");
    tr=new StructureCore808.FreeTracker813();obs(tr,1000,buy(160));e=obs(tr,2000,buy(161));
    check(e!=null,"one readable pixel retracement away from zones; no minimum percentage");
    tr=new StructureCore808.FreeTracker813();obs(tr,1000,buy(161));e=obs(tr,2000,buy(179));
    check(e!=null,"deep retracement still green; no maximum percentage");
    tr=new StructureCore808.FreeTracker813();obs(tr,1000,buy(166));
    check(obs(tr,2000,buy(160))==null,"continuation is not entry");
    check(obs(tr,3000,buy(160))==null,"flat price is not entry");
    tr=new StructureCore808.FreeTracker813();obs(tr,1000,buy(158));
    check(obs(tr,2000,buy(154))==null,"no entry at recent maximum");
    check(frame(series(false),bar(150,152,195,-1,170,188)).structure808==null,"wrong color blocked");
    List<Atlas25Core.Bar> bars=series(false);
    bars.set(4,bar(140,182,208,-1,188,202));
    check(frame(bars,bar(150,152,195,1,188,160)).structure808==null,"previous color mismatch blocked");
    check(frame(series(true),bar(150,152,195,1,188,160)).structure808==null,"opposing trend/color blocked");
    // Make a formed swing high at y=169 and then retrace towards its level.
    bars=series(false);
    bars.set(2,bar(120,169,232,1,225,199));
    check(!frame(bars,bar(150,152,195,1,188,169)).structure808.confirmable,"formed swing resistance blocked");
    tr=new StructureCore808.FreeTracker813();obs(tr,1000,buy(158));check(obs(tr,4000,buy(163))==null,"stale observation blocked");
    tr=new StructureCore808.FreeTracker813();obs(tr,1000,buy(158));check(tr.observe("OTHER",1,2,2000,buy(163))==null,"other pair blocked");
    tr=new StructureCore808.FreeTracker813();obs(tr,1000,buy(158));check(obs(tr,2000,frame(series(false),bar(150,152,195,1,184,163)))==null,"different opening/scale blocked");
    tr=new StructureCore808.FreeTracker813();obs(tr,1000,buy(158));tr.observe("DEMO",1,2,1500,null);check(obs(tr,2000,buy(163))==null,"unreadable frame resets");
    System.out.println("SA813 "+checks+" checks");
  }
}
