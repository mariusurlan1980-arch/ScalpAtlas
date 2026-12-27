package ro.atlasone.demo;

import android.content.*;
import android.graphics.Bitmap;
import android.media.*;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import java.nio.*;
import java.util.concurrent.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class ClipRecorder {
    private MediaCodec codec; private MediaMuxer mux; private android.os.ParcelFileDescriptor fd;
    private Uri uri; private int w,h,track=-1; private boolean muxStarted,failed; private long begin=-1,lastPts=-1;
    private final Context context;
    ClipRecorder(Context c){context=c;}
    boolean start(int width,int height) {
        try {
            w=Math.max(2,((int)Math.min(480,width)/2)*2);
            h=Math.max(2,((int)(w*(double)height/width)/2)*2);
            MediaFormat f=MediaFormat.createVideoFormat("video/avc",w,h);
            f.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
            f.setInteger(MediaFormat.KEY_BIT_RATE,1_000_000);
            f.setInteger(MediaFormat.KEY_FRAME_RATE,2);
            f.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);
            codec=MediaCodec.createEncoderByType("video/avc");
            codec.configure(f,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
            ContentValues v=new ContentValues();
            v.put(MediaStore.Video.Media.DISPLAY_NAME,"AtlasOne_"+new SimpleDateFormat("yyyyMMdd_HHmmss",Locale.ROOT).format(new Date())+".mp4");
            v.put(MediaStore.Video.Media.MIME_TYPE,"video/mp4");
            v.put(MediaStore.Video.Media.RELATIVE_PATH,Environment.DIRECTORY_MOVIES+"/AtlasOne");
            v.put(MediaStore.Video.Media.IS_PENDING,1);
            uri=context.getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,v);
            if(uri==null)throw new IllegalStateException("MediaStore");
            fd=context.getContentResolver().openFileDescriptor(uri,"rw");
            if(fd==null)throw new IllegalStateException("Descriptor");
            mux=new MediaMuxer(fd.getFileDescriptor(),MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            return true;
        }catch(Exception e){failed=true;finish(false);return false;}
    }
    boolean frame(Bitmap bmp,long ms){
        if(codec==null||failed)return false;
        Bitmap scaled=null;
        try{
            int id=codec.dequeueInputBuffer(15_000);
            if(id<0){drain(false);return true;}
            android.media.Image img=codec.getInputImage(id);
            if(img==null)throw new IllegalStateException("YUV input unavailable");
            scaled=Bitmap.createScaledBitmap(bmp,w,h,true);
            int[] p=new int[w*h];scaled.getPixels(p,0,w,0,0,w,h);
            android.media.Image.Plane[] planes=img.getPlanes();
            for(int y=0;y<h;y++)for(int x=0;x<w;x++){
                int c=p[y*w+x],r=(c>>16)&255,g=(c>>8)&255,b=c&255;
                put(planes[0],x,y,clip(((66*r+129*g+25*b+128)>>8)+16));
                if((x&1)==0&&(y&1)==0){
                    put(planes[1],x/2,y/2,clip(((-38*r-74*g+112*b+128)>>8)+128));
                    put(planes[2],x/2,y/2,clip(((112*r-94*g-18*b+128)>>8)+128));
                }
            }
            if(begin<0)begin=ms;
            long pts=Math.max(lastPts+1,(ms-begin)*1000); lastPts=pts;
            codec.queueInputBuffer(id,0,w*h*3/2,pts,0);
            drain(false);
            return true;
        }catch(Exception e){failed=true;return false;}finally{if(scaled!=null&&scaled!=bmp)scaled.recycle();}
    }
    private static int clip(int v){return Math.max(0,Math.min(255,v));}
    private static void put(android.media.Image.Plane p,int x,int y,int v){
        ByteBuffer b=p.getBuffer();int index=y*p.getRowStride()+x*p.getPixelStride();
        if(index>=b.limit())throw new IllegalStateException("Plane bounds");b.put(index,(byte)v);
    }
    private void drain(boolean end){
        MediaCodec.BufferInfo i=new MediaCodec.BufferInfo();int retries=0;
        while(true){
            int id=codec.dequeueOutputBuffer(i,end?10_000:0);
            if(id==MediaCodec.INFO_TRY_AGAIN_LATER){if(!end||++retries>80)return;continue;}
            if(id==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){track=mux.addTrack(codec.getOutputFormat());mux.start();muxStarted=true;continue;}
            if(id<0)continue;
            ByteBuffer b=codec.getOutputBuffer(id);
            if(b!=null&&i.size>0&&(i.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0&&muxStarted){b.position(i.offset);b.limit(i.offset+i.size);mux.writeSampleData(track,b,i);}
            boolean eos=(i.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;codec.releaseOutputBuffer(id,false);if(eos)return;
        }
    }
    String finish(boolean keep){
        boolean valid=keep&&!failed;
        try {if(codec!=null&&valid){int id=codec.dequeueInputBuffer(25_000);if(id>=0){codec.queueInputBuffer(id,0,0,Math.max(0,lastPts+1),MediaCodec.BUFFER_FLAG_END_OF_STREAM);drain(true);}else valid=false;}}catch(Exception e){valid=false;}
        if(codec!=null){try{codec.stop();}catch(Exception ignored){}try{codec.release();}catch(Exception ignored){}codec=null;}
        if(mux!=null){try{if(muxStarted)mux.stop();else valid=false;}catch(Exception e){valid=false;}try{mux.release();}catch(Exception ignored){}mux=null;}
        if(fd!=null){try{fd.close();}catch(Exception ignored){}fd=null;}
        if(uri!=null){
            try{if(valid){ContentValues v=new ContentValues();v.put(MediaStore.Video.Media.IS_PENDING,0);context.getContentResolver().update(uri,v,null,null);}
            else context.getContentResolver().delete(uri,null,null);}catch(Exception e){valid=false;}
            uri=null;
        }
        return valid?"VIDEO SALVAT":"VIDEO INDISPONIBIL";
    }
}
