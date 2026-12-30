package com.scalpatlas.app;
public final class AtlasIdentity801Test {
    static int checks=0;
    static void check(boolean yes,String what){if(!yes)throw new AssertionError(what);System.out.println("PASS "+what);checks++;}
    public static void main(String[] args) {
        var g=new AtlasIdentity801();String p="AED/CNY OTC";long n=10;
        check(g.observePair(p,p,n,1000,true,92),"first native pair");
        check(!g.pairReady(p,n,1000),"one pair reading cannot arm");
        check(!g.observePair(p,p,n,1100,true,92),"duplicate pair read ignored");
        check(g.observePair(p,p,n,1600,true,92)&&g.pairReady(p,n,1600),"two independent native pair reads");
        check(g.observeTf(p,n,1800,"M5"),"first M5 frame");
        check(!g.ready(p,n,1800),"one frame cannot arm");
        check(!g.observeTf(p,n,1800,"M5"),"same OCR frame cannot count twice");
        check(g.observeTf(p,n,2600,"M5")&&g.ready(p,n,2600),"verified before 12-second identity deadline");
        check(!g.ready(p,n,6000),"stale native pair blocks entry");
        check(g.observePair(p,p,n,4200,true,92)&&g.ready(p,n,4200),"fresh native read retains proof");
        check(!g.observePair(p,p,n,4700,false,92)&&!g.ready(p,n,4700),"Real or unconfirmed Demo invalidates");
        check(g.observePair(p,p,n,4900,true,92)&&!g.ready(p,n,5000),"account return requires new proof");
        check(!g.observePair(p,p,n,5500,true,91)&&!g.ready(p,n,5500),"sub-92 payout invalidates");
        check(!g.observePair(p,"AUD/JPY",n,6000,true,92)&&!g.ready(p,n,6000),"mismatched pair invalidates");
        g.invalidate();
        g.observePair(p,p,n,1000,true,92);g.observePair(p,p,n,1600,true,92);
        g.observeTf(p,n,1800,"M5");g.observeTf(p,n,2600,"M5");
        check(g.ready(p,n,2600),"baseline");
        check(g.observeTf(p,n,3100,"M10")&&!g.ready(p,n,3100),"conflicting M10 immediately blocks");
        check(!g.observeTf(p,n,2600,"M5"),"out-of-order OCR ignored");
        g.observeTf(p,n,3800,"M5");g.observeTf(p,n,4400,"M5");
        check(g.observePair(p,p,n,4600,true,92)&&g.ready(p,n,4600),"fresh recovery");
        check(!g.observeTf(p,n,4400,"M15")&&!g.ready(p,n,4600),"conflicting same-frame reading blocks");
        g.observePair("AUD/JPY","AUD/JPY",n+1,5000,true,92);
        check(!g.observeTf(p,n,5600,"M5"),"old pair/generation callback rejected");
        check(!g.ready("AUD/JPY",n+1,5600),"new pair cannot inherit M5");
        check("M5".equals(AtlasIdentity801.parseTimeframe("M5\n01:21")),"literal M5");
        check("M5".equals(AtlasIdentity801.parseTimeframe("M 5 01:19")),"split M5");
        check(AtlasIdentity801.parseTimeframe("MS\n01:21")==null,"MS not guessed");
        check(AtlasIdentity801.parseTimeframe("1.83111 01:21")==null,"price and timer not TF");
        check(AtlasIdentity801.parseTimeframe("M5 M15")==null,"ambiguous timeframe rejected");
        check("M10".equals(AtlasIdentity801.parseTimeframe("M10")),"M10 explicitly recognized, not M5");
        int[] c=AtlasIdentity801.crop(480,966,454,297);
        check(c!=null&&c[0]<=352&&c[2]>=372&&c[1]<=282&&c[3]>=297,"video ROI contains M5 caption");
        check(AtlasIdentity801.crop(480,966,454,900)==null,"never reads order control");
        System.out.println("TOTAL SA801 identity checks "+checks);
    }
}
