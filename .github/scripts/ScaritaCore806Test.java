package com.scalpatlas.app;
import java.util.*;
public final class ScaritaCore806Test{
 static int checks;
 static void check(boolean b,String label){if(!b)throw new AssertionError(label);checks++;System.out.println("PASS "+label);}
 static Atlas25Core.Bar bar(boolean buy,int x,int o,int c,int l,int h){
   return ScaritaCore805Test.bar(buy,x,o,c,l,h);
 }
 static List<Atlas25Core.Bar> series(boolean buy,int touch){
   List<Atlas25Core.Bar> b=new ArrayList<>();
   int[][] a={{40,24,20,45},{24,57,23,85},{57,32,30,59},{32,65,31,95}};
   for(int i=0;i<a.length;i++)b.add(bar(buy,100+20*i,a[i][0],a[i][1],a[i][2],a[i][3]));
   for(int i=3;i<touch;i++){
      int level=40+(i-3)*10;
      int x=180+(i-3)*40;
      b.add(bar(buy,x,level+3,level+7,level-2,level+10));
      b.add(bar(buy,x+20,level+7,level+28,level+6,level+60));
   }
   return b;
 }
 static Atlas25Core.LiveBody frame(boolean buy,int touch,boolean after){
   int level=40+(touch-3)*10,x=180+(touch-3)*40;
   var b=series(buy,touch);
   var live=bar(buy,x,level+3,after?level+6:level+1,level-2,level+8);
   var setup=ScaritaCore805.detect(b,live,240);
   return new Atlas25Core.LiveBody(live.side,x,7,ScaritaCore805Test.y(buy,level+3),ScaritaCore805Test.y(buy,after?level+6:level+1),240,null,0,false,null,null,null,setup);
 }
 public static void main(String[] args){
  for(boolean buy:new boolean[]{true,false}){
   String dir=buy?"BUY":"SELL";var tracker=new ScaritaCore805.Tracker();
   for(int touch=3;touch<=5;touch++){
    var a=frame(buy,touch,false);var b=frame(buy,touch,true);
    if(a.scarita805!=null)System.out.println("anchors "+a.scarita805.anchorX+","+a.scarita805.secondX+" ordinal "+a.scarita805.ordinal);
    check(a.scarita805!=null&&b.scarita805!=null,dir+" touch "+touch+" potential");
    check(a.scarita805.ordinal==touch&&b.scarita805.ordinal==touch,dir+" touch "+touch+" preserves two anchors");
    check(tracker.observe("PAIR",1,1,1000L+touch*10000,a)==null,dir+" touch "+touch+" first frame waits");
    var e=tracker.observe("PAIR",1,1,2000L+touch*10000,b);
    check(e!=null&&e.side.equals(dir),dir+" touch "+touch+" confirmed return eligible");
    check(tracker.observe("PAIR",1,1,3000L+touch*10000,b)==null,dir+" touch "+touch+" no duplicate");
   }
   check(series(buy,3).size()==4,dir+" only four closed candles prove local geometry (no seven minimum)");
   var contrary=new ArrayList<Atlas25Core.Bar>();
   contrary.add(bar(buy,20,150,130,128,152));
   contrary.add(bar(buy,40,130,106,104,132));
   contrary.add(bar(buy,60,106,80,78,108));
   contrary.add(bar(buy,80,80,40,38,82));
   contrary.addAll(series(buy,3));
   var local=ScaritaCore805.detect(contrary,bar(buy,180,43,46,38,48),240);
   check(local!=null&&local.side==(buy?1:-1)&&local.anchorX==100&&local.secondX==140,dir+" local line allowed despite earlier opposite broad move");

   var a=series(buy,3);var last=a.remove(a.size()-1);
   check(ScaritaCore805.detect(a,last,240)==null,dir+" second pivot cannot trigger");
  }
  System.out.println("TOTAL SA806 checks "+checks);
 }
}
