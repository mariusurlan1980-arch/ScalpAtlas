package com.scalpatlas.app;
import java.util.*;
public final class StairWick790Test {
  static int checks;
  static void check(boolean value,String what){if(!value)throw new AssertionError(what);checks++;System.out.println("PASS "+what);}
  static int y(boolean buy,int v){return buy?v:220-v;}
  static CandleForceCore.Bar bar(boolean buy,int x,int top,int bottom,int bt,int bb){
    return new CandleForceCore.Bar(x,Math.min(y(buy,top),y(buy,bottom)),Math.max(y(buy,top),y(buy,bottom)),buy?1:-1,Math.min(y(buy,bt),y(buy,bb)),Math.max(y(buy,bt),y(buy,bb)));
  }
  static List<CandleForceCore.Bar> series(boolean buy,int n){
    List<CandleForceCore.Bar> list=new ArrayList<>();
    for(int i=0;i<n;i++){int c=160-i*16;list.add(bar(buy,220+i*20,c-22,c+9,c-6,c+9));}
    return list;
  }
  static void paint(int[] p,int w,CandleForceCore.Bar b){
    int col=b.side>0?0xff14d56a:0xffe83437;
    for(int j=b.top;j<=b.bottom;j++)p[j*w+b.x]=col;
    for(int j=b.bodyTop;j<=b.bodyBottom;j++)for(int x=b.x-3;x<=b.x+3;x++)p[j*w+x]=col;
  }
  static CandleForceCore.LiveBody pixel(boolean buy,int closed,int wick,boolean oppose,boolean flat){
    int w=500,h=220;int[] p=new int[w*h];List<CandleForceCore.Bar> bars=series(buy,closed);
    for(CandleForceCore.Bar b:bars)paint(p,w,b);
    int c=160-closed*16+(flat?25:0),extreme=c-15,open=c+9,close=extreme+wick;
    paint(p,w,bar(oppose?!buy:buy,220+closed*20,extreme,open,close,open));
    return CandleForceCore.findStairWickBody790(p,w,h,y(oppose?!buy:buy,close),450);
  }
  public static void main(String[] args){
    for(boolean buy:new boolean[]{true,false}){
      String side=buy?"BUY":"SELL";
      for(int n=1;n<=4;n++){
        CandleForceCore.LiveBody a=pixel(buy,n,0,false,false),b=pixel(buy,n,5,false,false);
        check(a!=null&&a.dynamic!=null&&!a.dynamic.rejected&&b!=null&&b.dynamic!=null&&b.dynamic.rejected,side+" candle "+(n+1)+" detected from pixels");
        CandleForceCore.WickTracker780 t=new CandleForceCore.WickTracker780();
        check(t.observe("EUR/USD",1,1,1000,a)==null,side+" baseline does not signal");
        CandleForceCore.LiveEntry e=t.observe("EUR/USD",1,1,1500,b);
        check(e!=null&&e.side.equals(side),side+" candle "+(n+1)+" fresh wick signal");
        check(t.observe("EUR/USD",1,1,2000,b)==null,side+" no repeat");
      }
      for(int n:new int[]{0,5}){CandleForceCore.LiveBody b=pixel(buy,n,5,false,false);check(b!=null&&b.dynamic==null,side+" candle "+(n+1)+" rejected");}
      CandleForceCore.LiveBody a=pixel(buy,2,0,false,false),b=pixel(buy,2,5,false,false),flat=pixel(buy,2,5,false,true),opp=pixel(buy,2,5,true,false);
      check(flat==null||flat.dynamic==null,side+" direction rejected");check(opp==null||opp.dynamic==null,side+" opposing candle rejected");
      CandleForceCore.WickTracker780 t=new CandleForceCore.WickTracker780();
      check(t.observe("EUR/USD",1,1,1000,b)==null&&t.observe("EUR/USD",1,1,1500,b)==null,side+" static wick rejected");
      t.reset();check(t.observe("EUR/USD",1,1,1000,a)==null&&t.observe("USD/JPY",2,2,1500,b)==null,side+" rotation resets evidence");
    }
    System.out.println("TOTAL SA790 checks "+checks);
  }
}
