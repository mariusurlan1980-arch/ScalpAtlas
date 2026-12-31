package com.scalpatlas.app;
import java.util.ArrayList;
/** Pure optical ATLAS 2–5 early marked-level detector. No broker or Android dependency. */
public final class Atlas25Core {
    public static final long SCAN_MS=12000L, MAX_WATCH_MS=60000L, MAX_FRAME_AGE_MS=2500L;
    public static final class LiveEntry {
        public final String instrument,side;
        public final long epoch,tick;
        LiveEntry(String instrument,String side,long epoch,long tick){
            this.instrument=instrument;this.side=side;this.epoch=epoch;this.tick=tick;
        }
    }
    public static final class LiveBody {
        public final int side,x,width,open,close,chartHeight;
        public final DynamicLevel dynamic;
        // Same structural level after an observed early cross; never starts an entry.
        public final DynamicLevel continuation802;
        public final TwoCandle803 two803;
        public final ImpulseCore804.Setup impulse804;
        public final ScaritaCore805.Setup scarita805;
        public final ReversalCore807.Setup reversal807;
        public final StructureCore808.Setup structure808;
        public final String structureReason812;
        public final boolean referenceWatch799;
        // Scan only: signed count of consecutive closed bodies; MIN_VALUE = unreadable.
        public final int rotationRun744;
        public LiveBody(int side,int x,int width,int open,int close,int chartHeight) {
            this(side,x,width,open,close,chartHeight,null,Integer.MIN_VALUE);
        }
        LiveBody(int side,int x,int width,int open,int close,int chartHeight,DynamicLevel dynamic) {
            this(side,x,width,open,close,chartHeight,dynamic,Integer.MIN_VALUE);
        }
        LiveBody(int side,int x,int width,int open,int close,int chartHeight,DynamicLevel dynamic,int run) {
            this(side,x,width,open,close,chartHeight,dynamic,run,false);
        }
        LiveBody(int side,int x,int width,int open,int close,int chartHeight,DynamicLevel dynamic,int run,boolean referenceWatch) {
            this(side,x,width,open,close,chartHeight,dynamic,run,referenceWatch,dynamic);
        }
        LiveBody(int side,int x,int width,int open,int close,int chartHeight,DynamicLevel dynamic,int run,boolean referenceWatch,DynamicLevel continuation) {
            this(side,x,width,open,close,chartHeight,dynamic,run,referenceWatch,continuation,null);
        }
        LiveBody(int side,int x,int width,int open,int close,int chartHeight,DynamicLevel dynamic,int run,boolean referenceWatch,DynamicLevel continuation,TwoCandle803 two) {
            this(side,x,width,open,close,chartHeight,dynamic,run,referenceWatch,continuation,two,null);
        }
        LiveBody(int side,int x,int width,int open,int close,int chartHeight,DynamicLevel dynamic,int run,boolean referenceWatch,DynamicLevel continuation,TwoCandle803 two,ImpulseCore804.Setup impulse) {
            this(side,x,width,open,close,chartHeight,dynamic,run,referenceWatch,continuation,two,impulse,null);
        }
        LiveBody(int side,int x,int width,int open,int close,int chartHeight,DynamicLevel dynamic,int run,boolean referenceWatch,DynamicLevel continuation,TwoCandle803 two,ImpulseCore804.Setup impulse,ScaritaCore805.Setup scarita) {
            this(side,x,width,open,close,chartHeight,dynamic,run,referenceWatch,continuation,two,impulse,scarita,null);
        }
        LiveBody(int side,int x,int width,int open,int close,int chartHeight,DynamicLevel dynamic,int run,boolean referenceWatch,DynamicLevel continuation,TwoCandle803 two,ImpulseCore804.Setup impulse,ScaritaCore805.Setup scarita,ReversalCore807.Setup reversal) {
            this(side,x,width,open,close,chartHeight,dynamic,run,referenceWatch,continuation,two,impulse,scarita,reversal,null);
        }
        LiveBody(int side,int x,int width,int open,int close,int chartHeight,DynamicLevel dynamic,int run,boolean referenceWatch,DynamicLevel continuation,TwoCandle803 two,ImpulseCore804.Setup impulse,ScaritaCore805.Setup scarita,ReversalCore807.Setup reversal,StructureCore808.Setup structure) {
            this(side,x,width,open,close,chartHeight,dynamic,run,referenceWatch,continuation,two,impulse,scarita,reversal,structure,"");
        }
        LiveBody(int side,int x,int width,int open,int close,int chartHeight,DynamicLevel dynamic,int run,boolean referenceWatch,DynamicLevel continuation,TwoCandle803 two,ImpulseCore804.Setup impulse,ScaritaCore805.Setup scarita,ReversalCore807.Setup reversal,StructureCore808.Setup structure,String structureReason812) {
            this.side=side;this.x=x;this.width=width;this.open=open;this.close=close;this.chartHeight=chartHeight;this.dynamic=dynamic;this.rotationRun744=run;this.referenceWatch799=referenceWatch;this.continuation802=continuation;this.two803=two;this.impulse804=impulse;this.scarita805=scarita;this.reversal807=reversal;this.structure808=structure;this.structureReason812=structureReason812;
        }
        double size(){return Math.abs(open-close)/(double)chartHeight;}
    }
    private static int candleColor(int c) {
        int r=(c>>>16)&255,g=(c>>>8)&255,b=c&255;
        return g>=78&&g>r*1.38&&g>b*1.15&&g-r>34?1:
            r>=95&&r>g*1.42&&r>b*1.25&&r-g>34?-1:0;
    }
    /** Screen Y increases downwards. A zone is a recent, already-confirmed
     * local extreme of closed candles; no staircase or trend is required. */
    public static final class DynamicLevel {
        public final int side;
        public final double level, tolerance, distance;
        public final boolean rejected;
        public final int ordinal;
        DynamicLevel(int side,double level,double tolerance,double distance,boolean rejected,int ordinal){
            this.side=side;this.level=level;this.tolerance=tolerance;this.distance=distance;this.rejected=rejected;this.ordinal=ordinal;
        }
    }
    static final class Bar {
        final int x,top,bottom,side,bodyTop,bodyBottom;
        Bar(int x,int top,int bottom){this(x,top,bottom,0);}
        Bar(int x,int top,int bottom,int side){this(x,top,bottom,side,top,bottom);}
        Bar(int x,int top,int bottom,int side,int bodyTop,int bodyBottom){this.x=x;this.top=top;this.bottom=bottom;this.side=side;this.bodyTop=bodyTop;this.bodyBottom=bodyBottom;}
        double bodyCenter(){return (bodyTop+bodyBottom)/2d;}
    }
    private static ArrayList<Bar> readClosedBars744(int[] px,int w,int h,int liveStart,int liveEnd) {
        return readClosedBars744(px,w,h,liveStart,liveEnd,3);
    }
    private static ArrayList<Bar> readClosedBars744(int[] px,int w,int h,int liveStart,int liveEnd,int minBody) {
        ArrayList<Bar> bars=new ArrayList<>();
        int start=-1,end=-1,dir=0;
        int liveWidth=liveEnd-liveStart+1;
        for(int x=(int)(w*.06);x<=liveStart;x++){
            int green=0,red=0;
            if(x<liveStart)for(int y=0;y<h;y++){
                int color=candleColor(px[y*w+x]);if(color>0)green++;else if(color<0)red++;
            }
            int next=green>=minBody&&green>2*red?1:red>=minBody&&red>2*green?-1:0;
            if(start>=0&&(next==0||next!=dir)){
                int width=end-start+1;
                if(width>=Math.max(3,liveWidth*.55)&&width<=liveWidth*1.7){
                    Bar b=readBar(px,w,h,start,end,dir,minBody);
                    if(b!=null)bars.add(b);
                }
                start=-1;
            }
            if(next!=0){if(start<0)start=x;end=x;dir=next;}
        }
        return bars;
    }
    /** SA806 only: recover a genuinely visible narrow/doji candle inside a
     * geometrically established spacing gap. No price or missing candle is
     * fabricated; if neither color has enough contiguous pixel support, keep
     * the gap unreadable and the strategy will refuse that local line. */
    private static ArrayList<Bar> recoverStairBars806(int[] px,int w,int h,ArrayList<Bar> original,Bar live,int liveWidth) {
        if(live==null||original.size()<3)return original;
        ArrayList<Bar> all=new ArrayList<>(original);all.add(live);
        int[] gaps=new int[Math.min(all.size()-1,24)];
        for(int i=0;i<gaps.length;i++){int j=all.size()-1-i;gaps[i]=all.get(j).x-all.get(j-1).x;}
        java.util.Arrays.sort(gaps);
        double spacing=gaps[gaps.length/2];
        if(spacing<3||spacing>liveWidth*5d)return original;
        ArrayList<Bar> recovered=new ArrayList<>();
        for(int i=0;i<all.size()-1;i++){
            Bar a=all.get(i),b=all.get(i+1);recovered.add(a);
            int dx=b.x-a.x, count=(int)Math.round(dx/spacing);
            if(count<2||count>6||Math.abs(dx-spacing*count)>spacing*.55)continue;
            double local=(double)dx/count;
            int half=Math.max(1,Math.min((int)((local-1)/2),Math.max(1,liveWidth/2)));
            for(int j=1;j<count;j++){
                int center=(int)Math.round(a.x+j*local);
                int start=Math.max(a.x+1,center-half),end=Math.min(b.x-1,center+half);
                if(start<0||end>=w||end-start+1<3)continue;
                Bar chosen=null;
                for(int dir:new int[]{1,-1}){
                    int best=0,bt=-1,bb=-1,run=0;
                    for(int y=1;y<h-1;y++){
                        int same=0,opposite=0;
                        for(int x=start;x<=end;x++){
                            int c=candleColor(px[y*w+x]);if(c==dir)same++;else if(c==-dir)opposite++;
                        }
                        if(same>=2&&opposite==0){run++;if(run>best){best=run;bb=y;bt=y-run+1;}}
                        else run=0;
                    }
                    if(best<1||best>h*.35)continue;
                    // Search only the real colored pixels connected to the
                    // body. The narrow bar must have at least 3 colored rows.
                    int top=bt,bottom=bb;
                    for(int y=bt-1;y>0;y--){
                        boolean hit=false;for(int x=Math.max(start,center-1);x<=Math.min(end,center+1);x++)
                            if(candleColor(px[y*w+x])==dir){hit=true;break;}
                        if(!hit)break;top=y;
                    }
                    for(int y=bb+1;y<h-1;y++){
                        boolean hit=false;for(int x=Math.max(start,center-1);x<=Math.min(end,center+1);x++)
                            if(candleColor(px[y*w+x])==dir){hit=true;break;}
                        if(!hit)break;bottom=y;
                    }
                    if(bottom-top<2||bottom-top>h*.55)continue;
                    Bar candidate=new Bar(center,top,bottom,dir,bt,bb);
                    if(chosen!=null){chosen=null;break;} // ambiguous mixed colors
                    chosen=candidate;
                }
                if(chosen!=null)recovered.add(chosen);
            }
        }
        return recovered;
    }
    static int rotationRun744(java.util.List<Bar> bars,Bar live) {
        if(live==null||bars.size()<2)return Integer.MIN_VALUE;
        int n=bars.size();
        Bar last=bars.get(n-1), prev=bars.get(n-2);
        int gap=live.x-last.x, prior=last.x-prev.x;
        if(gap<3||prior<.65*gap||prior>1.5*gap||last.side==0||prev.side==0)return Integer.MIN_VALUE;
        if(last.side!=prev.side)return 0;
        int count=2;
        for(int i=n-3;i>=0;i--){
            Bar a=bars.get(i),b=bars.get(i+1);
            int dx=b.x-a.x;
            if(a.side!=last.side||dx<.65*gap||dx>1.5*gap)break;
            count++;
        }
        return count*last.side;
    }
    /** Count a real trend-aligned, contiguous same-colour staircase.
     * Its first candle follows an opposite-colour pullback. A missing bar,
     * direction break or more than four CLOSED candles is not eligible. */
    static int sequenceCount800(java.util.List<Bar> bars,Bar reference,int gap) {
        if(bars.size()<2||reference==null||reference.side==0||gap<3)return 0;
        int n=bars.size(),side=reference.side;
        int count=1;
        Bar next=reference;
        for(int i=n-1;i>=0;i--){
            Bar a=bars.get(i);
            int dx=next.x-a.x;
            if(dx<.65*gap||dx>1.5*gap)return 0;
            if(a.side==-side) {
                // Candle 1 is the isolated start of the sequence, not a
                // renumbered fifth/sixth red or green candle.
                int firstClose=side>0?next.bodyTop:next.bodyBottom;
                Bar later=a;
                for(int j=i-1;j>=Math.max(0,i-3);j--){
                    Bar older=bars.get(j);
                    int olderGap=later.x-older.x;
                    if(olderGap<.65*gap||olderGap>1.5*gap)return 0;
                    if(older.side==side){
                        int olderClose=side>0?older.bodyTop:older.bodyBottom;
                        return side*(olderClose-firstClose)>=2?count:0;
                    }
                    if(older.side!=-side)return 0;
                    later=older;
                }
                return 0;
            }
            if(a.side!=side||side*(a.bodyCenter()-next.bodyCenter())<1)return 0;
            int aClose=side>0?a.bodyTop:a.bodyBottom;
            int nextClose=side>0?next.bodyTop:next.bodyBottom;
            if(side*(aClose-nextClose)<1||++count>4)return 0;
            next=a;
        }
        // The beginning of this run was not observed.
        return 0;
    }

    /** Candle 1 is reference only. Candles 2–5 can trigger early at the
     * CLOSE of the preceding body's level, provided the preceding closed
     * candle has the approved directional wick. No wick wait on the live candle. */
    static DynamicLevel earlyBodyCross800(java.util.List<Bar> bars,Bar live,int open,int close,int h) {
        return bodyLevel802(bars,live,open,close,h,false);
    }
    private static DynamicLevel bodyLevel802(java.util.List<Bar> bars,Bar live,int open,int close,int h,boolean continuation) {
        if(bars.size()<3||live==null||h<=0||live.side==0||live.top<0||live.bottom>=h||
            live.top>Math.min(open,close)||live.bottom<Math.max(open,close)||live.side*(open-close)<=0)return null;
        int side=live.side,n=bars.size();
        Bar reference=bars.get(n-1);
        int gap=live.x-reference.x;
        if(reference.side!=side||side*(reference.bodyCenter()-live.bodyCenter())<1)return null;
        int closed=sequenceCount800(bars.subList(0,n-1),reference,gap);
        if(closed<1||closed>4)return null;
        int level=side>0?reference.bodyTop:reference.bodyBottom;
        double typical=Math.max(2,reference.bodyBottom-reference.bodyTop+1);
        int wick=side>0?reference.bodyTop-reference.top:reference.bottom-reference.bodyBottom;
        if(wick<Math.max(3,typical*.15))return null;
        double near=Math.max(2,Math.min(4,typical*.08));
        double maxEarly=Math.max(4,Math.min(10,typical*.20));
        if(Math.abs(open-level)>near)return null;
        double distance=side*(level-close);
        if(distance< -near||(!continuation&&distance>maxEarly))return null;
        return new DynamicLevel(side,level,typical,distance,distance>=2,closed+1);
    }

    /** Read-only watch on candle 1–4 with a directional wick. While the
     * candle is still forming it cannot count as a CLOSED reference. */
    static boolean referencePotential799(java.util.List<Bar> bars,Bar first) {
        if(bars.size()<2||first==null||first.side==0)return false;
        int side=first.side,gap=first.x-bars.get(bars.size()-1).x;
        int run=sequenceCount800(bars,first,gap);
        if(run<1||run>4)return false;
        double typical=Math.max(2,first.bodyBottom-first.bodyTop+1);
        int wick=side>0?first.bodyTop-first.top:first.bottom-first.bodyBottom;
        return wick>=Math.max(3,typical*.15);
    }

    /** Two fresh, compatible frames of the SAME eligible candle 2–5. The first is
     * close to the marked body level, the second crosses it early in the
     * direction of its colour. Never emit a static, late or repeated entry. */
    public static final class CrossTracker799 {
        private String pair="";
        private long epoch=-1,generation=-1,previousAt=-1,issuedAt=-1;
        private int issuedX=-10000,issuedOpen=-10000;
        private LiveBody previous=null;
        private void clearSample(){previous=null;previousAt=-1;}
        public synchronized void reset(){clearSample();pair="";epoch=-1;generation=-1;issuedAt=-1;issuedX=-10000;issuedOpen=-10000;}
        public synchronized LiveEntry observe(String instrument,long e,long g,long tick,LiveBody b) {
            if(instrument==null||instrument.isEmpty()){reset();return null;}
            if(!instrument.equals(pair)||epoch!=e||generation!=g){reset();pair=instrument;epoch=e;generation=g;}
            if(b==null||b.dynamic==null||b.side!=b.dynamic.side){clearSample();return null;}
            if(issuedAt>=0&&tick-issuedAt<300000&&Math.abs(issuedX-b.x)<=3&&Math.abs(issuedOpen-b.open)<=3)return null;
            if(previousAt>=0&&tick-previousAt<250){if(tick<previousAt)clearSample();return null;}
            LiveBody p=previous;long elapsed=tick-previousAt;
            previous=b;previousAt=tick;
            if(p==null||elapsed>2000||p.side!=b.side||p.chartHeight!=b.chartHeight||
               Math.abs(p.x-b.x)>2||Math.abs(p.width-b.width)>2||Math.abs(p.open-b.open)>2||
               Math.abs(p.dynamic.level-b.dynamic.level)>1||p.dynamic.ordinal!=b.dynamic.ordinal)return null;
            double near=Math.max(2,Math.min(4,b.dynamic.tolerance*.08));
            double maxEarly=Math.max(4,Math.min(10,b.dynamic.tolerance*.20));
            if(!b.dynamic.rejected||p.dynamic.distance>near||p.dynamic.distance< -near||
                b.dynamic.distance>maxEarly||b.dynamic.distance<=p.dynamic.distance||
                b.side*(p.close-b.close)<1)return null;
            issuedX=b.x;issuedOpen=b.open;issuedAt=tick;clearSample();
            return new LiveEntry(instrument,b.side>0?"BUY":"SELL",e,tick);
        }
    }


    /** 15 seconds AFTER the original two-frame crossing. No asynchronous order
     * scheduling: only a newly captured, continuously valid same candle can
     * emit. A lost frame, context, marked level or direction cancels the setup. */
    public static final class DelayedTracker802 {
        public static final long DELAY_MS=15000L;
        private final CrossTracker799 early=new CrossTracker799();
        private LiveEntry pending;
        private LiveBody anchor;
        private long generation,lastTick;
        public synchronized boolean waiting(){return pending!=null;}
        public synchronized long remaining(long tick){return pending==null?0:Math.max(0,DELAY_MS-(tick-pending.tick));}
        private void cancel(){pending=null;anchor=null;lastTick=-1;}
        public synchronized LiveEntry observe(String pair,long epoch,long gen,long tick,LiveBody b) {
            if(pending!=null) {
                DynamicLevel level=b==null?null:b.continuation802;
                if(!pending.instrument.equals(pair)||pending.epoch!=epoch||generation!=gen||
                    tick<lastTick||tick-lastTick>MAX_FRAME_AGE_MS||
                    tick-pending.tick>DELAY_MS+MAX_FRAME_AGE_MS||
                    b==null||level==null||!level.rejected||level.ordinal<2||level.ordinal>5||
                    b.side!=anchor.side||level.side!=anchor.side||
                    b.chartHeight!=anchor.chartHeight||Math.abs(b.x-anchor.x)>2||
                    Math.abs(b.width-anchor.width)>2||Math.abs(b.open-anchor.open)>2||
                    Math.abs(level.level-anchor.dynamic.level)>1||level.ordinal!=anchor.dynamic.ordinal) {
                    cancel();
                    early.observe(pair,epoch,gen,tick,null);
                    return null;
                }
                // Duplicate observations never satisfy the final proof.
                if(tick==lastTick)return null;
                lastTick=tick;
                if(tick-pending.tick<DELAY_MS)return null;
                LiveEntry ready=new LiveEntry(pair,pending.side,epoch,tick);
                cancel();
                return ready;
            }
            LiveEntry candidate=early.observe(pair,epoch,gen,tick,b);
            if(candidate!=null&&b.dynamic.ordinal>=2&&b.dynamic.ordinal<=5) {
                pending=candidate;anchor=b;generation=gen;lastTick=tick;
            }
            return null;
        }
    }

    private static Bar readBar(int[] px,int w,int h,int start,int end,int side) {
        return readBar(px,w,h,start,end,side,3);
    }
    private static Bar readBar(int[] px,int w,int h,int start,int end,int side,int minFilled) {
        int top=h,bottom=-1,filled=0,run=0,best=0,bt=-1,bb=-1;
        int width=end-start+1;
        for(int y=0;y<h;y++){
            int n=0;
            for(int x=start;x<=end;x++)if(candleColor(px[y*w+x])==side)n++;
            if(n>0){top=Math.min(top,y);bottom=y;}
            if(n>=Math.ceil(width*.75)){filled++;run++;if(run>best){best=run;bb=y;bt=y-run+1;}}else run=0;
        }
        if(top<=0||bottom>=h-1||bottom-top<(minFilled==2?1:3)||bottom-top>h*.55||filled<minFilled)return null;
        return new Bar((start+end)/2,top,bottom,side,bt,bb);
    }

    /** A colored active-price badge is different from an ordinary grey axis label. */
    public static boolean isBlue(int r,int g,int b) {
        return r>=27 && r<=125 && g>=52 && g<=170 && b>=85 && b<=215
                && g-r>=7 && b-r>=23 && b-g>=7;
    }
    /** Locate the horizontal extent of the solid quote badge within its detected row band. */
    public static int[] findBadgeSpan(int[] pixels,int width,int height) {
        if(width<1 || height<1 || pixels==null || pixels.length!=width*height) return null;
        int left=-1,right=-1,supported=0;
        for(int x=0;x<width;x++) {
            int blue=0;
            for(int y=0;y<height;y++) {
                int c=pixels[y*width+x];
                if(isBlue((c>>>16)&255,(c>>>8)&255,c&255)) blue++;
            }
            if(blue*100>=height*35) {
                if(left<0)left=x;
                right=x+1;supported++;
            }
        }
        if(left<0 || right-left<8 || supported*100<(right-left)*50) return null;
        return new int[]{left,right};
    }
    /** Result of the geometry scan; no score is silently converted into a price. */
    public static final class BadgeDetection {
        public final int left,top,right,bottom,bands,candidates;
        BadgeDetection(int l,int t,int r,int b,int bands,int candidates) {
            left=l;top=t;right=r;bottom=b;this.bands=bands;this.candidates=candidates;
        }
        public boolean found(){return candidates==1 && right>left && bottom>top;}
    }
    /**
     * Scan a right-chart ROI in absolute screen coordinates. Unlike SA714, the
     * badge need not touch the frame edge: letterboxed Android captures and
     * broker insets are allowed. A line or two competing badges fail closed.
     */
    public static BadgeDetection findQuoteBadge(int[] argb,int roiW,int roiH,
            int xOffset,int yOffset,int frameW,int frameH) {
        if(argb==null||roiW<1||roiH<1||argb.length!=roiW*roiH||
                frameW<240||frameH<450)return new BadgeDetection(0,0,0,0,0,0);
        int minRow=Math.max(9,(int)(frameW*.047));
        int minHeight=Math.max(6,(int)(frameH*.007));
        int maxHeight=Math.max(minHeight+1,(int)(frameH*.041));
        int bridge=Math.max(2,(int)(frameH*.008));
        ArrayList<int[]> bands=new ArrayList<>();
        int first=-1,last=-1,goodRows=0;
        for(int y=0;y<roiH;y++){
            int blue=0;
            for(int x=0;x<roiW;x++){
                int c=argb[y*roiW+x];
                if(isBlue((c>>>16)&255,(c>>>8)&255,c&255))blue++;
            }
            if(blue<minRow)continue;
            if(first<0||y-last>bridge){
                if(first>=0)bands.add(new int[]{first,last+1,goodRows});
                first=y;goodRows=0;
            }
            last=y;goodRows++;
        }
        if(first>=0)bands.add(new int[]{first,last+1,goodRows});
        int[] accepted=null;int n=0;
        for(int[] band:bands){
            int bh=band[1]-band[0];
            if(bh<minHeight||bh>maxHeight||band[2]*100<bh*35)continue;
            int[] strip=new int[roiW*bh];
            System.arraycopy(argb,band[0]*roiW,strip,0,strip.length);
            int[] span=findBadgeSpan(strip,roiW,bh);
            if(span==null)continue;
            int bw=span[1]-span[0],x1=xOffset+span[0],x2=xOffset+span[1];
            // Permit side insets; reject chart interior and long horizontal lines.
            if(bw<Math.max(12,(int)(frameW*.052))||bw>frameW*.29||
                    x1<frameW*.63||x2<frameW*.83)continue;
            int fill=0;
            for(int y=0;y<bh;y++)for(int x=span[0];x<span[1];x++){
                int c=strip[y*roiW+x];
                if(isBlue((c>>>16)&255,(c>>>8)&255,c&255))fill++;
            }
            if(fill*100<bw*bh*34)continue;
            n++;
            accepted=new int[]{x1,yOffset+band[0],x2,yOffset+band[1]};
        }
        if(n!=1)return new BadgeDetection(0,0,0,0,bands.size(),n);
        return new BadgeDetection(accepted[0],accepted[1],accepted[2],accepted[3],bands.size(),n);
    }
    public static LiveBody findEarlyCandleCross800(int[] px,int w,int h,int badgeY,int rightLimit) {
        return findChartBody804(px,w,h,badgeY,rightLimit,0);
    }
    public static LiveBody findImpulseFrame804(int[] px,int w,int h,int badgeY,int rightLimit) {
        return findChartBody804(px,w,h,badgeY,rightLimit,1);
    }
    public static LiveBody findScaritaFrame805(int[] px,int w,int h,int badgeY,int rightLimit) {
        return findChartBody804(px,w,h,badgeY,rightLimit,2);
    }
    public static LiveBody findReversalFrame807(int[] px,int w,int h,int badgeY,int rightLimit) {
        return findChartBody804(px,w,h,badgeY,rightLimit,3);
    }
    public static LiveBody findStructureFrame808(int[] px,int w,int h,int badgeY,int rightLimit) {
        return findChartBody804(px,w,h,badgeY,rightLimit,4);
    }
    public static LiveBody findFreePullbackFrame813(int[] px,int w,int h,int badgeY,int rightLimit) {
        return findChartBody804(px,w,h,badgeY,rightLimit,5);
    }
    public static LiveBody findEarlyPullbackFrame814(int[] px,int w,int h,int badgeY,int rightLimit) {
        return findChartBody804(px,w,h,badgeY,rightLimit,6);
    }
    private static LiveBody findChartBody804(int[] px,int w,int h,int badgeY,int rightLimit,int mode) {
        if(px==null||w<240||h<100||px.length!=w*h)return null;
        int left=(int)(w*.40), right=Math.min((int)(w*.91),rightLimit);
        if(right<=left)return null;
        int start=-1,end=-1,side=0,lastStart=-1,lastEnd=-1,lastSide=0;
        for(int x=left;x<=right;x++){
            int green=0,red=0;
            if(x<right)for(int y=0;y<h;y++){
                int c=candleColor(px[y*w+x]);if(c>0)green++;else if(c<0)red++;
            }
            int minPixels=2;
            int dir=green>=minPixels&&green>2*red?1:red>=minPixels&&red>2*green?-1:0;
            if(dir==0||dir!=side){
                if(start>=0){lastStart=start;lastEnd=end;lastSide=side;start=-1;}
            }
            if(dir!=0){if(start<0)start=x;end=x;side=dir;}
        }
        if(lastStart<0)return null;
        int width=lastEnd-lastStart+1;
        if(width<Math.max(3,(int)(w*.005))||width>Math.max(18,(int)(w*.065))||
            lastEnd>=right-1)return null;
        int first=-1,last=-1,run=0,best=0,bestTop=-1,bestBottom=-1;
        for(int y=0;y<h;y++){
            int n=0;
            for(int x=lastStart;x<=lastEnd;x++)if(candleColor(px[y*w+x])==lastSide)n++;
            if(n>=Math.ceil(width*.8)){
                if(run==0)first=y;
                last=y;run++;
                if(run>best){best=run;bestTop=first;bestBottom=last;}
            }else run=0;
        }
        if(best<2||best>h*.35||bestTop<=0||bestBottom>=h-1)return null;
        int close=lastSide>0?bestTop:bestBottom, open=lastSide>0?bestBottom:bestTop;
        if(Math.abs(close-badgeY)>Math.max(5,h*.025))return null;
        int x=(lastStart+lastEnd)/2;
        ArrayList<Bar> bars=readClosedBars744(px,w,h,lastStart,lastEnd,mode>=3?2:3);
        Bar live=readBar(px,w,h,lastStart,lastEnd,lastSide,2);
        if(mode==4||mode==5||mode==6){
            bars=recoverStairBars806(px,w,h,bars,live,width);
            StructureCore808.Inspection inspection=mode==6?StructureCore808.inspectEarly814(bars,live,h):mode==5?StructureCore808.inspectFree813(bars,live,h):StructureCore808.inspect(bars,live,h);
            return new LiveBody(lastSide,x,width,open,close,h,null,rotationRun744(bars,live),false,null,null,null,null,null,inspection.setup,inspection.reason);
        }
        if(mode==3){
            bars=recoverStairBars806(px,w,h,bars,live,width);
            return new LiveBody(lastSide,x,width,open,close,h,null,rotationRun744(bars,live),false,null,null,null,null,ReversalCore807.detect(bars,live,h));
        }
        if(mode==2){
            bars=recoverStairBars806(px,w,h,bars,live,width);
            return new LiveBody(lastSide,x,width,open,close,h,null,rotationRun744(bars,live),false,null,null,null,ScaritaCore805.detect(bars,live,h));
        }
        if(mode==1)return new LiveBody(lastSide,x,width,open,close,h,null,rotationRun744(bars,live),false,null,null,
            ImpulseCore804.detect(bars,live,h));
        DynamicLevel level=live==null?null:earlyBodyCross800(bars,live,open,close,h);
        return new LiveBody(lastSide,x,width,open,close,h,level,rotationRun744(bars,live),
            level==null && referencePotential799(bars,live),
            live==null?null:bodyLevel802(bars,live,open,close,h,true),
            twoCandle803(bars,live));
    }



    /** L1 is the first closed candle of a same-colour run, L2 is live.
     * No wick, breakout, price distance or legacy strategy requirement. */
    public static final class TwoCandle803 {
        public final int side,referenceX,referenceTop,referenceBottom;
        TwoCandle803(int side,Bar first) {
            this.side=side;referenceX=first.x;referenceTop=first.bodyTop;referenceBottom=first.bodyBottom;
        }
    }
    static TwoCandle803 twoCandle803(java.util.List<Bar> bars,Bar live) {
        if(live==null||live.side==0||bars.size()<6)return null;
        int n=bars.size();
        Bar first=bars.get(n-1),older=bars.get(n-2);
        int gap=live.x-first.x;
        if(gap<3||first.side!=live.side||older.side!=-first.side)return null;
        // Need five readable preceding closed candles to define "moderate".
        int[] sizes=new int[5];
        Bar next=first;
        for(int i=0;i<5;i++) {
            Bar b=bars.get(n-2-i);
            int dx=next.x-b.x;
            if(b.side==0||dx<.65*gap||dx>1.5*gap||b.bodyBottom<=b.bodyTop)return null;
            sizes[i]=b.bodyBottom-b.bodyTop+1;next=b;
        }
        java.util.Arrays.sort(sizes);
        int body=first.bodyBottom-first.bodyTop+1;
        if(body<3||body>sizes[2]*1.5)return null;
        return new TwoCandle803(first.side,first);
    }

    /** Read actual M5 countdown from the axis crop, never the order expiry
     * or the wall clock. Two distinct consistent readings required. */
    public static final class CandleClock803 {
        private static final java.util.regex.Pattern TIMER=java.util.regex.Pattern.compile(
            "(?<![0-9:])([0-5]|0[0-5]):([0-5][0-9])(?![0-9:])");
        private String pair="";
        private long gen=-1,last=-1;
        private int remaining=-1,proof=0;
        public static Integer parseRemaining(String text) {
            if(text==null||!"M5".equals(AtlasIdentity801.parseTimeframe(text)))return null;
            var m=TIMER.matcher(text);Integer result=null;
            while(m.find()){
                int v=Integer.parseInt(m.group(1))*60+Integer.parseInt(m.group(2));
                if(v>300||result!=null)return null;
                result=v;
            }
            return result;
        }
        public synchronized void invalidate(){pair="";gen=-1;last=-1;remaining=-1;proof=0;}
        public synchronized void observe(String p,long g,long tick,Integer seconds) {
            if(p==null||p.isEmpty()||tick<0)return;
            if(!p.equals(pair)||g!=gen){invalidate();pair=p;gen=g;}
            if(tick<=last)return;
            if(seconds==null||seconds<0||seconds>300){last=tick;remaining=-1;proof=0;return;}
            long dt=tick-last;
            int decrease=remaining-seconds;
            boolean consistent=last>=0&&remaining>=0&&dt>=500&&dt<=3000&&
                decrease>=0&&Math.abs(decrease*1000L-dt)<=1100L;
            proof=consistent?Math.min(2,proof+1):1;
            remaining=seconds;last=tick;
        }
        /** Estimated elapsed time from the broker's integer countdown,
         * valid only on fresh frames. Quantization is at most about 1 s. */
        public synchronized long ageMs(String p,long g,long tick) {
            if(!pair.equals(p)||gen!=g||proof<2||tick-last<0||tick-last>2000L)return -1;
            return (300L-remaining)*1000L+tick-last;
        }
    }

    /** Strategy 1–2, one entry at the first fresh eligible frame in the
     * 8-second window. No stale signal or first sight after the window. */
    public static final class TwoTracker803 {
        public static final long ENTRY_MS=8000L, WINDOW_END_MS=9500L;
        private String pair="";
        private long epoch=-1,gen=-1,lastTick=-1,issuedAt=-1,previousAge=-1;
        private LiveBody previous;
        private boolean waiting;
        public synchronized boolean waiting(){return waiting;}
        public synchronized LiveEntry observe(String p,long e,long g,long tick,LiveBody b,long age) {
            if(p==null||p.isEmpty()){clear();pair="";return null;}
            if(!p.equals(pair)||epoch!=e||gen!=g){clear();pair=p;epoch=e;gen=g;}
            if(issuedAt>=0&&tick-issuedAt<300000L){waiting=false;return null;}
            if(b==null||b.two803==null||age<0||age>WINDOW_END_MS){previous=null;lastTick=-1;previousAge=-1;waiting=false;return null;}
            if(tick<=lastTick)return null;
            LiveBody prior=previous;long delta=tick-lastTick,priorAge=previousAge;
            previous=b;lastTick=tick;previousAge=age;waiting=age<ENTRY_MS;
            if(prior==null||delta>2000L||prior.side!=b.side||prior.chartHeight!=b.chartHeight||
                Math.abs(prior.x-b.x)>2||Math.abs(prior.open-b.open)>2||
                Math.abs(prior.two803.referenceX-b.two803.referenceX)>2||
                Math.abs(prior.two803.referenceTop-b.two803.referenceTop)>2||
                Math.abs(prior.two803.referenceBottom-b.two803.referenceBottom)>2)return null;
            // Do not start a signal after 8 s: the preceding compatible
            // observation must itself have occurred before the entry window.
            if(age<ENTRY_MS||priorAge>=ENTRY_MS||priorAge<0||Math.abs((age-priorAge)-delta)>1200L)return null;
            issuedAt=tick;waiting=false;return new LiveEntry(p,b.side>0?"BUY":"SELL",e,tick);
        }
        private void clear(){previous=null;lastTick=-1;issuedAt=-1;previousAge=-1;waiting=false;}
    }

    /** Hold a verified setup only while fresh and for at most 60s after the scan. */
    public static boolean keepWatching(long now,long deadline,long observed,boolean sameSetup) {
        return sameSetup && observed>0 && now-observed>=0 && now-observed<=MAX_FRAME_AGE_MS
            && now>=deadline && now-deadline<MAX_WATCH_MS;
    }
}
