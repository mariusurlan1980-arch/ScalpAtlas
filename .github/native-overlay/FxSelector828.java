package com.scalpatlas.app;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure parsing and geometry guards for the instrument selector, not orders. */
public final class FxSelector828 {
    private static final Pattern FX=Pattern.compile("^(?:[^\\p{L}\\p{N}]{0,20})?([A-Z]{3})\\s*/\\s*([A-Z]{3})(?:\\s*\\(?\\s*(O\\s*T\\s*C)\\s*\\)?)?\\s*(?:\\+?\\s*\\d{1,3}\\s*%)?\\s*[⌄▾▼]?\\s*$",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
    private static final Pattern OTC=Pattern.compile("^\\s*\\(?\\s*O\\s*T\\s*C\\s*\\)?\\s*$",Pattern.CASE_INSENSITIVE);
    private static final Pattern DANGER=Pattern.compile("\\b(QT\\s*(?:Demo|Real)|BUY|SELL|Cumpărați|Vindeți|Amount|Suma|Sumă|Time|Expirare|Închidere automată|Balance|Sold|Cont|Account|Wallet)\\b",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);
    public static boolean dangerous(String s){return s!=null&&DANGER.matcher(s).find();}
    public static boolean otcOnly(String s){return s!=null&&OTC.matcher(s.trim()).matches();}
    public static String pair(String s){
        if(s==null||dangerous(s))return null;
        Matcher m=FX.matcher(s.trim());
        if(!m.matches())return null;
        return m.group(1).toUpperCase(Locale.ROOT)+"/"+m.group(2).toUpperCase(Locale.ROOT)+(m.group(3)==null?"":" OTC");
    }
    public static final class Box {
        public final int l,t,r,b;
        public Box(int l,int t,int r,int b){this.l=l;this.t=t;this.r=r;this.b=b;}
        public int w(){return r-l;} public int h(){return b-t;}
        public int x(){return (l+r)/2;} public int y(){return(t+b)/2;}
        public boolean valid(){return w()>0&&h()>0;}
        public boolean overlap(Box o){return l<o.r&&r>o.l&&t<o.b&&b>o.t;}
        public boolean has(int x,int y){return x>=l&&x<r&&y>=t&&y<b;}
    }
    public static boolean anchor(Box a,int w,int h){
        return a.valid()&&a.l>=w*.03&&a.r<=w*.58&&a.t>=h*.105&&a.b<=h*.30&&a.h()<=h*.075;
    }
    public static boolean adjacentOtc(Box a,Box o,int w,int h){
        return anchor(a,w,h)&&anchor(o,w,h)&&Math.abs(o.y()-a.y())<=Math.max(a.h(),o.h())/2.0
                &&o.l>=a.l-w*.015&&o.l<=a.r+w*.075;
    }
    public static boolean target(Box t,Box a,Box overlay,int w,int h){
        return anchor(t,w,h)&&t.w()<=w*.52&&t.h()<=h*.075&&t.has(a.x(),a.y())
                &&(overlay==null||!t.overlap(overlay));
    }
    /** SA829: narrower than semantic navigation, limited to a live FX label.
     * Its entire rectangle is outside the account tile and overlay. */
    public static boolean physicalDemo829(Box a,Box overlay,int w,int h){
        return anchor(a,w,h)&&a.w()>=w*.025&&a.h()>=h*.008&&
                a.r<=w*.49&&a.x()>=w*.13&&a.x()<=w*.40&&
                a.y()>=h*.12&&a.y()<=h*.23&&
                overlay!=null&&!a.overlap(overlay);
    }
    public static boolean physicalAccountGap829(Box a,Box account,int w,int h){
        return a.valid()&&account.valid()&&!a.overlap(account)&&
                a.t>=account.b+h*.012&&a.r<=account.l-w*.025;
    }
    public static boolean separated(Box t,Box account,int w,int h){
        if(!t.valid()||!account.valid()||t.overlap(account))return false;
        // The entire candidate must be below OR clearly left of the visible account tile.
        return t.t>=account.b+h*.008||t.r<=account.l-w*.025;
    }
}
