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
