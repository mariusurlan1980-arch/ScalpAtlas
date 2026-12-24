package com.scalpatlas.app;
import java.math.BigDecimal;

public final class CandleForceCoreTest {
    private static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    private static BigDecimal p(int t){return new BigDecimal("1.23400").add(BigDecimal.valueOf(t,5));}
    public static void main(String[] args) {
        check(CandleForceCore.parsePrice("0.0076394").equals(new BigDecimal("0.0076394")),"quote");
        check(CandleForceCore.parsePrice("92%")==null,"reject payout");
        check(CandleForceCore.parsePrice("00:03")==null,"reject timer");
        check(CandleForceCore.parseCountdown("04:57")==297,"timer");
        check(CandleForceCore.parseCountdown("18:40")==-1,"reject phone time");
        check(CandleForceCore.isBlue(67,100,137),"blue label");
        check(!CandleForceCore.isBlue(140,145,150),"grey axis");
        check(CandleForceCore.parsePrice("0 . 007 6713").equals(new BigDecimal("0.0076713")),"split readable decimal");
        check(CandleForceCore.parsePrice("O.0076713")==null,"reject letter, never guess zero");
        check(CandleForceCore.parsePrice("0.0076713 0.0076800")==null,"reject two prices");
        check(CandleForceCore.parseCountdown("04 : 58")==298,"split timer");
        int[] badge=new int[100*20];
        java.util.Arrays.fill(badge,0xff222a38);
        // Long, thin quote line is not the filled badge.
        for(int x=0;x<100;x++)badge[9*100+x]=0xff436489;
        for(int y=0;y<20;y++)for(int x=42;x<99;x++)badge[y*100+x]=0xff436489;
        for(int y=5;y<15;y++)for(int x=50;x<92;x+=4)badge[y*100+x]=0xffeeeeee;
        int[] extent=CandleForceCore.findBadgeSpan(badge,100,20);
        check(extent!=null&&extent[0]==42&&extent[1]==99,"filled badge geometry, not horizontal line");
        check(CandleForceCore.contrastInk(0xff436489,true)==0xffffffff,"blue background to white");
        check(CandleForceCore.contrastInk(0xffeeeeee,true)==0xff000000,"white glyph to black");
        CandleForceCore e=new CandleForceCore();
        for(int t=0;t<=240;t++)e.ingest("KES/USD OTC",1,1000000+t*1000L,t*1000L,p(t),92,300-t);
        check(e.wins()==1&&e.losses()==0,"exact virtual 180s expiration");
        String[] csv=e.csvSnapshot().split("\n");
        for(String row:csv)check(row.split(",",-1).length==26,"CSV columns: "+row);
        e.invalidate("ALTĂ PERECHE");
        check(e.unknown()==3,"pending entries marked unknown");
        CandleForceCore discontinuity=new CandleForceCore();
        for(int t=0;t<=60;t++)discontinuity.ingest("X/Y",1,t*1000L,t*1000L,p(t),92,-1);
        discontinuity.ingest("X/Y",1,240000,240000,p(240),92,-1);
        check(discontinuity.wins()==0&&discontinuity.unknown()==1,"gap not settled as win");
        CandleForceCore payout=new CandleForceCore();
        for(int t=0;t<=240;t++)payout.ingest("X/Y",1,t*1000L,t*1000L,p(t),89,-1);
        check(payout.wins()==0&&payout.losses()==0,"payout 89 not evaluated");
        check(!payout.csvSnapshot().contains("ENTRY,"),"no virtual entry if payout not 92");
        System.out.println("PASS CANDLE FORCE offline Java tests");
    }
}
