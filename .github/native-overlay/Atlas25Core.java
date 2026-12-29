package com.scalpatlas.app;
import java.util.ArrayList;
/** Pure optical ATLAS 1–2 marked-level detector. No broker or Android dependency. */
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
            this.side=side;this.x=x;this.width=width;this.open=open;this.close=close;this.chartHeight=chartHeight;this.dynamic=dynamic;this.rotationRun744=run;this.referenceWatch799=referenceWatch;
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
        DynamicLevel(int side,double level,double tolerance,double distance,boolean rejected){
            this.side=side;this.level=level;this.tolerance=tolerance;this.distance=distance;this.rejected=rejected;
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
        ArrayList<Bar> bars=new ArrayList<>();
        int start=-1,end=-1,dir=0;
        int liveWidth=liveEnd-liveStart+1;
        for(int x=(int)(w*.06);x<=liveStart;x++){
            int green=0,red=0;
            if(x<liveStart)for(int y=0;y<h;y++){
                int color=candleColor(px[y*w+x]);if(color>0)green++;else if(color<0)red++;
            }
            int next=green>=3&&green>2*red?1:red>=3&&red>2*green?-1:0;
            if(start>=0&&(next==0||next!=dir)){
                int width=end-start+1;
                if(width>=Math.max(3,liveWidth*.55)&&width<=liveWidth*1.7){
                    Bar b=readBar(px,w,h,start,end,dir);
                    if(b!=null)bars.add(b);
                }
                start=-1;
            }
            if(next!=0){if(start<0)start=x;end=x;dir=next;}
        }
        return bars;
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
    /** The marked level is the CLOSE of reference candle 1's BODY, not
     * its wick. Candle 1 must start an isolated same-colour sequence after
     * an opposite-colour candle. Candle 2 must cross in the same direction.
     * Reject a gap, a later candle, an unclear trend or an already late entry. */
    static DynamicLevel firstBodyCross799(java.util.List<Bar> bars,Bar live,int open,int close,int h) {
        if(bars.size()<3||live==null||h<=0||live.side==0||live.top<0||live.bottom>=h||
            live.top>Math.min(open,close)||live.bottom<Math.max(open,close)||live.side*(open-close)<=0)return null;
        int side=live.side,n=bars.size();
        Bar reference=bars.get(n-1), before=bars.get(n-2);
        int gap=live.x-reference.x, prior=reference.x-before.x;
        if(gap<3||prior<.65*gap||prior>1.5*gap||reference.side!=side||before.side!=-side)return null;

        // Direction must continue a prior directional move across a short
        // opposite-colour pullback; candle #1's close must extend that move.
        int level=side>0?reference.bodyTop:reference.bodyBottom;
        int earlierClose=Integer.MIN_VALUE;
        for(int i=n-3;i>=Math.max(0,n-5);i--){
            Bar a=bars.get(i),next=bars.get(i+1);
            int dx=next.x-a.x;
            if(dx<.65*gap||dx>1.5*gap)break;
            if(a.side==side){earlierClose=side>0?a.bodyTop:a.bodyBottom;break;}
            if(a.side!=-side)break;
        }
        if(earlierClose==Integer.MIN_VALUE||side*(earlierClose-level)<2)return null;
        double typical=Math.max(2,reference.bodyBottom-reference.bodyTop+1);
        // Keep the approved wick criterion on candle #1: upper BUY,
        // lower SELL. Candle #2 does not need to form a new wick.
        int referenceWick=side>0?reference.bodyTop-reference.top:reference.bottom-reference.bodyBottom;
        if(referenceWick<Math.max(3,typical*.15))return null;
        double near=Math.max(2,Math.min(4,typical*.08));
        double maxEarly=Math.max(4,Math.min(10,typical*.20));
        // Open must be anchored to the marked level. A gap or a close far
        // beyond it is not evidence that we witnessed the crossing live.
        if(Math.abs(open-level)>near)return null;
        double distance=side*(level-close);
        if(distance< -near||distance>maxEarly)return null;
        return new DynamicLevel(side,level,typical,distance,distance>=2);
    }

    /** Read-only watch on a potential reference candle #1. It is not
     * closed yet and therefore can never authorize a gesture. */
    static boolean referencePotential799(java.util.List<Bar> bars,Bar first) {
        if(bars.size()<2||first==null||first.side==0)return false;
        int n=bars.size(),side=first.side,level=side>0?first.bodyTop:first.bodyBottom;
        Bar prior=bars.get(n-1);
        int gap=first.x-prior.x;
        if(gap<3||prior.side!=-side)return false;
        for(int i=n-2;i>=Math.max(0,n-4);i--){
            Bar a=bars.get(i),next=bars.get(i+1);
            int dx=next.x-a.x;
            if(dx<.65*gap||dx>1.5*gap)return false;
            if(a.side==side) {
                int earlierClose=side>0?a.bodyTop:a.bodyBottom;
                double typical=Math.max(2,first.bodyBottom-first.bodyTop+1);
                int wick=side>0?first.bodyTop-first.top:first.bottom-first.bodyBottom;
                return side*(earlierClose-level)>=2 && wick>=Math.max(3,typical*.15);
            }
            if(a.side!=-side)return false;
        }
        return false;
    }

    /** Two fresh, compatible frames of the SAME candle #2. The first is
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
               Math.abs(p.dynamic.level-b.dynamic.level)>1)return null;
            double near=Math.max(2,Math.min(4,b.dynamic.tolerance*.08));
            double maxEarly=Math.max(4,Math.min(10,b.dynamic.tolerance*.20));
            if(!b.dynamic.rejected||p.dynamic.distance>near||p.dynamic.distance< -near||
                b.dynamic.distance>maxEarly||b.dynamic.distance<=p.dynamic.distance||
                b.side*(p.close-b.close)<1)return null;
            issuedX=b.x;issuedOpen=b.open;issuedAt=tick;clearSample();
            return new LiveEntry(instrument,b.side>0?"BUY":"SELL",e,tick);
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
    public static LiveBody findSecondCandleCross799(int[] px,int w,int h,int badgeY,int rightLimit) {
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
        ArrayList<Bar> bars=readClosedBars744(px,w,h,lastStart,lastEnd);
        Bar live=readBar(px,w,h,lastStart,lastEnd,lastSide,2);
        DynamicLevel level=live==null?null:firstBodyCross799(bars,live,open,close,h);
        return new LiveBody(lastSide,x,width,open,close,h,level,rotationRun744(bars,live),
            level==null && referencePotential799(bars,live));
    }


    /** Hold a verified setup only while fresh and for at most 60s after the scan. */
    public static boolean keepWatching(long now,long deadline,long observed,boolean sameSetup) {
        return sameSetup && observed>0 && now-observed>=0 && now-observed<=MAX_FRAME_AGE_MS
            && now>=deadline && now-deadline<MAX_WATCH_MS;
    }
}
