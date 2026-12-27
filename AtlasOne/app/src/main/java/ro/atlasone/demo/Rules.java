package ro.atlasone.demo;

import java.util.*;
import java.util.regex.*;

public final class Rules {
    public static final long ROTATION_MS=60_000L, TRADE_MS=180_000L;
    public static final int PAYOUT_MIN=92;
    public enum Side { NONE, BUY, SELL }
    public static final Pattern DEMO=Pattern.compile("(?i)\\bQT\\s*Demo\\b");
    public static final Pattern REAL=Pattern.compile("(?i)\\bQT\\s*Real\\b");
    public static boolean allowedPackage(String p) {
        return "com.pocketoption.broker".equals(p)||"com.potradeweb".equals(p);
    }
    public static boolean demo(String p, List<String> header, List<String> all) {
        return allowedPackage(p)&&header.stream().anyMatch(s->DEMO.matcher(s).find())&&all.stream().noneMatch(s->REAL.matcher(s).find());
    }
    public static boolean canOrder(boolean demo, boolean m5, boolean expiry180, int payout, boolean busy, boolean recordingReady) {
        return demo&&m5&&expiry180&&payout>=PAYOUT_MIN&&payout<=100&&!busy&&recordingReady;
    }
    public static final class Candle {
        public final int x,top,bottom,bodyTop,bodyBottom;
        public final boolean green;
        public Candle(int x,int top,int bottom,int bodyTop,int bodyBottom,boolean green) {
            this.x=x;this.top=top;this.bottom=bottom;this.bodyTop=bodyTop;this.bodyBottom=bodyBottom;this.green=green;
        }
        public double center(){return (bodyTop+bodyBottom)/2.0;}
        public int body(){return bodyBottom-bodyTop+1;}
        public int upper(){return bodyTop-top;}
        public int lower(){return bottom-bodyBottom;}
    }
    // Pixel y grows down. Three preceding bodies give the short directional
    // context; the rightmost live candle is the only signal candle.
    public static Side signal(List<Candle> candles) {
        if(candles.size()<4)return Side.NONE;
        int n=candles.size();
        Candle a=candles.get(n-4),b=candles.get(n-3),c=candles.get(n-2),d=candles.get(n-1);
        if(d.body()<2||d.bottom-d.top<8)return Side.NONE;
        boolean down=a.center()<b.center()&&b.center()<c.center();
        boolean up=a.center()>b.center()&&b.center()>c.center();
        if(d.green&&up&&d.upper()>=2*d.body()&&d.lower()<=d.body())return Side.BUY;
        if(!d.green&&down&&d.lower()>=2*d.body()&&d.upper()<=d.body())return Side.SELL;
        return Side.NONE;
    }
    public static long remaining(long end,long now){return Math.max(0,end-now);}
    public static boolean rotate(long elapsed,boolean busy){return !busy&&elapsed>=ROTATION_MS;}
}
