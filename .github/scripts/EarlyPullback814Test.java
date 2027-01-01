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
      // Candidate-body and wick outliers fail both directions; normal retracement remains valid.
      var sizes=series(sell);
      var smallL1=bar(300,218,252,1,226,224);
      sizes.set(4,sell?mirror(smallL1):smallL1);
      check(frame(sizes,live(sell,215)).structureReason812.equals("L1 • LUMÂNARE PREA MICĂ"),
        side+" SA817 tiny L1 blocked");
      var largeL1=bar(300,218,285,1,279,224);
      sizes.set(4,sell?mirror(largeL1):largeL1);
      check(frame(sizes,live(sell,215)).structureReason812.equals("L1 • LUMÂNARE PREA LUNGĂ"),
        side+" SA817 oversized L1 body blocked");
      var wickL1=bar(300,140,252,1,248,224);
      sizes.set(4,sell?mirror(wickL1):wickL1);
      check(frame(sizes,live(sell,215)).structureReason812.equals("L1 • LUMÂNARE PREA LUNGĂ"),
        side+" SA817 oversized L1 wick blocked");
      check(sample(sell,223).structureReason812.equals("L2 • LUMÂNARE PREA MICĂ"),
        side+" SA817 tiny L2 blocked");
      var longL2=bar(320,160,230,1,224,170);
      check(frame(series(sell),sell?mirror(longL2):longL2).structureReason812.equals("L2 • LUMÂNARE PREA LUNGĂ"),
        side+" SA817 oversized L2 body blocked");
      var wickL2=bar(320,125,240,1,224,215);
      check(frame(series(sell),sell?mirror(wickL2):wickL2).structureReason812.equals("L2 • LUMÂNARE PREA LUNGĂ"),
        side+" SA817 oversized L2 wick blocked");
      check(StructureCore808.recheckEarly814(e,b,10,sample(sell,223),11,2450,2500)==null,
        side+" SA817 tiny final candle invalidates pending order");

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
    // A broad rising structure with a local correction. Last five alone
    // are descending, but the original upward structure is intact.
    var broad=new ArrayList<Atlas25Core.Bar>();
    int[] mids={310,300,285,270,258,245,230,218,226,240,247,233};
    for(int i=0;i<mids.length;i++){
      int y=mids[i];int side=i==0||y<mids[i-1]?1:-1;
      broad.add(bar(60+20*i,y-13,y+13,side,y+side*6,y-side*6));
    }
    check(StructureCore808.dominantDirection815(broad,0,broad.size(),27)==1,
      "SA815 broad BUY remains BUY through local correction");
    var ba=frame(broad,bar(300,210,230,1,227,213));
    var bb=frame(broad,bar(300,210,230,1,227,219));
    check(eligible(bb),"SA815 broad BUY permits a valid early L2 after local correction");
    var bt=new StructureCore808.EarlyTracker814();obs(bt,1000,ba);
    check(obs(bt,2000,bb)!=null,"SA815 broad trend L2 retracement generates a candidate");
    var mirrorBroad=new ArrayList<Atlas25Core.Bar>();
    for(var x:broad)mirrorBroad.add(mirror(x));
    check(StructureCore808.dominantDirection815(mirrorBroad,0,mirrorBroad.size(),27)==-1,
      "SA815 broad SELL mirrored");
    var flat=new ArrayList<Atlas25Core.Bar>();
    for(int i=0;i<12;i++){int y=280+i%2;flat.add(bar(40+20*i,y-13,y+13,i%2==0?1:-1,y+3,y-3));}
    check(StructureCore808.dominantDirection815(flat,0,flat.size(),27)==0,"SA815 flat ambiguous blocked");
    var broken=new ArrayList<>(broad);
    for(int i=8;i<12;i++){int y=260+(i-8)*18;broken.set(i,bar(60+20*i,y-13,y+13,-1,y-6,y+6));}
    check(StructureCore808.dominantDirection815(broken,0,broken.size(),27)==0,"SA815 deep broken trend blocked");
    // Sequence starts after a true correction, not merely after a wick.
    var opposite=new ArrayList<>(broad);
    opposite.set(10,bar(260,230,258,1,250,236));
    opposite.set(11,bar(280,226,250,-1,232,244));
    check(StructureCore808.dominantDirection815(opposite,0,opposite.size(),27)==1,
      "SA816 fixture has broad BUY trend");
    check(!eligible(frame(opposite,bar(300,238,264,-1,244,258))),
      "SA816 SELL near support/resistance still blocked");
    for(boolean mirrored:new boolean[]{false,true}){
      var list=new ArrayList<Atlas25Core.Bar>();
      for(var c0:opposite)list.add(mirrored?mirror(c0):c0);
      var liveA=bar(300,238,294,-1,244,275);
      var liveB=bar(300,238,294,-1,244,272);
      if(mirrored){liveA=mirror(liveA);liveB=mirror(liveB);}
      var x=frame(list,liveA);var y=frame(list,liveB);
      String side=mirrored?"BUY":"SELL";
      check(eligible(y),"SA816 "+side+" against broad trend eligible away from levels");
      var tr=new StructureCore808.EarlyTracker814();obs(tr,1000,x);
      var e=obs(tr,2000,y);
      check(e!=null&&side.equals(e.side),"SA816 "+side+" against trend only on confirmed L2 retreat");
      check(StructureCore808.recheckEarly814(e,y,10,y,11,2450,2500)!=null,
        "SA816 "+side+" countertrend L2 fresh final frame confirms");
    }
    var sideways=new ArrayList<Atlas25Core.Bar>();
    int[] sidewaysMids={260,280,265,280,260,280,265,280,260,280,265,270};
    for(int i=0;i<sidewaysMids.length;i++){
      int y=sidewaysMids[i],side=i%2==0?1:-1;
      sideways.add(bar(60+20*i,y-15,y+15,side,y+side*4,y-side*4));
    }
    check(StructureCore808.dominantDirection815(sideways,0,sideways.size(),31)==0,
      "SA816 fixture has no dominant trend");
    var sa=frame(sideways,bar(300,268,298,-1,274,284));
    var sb=frame(sideways,bar(300,268,298,-1,274,280));
    check(eligible(sb),"SA816 sideways L2 eligible without dominant trend");
    var st=new StructureCore808.EarlyTracker814();obs(st,1000,sa);
    check(obs(st,2000,sb)!=null,"SA816 sideways L2 actual retreat gives signal");
    check(!eligible(frame(sideways,bar(300,268,298,-1,274,290))),
      "SA816 sideways L2 near extreme still blocked");
    check(!eligible(frame(sideways,bar(300,262,278,1,274,266))),
      "SA816 mismatch of L1/L2 colours blocked independent of trend");
    var proof=new StructureCore808.OrderObservation815();
    check(proof.observe(100,1000,1000,300000,true,1).contains("1/2"),"SA815 one chart reading never confirms");
    check(proof.observe(100,1000,1000,300000,true,1).contains("1/2"),"SA815 duplicated reading not counted");
    check(proof.observe(100,3500,3500,300000,true,1).contains("2/2"),"SA815 independent readings verify visible counter only");
    check(proof.observe(100,6000,6000,300000,true,0).contains("NU DUBLEZ"),"SA815 absent counter is not closed proof");
    check(proof.observe(100,8500,8500,300000,false,1).contains("NECONFIRMAT"),"SA815 wrong identity invalidates proof");
    check(proof.observe(200,11000,1000,300000,true,1).contains("1/2"),"SA815 new order resets evidence");
    check(proof.observe(200,13500,301000,300000,true,null).contains("REZULTAT NEVERIFICAT"),"SA815 expiry is not verified settlement");
    proof.clear();
    check(proof.status().contains("AȘTEPT"),"SA815 reset removes stale evidence");
    for(int dir:new int[]{1,-1}){
      var fast=new StructureCore808.AdvancedRotation817();
      fast.observe("EUR",1,2,1000,10,dir,true,false);
      fast.observe("EUR",1,2,2000,11,dir,true,false);
      check(!fast.ready("EUR",1,2,3000),"SA818 wait at least 3s "+dir);
      fast.observe("EUR",1,2,3000,12,0,false,true);
      check(fast.ready("EUR",1,2,4000),"SA818 two fresh L3+ captures and one unreadable permit rotation at 3s "+dir);
      check(!fast.ready("GBP",1,2,4000)&&!fast.ready("EUR",1,3,4000)&&!fast.ready("EUR",2,2,4000),
        "SA818 identity and generation isolation "+dir);
      check(!fast.ready("EUR",1,2,4501),"SA818 stale evidence blocked "+dir);
      fast.observe("EUR",1,2,4100,14,dir,false,false);
      check(!fast.ready("EUR",1,2,4100),"SA818 confirmed L1/L2 cancels early rotation "+dir);
      fast.observe("EUR",1,2,5000,20,dir,true,false);
      fast.observe("EUR",1,2,6000,20,dir,true,false);
      fast.observe("EUR",1,2,7000,20,dir,true,false);
      check(!fast.ready("EUR",1,2,8000),"SA818 duplicate screenshot cannot rotate "+dir);
      fast.observe("EUR",1,2,8000,21,dir,true,false);
      check(fast.ready("EUR",1,2,8000),"SA818 second independent image after short gap confirms "+dir);
      fast.observe("EUR",1,2,8100,24,-dir,true,false);
      check(!fast.ready("EUR",1,2,8100),"SA818 colour change invalidates rotation proof "+dir);
      fast.reset();
      check(!fast.ready("EUR",1,2,8100),"SA818 navigation clears evidence "+dir);
      fast.observe("EUR",1,2,9000,25,dir,true,false);
      fast.observe("EUR",1,2,14000,26,dir,true,false);
      check(!fast.ready("EUR",1,2,14000),"SA818 long gap resets timer "+dir);
      fast.observe("EUR",1,2,15000,27,0,false,true);
      fast.observe("EUR",1,2,16000,28,dir,true,false);
      check(fast.ready("EUR",1,2,17000),"SA818 alternating unreadable/valid captures permit rotation "+dir);
      fast.observe("EUR",1,3,17100,29,0,false,true);
      check(!fast.ready("EUR",1,2,17100),"SA818 unreadable new identity invalidates proof "+dir);
    }
    System.out.println("SA818 "+checks+" checks");

  }
}
