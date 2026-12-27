package ro.atlasone.demo;

import java.util.*;

// Uses only chart pixels; rejects horizontal lines, labels and oversized clusters.
public final class CandleReader {
    private static int color(int rgb) {
        int r=(rgb>>16)&255,g=(rgb>>8)&255,b=rgb&255;
        if(g>=85&&g-r>=35&&g-b>=20)return 1;
        if(r>=105&&r-g>=45&&r-b>=25)return -1;
        return 0;
    }
    public static List<Rules.Candle> read(int[] rgb,int w,int h) {
        List<Rules.Candle> out=new ArrayList<>();
        if(w<80||h<80||rgb.length!=w*h)return out;
        // Suppress long horizontal lines before segmenting candle columns.
        boolean[] skip=new boolean[h];
        for(int y=0;y<h;y++){int r=0,g=0;for(int x=0;x<w;x++){int c=color(rgb[y*w+x]);if(c>0)g++;if(c<0)r++;}skip[y]=Math.max(r,g)>w*.28;}
        int[] count=new int[w];
        for(int x=0;x<w;x++)for(int y=0;y<h;y++)if(!skip[y]&&color(rgb[y*w+x])!=0)count[x]++;
        for(int x=0;x<w;) {
            if(count[x]<2){x++;continue;}
            int l=x;while(x<w&&count[x]>=2)x++;int r=x-1,span=r-l+1;
            if(span<3||span>Math.max(14,w/18))continue;
            int reds=0,greens=0;
            for(int y=0;y<h;y++)if(!skip[y])for(int j=l;j<=r;j++){int c=color(rgb[y*w+j]);if(c>0)greens++;if(c<0)reds++;}
            boolean green=greens>reds;int target=green?1:-1;
            if(Math.min(reds,greens)*3>Math.max(reds,greens))continue;
            int top=h,bottom=-1,bt=h,bb=-1;
            int threshold=Math.max(2,(int)Math.ceil(span*.60));
            for(int y=0;y<h;y++){
                if(skip[y])continue;
                int row=0;for(int j=l;j<=r;j++)if(color(rgb[y*w+j])==target)row++;
                if(row>0){top=Math.min(top,y);bottom=y;}
                if(row>=threshold){bt=Math.min(bt,y);bb=y;}
            }
            if(bottom-top<5||bottom-top>h*.55||bt>bb||bt==0||bb>=h-1)continue;
            // Do not infer a wick from disconnected marks of the same colour.
            int missing=0;for(int y=top;y<=bottom;y++){
                boolean present=skip[y];for(int j=l;j<=r&&!present;j++)present=color(rgb[y*w+j])==target;
                if(!present)missing++;
            }
            if(missing>Math.max(2,(bottom-top)/8))continue;
            out.add(new Rules.Candle((l+r)/2,top,bottom,bt,bb,green));
        }
        // The last four must lie on plausibly evenly spaced candle columns.
        if(out.size()>=4){
            int n=out.size(),d1=out.get(n-3).x-out.get(n-4).x,d2=out.get(n-2).x-out.get(n-3).x,d3=out.get(n-1).x-out.get(n-2).x;
            int min=Math.min(d1,Math.min(d2,d3)),max=Math.max(d1,Math.max(d2,d3));
            if(min<4||max>min*1.6)return Collections.emptyList();
        }
        return out;
    }
}
