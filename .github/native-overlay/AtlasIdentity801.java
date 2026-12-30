package com.scalpatlas.app;

import java.util.regex.Pattern;

/** Read-only chart readiness. Pair is supplied by the existing verified
 * accessibility reader, TF by visible pixels. Never executes an order. */
public final class AtlasIdentity801 {
    private String pair="";
    private long generation=-1, pairAt=-1, tfAt=-1;
    private int pairReads=0, tfReads=0;
    private String timeframe="";
    public static final long PAIR_MAX_AGE_MS=3500, TF_MAX_AGE_MS=6500;
    private static final long MIN_DISTINCT_MS=500;
    private static final Pattern TF=Pattern.compile("(?i)(?<![A-Z0-9])M\\s*(5|10|15)(?![A-Z0-9])");

    private void scope(String expected,long gen) {
        if(!pair.equals(expected)||generation!=gen){
            pair=expected; generation=gen; pairAt=tfAt=-1;
            pairReads=tfReads=0; timeframe="";
        }
    }
    /** Returns true only for a NEW independently observed valid semantic read. */
    public synchronized boolean observePair(String expected,String visible,long gen,long tick,boolean demo,int payout){
        if(expected==null||expected.isEmpty()||tick<0)return false;
        scope(expected,gen);
        if(!demo||payout!=92||!expected.equals(visible)){
            pairAt=tfAt=-1;pairReads=tfReads=0;timeframe="";return false;
        }
        if(pairAt>=0&&tick-pairAt<MIN_DISTINCT_MS)return false;
        pairReads=pairAt>=0&&tick-pairAt<=PAIR_MAX_AGE_MS?Math.min(2,pairReads+1):1;
        pairAt=tick;
        return true;
    }
    /** Counts distinct CAPTURE times, not callbacks or duplicate OCR passes. */
    public synchronized boolean observeTf(String expected,long gen,long captured,String observed){
        if(expected==null||!pair.equals(expected)||generation!=gen||pairReads<1||captured<0)return false;
        if(!"M5".equals(observed)&&!"M10".equals(observed)&&!"M15".equals(observed))return false;
        if(tfAt>=0&&captured<tfAt)return false;
        if(tfAt>=0&&captured==tfAt){
            if(!timeframe.equals(observed)){timeframe="";tfReads=0;}
            return false;
        }
        if(tfAt>=0&&captured-tfAt<MIN_DISTINCT_MS)return false;
        tfReads=observed.equals(timeframe)&&tfAt>=0&&captured-tfAt<=TF_MAX_AGE_MS?Math.min(2,tfReads+1):1;
        timeframe=observed;tfAt=captured;
        return true;
    }
    public synchronized boolean pairReady(String expected,long gen,long now){
        return pair.equals(expected)&&generation==gen&&pairReads>=2&&now-pairAt>=0&&now-pairAt<=PAIR_MAX_AGE_MS;
    }
    public synchronized boolean m5Ready(String expected,long gen,long now){
        return pair.equals(expected)&&generation==gen&&tfReads>=2&&"M5".equals(timeframe)&&now-tfAt>=0&&now-tfAt<=TF_MAX_AGE_MS;
    }
    public synchronized boolean ready(String expected,long gen,long now){
        return pairReady(expected,gen,now)&&m5Ready(expected,gen,now);
    }
    public synchronized void invalidate(){pair="";generation=-1;pairAt=tfAt=-1;pairReads=tfReads=0;timeframe="";}
    /** Exact M5/M10/M15 only; never guess that OCR 'MS' means M5. */
    public static String parseTimeframe(String text){
        if(text==null)return null;
        var m=TF.matcher(text);String result=null;
        while(m.find()){
            String found="M"+m.group(1);
            if(result!=null&&!result.equals(found))return null;
            result=found;
        }
        return result;
    }
    /** Timeframe label is immediately left of the visible price badge;
     * crop is only the right chart axis near the live price, never buttons. */
    public static int[] crop(int w,int h,int quoteRight,int quoteY){
        if(w<240||h<450||quoteRight<w*.83||quoteRight>w||quoteY<h*.17||quoteY>h*.66)return null;
        int left=Math.max(0,quoteRight-(int)(w*.28));
        int right=Math.min(w,quoteRight-(int)(w*.13));
        int top=Math.max(0,quoteY-(int)(h*.039));
        int bottom=Math.min(h,quoteY+(int)(h*.028));
        if(right-left<20||bottom-top<20)return null;
        return new int[]{left,top,right,bottom};
    }
}
