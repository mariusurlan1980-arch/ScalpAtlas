package com.scalpatlas.app;
public class FxSelector828Test {
    static void ok(boolean b){if(!b)throw new AssertionError();}
    static FxSelector828.Box b(int l,int t,int r,int b){return new FxSelector828.Box(l,t,r,b);}
    public static void main(String[] args){
        ok("EUR/USD OTC".equals(FxSelector828.pair("🇪🇺🇺🇸 EUR/USD OTC ▾")));
        ok("EUR/USD".equals(FxSelector828.pair("EUR / USD")));
        ok("EUR/USD OTC".equals(FxSelector828.pair("EUR/USD (O T C) +92%")));
        ok(FxSelector828.pair("QT Real EUR/USD OTC")==null);
        ok(FxSelector828.pair("BUY EUR/USD")==null);
        ok(FxSelector828.pair("EUR/USD OTC balance")==null);
        ok(FxSelector828.otcOnly(" (O T C) "));
        int w=480,h=966;
        FxSelector828.Box pair=b(101,143,168,158), otc=b(170,143,198,158),selector=b(47,132,223,168);
        FxSelector828.Box account=b(263,50,376,101), overlay=b(24,808,456,913);
        ok(FxSelector828.anchor(pair,w,h));
        ok(FxSelector828.adjacentOtc(pair,otc,w,h));
        ok(!FxSelector828.adjacentOtc(pair,b(170,190,198,210),w,h));
        ok(FxSelector828.target(selector,pair,overlay,w,h));
        ok(FxSelector828.separated(selector,account,w,h));
        ok(!FxSelector828.target(b(20,65,420,190),pair,overlay,w,h));
        ok(!FxSelector828.target(account,pair,overlay,w,h));
        ok(!FxSelector828.separated(selector,b(150,145,340,185),w,h));
        ok(!FxSelector828.target(selector,pair,b(45,133,225,171),w,h));
        ok(FxSelector828.separated(selector,b(265,130,375,166),w,h));
        ok(FxSelector828.physicalDemo829(pair,overlay,w,h));
        ok(FxSelector828.physicalDemo829(selector,overlay,w,h));
        ok(FxSelector828.physicalAccountGap829(selector,account,w,h));
        ok(!FxSelector828.physicalDemo829(account,overlay,w,h));
        ok(!FxSelector828.physicalDemo829(b(101,143,300,158),overlay,w,h));
        ok(!FxSelector828.physicalDemo829(pair,b(100,140,170,165),w,h));
        ok(!FxSelector828.physicalAccountGap829(pair,b(150,145,340,185),w,h));
        ok(!FxSelector828.physicalAccountGap829(selector,b(263,130,376,166),w,h));
        ok(!FxSelector828.physicalAccountGap829(selector,b(207,50,376,101),w,h));
        System.out.println("PASS selector labels, safe semantic and Demo physical geometry");
    }
}
