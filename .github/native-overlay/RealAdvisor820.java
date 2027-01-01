package com.scalpatlas.app;

/** Read-only pattern observer. It has no broker or order API. */
public final class RealAdvisor820 {
    public static final long SIGNAL_MS=2500, SCAN_MS=5_000, WATCH_MS=300_000;
    private StructureCore808.EarlyTracker814 tracker=new StructureCore808.EarlyTracker814();
    private final StructureCore808.AdvancedRotation817 rotation=new StructureCore808.AdvancedRotation817();
    private Atlas25Core.LiveEntry pending;
    private Atlas25Core.LiveBody original;
    private long stamp=-1,lastTick=-1,lastSource=-1,epoch=-1,generation=-1,watchAt=-1;
    private String pair="", state="ANALIZĂ ÎN CURS", side="";
    private boolean prepare, alerted;
    private long signalUntil=-1;
    public synchronized void reset(){
        tracker=new StructureCore808.EarlyTracker814();rotation.reset();pending=null;original=null;
        stamp=lastTick=lastSource=watchAt=-1;pair="";epoch=generation=-1;prepare=alerted=false;side="";signalUntil=-1;state="ANALIZĂ ÎN CURS";
    }
    public synchronized String state(){return state;}
    public synchronized boolean preparing(){return prepare;}
    public synchronized boolean freshPreparing(long now){return prepare&&lastTick>=0&&now>=lastTick&&now-lastTick<=StructureCore808.FRESH_MS;}
    public synchronized boolean alerted(){return alerted;}
    public synchronized String signal(long now){return alerted&&now<=signalUntil?side:"";}
    public synchronized boolean rotate(String p,long e,long g,long now,long scanStarted){
        if(alerted||pending!=null||!p.equals(pair)||e!=epoch||g!=generation)return false;
        if(prepare&&watchAt>=0&&now>=lastTick&&now-lastTick<=StructureCore808.FRESH_MS&&now-scanStarted<WATCH_MS)return false;
        return now-scanStarted>=SCAN_MS;
    }
    public synchronized String observe(String p,long e,long g,long tick,long source,long now,Atlas25Core.LiveBody body, boolean valid){
        if(!valid||p==null||p.isBlank()||source<=0||tick<0||now-tick<0||now-tick>1250){
            // Fail closed on identity loss. Already emitted alerts stay paused until explicit resume.
            if(!alerted)reset();else signalUntil=-1;
            return "";
        }
        if(alerted)return "";
        if(!p.equals(pair)||e!=epoch||g!=generation){ reset();pair=p;epoch=e;generation=g; }
        if(tick<=lastTick||source<=lastSource)return "";
        lastTick=tick;lastSource=source;
        final String reason=body==null?"CADRE/LUMÂNĂRI NECITITE":body.structureReason812;
        final StructureCore808.Setup model=body==null?null:body.structure808;
        final boolean advanced=body!=null&&model==null&&reason.startsWith("L3+");
        final boolean unreadable=body==null||reason.startsWith("CADRE/")||reason.startsWith("DISTANȚĂ LUMÂNĂRI")||reason.startsWith("SERIE LUMÂNĂRI");
        rotation.observe(p,e,g,tick,source,body==null?0:body.side,advanced,unreadable);
        if(pending!=null){
            Atlas25Core.LiveEntry verified=StructureCore808.recheckEarly814(pending,original,stamp,body,source,tick,now);
            pending=null;original=null;stamp=-1;
            if(verified!=null){ alerted=true; prepare=false; side=verified.side;signalUntil=now+SIGNAL_MS;state="MODEL L2 DETECTAT";return side; }
            prepare=false;state="REVERIFICARE ANULATĂ";return "";
        }
        Atlas25Core.LiveEntry entry=tracker.observe(p,e,g,tick,body);
        prepare=model!=null&&model.confirmable&&tracker.waiting();
        if(prepare){watchAt=tick;state="PREGĂTEȘTE-TE • POSIBIL SEMNAL";} else {watchAt=-1;state=reason;}
        if(entry!=null){ pending=entry;original=body;stamp=source;prepare=true;state="PREGĂTEȘTE-TE • REVERIFICARE"; }
        return "";
    }
}
