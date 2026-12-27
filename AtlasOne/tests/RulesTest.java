package ro.atlasone.demo;
import java.util.*;
public class RulesTest {
    private static int n=0;
    private static void check(boolean value,String name){n++;if(!value)throw new AssertionError(name);System.out.println("OK "+name);}
    private static Rules.Candle c(int x,int y,boolean g){return new Rules.Candle(x,y-2,y+12,y,y+8,g);}
    private static List<Rules.Candle> seq(boolean up,boolean good){
        return Arrays.asList(c(10,up?70:20,up),c(22,up?55:35,up),c(34,up?40:50,up),
            up?new Rules.Candle(46,good?8:28,36,29,33,true):new Rules.Candle(46,59,good?87:69,62,66,false));
    }
    private static void paint(int[] p,int w,int x,int top,int bottom,int bt,int bb,int color){
        for(int y=top;y<=bottom;y++)p[y*w+x]=color;
        for(int y=bt;y<=bb;y++)for(int j=x-3;j<=x+3;j++)p[y*w+j]=color;
    }
    public static void main(String[] args){
        String pkg="com.pocketoption.broker";List<String> demo=Arrays.asList("QT Demo");
        check(Rules.demo(pkg,demo,demo),"QT Demo explicit");
        check(!Rules.demo(pkg,demo,Arrays.asList("QT Demo","QT Real")),"Real and mixed menu blocked");
        check(!Rules.demo(pkg,Collections.emptyList(),demo),"header not verified");
        check(!Rules.demo("com.android.chrome",demo,demo),"unknown app blocked");
        check(Rules.canOrder(true,true,true,92,false,true),"Demo entry at 92%");
        check(!Rules.canOrder(false,true,true,99,false,true),"real never orders");
        check(!Rules.canOrder(true,false,true,92,false,true),"M5 required");
        check(!Rules.canOrder(true,true,false,92,false,true),"3 minutes required");
        check(!Rules.canOrder(true,true,true,91,false,true),"91 blocked");
        check(!Rules.canOrder(true,true,true,92,true,true),"one active position");
        check(!Rules.canOrder(true,true,true,92,false,false),"recorder required");
        check(Rules.rotate(60000,false)&&!Rules.rotate(59999,false)&&!Rules.rotate(999999,true),"rotate only after 60s and not busy");
        check(Rules.remaining(180000,1000)==179000&&Rules.remaining(1000,2000)==0,"3 min hold");
        check(Rules.signal(seq(true,true))==Rules.Side.BUY,"green upper wick + ascending -> BUY");
        check(Rules.signal(seq(false,true))==Rules.Side.SELL,"red lower wick + descending -> SELL");
        check(Rules.signal(seq(true,false))==Rules.Side.NONE,"short upper wick rejected");
        check(Rules.signal(seq(false,false))==Rules.Side.NONE,"short lower wick rejected");
        check(Rules.signal(Collections.emptyList())==Rules.Side.NONE,"no chart no order");
        int w=140,h=120;int[] p=new int[w*h];int green=0xff12cf68;
        paint(p,w,25,82,100,87,96,green);paint(p,w,45,63,82,67,78,green);
        paint(p,w,65,43,65,48,59,green);paint(p,w,85,11,45,37,41,green);
        check(Rules.signal(CandleReader.read(p,w,h))==Rules.Side.BUY,"synthetic image BUY");
        Arrays.fill(p,0);int red=0xffed3030;
        paint(p,w,25,10,26,13,22,red);paint(p,w,45,29,46,32,41,red);
        paint(p,w,65,48,65,51,60,red);paint(p,w,85,67,108,70,74,red);
        check(Rules.signal(CandleReader.read(p,w,h))==Rules.Side.SELL,"synthetic image SELL");
        check(CandleReader.read(new int[w*h],w,h).isEmpty(),"empty pixels blocked");
        System.out.println("TOTAL "+n+" checks");
    }
}
