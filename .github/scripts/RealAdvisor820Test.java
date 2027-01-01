package com.scalpatlas.app;
public final class RealAdvisor820Test {
  static int checks;
  static void check(boolean b,String label){if(!b)throw new AssertionError(label);checks++;System.out.println("PASS "+label);}
  public static void main(String[] args){
    for(boolean sell:new boolean[]{false,true}){
      String side=sell?"SELL":"BUY";
      var a=EarlyPullback814Test.sample(sell,207);var b=EarlyPullback814Test.sample(sell,215);
      var r=new RealAdvisor820();
      check(r.observe("EUR",1,1,1000,10,1020,a,true).isEmpty(),side+" first frame silent");
      check(r.observe("EUR",1,1,2000,11,2020,b,true).isEmpty()&&r.preparing(),side+" yellow only before final frame");
      check(r.observe("EUR",1,1,2450,11,2500,b,true).isEmpty(),side+" duplicate camera source silent");
      check(!r.rotate("EUR",1,1,2450,0),side+" rotation suspended while pending");
      check(side.equals(r.observe("EUR",1,1,2500,12,2550,b,true)),side+" third fresh frame emits advisory");
      check(side.equals(r.signal(3000))&&r.alerted(),side+" displayed briefly");
      check(r.signal(5051).isEmpty()&&r.alerted(),side+" stale alert not displayed, still paused");
      check(!r.rotate("EUR",1,1,350000,0),side+" never time-resume after signal");
      check(r.observe("EUR",1,1,350000,13,350030,b,true).isEmpty(),side+" no repeat before manual resume");
      r.reset();r.observe("EUR",1,1,1000,10,1020,a,true);r.observe("EUR",1,1,2000,11,2020,b,true);
      check(r.observe("EUR",1,1,2450,12,2500,b,false).isEmpty()&&!r.alerted(),side+" invalid identity revokes candidate");
      r.reset();r.observe("EUR",1,1,1000,10,1020,a,true);r.observe("EUR",1,1,2000,11,2020,b,true);
      check(r.observe("GBP",2,2,2450,12,2500,b,true).isEmpty(),side+" changed pair cannot reuse signal");
      r.reset();r.observe("EUR",1,1,1000,10,1020,a,true);r.observe("EUR",1,1,2000,11,2020,b,true);
      check(r.observe("EUR",1,1,2450,12,2500,EarlyPullback814Test.sample(sell,226),true).isEmpty(),side+" changed colour cancels signal");
      var late=EarlyPullback814Test.series(sell);
      var third=EarlyPullback814Test.bar(280,224,254,1,248,230);
      late.set(3,sell?EarlyPullback814Test.mirror(third):third);
      var l=EarlyPullback814Test.frame(late,EarlyPullback814Test.live(sell,215));
      r.reset();r.observe("EUR",1,1,1000,10,1020,l,true);r.observe("EUR",1,1,2000,11,2020,l,true);
      check(!r.rotate("EUR",1,1,3000,0),side+" L3+ not before timing guard");
      r.observe("EUR",1,1,4000,12,4020,l,true);
      check(!r.rotate("EUR",1,1,4020,0),side+" L3+ waits for 5-second dwell");
      check(r.rotate("EUR",1,1,5000,0),side+" L3+ rotates at 5 seconds");
    }
    var idle=new RealAdvisor820();
    idle.observe("EUR",1,1,1000,1,1050,null,true);
    check(!idle.rotate("EUR",1,1,4999,0),"ordinary idle scan not before 5 sec");
    check(idle.rotate("EUR",1,1,5000,0),"ordinary idle scan at 5 sec");
    var candidate=new RealAdvisor820();
    candidate.observe("EUR",1,1,1000,1,1050,EarlyPullback814Test.sample(false,207),true);
    candidate.observe("EUR",1,1,2000,2,2050,EarlyPullback814Test.sample(false,215),true);
    check(candidate.freshPreparing(2200)&&!candidate.rotate("EUR",1,1,2200,0),"fresh preparation suspends rotation");
    check(!candidate.freshPreparing(5000),"stale preparation expires instead of holding a pair");
    System.out.println("SA820 REAL ADVISOR "+checks+" checks");
  }
}
