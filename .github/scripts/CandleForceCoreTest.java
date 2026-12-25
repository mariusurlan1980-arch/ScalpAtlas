package com.scalpatlas.app;
import java.math.BigDecimal;

public final class CandleForceCoreTest {
    private static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    private static BigDecimal p(int t){return new BigDecimal("1.23400").add(BigDecimal.valueOf(t,5));}
    // Synthetic screen matching the inset geometry seen in 25356, not a reconstruction
    // of the missing raw Android image. Test actual production locator.
    private static void syntheticBadge(int[] pixels,int w,int x1,int x2,int y1,int h) {
        for(int y=y1;y<y1+h;y++)for(int x=x1;x<x2;x++)
            if((x>=x1+2&&x<x2-2)||(y>=y1+2&&y<y1+h-2))pixels[y*w+x]=0xff436489;
        for(int y=y1+5;y<y1+h-4;y++)for(int x=x1+7;x<x2-6;x+=5)pixels[y*w+x]=0xffeeeeee;
    }
    private static void geometryTests() {
        int fw=480,fh=966,xoff=312,yoff=145,w=fw-xoff,h=540;
        int[] roi=new int[w*h];
        java.util.Arrays.fill(roi,0xff222838);
        // Full label ends at 95% of frame width, not 96%; the left blue line is thin.
        for(int x=0;x<w;x++)roi[120*w+x]=0xff436489;
        syntheticBadge(roi,w,70,143,110,23);
        CandleForceCore.BadgeDetection b=CandleForceCore.findQuoteBadge(roi,w,h,xoff,yoff,fw,fh);
        check(b.found()&&b.left==382&&b.right==455&&b.top==255,"inset price badge");
        java.util.Arrays.fill(roi,0xff222838);
        syntheticBadge(roi,w,83,166,110,23);
        b=CandleForceCore.findQuoteBadge(roi,w,h,xoff,yoff,fw,fh);
        check(b.found()&&b.right==478,"edge price badge");
        syntheticBadge(roi,w,70,143,250,23);
        b=CandleForceCore.findQuoteBadge(roi,w,h,xoff,yoff,fw,fh);
        check(!b.found()&&b.candidates==2,"ambiguous blue badges rejected");
        java.util.Arrays.fill(roi,0xff222838);
        for(int x=0;x<w;x++)roi[120*w+x]=0xff436489;
        check(!CandleForceCore.findQuoteBadge(roi,w,h,xoff,yoff,fw,fh).found(),"thin line not price");
        java.util.Arrays.fill(roi,0xff222838);
        for(int y=110;y<133;y++)for(int x=70;x<143;x++)roi[y*w+x]=0xff999999;
        check(!CandleForceCore.findQuoteBadge(roi,w,h,xoff,yoff,fw,fh).found(),"grey price-axis text not price");
        check(new BigDecimal("0.0076789").equals(CandleForceCore.agreePrice("0.0076789","0 . 0076789")),"matching renderings");
        check(CandleForceCore.agreePrice("0.0076789","0.0076788")==null,"contradictory renderings fail closed");
        check(new BigDecimal("0.0076789").equals(CandleForceCore.agreePrice("","0.0076789")),"one readable rendering for observation");
    }
    private static CandleForceCore.LiveBody body(int side,int pixels) {
        return new CandleForceCore.LiveBody(side,350,10,250,250-side*pixels,400);
    }
    private static void sample(CandleForceCore core,int side,int t,int body,int payout) {
        core.ingestLive("X/Y",7,t*1000L,t*1000L,p(side*t),payout,(250-t+600)%300,
            99,0,body(side,body));
    }
    private static void liveWatchTests(){
        for(int side:new int[]{1,-1}){
            CandleForceCore q=new CandleForceCore(true);
            sample(q,side,0,5,92);
            sample(q,side,1,6,92);
            check(q.liveWatchDeadline("X/Y",7,1000,10000)==0,"insufficient growth cannot extend");
            sample(q,side,2,8,92);
            check(q.liveWatchDeadline("X/Y",7,2000,10000)==60000,"potential extends to 60s total");
            check(!q.csvSnapshot().contains("ENTRY,"),"watch is not entry");
            check(q.csvSnapshot().contains("LIVE_POTENTIAL=true"),"potential recorded in CSV");
            check(q.liveWatchDeadline("OTHER",7,2000,10000)==0,"wrong pair");
            check(q.liveWatchDeadline("X/Y",8,2000,10000)==0,"wrong epoch");
            check(q.liveWatchDeadline("X/Y",7,5000,10000)==0,"stale potential");
            sample(q,side,3,8,92);
            check(q.liveWatchDeadline("X/Y",7,3000,10000)==0,"stalled body");
            sample(q,side,4,10,91);
            check(q.liveWatchDeadline("X/Y",7,4000,10000)==0,"payout too low");
            q.invalidate("pair changed");
            check(q.liveWatchDeadline("X/Y",7,4000,10000)==0,"identity reset");
        }
        CandleForceCore stale=new CandleForceCore(true);
        for(int t=0;t<5;t++)sample(stale,1,t,new int[]{5,6,7,9,16}[t],92);
        check(stale.takeLiveEntry("X/Y",7,5000)==null,"wrong frame cannot dispatch");
        check(stale.takeLiveEntry("X/Y",7,4000)==null,"stale notification discarded");
        CandleForceCore flat=new CandleForceCore(true);
        for(int t=0;t<10;t++)sample(flat,1,t,10,92);
        check(flat.liveWatchDeadline("X/Y",7,9000,10000)==0,"flat leaves normal 10s scan");
        System.out.println("PASS SA723 watch: 10s normal, 60s total on fresh potential, no entry from watch");
    }
    private static void sustainedTests(){
        for(int side:new int[]{1,-1}){
            CandleForceCore q=new CandleForceCore(true);
            int[] sizes={5,7,9,11,13};
            for(int t=0;t<sizes.length;t++){
                sample(q,side,t,sizes[t],92);
                if(t<4)check(q.takeLiveEntry("X/Y",7,t*1000L)==null,"four frames required");
            }
            check(q.csvSnapshot().contains("LIVE_GATE=PRESSURE"),"smooth body pressure recognised");
            check(q.csvSnapshot().lines().filter(line->line.startsWith("ENTRY,")).count()==1,"only 180s virtual horizon");
            CandleForceCore.LiveEntry entry=q.takeLiveEntry("X/Y",7,4000);
            check(entry!=null,"early entry");
            q.rejectLiveEntry(entry);
            check(q.pressureUntil("X/Y",7,4000)==0,"blocked gesture cannot hold rotation");
            check(q.csvSnapshot().contains("NO_GESTURE"),"rejection documented");
            for(int t=5;t<=8;t++)sample(q,side,t,13+2*(t-4),92);
            check(q.takeLiveEntry("X/Y",7,8000)!=null,"only fresh pressure after rejection");
        }
        CandleForceCore slow=new CandleForceCore(true);
        for(int t=0;t<5;t++)sample(slow,1,t,5+t,92);
        check(!slow.csvSnapshot().contains("ENTRY,"),"slow body rejected");
        CandleForceCore missing=new CandleForceCore(true);
        for(int t=0;t<6;t++)sample(missing,1,t,5+2*t,t==3?91:92);
        check(!missing.csvSnapshot().contains("ENTRY,"),"no entry across payout failure");
        // Body expansion can qualify independently of numerical quote direction.
        CandleForceCore bodyOnly=new CandleForceCore(true);
        for(int t=0;t<4;t++)bodyOnly.ingestLive("X/Y",7,t*1000L,t*1000L,p(-t),92,-1,-1,-1,body(1,60+t*2));
        check(bodyOnly.takeLiveEntry("X/Y",7,3000)!=null,"pressure only, no absolute body cap or quote-direction filter");
        System.out.println("PASS SA728 simple pressure, single horizon, reject/retry on fresh frames");
    }
    private static void pressureTests(){
        for(int side:new int[]{1,-1}){
            CandleForceCore q=new CandleForceCore(true);
            sample(q,side,0,5,92);
            sample(q,side,1,6,92);
            sample(q,side,2,7,92);
            sample(q,side,3,9,92);
            check(!q.csvSnapshot().contains("ENTRY,"),"no premature sample");
            sample(q,side,4,16,92);
            check(q.csvSnapshot().contains("VIRTUAL_LIVE_SIGNAL"),"accelerating body entry");
            check(q.csvSnapshot().contains(side>0?",BUY,,":",SELL,,"),"mirrored direction");
            CandleForceCore.LiveEntry e=q.takeLiveEntry("X/Y",7,4000);
            check(e!=null&&e.side.equals(side>0?"BUY":"SELL")&&e.epoch==7&&e.tick==4000,"typed current signal");
            check(q.takeLiveEntry("X/Y",7,4000)==null,"no replay of signal");

            check(q.pressureUntil("X/Y",7,4000)==186500,"hold for 180s plus observation margin");
            check(!q.csvSnapshot().contains("WAIT_BASELINE_60S"),"no old baseline in pressure mode");
            for(int i=5;i<=187;i++)q.ingest("X/Y",7,i*1000L,i*1000L,p(side*i),92,(250-i+600)%300);
            String csv=q.csvSnapshot();
            for(int h=180;h<=180;h+=60){
                final String tag="HORIZON_S="+h;
                check(csv.lines().filter(line->line.startsWith("ENTRY,")&&line.contains(tag+"\"")).count()==1,"one virtual entry "+h);
                check(csv.lines().filter(line->line.startsWith("RESULT,")&&line.contains(tag+";")&&line.contains(",WIN,")).count()==1,"settlement "+h);
            }
            check(q.pressureUntil("X/Y",7,187000)==0,"release rotation");
        }
        // Flat, weak, interrupted and payout mismatch cannot trigger.
        for(int[] sizes:new int[][]{{5,6,7,8,9},{10,10,10,10,10},{5,6,12,4,16}}){
            CandleForceCore c=new CandleForceCore(true);
            for(int t=0;t<sizes.length;t++)sample(c,1,t,sizes[t],92);
            check(!c.csvSnapshot().contains("ENTRY,"),"reject weak/flat/reversing impulse");
        }
        CandleForceCore blocked=new CandleForceCore(true);
        for(int t=0;t<5;t++)sample(blocked,1,t,new int[]{5,6,7,9,16}[t],t==3?91:92);
        check(!blocked.csvSnapshot().contains("ENTRY,"),"payout interrupted");
        CandleForceCore red=new CandleForceCore(true);
        for(int t=0;t<5;t++)sample(red,-1,t,new int[]{5,6,7,9,16}[t],92);
        red.invalidate("PAIR_CHANGED");
        check(red.csvSnapshot().lines().filter(line->line.startsWith("RESULT,")&&line.contains("UNKNOWN")).count()==1,"invalidate the sole horizon");
        int w=480,h=400;
        int[] pixels=new int[w*h];
        // Prior body is ignored. Forming green is at quote level.
        for(int x=290;x<300;x++)for(int y=180;y<230;y++)pixels[y*w+x]=0xffee2222;
        for(int x=340;x<350;x++)for(int y=200;y<216;y++)pixels[y*w+x]=0xff22bb44;
        CandleForceCore.LiveBody b=CandleForceCore.findLiveBody(pixels,w,h,200,420);
        check(b!=null&&b.side==1&&b.open==215&&b.close==200,"read only rightmost body");
        check(CandleForceCore.findLiveBody(pixels,w,h,180,420)==null,"badge disagreement");
        for(int y=200;y<215;y++)pixels[y*w+365]=0xffee2222;
        check(CandleForceCore.findLiveBody(pixels,w,h,200,420)==null,"rightmost thin wick rejects older body");
        System.out.println("PASS SA723 live-body geometry, early mirrored signals, single 180s settlement, no weak or interrupted signal");
    }
    private static void optionalTimerTests(){
        for(int side:new int[]{1,-1}){
            CandleForceCore q=new CandleForceCore(true);
            int[] sizes={5,6,7,9,16};
            for(int t=0;t<sizes.length;t++){
                q.ingestLive("X/Y",7,t*1000L,t*1000L,p(side*t),92,-1,-1,-1,body(side,sizes[t]));
                if(t<4)check(q.takeLiveEntry("X/Y",7,t*1000L)==null,"no premature entry");
            }
            check(q.takeLiveEntry("X/Y",7,4000)!=null,"verified M5 optical signal without countdown");
            check(q.sampleReady("X/Y",7,4000),"scan ready with no countdown");
            check(q.csvSnapshot().contains("M5_TIMER_OPTIONAL"),"record missing timer explicitly");
        }
        CandleForceCore gap=new CandleForceCore(true);
        int[] sizes={5,6,7,9,16,24};
        for(int t=0;t<sizes.length;t++){
            gap.ingestLive("X/Y",7,t*1000L,t*1000L,p(t),92,-1,-1,-1,t==2?null:body(1,sizes[t]));
            if(t==2)check(gap.takeLiveEntry("X/Y",7,2000)==null,"no entry on missing body");
        }
        check(gap.csvSnapshot().contains("VIRTUAL_LIVE_SIGNAL"),"short missing body recovers");
        CandleForceCore boundary=new CandleForceCore(true);
        for(int t=0;t<5;t++)
            boundary.ingestLive("X/Y",7,t*1000L,t*1000L,p(t),92,t==3?2:-1,-1,-1,body(1,sizes[t]));
        check(!boundary.csvSnapshot().contains("ENTRY,"),"known boundary blocks");
        CandleForceCore changed=new CandleForceCore(true);
        for(int t=0;t<5;t++)
            changed.ingestLive("X/Y",7,t*1000L,t*1000L,p(t),92,-1,-1,-1,
                t==3?new CandleForceCore.LiveBody(1,370,10,250,240,400):body(1,sizes[t]));
        check(!changed.csvSnapshot().contains("ENTRY,"),"changed optical anchor resets");
        System.out.println("PASS SA727 optional countdown, missing body recovery, rollover and identity guards");
    }
    public static void main(String[] args) {
        optionalTimerTests();
        pressureTests();
        sustainedTests();
        liveWatchTests();
        geometryTests();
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
        CandleForceCore diag=new CandleForceCore();
        diag.diagnostic("X/Y",0,0,"QUOTE_BADGE_UNREADABLE");
        diag.diagnostic("X/Y",1000,1000,"QUOTE_BADGE_UNREADABLE");
        check(diag.rowCount()==1&&diag.quoteCount()==0,"rate-limited diagnostic never adds quote");
        diag.ingest("X/Y",1,1000,1000,p(1),92,-1);
        check(diag.csvSnapshot().contains("WAIT_BASELINE_60S;M5_TIMER_UNREADABLE"),"missing timer reason");
        diag.ingest("X/Y",1,2000,2000,p(2),92,2);
        diag.ingest("X/Y",1,3000,3000,p(3),92,1);
        diag.ingest("X/Y",1,4000,4000,p(4),92,300);
        check(diag.csvSnapshot().contains("M5_BODY_OBSERVED"),"body after verified observed boundary");
        diag.ingest("X/Y",1,5000,5000,p(5),92,-1);
        diag.ingest("X/Y",1,6000,6000,p(6),92,298);
        String[] observed=diag.csvSnapshot().split("\n");
        check(!observed[observed.length-1].split(",",-1)[20].isEmpty(),"body restored after one missing timer");
        diag.ingest("X/Y",1,9500,9500,p(9),92,295);
        check(diag.csvSnapshot().contains("DATA_GAP_MS=3500;QUOTE_WINDOW_RESET;M5_BODY_OBSERVED"),"same-candle timer restores verified open after short quote gap");
        String[] afterGap=diag.csvSnapshot().split("\n");
        check(afterGap[afterGap.length-1].split(",",-1)[7].isEmpty(),"5s strict window still reset");
        check(afterGap[afterGap.length-1].contains("BASELINE_REMAINING_MS=51500"),"evaluation schedule not endlessly reset");
        diag.ingest("X/Y",1,17000,17000,p(17),92,287);
        String[] longGap=diag.csvSnapshot().split("\n");
        check(longGap[longGap.length-1].split(",",-1)[20].isEmpty(),"long gap clears body");
        CandleForceCore stuck=new CandleForceCore();
        for(int t=0;t<=6;t++)stuck.ingest("X/Y",1,t*1000L,t*1000L,p(t),92,t==0?181:180);
        String[] frozen=stuck.csvSnapshot().split("\n");
        check(frozen[frozen.length-1].split(",",-1)[6].isEmpty(),"static expiry field is not accepted as M5");
        CandleForceCore unknownOpen=new CandleForceCore();
        for(int t=0;t<=4;t++)unknownOpen.ingest("X/Y",1,t*1000L,t*1000L,p(t),92,180-t);
        check(!unknownOpen.csvSnapshot().contains("M5_BODY_OBSERVED"),"no body without observed boundary");
        // Replay the ten gap lengths found in the user's CSV without importing quotes.
        CandleForceCore gaps=new CandleForceCore();
        long tick=0;
        for(int gap:new int[]{2663,3056,3158,3375,3841,3897,4023,4391,6926,9691}){
            for(int t=0;t<45;t++){gaps.ingest("X/Y",1,tick,tick,p(t),92,-1);tick+=1000;}
            tick+=gap-1000;
        }
        gaps.ingest("X/Y",1,tick,tick,p(1),92,-1);
        check(!gaps.csvSnapshot().contains("ENTRY,"),"gaps cannot manufacture a virtual entry");
        check(gaps.csvSnapshot().contains("NO_CONTINUOUS_60S"),"periodic rejection instead of endless baseline reset");
        CandleForceCore crossGap=new CandleForceCore();
        crossGap.ingest("X/Y",1,0,0,p(0),92,3);
        crossGap.ingest("X/Y",1,1000,1000,p(1),92,2);
        crossGap.ingest("X/Y",1,5000,5000,p(5),92,298);
        check(!crossGap.csvSnapshot().contains("M5_BODY_OBSERVED"),"missed boundary cannot manufacture open");
        CandleForceCore exactGap=new CandleForceCore();
        long t719=0;
        for(int gap:new int[]{3313,5658,2604,4470,3874,3917,2567,3140,2550,2629,2554,3216}){
            for(int t=0;t<45;t++){exactGap.ingest("AED/CNY OTC",1,t719,t719,p(t),92,-1);t719+=1000;}
            t719+=gap-1000;
        }
        exactGap.ingest("AED/CNY OTC",1,t719,t719,p(0),92,-1);
        check(!exactGap.csvSnapshot().contains("ENTRY,"),"SA718 observed gaps cannot create entries");
        check(exactGap.csvSnapshot().contains("NO_CONTINUOUS_60S"),"SA718 gaps reported as explicit rejections");
        check(!diag.csvSnapshot().contains("ENTRY,"),"short sequence not eligible");
        check(payout.csvSnapshot().contains("PAYOUT_NOT_92"),"baseline payout rejection reason");
        check(e.csvSnapshot().contains("HYPOTHETICAL_ENTRY"),"baseline eligibility recorded");
        for(String row:diag.csvSnapshot().split("\n"))check(row.split(",",-1).length==26,"diagnostic CSV columns");
        CandleForceCore sample=new CandleForceCore();
        for(int t=0;t<=10;t++)sample.ingest("X/Y",7,t*1000L,t*1000L,p(t),92,250-t);
        check(sample.sampleReady("X/Y",7,10000),"eligible research sample");
        check(!sample.sampleReady("A/B",7,10000),"other pair rejected");
        check(!sample.sampleReady("X/Y",8,10000),"other epoch rejected");
        check(!sample.sampleReady("X/Y",7,13000),"stale quote rejected");
        check(!sample.sampleAlive("X/Y",7,17000),"sample expires after gap");
        for(int t=11;t<=75;t++)sample.ingest("X/Y",7,t*1000L,t*1000L,p(t),92,250-t);
        check(sample.csvSnapshot().contains("HYPOTHETICAL_ENTRY"),"continuous sample reaches 60s reference");
        sample.opticalCandle("X/Y",75000,75000,0,false,.5,.3,.7,.4);
        String[] sr=sample.csvSnapshot().split("\n");
        String[] optical=sr[sr.length-1].split(",",-1);
        check(optical.length==26&&optical[0].equals("CANDLE_OPTICAL")&&optical[5].isEmpty()&&optical[20].isEmpty(),"optical geometry, no fake price/body bps");
        check(optical[23].contains("BODY_RATIO=0.250000")&&optical[23].contains("COLOR=GREEN"),"optical metrics");
        int count=sample.rowCount();
        sample.opticalCandle("X/Y",75000,75000,0,false,.5,.6,.7,.4);
        check(sample.rowCount()==count,"invalid OHLC rejected");
        int[] strip=new int[480*30];
        for(int y=10;y<17;y++)for(int x=80;x<400;x++)strip[y*480+x]=x<95?0xff33bb44:0xffdd3322;
        check(CandleForceCore.sentimentStripTop(strip,480,30)==10,"wide sentiment strip");
        java.util.Arrays.fill(strip,0);
        for(int y=10;y<17;y++)for(int x=80;x<100;x++)strip[y*480+x]=0xffdd3322;
        check(CandleForceCore.sentimentStripTop(strip,480,30)==-1,"narrow candle not sentiment bar");
        System.out.println("PASS CANDLE FORCE offline Java tests");
    }
}
