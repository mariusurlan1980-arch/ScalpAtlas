package com.scalpatlas.app;
import java.util.ArrayList;
import java.util.List;
public final class EarlyPullback814Test {
  static int checks=0;
  static void check(boolean b,String s){if(!b)throw new AssertionError(s);checks++;System.out.println("PASS "+s);}
  static Atlas25Core.Bar bar(int x,int high,int low,int side,int open,int close){
    return new Atlas25Core.Bar(x,high,low,side,Math.min(open,close),Math.max(open,close));
  }
  static Atlas25Core.Bar mirror(Atlas25Core.Bar b){
    return bar(b.x,400-b.bottom,400-b.top,-b.side,400-(b.side>0?b.bodyBottom:b.bodyTop),400-(b.side>0?b.bodyTop:b.bodyBottom));
  }
  static List<Atlas25Core.Bar> series(boolean sell){
    List<Atlas25Core.Bar> r=new ArrayList<>();
    r.add(bar(220,252,278,1,272,258));r.add(bar(240,238,264,1,260,242));
    r.add(bar(260,224,250,1,245,230));r.add(bar(280,224,254,-1,230,248));
    r.add(bar(300,218,252,1,248,224));
    if(sell)for(int i=0;i<r.size();i++)r.set(i,mirror(r.get(i)));
    return r;
  }
  static Atlas25Core.Bar live(boolean sell,int close){
    Atlas25Core.Bar b=bar(320,204,230,close<224?1:-1,224,close);
    return sell?mirror(b):b;
  }
  static Atlas25Core.LiveBody frame(List<Atlas25Core.Bar> bars, Atlas25Core.Bar live){
    StructureCore808.Inspection i=StructureCore808.inspectEarly814(bars,live,400);
    return new Atlas25Core.LiveBody(live.side,live.x,7,live.side>0?live.bodyBottom:live.bodyTop,
      live.side>0?live.bodyTop:live.bodyBottom,400,null,0,false,null,null,null,null,null,i.setup,i.reason);
  }
  static Atlas25Core.LiveBody sample(boolean sell,int close){return frame(series(sell),live(sell,close));}
  static Atlas25Core.LiveBody picture(boolean sell,int close){
    int w=500,h=400;int[] px=new int[w*h];
    for(Atlas25Core.Bar b:series(sell))ImpulseCore804Test.paint(px,w,b);
    ImpulseCore804Test.paint(px,w,live(sell,close));
    return Atlas25Core.findEarlyPullbackFrame814(px,w,h,sell?400-close:close,450);
  }
  static boolean eligible(Atlas25Core.LiveBody b){return b!=null&&b.structure808!=null&&b.structure808.confirmable;}
  static Atlas25Core.LiveEntry obs(StructureCore808.EarlyTracker814 tr,long t,Atlas25Core.LiveBody b){return tr.observe("DEMO",1,2,t,b);}
  public static void main(String[] args){
    for(boolean sell:new boolean[]{false,true}){
      String side=sell?"SELL":"BUY";
      Atlas25Core.LiveBody a=sample(sell,207),b=sample(sell,215);
      check(a.structure808!=null&&!eligible(a),side+" at current extreme blocked");
      check(eligible(b),side+" L2 away from levels");
      StructureCore808.EarlyTracker814 tr=new StructureCore808.EarlyTracker814();
      check(obs(tr,1000,a)==null,side+" one frame never signals");
      Atlas25Core.LiveEntry e=obs(tr,2000,b);
      check(e!=null&&side.equals(e.side),side+" shrink within second same-colour candle");
      check(StructureCore808.recheckEarly814(e,b,10,b,11,2450,2500)!=null,side+" distinct fresh third frame confirms");
      check(StructureCore808.recheckEarly814(e,b,10,b,10,2450,2500)==null,side+" old image timestamp blocked");
      check(StructureCore808.recheckEarly814(e,b,10,b,11,2450,3100)==null,side+" final frame stale blocked");
      check(StructureCore808.recheckEarly814(e,b,10,b,11,3600,3620)==null,side+" candidate expired");
      check(StructureCore808.recheckEarly814(e,b,10,sample(sell,226),11,2450,2500)==null,side+" colour changed before dispatch");
      check(StructureCore808.recheckEarly814(e,b,10,a,11,2450,2500)==null,side+" return to extreme blocked");
      check(StructureCore808.recheckEarly814(e,b,10,null,11,2450,2500)==null,side+" unreadable final frame blocked");
      check(StructureCore808.recheckEarly814(e,b,10,sample(sell,212),11,2450,2500)==null,side+" renewed advance blocked");
      check(obs(tr,3000,b)==null,side+" duplicate L2 blocked");
      var late=series(sell);
      Atlas25Core.Bar third=bar(280,224,254,1,248,230);
      late.set(3,sell?mirror(third):third);
      var l=frame(late,live(sell,215));
      check(l.structure808==null&&l.structureReason812.startsWith("L3+"),side+" third and later same-colour candles blocked");
      var longTrend=series(sell);
      var smallOpposite=bar(280,215,230,-1,219,224);
      longTrend.set(3,sell?mirror(smallOpposite):smallOpposite);
      var longRef=bar(300,203,225,1,224,208);
      longTrend.set(4,sell?mirror(longRef):longRef);
      var far=bar(320,180,210,1,208,190);
      var extended=frame(longTrend,sell?mirror(far):far);
      check(!eligible(extended)&&extended.structureReason812.equals("TREND PREA ÎNDEPĂRTAT"),side+" extended trend after tiny opposite blocked");
      check(!eligible(sample(sell,223)),side+" body nearly neutral blocked");
      tr=new StructureCore808.EarlyTracker814();
      obs(tr,1000,sample(sell,214));
      check(obs(tr,2000,b)==null,side+" one-pixel noise not entry");
      tr=new StructureCore808.EarlyTracker814();
      obs(tr,1000,b);check(obs(tr,2000,a)==null,side+" continued advance not entry");
      var picA=picture(sell,207);var picB=picture(sell,215);
      check(picA!=null&&eligible(picB),side+" full pixel read uses actual active L2");
      tr=new StructureCore808.EarlyTracker814();obs(tr,1000,picA);
      check(obs(tr,2000,picB)!=null,side+" pixel frames produce L2 candidate");
    }
    System.out.println("SA814 "+checks+" checks");
  }
}
