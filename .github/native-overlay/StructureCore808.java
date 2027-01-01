package com.scalpatlas.app;

import java.util.Arrays;
import java.util.List;

/** SA812 ATLAS IRC EARLY: direction from price structure, not a candle-color sequence.
 * All quantities are optical chart pixels, normalized to the candidate direction.
 * No broker, stake, Android or order permissions. */
public final class StructureCore808 {
    public static final long SCAN_MS=60_000L, ANALYSIS_MS=1_000L,
        FRESH_MS=2_500L, WATCH_MS=300_000L;
    // Experimental Demo parameters: more admissible pullbacks, earlier recovery.
    static final double MIN_PULL=.18, MAX_PULL=.67, RECOVER=.30, MAX_RECOVER=.60;
    public static final class Setup {
        public final int side, anchorX, liveX;
        public final double peak, floor, level, price, typical;
        public final boolean confirmable;
        Setup(int side,int anchorX,int liveX,double peak,double floor,double level,
              double price,double typical,boolean confirmable) {
            this.side=side;this.anchorX=anchorX;this.liveX=liveX;
            this.peak=peak;this.floor=floor;this.level=level;this.price=price;
            this.typical=typical;this.confirmable=confirmable;
        }
    }
    private static double q(int side,double y){return -side*y;}
    private static double hi(int d,Atlas25Core.Bar b){return q(d,d>0?b.top:b.bottom);}
    private static double lo(int d,Atlas25Core.Bar b){return q(d,d>0?b.bottom:b.top);}
    // Colour decodes the close's screen coordinate only; no color filter.
    private static double close(int d,Atlas25Core.Bar b){return q(d,b.side>0?b.bodyTop:b.bodyBottom);}
    private static double mid(int d,Atlas25Core.Bar b){return (hi(d,b)+lo(d,b))*.5;}
    private static boolean adjacent(Atlas25Core.Bar a,Atlas25Core.Bar b,int gap){
        int dx=b.x-a.x;return dx>=gap*.65&&dx<=gap*1.50;
    }
    private static boolean readable(Atlas25Core.Bar b,int h){
        return b!=null&&b.side!=0&&b.top>0&&b.bottom<h-1&&b.top<=b.bodyTop&&
            b.bodyTop<=b.bodyBottom&&b.bodyBottom<=b.bottom&&b.bottom-b.top<=h*.55;
    }

    /** Read-only diagnostic: reports the furthest structural stage reached by
     * any candidate, without changing entry thresholds or authorizing gestures. */
    public static final class Inspection {
        public final Setup setup;
        public final String reason;
        Inspection(Setup setup,String reason){this.setup=setup;this.reason=reason;}
    }
    private static final class Reject {
        int stage=-1;
        String reason="TREND NECONFIRMAT";
        Setup note(int stage,String reason){
            if(stage>this.stage){this.stage=stage;this.reason=reason;}
            return null;
        }
    }
    static Setup detect(List<Atlas25Core.Bar> bars,Atlas25Core.Bar live,int height){
        return inspect(bars,live,height).setup;
    }
    static Inspection inspect(List<Atlas25Core.Bar> bars,Atlas25Core.Bar live,int height){
        if(bars==null||bars.size()<5||height<100||!readable(live,height))
            return new Inspection(null,"CADRE/LUMÂNĂRI INSUFICIENTE");
        int n=bars.size(),gap=live.x-bars.get(n-1).x;
        if(gap<3)return new Inspection(null,"DISTANȚĂ LUMÂNĂRI NECITITĂ");
        int first=n;
        Atlas25Core.Bar next=live;
        while(first>0&&n-first<16&&readable(bars.get(first-1),height)&&adjacent(bars.get(first-1),next,gap)){
            next=bars.get(--first);
        }
        if(n-first<5)return new Inspection(null,"SERIE LUMÂNĂRI INCOMPLETĂ");
        int[] ranges=new int[Math.min(10,n-first)];
        for(int i=0;i<ranges.length;i++){
            Atlas25Core.Bar b=bars.get(n-1-i);ranges[i]=b.bottom-b.top+1;
        }
        Arrays.sort(ranges);
        double typical=Math.max(4,ranges[ranges.length/2]);
        Setup best=null;Reject reject=new Reject();
        for(int d:new int[]{1,-1}){
            Setup candidate=null;
            // Impulse can be followed by one to three closed pullback bars,
            // or by a pullback developing inside the current candle.
            for(int pull=0;pull<=3;pull++){
                int end=n-1-pull;
                if(end-4<first)continue;
                candidate=pattern(bars,live,d,end,typical,reject);
                if(candidate!=null)break;
            }
            if(candidate!=null){if(best!=null)return new Inspection(null,"DIRECȚIE AMBIGUĂ");best=candidate;}
        }
        return new Inspection(best,best==null?reject.reason:
            (best.confirmable?"ZONĂ RELUARE":"AȘTEPT RELUAREA")+" "+(best.side>0?"BUY":"SELL"));
    }

    private static Setup pattern(List<Atlas25Core.Bar> bars,Atlas25Core.Bar live,int d,int end,double typical,Reject reject){
        int n=bars.size(),start=end-2;
        Atlas25Core.Bar a=bars.get(end-4),b=bars.get(end-3),
            c=bars.get(start),e=bars.get(end),prev=bars.get(end-1);
        double eps=Math.max(1,typical*.06);
        // Dominant trend: late highs AND lows displaced beyond earlier
        // highs/lows, positive center slope, and non-choppy net progress.
        double earlyHi=Math.max(hi(d,a),hi(d,b)), earlyLo=Math.min(lo(d,a),lo(d,b));
        double lateHi=Math.max(hi(d,prev),hi(d,e)), lateLo=Math.min(lo(d,prev),lo(d,e));
        if(lateHi-earlyHi<typical*.45||lateLo-earlyLo<typical*.25)return reject.note(1,"TREND NECONFIRMAT");
        double travel=0;int advances=0;
        for(int i=end-3;i<=end;i++){
            double delta=mid(d,bars.get(i))-mid(d,bars.get(i-1));
            travel+=Math.abs(delta);if(delta>eps)advances++;
        }
        double net=mid(d,e)-mid(d,a);
        if(advances<2||net<typical*.75||travel<=0||net/travel<.50)return reject.note(1,"TREND NECONFIRMAT");
        // A genuine recent impulse: directional highs/lows and close advance.
        double impulseStart=lo(d,c),peak=hi(d,e),amp=peak-impulseStart;
        if(amp<Math.max(8,typical*1.25)||hi(d,e)<hi(d,prev)||
            lo(d,e)<lo(d,prev)-eps||hi(d,prev)<hi(d,c)-eps||
            mid(d,e)-mid(d,c)<typical*.65||peak-close(d,e)>typical*.65)return reject.note(2,"IMPULS NECONFIRMAT");
        double floor=lo(d,live),pullHigh=Double.NEGATIVE_INFINITY;
        for(int i=end+1;i<n;i++){
            Atlas25Core.Bar p=bars.get(i);
            floor=Math.min(floor,lo(d,p));pullHigh=Math.max(pullHigh,hi(d,p));
        }
        double price=close(d,live),depth=peak-floor;
        // Allow a real 18–67% correction, including shallower pullbacks.
        // Noise, breaks of the impulse origin or prior peak still invalidate.
        if(depth<Math.max(Math.max(4,typical*.25),amp*MIN_PULL))return reject.note(3,"RETRAGERE PREA MICĂ");
        if(depth>amp*MAX_PULL||floor<=impulseStart)return reject.note(4,"RETRAGERE PREA ADÂNCĂ");
        if(pullHigh>peak+eps||hi(d,live)>peak+eps)return reject.note(5,"IMPULS DEPĂȘIT");
        double level=floor+depth*RECOVER,room=Math.max(Math.max(2,typical*.30),depth*(1-MAX_RECOVER));
        if(price>peak-room)return reject.note(6,"INTRARE TÂRZIE / APROAPE DE EXTREMĂ");
        boolean confirmable=price>=level+eps && price<=floor+depth*MAX_RECOVER;
        return new Setup(d,e.x,live.x,peak,floor,level,price,typical,confirmable);
    }

    public static boolean keepWatching(long now,long deadline,long observed,boolean sameSetup){
        return sameSetup&&observed>0&&now>=deadline&&now-deadline<WATCH_MS-SCAN_MS&&
            now>=observed&&now-observed<=FRESH_MS;
    }

    public static final class Tracker {
        private String pair="";
        private long epoch=-1,generation=-1,previousAt=-1,issuedAt=-1;
        private int issuedAnchor=-10000,issuedSide;
        private Setup previous;
        private boolean waiting;
        private String reason="AȘTEPT CADRU";
        public synchronized boolean waiting(){return waiting;}
        public synchronized String reason(){return reason;}

        public synchronized Atlas25Core.LiveEntry observe(String p,long e,long g,long tick,Atlas25Core.LiveBody b){
            if(p==null||p.isEmpty()){reset();pair="";reason="PERECHE NECONFIRMATĂ";return null;}
            if(!p.equals(pair)||epoch!=e||generation!=g){reset();pair=p;epoch=e;generation=g;}
            Setup s=b==null?null:b.structure808;
            if(s==null){previous=null;previousAt=-1;waiting=false;reason="FĂRĂ MODEL";return null;}
            if(tick<=previousAt){reason="CADRU VECHI";return null;}
            if(issuedAt>=0&&tick>=issuedAt&&tick-issuedAt<WATCH_MS&&issuedSide==s.side&&
                Math.abs(issuedAnchor-s.anchorX)<=3){waiting=false;reason="SEMNAL DEJA EVALUAT";return null;}
            Setup a=previous;long delta=tick-previousAt;
            previous=s;previousAt=tick;waiting=true;
            if(a==null||delta<500||delta>FRESH_MS){reason="AȘTEPT DOUĂ CADRE NOI";return null;}
            if(!s.confirmable){reason="AȘTEPT RELUAREA";return null;}
            if(a.side!=s.side||Math.abs(a.anchorX-s.anchorX)>2||Math.abs(a.liveX-s.liveX)>2||
                Math.abs(a.peak-s.peak)>2||Math.abs(a.floor-s.floor)>2||
                Math.abs(a.level-s.level)>2){reason="STRUCTURĂ SCHIMBATĂ";return null;}
            double eps=Math.max(1,s.typical*.06);
            // Early recovery on two fresh frames. Accept a one-epsilon band
            // around the threshold to tolerate pixel rounding, not a late chase.
            // No signal if the prior frame was already confirmable or if price stalls.
            if(a.confirmable||a.price>a.level+eps){reason="RELUARE DEJA TRECUTĂ";return null;}
            if(s.price<s.level+eps||s.price-a.price<eps){reason="RELUARE FĂRĂ AVANS";return null;}
            issuedAt=tick;issuedAnchor=s.anchorX;issuedSide=s.side;waiting=false;reason="CONTINUARE CONFIRMATĂ";
            return new Atlas25Core.LiveEntry(p,s.side>0?"BUY":"SELL",e,tick);
        }
        private void reset(){previous=null;previousAt=issuedAt=-1;issuedAnchor=-10000;issuedSide=0;waiting=false;}
    }

    /** SA813: same-colour retracement while the live body still agrees with
     * the closed-bar trend. No percentage threshold and no recovery trigger.
     * The old IRC detector remains isolated for regression tests. */
    static Inspection inspectFree813(List<Atlas25Core.Bar> bars, Atlas25Core.Bar live, int h) {
        if(bars==null||bars.size()<5||h<100||!readable(live,h))
            return new Inspection(null,"CADRE/LUMÂNĂRI INSUFICIENTE");
        int n=bars.size(), d=live.side;
        Atlas25Core.Bar prev=bars.get(n-1);
        int gap=live.x-prev.x;
        if(gap<3||prev.side!=d)return new Inspection(null,"AȘTEPT DOUĂ CULORI IDENTICE");
        int first=n;
        Atlas25Core.Bar next=live;
        while(first>0&&n-first<10&&readable(bars.get(first-1),h)&&adjacent(bars.get(first-1),next,gap)){
            next=bars.get(--first);
        }
        if(n-first<5)return new Inspection(null,"SERIE LUMÂNĂRI INCOMPLETĂ");
        int[] ranges=new int[n-first];
        for(int i=first;i<n;i++)ranges[i-first]=bars.get(i).bottom-bars.get(i).top+1;
        Arrays.sort(ranges);
        double typical=Math.max(4,ranges[ranges.length/2]);
        Atlas25Core.Bar a=bars.get(n-5), b=bars.get(n-4), c=bars.get(n-2);
        // Price geometry of the five closed bars, not just their colours.
        double earlyHi=Math.max(hi(d,a),hi(d,b)), earlyLo=Math.min(lo(d,a),lo(d,b));
        double lateHi=Math.max(hi(d,c),hi(d,prev)), lateLo=Math.min(lo(d,c),lo(d,prev));
        double travel=0; int advances=0;
        for(int i=n-4;i<n;i++){
            double step=mid(d,bars.get(i))-mid(d,bars.get(i-1));
            travel+=Math.abs(step);if(step>0)advances++;
        }
        double net=mid(d,prev)-mid(d,a);
        if(lateHi<=earlyHi||lateLo<=earlyLo||advances<2||net<=0||travel<=0||net/travel<.5)
            return new Inspection(null,"TREND NECONFIRMAT");
        double price=close(d,live), open=q(d,d>0?live.bodyBottom:live.bodyTop);
        if(price<=open)return new Inspection(null,"CULOARE ACTIVĂ NECONFIRMATĂ");
        double peak=hi(d,live);
        // Reject price near either recent extreme or an already formed local
        // swing level. Margin is optical/chart-scale, NOT a retracement ratio.
        double margin=Math.max(2,typical*.08);
        double highest=peak,lowest=lo(d,live);
        for(int i=first;i<n;i++){
            highest=Math.max(highest,hi(d,bars.get(i)));
            lowest=Math.min(lowest,lo(d,bars.get(i)));
        }
        String blocked=null;
        if(highest-price<=margin||price-lowest<=margin)
            blocked="APROAPE DE MAXIM/MINIM";
        for(int i=first+1;i<n-1&&blocked==null;i++){
            Atlas25Core.Bar l=bars.get(i-1),m=bars.get(i),r=bars.get(i+1);
            double H=hi(d,m),L=lo(d,m);
            if(H>=hi(d,l)&&H>=hi(d,r)&&(H>hi(d,l)||H>hi(d,r))&&Math.abs(price-H)<=margin)
                blocked="APROAPE DE SUPORT/REZISTENȚĂ";
            if(L<=lo(d,l)&&L<=lo(d,r)&&(L<lo(d,l)||L<lo(d,r))&&Math.abs(price-L)<=margin)
                blocked="APROAPE DE SUPORT/REZISTENȚĂ";
        }
        // Last closed close is a stable reference for chart translation/zoom.
        Setup candidate=new Setup(d,prev.x,live.x,peak,close(d,prev),open,price,typical,blocked==null);
        return new Inspection(candidate,blocked==null?"AȘTEPT RETRAGERE":blocked);
    }
    public static final class FreeTracker813 {
        private String pair="";
        private long epoch=-1,generation=-1,previousAt=-1,issuedAt=-1;
        private Setup previous;
        private int issuedAnchor=-10000,issuedSide;
        private boolean waiting;
        private String reason="AȘTEPT CADRU";
        public synchronized boolean waiting(){return waiting;}
        public synchronized String reason(){return reason;}
        public synchronized Atlas25Core.LiveEntry observe(String p,long e,long g,long tick,Atlas25Core.LiveBody b){
            if(p==null||p.isEmpty()){reset();pair="";reason="PERECHE NECONFIRMATĂ";return null;}
            if(!p.equals(pair)||epoch!=e||generation!=g){reset();pair=p;epoch=e;generation=g;}
            Setup s=b==null?null:b.structure808;
            if(s==null){previous=null;previousAt=-1;waiting=false;reason="FĂRĂ MODEL";return null;}
            if(tick<=previousAt){reason="CADRU VECHI";return null;}
            if(issuedAt>=0&&tick>=issuedAt&&tick-issuedAt<WATCH_MS&&issuedSide==s.side&&
                Math.abs(issuedAnchor-s.anchorX)<=3){waiting=false;reason="SEMNAL DEJA EVALUAT";return null;}
            Setup a=previous;long delta=tick-previousAt;
            previous=s;previousAt=tick;waiting=true;
            if(!s.confirmable){reason=b.structureReason812;return null;}
            if(a==null||delta<500||delta>FRESH_MS){reason="AȘTEPT DOUĂ CADRE NOI";return null;}
            if(a.side!=s.side||Math.abs(a.anchorX-s.anchorX)>2||Math.abs(a.liveX-s.liveX)>2||
                Math.abs(a.level-s.level)>1||Math.abs(a.floor-s.floor)>1||Math.abs(a.typical-s.typical)>1){
                reason="CADRU / LUMÂNARE SCHIMBATĂ";return null;
            }
            // A smaller same-colour body on a fresh frame is actual retracement.
            // One readable pixel is enough; no fixed fraction of candle range.
            double shrink=(a.price-a.level)-(s.price-s.level);
            if(shrink<1||s.peak-s.price<1||s.price<=s.level){reason="AȘTEPT RETRAGERE ACTIVĂ";return null;}
            // A simultaneously changing extreme suggests scale/identity change,
            // not a verified retracement from a previously observed price.
            if(s.peak<a.peak-1){reason="SCARĂ GRAFIC SCHIMBATĂ";return null;}
            issuedAt=tick;issuedAnchor=s.anchorX;issuedSide=s.side;waiting=false;reason="RETRAGERE ACTIVĂ CONFIRMATĂ";
            return new Atlas25Core.LiveEntry(p,s.side>0?"BUY":"SELL",e,tick);
        }
        private void reset(){previous=null;previousAt=issuedAt=-1;issuedAnchor=-10000;issuedSide=0;waiting=false;}
    }

    /** SA818: two distinct confirmations spanning >=1s, with at most a
     * short unreadable gap. Timing is for navigation only, never order entry.
     * A readable contrary/setup frame immediately invalidates the proof. */
    public static final class AdvancedRotation817 {
        private static final long MIN_DWELL_MS=3000L, MAX_GAP_MS=4000L;
        private String pair="";
        private long epoch=-1,generation=-1,first=-1,last=-1,stamp=-1;
        private int side,count;
        public synchronized void reset(){
            pair="";epoch=generation=first=last=stamp=-1;side=count=0;
        }
        public synchronized void observe(String p,long e,long g,long tick,long source,int color,boolean advanced,boolean unreadable){
            if(p==null||p.isEmpty()||tick<0||source<=0){reset();return;}
            if(!p.equals(pair)||epoch!=e||generation!=g){reset();}
            if(last>=0&&(tick<=last||source<=stamp))return;
            if(last>=0&&tick-last>MAX_GAP_MS)reset();
            if(!advanced){
                if(!unreadable||(Math.abs(color)==1&&side!=0&&side!=color))reset();
                return;
            }
            if(Math.abs(color)!=1){reset();return;}
            if(side!=0&&side!=color)reset();
            pair=p;epoch=e;generation=g;side=color;
            if(count==0)first=tick;
            last=tick;stamp=source;count++;
        }
        public synchronized boolean pending(String p,long e,long g,long tick){
            return pair.equals(p)&&epoch==e&&generation==g&&count>0&&
                tick>=last&&tick-last<=FRESH_MS;
        }
        public synchronized boolean ready(String p,long e,long g,long tick){
            return pending(p,e,g,tick)&&count>=2&&last-first>=1000L&&tick-first>=MIN_DWELL_MS;
        }
    }

    /** Compare candidate bodies and entire candle ranges against preceding
     * closed candles, excluding L1 and L2 so neither outlier moves its threshold. */
    private static String sizeReason817(Atlas25Core.Bar b,double usualBody,double usualRange,String label){
        double body=b.bodyBottom-b.bodyTop,range=b.bottom-b.top+1;
        if(body<Math.max(3,usualBody*.22)||range<Math.max(4,usualRange*.25))
            return label+" • LUMÂNARE PREA MICĂ";
        if(body>usualBody*2.7||range>usualRange*3.0)
            return label+" • LUMÂNARE PREA LUNGĂ";
        return null;
    }

    /** SA814: only L2 after a verified opposite-colour closed bar, never L3+.
     * Absolute optical margins/structure-scale guards are not pullback-percent gates. */
    static Inspection inspectEarly814(List<Atlas25Core.Bar> bars, Atlas25Core.Bar live, int h){
        if(bars==null||bars.size()<5||h<100||!readable(live,h))
            return new Inspection(null,"CADRE/LUMÂNĂRI INSUFICIENTE");
        int n=bars.size(),d=live.side;
        Atlas25Core.Bar ref=bars.get(n-1),before=bars.get(n-2);
        int gap=live.x-ref.x;
        if(gap<3)return new Inspection(null,"DISTANȚĂ LUMÂNĂRI NECITITĂ");
        int first=n;
        Atlas25Core.Bar next=live;
        while(first>0&&n-first<12&&readable(bars.get(first-1),h)&&adjacent(bars.get(first-1),next,gap)){
            next=bars.get(--first);
        }
        if(n-first<5)return new Inspection(null,"SERIE LUMÂNĂRI INCOMPLETĂ");
        int[] ranges=new int[n-first];
        for(int i=first;i<n;i++)ranges[i-first]=bars.get(i).bottom-bars.get(i).top+1;
        Arrays.sort(ranges);
        double typical=Math.max(4,ranges[ranges.length/2]);
        // SA816: the same-colour L1/L2 sequence selects BUY or SELL.
        // No dominant trend, directional slope or trend-strength filter.
        // The closed-bar window is still used for local distance, extremes,
        // support/resistance and optical quality checks, not direction.
        if(ref.side!=d)return new Inspection(null,"AȘTEPT L1/L2 ACEEAȘI CULOARE");
        if(before.side!=-d)return new Inspection(null,"L3+ / SECVENȚĂ DEJA AVANSATĂ");
        // SA817: robust recent baseline excludes both candidate candles.
        int[] priorBody=new int[n-first-1],priorRange=new int[n-first-1];
        for(int i=first;i<n-1;i++){
            Atlas25Core.Bar b=bars.get(i);
            priorBody[i-first]=b.bodyBottom-b.bodyTop;
            priorRange[i-first]=b.bottom-b.top+1;
        }
        Arrays.sort(priorBody);Arrays.sort(priorRange);
        double usualBody=Math.max(3,priorBody[priorBody.length/2]);
        double usualRange=Math.max(4,priorRange[priorRange.length/2]);
        String size=sizeReason817(ref,usualBody,usualRange,"L1");
        if(size==null)size=sizeReason817(live,usualBody,usualRange,"L2");
        if(size!=null)return new Inspection(null,size);
        // Reject an already abnormally extended reference candle.
        if(Math.abs(ref.bodyBottom-ref.bodyTop)>2.5*typical)
            return new Inspection(null,"L1 IMPULS DEJA CONSUMAT");
        double price=close(d,live),open=q(d,d>0?live.bodyBottom:live.bodyTop),peak=hi(d,live);
        if(price<=open)return new Inspection(null,"CULOARE ACTIVĂ NECONFIRMATĂ");
        double highest=peak,lowest=lo(d,live),origin=lo(d,bars.get(first));
        for(int i=first;i<n;i++){
            highest=Math.max(highest,hi(d,bars.get(i)));
            lowest=Math.min(lowest,lo(d,bars.get(i)));
            origin=Math.min(origin,lo(d,bars.get(i)));
        }
        // A genuine recent swing correction may reset the distance guard;
        // one opposite-colour pixel/candle at the end of a mature trend cannot.
        for(int i=n-2;i>first;i--){
            Atlas25Core.Bar l=bars.get(i-1),m=bars.get(i),r=bars.get(i+1);
            double L=lo(d,m);
            if(L<=lo(d,l)&&L<=lo(d,r)&&(L<lo(d,l)||L<lo(d,r))&&
               hi(d,l)-L>=typical*.70){origin=L;break;}
        }
        if(price-origin>3.0*typical)return new Inspection(null,"TREND PREA ÎNDEPĂRTAT");
        // Wider guard in chart pixels: both displayed extremes, confirmed
        // recent swing levels, and a live body clearly separated from its open.
        double margin=Math.max(3,Math.max(typical*.30,(highest-lowest)*.06));
        String blocked=null;
        if(highest-price<=margin||price-lowest<=margin)blocked="APROAPE DE MAXIM/MINIM";
        if(price-open<=Math.max(2,typical*.12))blocked="CULOARE LA LIMITĂ / CORP PREA MIC";
        for(int i=first+1;i<n-1&&blocked==null;i++){
            Atlas25Core.Bar l=bars.get(i-1),m=bars.get(i),r=bars.get(i+1);
            double H=hi(d,m),L=lo(d,m);
            if(H>=hi(d,l)&&H>=hi(d,r)&&(H>hi(d,l)||H>hi(d,r))&&Math.abs(price-H)<=margin)
                blocked="APROAPE DE SUPORT/REZISTENȚĂ";
            if(L<=lo(d,l)&&L<=lo(d,r)&&(L<lo(d,l)||L<lo(d,r))&&Math.abs(price-L)<=margin)
                blocked="APROAPE DE SUPORT/REZISTENȚĂ";
        }
        return new Inspection(new Setup(d,ref.x,live.x,peak,close(d,ref),open,price,typical,blocked==null),
            blocked==null?"L2 • AȘTEPT RETRAGERE":blocked);
    }
    /** Grouped geometry: broad trend, local correction tolerated, no
     * inference from candle colour. With >=8 candles use medians of early,
     * middle and late structure, which reject individual wick outliers.
     * With only 5–7 use the original conservative early/late geometry. */
    static int dominantDirection815(List<Atlas25Core.Bar> bars,int first,int n,double typical){
        int count=n-first;
        if(count<5)return 0;
        int result=0;
        for(int d:new int[]{1,-1}){
            double travel=0,net=mid(d,bars.get(n-1))-mid(d,bars.get(first));
            int advances=0;
            for(int i=first+1;i<n;i++){
                double step=mid(d,bars.get(i))-mid(d,bars.get(i-1));
                travel+=Math.abs(step);if(step>0)advances++;
            }
            if(net<=0||travel<=0||advances<2||net/travel<.35)continue;
            boolean ok;
            if(count<8){
                double earlyHi=Math.max(hi(d,bars.get(first)),hi(d,bars.get(first+1)));
                double earlyLo=Math.min(lo(d,bars.get(first)),lo(d,bars.get(first+1)));
                double lateHi=Math.max(hi(d,bars.get(n-2)),hi(d,bars.get(n-1)));
                double lateLo=Math.min(lo(d,bars.get(n-2)),lo(d,bars.get(n-1)));
                ok=lateHi>earlyHi&&lateLo>earlyLo&&net/travel>=.45;
            }else{
                int k=count/3, midStart=first+k, lateStart=n-k;
                double earlyHi=median815(bars,first,midStart,d,true);
                double earlyLo=median815(bars,first,midStart,d,false);
                double middleHi=median815(bars,midStart,lateStart,d,true);
                double middleLo=median815(bars,midStart,lateStart,d,false);
                double lateHi=median815(bars,lateStart,n,d,true);
                double lateLo=median815(bars,lateStart,n,d,false);
                double shift=Math.max(1,typical*.20);
                // Both highs and lows must rise in the dominant direction
                // over the broad window. Permit a moderate local pullback
                // but not a broken middle swing / sustained opposite leg.
                ok=middleHi>earlyHi+shift&&middleLo>earlyLo+shift&&
                   lateHi>earlyHi+shift&&lateLo>earlyLo+shift&&
                   lateHi>=middleHi-typical*.85&&lateLo>=middleLo-typical*.85&&
                   lo(d,bars.get(n-1))>earlyLo&&
                   close(d,bars.get(n-1))>=middleLo;
            }
            if(ok){if(result!=0)return 0;result=d;}
        }
        return result;
    }
    private static double median815(List<Atlas25Core.Bar> bars,int from,int to,int d,boolean highs){
        double[] a=new double[to-from];
        for(int i=from;i<to;i++)a[i-from]=highs?hi(d,bars.get(i)):lo(d,bars.get(i));
        Arrays.sort(a);return (a[(a.length-1)/2]+a[a.length/2])*.5;
    }

    /** Read-only chart evidence for a durable Demo attempt. Never establishes
     * an order ID, booked result or closure. Missing badge is not zero proof.
     * Each new attempt starts with no proof; unrelated/old readings are ignored. */
    public static final class OrderObservation815 {
        private long attempt=-1,last=-1;
        private int consecutive=0;
        private boolean seen=false;
        private String status="AȘTEPT CONFIRMARE ORDIN";
        public synchronized void clear(){attempt=last=-1;consecutive=0;seen=false;status="AȘTEPT CONFIRMARE ORDIN";}
        public synchronized String observe(long token,long tick,long age,long expiry,boolean chartVerified,Integer badge){
            if(token<=0){clear();return status;}
            if(token!=attempt){clear();attempt=token;}
            if(tick<=last||last>=0&&tick-last<1000)return status;
            if(last>=0&&tick-last>6500)consecutive=0;
            last=tick;
            if(age<0||!chartVerified){consecutive=0;status="ORDIN • GRAFIC DEMO NECONFIRMAT";return status;}
            if(badge!=null&&badge>0){
                consecutive=Math.min(2,consecutive+1);
                if(consecutive>=2){seen=true;status="ORDIN DEMO VIZIBIL PE GRAFIC 2/2";}
                else status="INDICATOR ORDIN • CITIRE 1/2";
            }else{
                consecutive=0;
                if(age>=expiry)status="EXPIRARE ATINSĂ • REZULTAT NEVERIFICAT";
                else if(seen)status="INDICATOR ORDIN NECITIT • NU DUBLEZ";
                else status="AȘTEPT CONFIRMARE PE GRAFIC";
            }
            return status;
        }
        public synchronized String status(){return status;}
    }
    private static boolean sameEarly814(Setup a,Setup s){
        return a!=null&&s!=null&&a.side==s.side&&Math.abs(a.anchorX-s.anchorX)<=2&&
            Math.abs(a.liveX-s.liveX)<=2&&Math.abs(a.level-s.level)<=1&&
            Math.abs(a.floor-s.floor)<=1&&Math.abs(a.typical-s.typical)<=1;
    }
    public static final long FINAL_FRAME_AGE_814=600L, RECHECK_WINDOW_814=1500L;
    /** A different, newer optical frame must still show L2 in the correct
     * colour and away from levels. Never send a stale or recovered signal. */
    public static Atlas25Core.LiveEntry recheckEarly814(Atlas25Core.LiveEntry entry,Atlas25Core.LiveBody original,
            long originalStamp,Atlas25Core.LiveBody latest,long latestStamp,long tick,long now){
        if(entry==null||original==null||latest==null||originalStamp<=0||latestStamp<=originalStamp||
            tick-entry.tick<=0||tick-entry.tick>RECHECK_WINDOW_814||now-tick<0||
            now-tick>FINAL_FRAME_AGE_814)return null;
        Setup a=original.structure808,s=latest.structure808;
        if(!sameEarly814(a,s)||!s.confirmable||!a.confirmable||latest.side!=s.side||
           !entry.side.equals(s.side>0?"BUY":"SELL")||s.price<=s.level||
           (s.price-s.level)>(a.price-a.level)+1||s.peak<s.price+1)return null;
        return new Atlas25Core.LiveEntry(entry.instrument,entry.side,entry.epoch,tick);
    }
    public static final class EarlyTracker814 {
        private String pair="";
        private long epoch=-1,generation=-1,previousAt=-1,issuedAt=-1;
        private int issuedAnchor=-10000,issuedSide;
        private Setup previous;
        private boolean waiting;
        private String reason="AȘTEPT CADRU";
        public synchronized boolean waiting(){return waiting;}
        public synchronized String reason(){return reason;}
        public synchronized Atlas25Core.LiveEntry observe(String p,long e,long g,long tick,Atlas25Core.LiveBody b){
            if(p==null||p.isEmpty()){reset();pair="";reason="PERECHE NECONFIRMATĂ";return null;}
            if(!p.equals(pair)||epoch!=e||generation!=g){reset();pair=p;epoch=e;generation=g;}
            Setup s=b==null?null:b.structure808;
            if(s==null){previous=null;previousAt=-1;waiting=false;reason="FĂRĂ L2";return null;}
            if(tick<=previousAt){reason="CADRU VECHI";return null;}
            if(issuedAt>=0&&tick>=issuedAt&&tick-issuedAt<WATCH_MS&&issuedSide==s.side&&
               Math.abs(issuedAnchor-s.anchorX)<=3){waiting=false;reason="L2 DEJA EVALUATĂ";return null;}
            Setup a=previous;long delta=tick-previousAt;
            previous=s;previousAt=tick;waiting=true;
            if(!s.confirmable){reason=b.structureReason812;return null;}
            if(a==null||delta<500||delta>FRESH_MS){reason="AȘTEPT DOUĂ CADRE NOI";return null;}
            if(!sameEarly814(a,s)){reason="CADRU / LUMÂNARE SCHIMBATĂ";return null;}
            // Two readable pixels, or a small optical noise guard depending on
            // chart scale. No percentage of the live candle's retracement.
            double shrink=(a.price-a.level)-(s.price-s.level),noise=Math.max(2,s.typical*.05);
            if(shrink<noise||s.peak-s.price<noise||s.price<=s.level){reason="AȘTEPT RETRAGERE ACTIVĂ";return null;}
            if(s.peak<a.peak-1){reason="SCARĂ GRAFIC SCHIMBATĂ";return null;}
            issuedAt=tick;issuedAnchor=s.anchorX;issuedSide=s.side;waiting=false;reason="L2 • REVERIFIC CULOAREA";
            return new Atlas25Core.LiveEntry(p,s.side>0?"BUY":"SELL",e,tick);
        }
        private void reset(){previous=null;previousAt=issuedAt=-1;issuedAnchor=-10000;issuedSide=0;waiting=false;}
    }
}
