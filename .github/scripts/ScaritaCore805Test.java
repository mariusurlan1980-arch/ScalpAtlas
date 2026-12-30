package com.scalpatlas.app;
import java.util.*;
public final class ScaritaCore805Test {
  static int checks;
  static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;System.out.println("PASS "+name);}
  static int y(boolean buy,int v){return buy?240-v:v;}
  static Atlas25Core.Bar bar(boolean buy,int x,int open,int close,int min,int max){
    int a=y(buy,open),b=y(buy,close),lo=y(buy,min),hi=y(buy,max);
    return new Atlas25Core.Bar(x,Math.min(lo,hi),Math.max(lo,hi),a>b?1:-1,Math.min(a,b),Math.max(a,b));
  }
  static List<Atlas25Core.Bar> series(boolean buy) {
    int[][] b={{48,68,45,71},{68,58,54,70},{58,83,56,86},{83,73,69,85},
      {73,98,71,101},{98,88,84,100},{88,113,86,116},{113,103,99,115},
      {103,128,101,131}};
    List<Atlas25Core.Bar> v=new ArrayList<>();
    for(int i=0;i<b.length;i++)v.add(bar(buy,100+20*i,b[i][0],b[i][1],b[i][2],b[i][3]));
    return v;
  }
  static Atlas25Core.LiveBody picture(boolean buy,int o,int c,int low,int high,boolean missing){
    int w=500,h=240;int[] p=new int[w*h];
    for(var a:series(buy))ImpulseCore804Test.paint(p,w,a);
    ImpulseCore804Test.paint(p,w,bar(buy,missing?310:280,o,c,low,high));
    return Atlas25Core.findScaritaFrame805(p,w,h,y(buy,c),450);
  }
  static boolean has(Atlas25Core.LiveBody b){return b!=null&&b.scarita805!=null;}
  public static void main(String[] args){
    for(boolean buy:new boolean[]{true,false}){
      String side=buy?"BUY":"SELL";
      var a=picture(buy,116,112,106,118,false);
      var b=picture(buy,116,118,106,120,false);
      check(has(a)&&has(b),side+" dynamic stair detected from chart pixels");
      check(a.scarita805.warning&&!a.scarita805.confirmable,side+" temporary penetration = warning only");
      check(b.scarita805.confirmable&&b.scarita805.side==(buy?1:-1),side+" lower/upper wick continuation with sufficient room");
      check(b.scarita805.slope>0&&b.scarita805.room>=3,side+" oriented slope and room");
      check(b.scarita805.scale==1,side+" small interior stair selected");
      var broad=series(buy);
      broad.set(2,bar(buy,140,58,69,56,71));
      broad.set(3,bar(buy,160,69,80,67,82));
      broad.set(4,bar(buy,180,80,90,78,92));
      broad.set(5,bar(buy,200,90,100,88,102));
      broad.set(6,bar(buy,220,100,113,98,115));
      var big=ScaritaCore805.detect(broad,bar(buy,280,116,118,106,120),240);
      check(big!=null&&big.scale==2&&big.confirmable,side+" broad stair selected across six closed candles");
      var noWick=picture(buy,114,118,114,120,false);
      check(!has(noWick)||!noWick.scarita805.confirmable,side+" body without rejection wick does not confirm");
      var t=new ScaritaCore805.Tracker();
      check(t.observe("PAIR",1,1,1000,a)==null&&t.waiting(),side+" on warning watches, no entry");
      var e=t.observe("PAIR",1,1,2000,b);
      check(e!=null&&e.side.equals(side),side+" fresh confirmed return emits entry");
      check(t.observe("PAIR",1,1,3000,a)==null&&t.observe("PAIR",1,1,4000,b)==null,side+" no repeat on same candle");
      t=new ScaritaCore805.Tracker();check(t.observe("PAIR",1,1,1000,a)==null&&
          t.observe("PAIR",1,1,4000,b)==null,side+" stale observation cannot confirm");
      t=new ScaritaCore805.Tracker();check(t.observe("PAIR",1,1,1000,a)==null&&
          t.observe("NEW",2,2,2000,b)==null,side+" pair switch invalidates old observation");
      t=new ScaritaCore805.Tracker();check(t.observe("PAIR",1,1,1000,b)==null&&
          t.observe("PAIR",1,1,2000,b)==null,side+" stationary price is not confirmation");
      t=new ScaritaCore805.Tracker();check(t.observe("PAIR",1,1,1000,a)==null&&t.waiting()&&
          t.observe("PAIR",1,1,2000,null)==null&&!t.waiting(),side+" invalidation immediately clears watch");
      check(!has(picture(buy,116,118,63,120,false)),side+" deep structural break rejected");
      check(!has(picture(buy,116,130,106,132,false)),side+" insufficient room / late entry rejected");
      check(!has(picture(buy,116,118,106,120,true)),side+" gap/missing adjacent chart candle rejected");
      var flat=series(buy);for(int i=0;i<flat.size();i++)flat.set(i,bar(buy,100+20*i,80,85,78,87));
      check(ScaritaCore805.detect(flat,bar(buy,280,80,83,77,85),240)==null,side+" flat chart rejected");
    }
    check(ScaritaCore805.SCAN_MS==10000&&ScaritaCore805.ANALYSIS_MS==1000,"10s rotation, 1s analysis");
    check(ScaritaCore805.keepWatching(10000,10000,9900,true),"valid watch at deadline");
    check(ScaritaCore805.keepWatching(299999,10000,299900,true),"watch before 5-minute total dwell");
    check(!ScaritaCore805.keepWatching(300000,10000,299900,true),"watch capped at 5-minute total dwell");
    check(!ScaritaCore805.keepWatching(10000,10000,6000,true),"stale watch rejected");
    check(!ScaritaCore805.keepWatching(10000,10000,9900,false),"invalidated watch rotates");
    System.out.println("TOTAL SA805 checks "+checks);
  }
}
