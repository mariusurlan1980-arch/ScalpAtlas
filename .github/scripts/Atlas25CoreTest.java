package com.scalpatlas.app;
import java.util.*;
public final class Atlas25CoreTest {
  static int checks;
  static void check(boolean value,String what){if(!value)throw new AssertionError(what);checks++;System.out.println("PASS "+what);}
  static int y(boolean buy,int v){return buy?v:220-v;}
  static Atlas25Core.Bar bar(boolean buy,int x,int top,int bottom,int bt,int bb){
    return new Atlas25Core.Bar(x,Math.min(y(buy,top),y(buy,bottom)),Math.max(y(buy,top),y(buy,bottom)),buy?1:-1,Math.min(y(buy,bt),y(buy,bb)),Math.max(y(buy,bt),y(buy,bb)));
  }
  static List<Atlas25Core.Bar> series(boolean buy,int n){
    List<Atlas25Core.Bar> list=new ArrayList<>();
    for(int i=0;i<n;i++){int c=160-i*16;list.add(bar(buy,220+i*20,c-22,c+9,c-6,c+9));}
    return list;
  }
  static void paint(int[] p,int w,Atlas25Core.Bar b){
    int col=b.side>0?0xff14d56a:0xffe83437;
    for(int j=b.top;j<=b.bottom;j++)p[j*w+b.x]=col;
    for(int j=b.bodyTop;j<=b.bodyBottom;j++)for(int x=b.x-3;x<=b.x+3;x++)p[j*w+x]=col;
  }
  static Atlas25Core.LiveBody pixel(boolean buy,int closed,int wick,boolean oppose,boolean flat){
    int w=500,h=220;int[] p=new int[w*h];List<Atlas25Core.Bar> bars=series(buy,closed);
    for(Atlas25Core.Bar b:bars)paint(p,w,b);
    int c=160-closed*16+(flat?25:0),extreme=c-15,open=c+9,close=extreme+wick;
    paint(p,w,bar(oppose?!buy:buy,220+closed*20,extreme,open,close,open));
    return Atlas25Core.findStairWickBody790(p,w,h,y(oppose?!buy:buy,close),450);
  }
  public static void main(String[] args){
    for(boolean buy:new boolean[]{true,false}){
      String side=buy?"BUY":"SELL";
      for(int n=1;n<=4;n++){
        Atlas25Core.LiveBody a=pixel(buy,n,0,false,false),b=pixel(buy,n,5,false,false);
        check(a!=null&&a.dynamic!=null&&!a.dynamic.rejected&&b!=null&&b.dynamic!=null&&b.dynamic.rejected,side+" candle "+(n+1)+" detected from pixels");
        Atlas25Core.WickTracker780 t=new Atlas25Core.WickTracker780();
        check(t.observe("EUR/USD",1,1,1000,a)==null,side+" baseline does not signal");
        Atlas25Core.LiveEntry e=t.observe("EUR/USD",1,1,1500,b);
        check(e!=null&&e.side.equals(side),side+" candle "+(n+1)+" fresh wick signal");
        check(t.observe("EUR/USD",1,1,2000,b)==null,side+" no repeat");
      }
      for(int n:new int[]{0,5}){Atlas25Core.LiveBody b=pixel(buy,n,5,false,false);check(b!=null&&b.dynamic==null,side+" candle "+(n+1)+" rejected");}
      Atlas25Core.LiveBody a=pixel(buy,2,0,false,false),b=pixel(buy,2,5,false,false),flat=pixel(buy,2,5,false,true),opp=pixel(buy,2,5,true,false);
      check(flat==null||flat.dynamic==null,side+" direction rejected");check(opp==null||opp.dynamic==null,side+" opposing candle rejected");
      Atlas25Core.WickTracker780 t=new Atlas25Core.WickTracker780();
      check(t.observe("EUR/USD",1,1,1000,b)==null&&t.observe("EUR/USD",1,1,1500,b)==null,side+" static wick rejected");
      t.reset();check(t.observe("EUR/USD",1,1,1000,a)==null&&t.observe("USD/JPY",2,2,1500,b)==null,side+" rotation resets evidence");
    }
    check(Atlas25Core.keepWatching(12000,12000,11900,true),"watch fresh setup");
    check(!Atlas25Core.keepWatching(16000,12000,11900,true),"watch stale setup rejected");
    check(!Atlas25Core.keepWatching(12000,12000,11900,false),"watch changed pair rejected");
    check(!Atlas25Core.keepWatching(72000,12000,71900,true),"watch bounded to 60s");
    System.out.println("TOTAL ATLAS 2–5 checks "+checks);
  }
}
