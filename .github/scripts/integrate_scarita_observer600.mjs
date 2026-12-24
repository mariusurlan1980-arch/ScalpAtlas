import {readFileSync,writeFileSync} from "node:fs";
import {Script} from "node:vm";
// SA709: three or more consecutive trend candles, one closed shallow retracement.
// SA712: reject a deep retreat (including wicks); require a substantial but still early recovery.
function cleanCandlePattern709(bars,w,h) {
  if(!Array.isArray(bars)||bars.length<4||!Number.isFinite(w)||!Number.isFinite(h)||w<150||h<100)return null;
  const recent=bars.slice(-31),median=a=>{const b=[...a].sort((x,y)=>x-y);return b[Math.floor(b.length/2)];};
  if(!recent.every((c,i,a)=>c&&[c.x,c.open,c.close,c.high,c.low,c.width].every(Number.isFinite)&&
    c.width>=3&&c.x>=0&&c.x<=w&&c.high<=0&&c.low>=-h&&c.high>=Math.max(c.open,c.close)&&
    c.low<=Math.min(c.open,c.close)&&c.high>c.low&&(i===0||c.x>a[i-1].x)))return null;
  const spacing=median(recent.slice(1).map((b,i)=>b.x-recent[i].x));
  if(spacing<3||spacing>w*.09)return null;
  let start=0;
  for(let i=1;i<recent.length;i++)if(Math.abs(recent[i].x-recent[i-1].x-spacing)>Math.max(1.7,spacing*.18))start=i;
  const a=recent.slice(start),live=a.at(-1),closed=a.slice(0,-1);
  if(a.length<4)return null;
  const color=c=>Math.abs(c.close-c.open)>=2?Math.sign(c.close-c.open):0;
  const body=c=>Math.abs(c.close-c.open);
  const impulse=(end,d)=>{
    let i=end;
    while(i>=0&&color(closed[i])===d&&body(closed[i])>=3)i--;
    const run=closed.slice(i+1,end+1);
    if(run.length<3||!run.slice(1).every((c,j)=>d*(c.close-run[j].close)>0))return null;
    return {run,ref:median(run.map(body)),net:d*(run.at(-1).close-run[0].open)};
  };
  const shallow=(p,r,d)=>{
    if(!p||p.net<=0||p.ref<=0)return null;
    const lastTrend=p.run.at(-1),extreme=d===1?r.low:r.high;
    const depth=Math.max(0,d*(lastTrend.close-extreme));
    const contiguous=Math.abs(r.open-lastTrend.close)<=Math.max(2,.15*p.ref);
    return {bodyRatio:body(r)/p.ref,depthRatio:depth/p.net,
      valid:contiguous&&body(r)<=.65*p.ref&&depth<=.30*p.net&&depth<=1.15*p.ref&&
        d*(r.close-p.run[0].open)>0};
  };
  const last=closed.at(-1),d=-color(last);
  if(d){
    const p=impulse(closed.length-2,d),r=shallow(p,last,d);
    if(r){
      const trend=d===1?'UP':'DOWN',side=d===1?'BUY':'SELL';
      const base={mode:'CLEAN_CANDLE_709',trend,run:p.run.length,formingX:live.x/w,formingOpen:live.open/h,
        chartWidth712:w,chartHeight712:h,previous:d===1?'SELL':'BUY',
        shallow712:r.valid,retraceBodyRatio712:r.bodyRatio,retraceDepthRatio712:r.depthRatio};
      if(!r.valid)return {...base,phase:'REJECT',side:'NONE',reason712:'DEEP_PULLBACK'};
      if(Math.abs(live.open-last.close)>Math.max(2,.15*p.ref))return {...base,phase:'REJECT',side:'NONE',reason712:'GAP'};
      const size=body(live),maxEarly=Math.max(3,.75*p.ref),minRecovery=Math.max(3,.40*p.ref,.80*body(last));
      const recovery=d*(live.close-last.close)/body(last);
      const adverse=d===1?last.low-live.low:live.high-last.high;
      const cleanBody=size/(live.high-live.low)>=.50;
      const aligned=color(live)===d;
      const phase=aligned&&size>maxEarly?'LATE':
        aligned&&size>=minRecovery&&recovery>=.80&&cleanBody&&adverse<=Math.max(1,.10*p.ref)?'ENTRY':'WATCH';
      return {...base,phase,side:phase==='ENTRY'?side:'NONE',bodyPx:size,recovery712:recovery};
    }
  }
  // The opposite candle is still forming: watch only while it remains shallow.
  const trend=-color(live),p=trend?impulse(closed.length-1,trend):null;
  const r=trend?shallow(p,live,trend):null;
  if(r)return {mode:'CLEAN_CANDLE_709',trend:trend===1?'UP':'DOWN',phase:r.valid?'WATCH':'REJECT',side:'NONE',run:p.run.length,
    shallow712:r.valid,retraceBodyRatio712:r.bodyRatio,retraceDepthRatio712:r.depthRatio,reason712:r.valid?'':'DEEP_PULLBACK'};
  return null;
}
// SA702: the completed-candle structure, not the live candle colour, chooses direction.
function breakoutLocalEvidence(bars,w,h){
  if(!Array.isArray(bars)||bars.length<21||!Number.isFinite(w)||!Number.isFinite(h)||!(w>0&&h>0))return null;
  const recent=bars.slice(-31);
  if(!recent.every((c,i,a)=>c&&[c.open,c.close,c.high,c.low,c.x].every(Number.isFinite)&&
    c.high>=Math.max(c.open,c.close)&&c.low<=Math.min(c.open,c.close)&&c.high>c.low&&
    c.x>=0&&c.x<=w&&c.high<=0&&c.low>=-h&&(i===0||c.x>a[i-1].x)))return null;
  const closed=recent.slice(0,-1),l=recent.at(-1),n=closed.length;
  const median=a=>{const s=[...a].sort((a,b)=>a-b),i=Math.floor(s.length/2);return s.length%2?s[i]:(s[i-1]+s[i])/2;};
  const reference=median(closed.map(c=>Math.abs(c.close-c.open)));
  // Retain completed bar geometry to re-anchor display-only history after scrolling/zooming.
  const history702=closed.slice(-12).map(c=>[c.x/w,-c.open/h,-c.close/h,-c.high/h,-c.low/h]);
  const neutral={trend:'NONE',side:'NONE',history702,closedCount702:n};
  if(!(reference>0))return neutral;
  const tolerance=Math.max(.5,reference*.12), highs=[],lows=[];
  for(let i=2;i<n-2;i++){
    const c=closed[i],before=closed.slice(i-2,i),after=closed.slice(i+1,i+3);
    if(before.every(b=>c.high>=b.high)&&after.every(b=>c.high>b.high))highs.push({i,v:c.high});
    if(before.every(b=>c.low<=b.low)&&after.every(b=>c.low<b.low))lows.push({i,v:c.low});
  }
  if(highs.length<2||lows.length<2)return neutral;
  const [h1,h2]=highs.slice(-2),[l1,l2]=lows.slice(-2);
  const drift=median(closed.slice(-Math.floor(n/3)).map(c=>c.close))-median(closed.slice(0,Math.floor(n/3)).map(c=>c.close));
  const up=h2.v-h1.v>tolerance&&l2.v-l1.v>tolerance&&drift>tolerance;
  const down=h1.v-h2.v>tolerance&&l1.v-l2.v>tolerance&&drift<-tolerance;
  if(!up&&!down)return neutral;
  const d=up?1:-1, pivot=up?h2:l2, older=up?h1:l1;
  const v=pivot.v, pullback=closed.slice(pivot.i+1);
  const pullbackDepth=d===1?v-Math.min(...pullback.map(c=>c.low)):Math.max(...pullback.map(c=>c.high))-v;
  // Pullback must be visible historically; never resurrect a level already crossed on a closed bar.
  if(pullback.length<2||pullbackDepth<Math.max(1,reference*.6)||pullback.some(c=>d*(c.close-v)>tolerance))return neutral;
  const body=l.close-l.open,departure=d*(l.close-v),startDistance=d*(l.open-v);
  const minDeparture=Math.max(.5,.10*reference),maxDeparture=Math.max(2,.50*reference);
  const nearStart=Math.abs(startDistance)<=Math.max(3,reference*1.5)&&startDistance<=.5;
  const ratio=Math.abs(body)/(l.high-l.low),crossed=departure>=minDeparture,late=crossed&&departure>maxDeparture;
  const nearLine=nearStart&&crossed&&!late;
  const side=nearLine&&Math.sign(body)===d&&ratio>=.55?(d===1?'BUY':'SELL'):'NONE';
  const t=Math.max(.5,.10*reference);
  if(-(v+t)/h<0||-(v-t)/h>1)return neutral;
  return {breakout601:true,singleLine616:true,simple632:true,impuls648:true,trend702:true,
    earlyLine650:true,nearLine650:nearLine,trend:d===1?'UP':'DOWN',side,
    late617:late,mode644:'ATLAS_TREND_702',formingClose649:l.close/h,
    departure650:departure/h,maxDeparture650:maxDeparture/h,
    approach701:nearStart&&departure<=0&&departure>=-Math.max(3,reference*1.5),
    minDeparture701:minDeparture/h,formingOpen701:l.open/h,formingX701:l.x/w,
    history702,closedCount702:n,diagonal702:[closed[older.i].x/w,-older.v/h,closed[pivot.i].x/w,-v/h],
    level:{left:closed[pivot.i].x/w,right:l.x/w,top:-(v+t)/h,bottom:-(v-t)/h}};
}
// SA706: local directional rectangle for OBSERVATION ONLY. Use measured,
// contiguous body geometry; never invent missing candles, quotes or a line.
// Deliberately independent of the existing 20-completed-candle entry model.
function localTrendPreview706(recent,w,h){
  if(!Array.isArray(recent)||recent.length<5||!Number.isFinite(w)||!Number.isFinite(h)||w<150||h<100)return null;
  if(!recent.every((b,i,a)=>b&&[b.x,b.width,b.open,b.close,b.high,b.low].every(Number.isFinite)&&
    b.x>=0&&b.x<=w&&b.width>=2&&b.high>=Math.max(b.open,b.close)&&b.low<=Math.min(b.open,b.close)&&
    b.high<=0&&b.low>=-h&&b.high>b.low&&(i===0||b.x>a[i-1].x)))return null;
  const median=a=>{const s=[...a].sort((a,b)=>a-b),i=Math.floor(s.length/2);return s.length%2?s[i]:(s[i-1]+s[i])/2;};
  const spacing=median(recent.slice(1).map((b,i)=>b.x-recent[i].x));
  if(spacing<3||spacing>w*.09)return null;
  let start=recent.length-1;
  if(recent[start].width>spacing*1.12)return null;
  while(start>0&&recent[start-1].width<=spacing*1.12&&
    Math.abs(recent[start].x-recent[start-1].x-spacing)<=Math.max(1.7,spacing*.20))start--;
  const completed=recent.slice(start,-1),live=recent.at(-1);
  // One fixed long window and one shorter local impulse window. A 4-candle
  // move may follow a retracement; never bridge an unreadable candle.
  for(const length of [6,4]){
    if(completed.length<length)continue;
    const bars=completed.slice(-length),n=bars.length,first=bars[0],last=bars.at(-1);
    const sizes=bars.map(b=>Math.abs(b.close-b.open)),ref=median(sizes);
    if(ref<2)continue;
    const net=last.close-first.open,d=net>0?1:-1;
    if(Math.abs(net)<Math.max(6,ref*1.6))continue;
    if(bars.filter(b=>d*(b.close-b.open)>0).length<Math.ceil(n*.75))continue;
    const progress=bars.slice(1).filter((b,i)=>d*(b.close-bars[i].close)>0).length;
    if(progress<Math.ceil((n-1)*.66))continue;
    if(['high','low'].some(field=>d*(median(bars.slice(-2).map(b=>b[field]))-median(bars.slice(0,2).map(b=>b[field])))<ref*.25))continue;
    // An appreciable reversal after the completed movement invalidates context.
    if(d*(live.close-last.close)<-Math.max(ref,Math.abs(net)*.35))continue;
    const top=-Math.max(...bars.map(b=>b.high))/h,bottom=-Math.min(...bars.map(b=>b.low))/h;
    const left=(first.x-first.width/2)/w,right=(last.x+last.width/2)/w;
    if([left,top,right,bottom].some(v=>!Number.isFinite(v)||v<0||v>1)||right<=left||bottom<=top)continue;
    return {mode:'LOCAL_TREND_OBSERVATION_706',observationOnly:true,trend:d===1?'UP':'DOWN',
      completedCount:n,zone:[left,top,right,bottom]};
  }
  return null;
}
function observeOnly600(url,frameId){
  const image=new Image();
  image.onerror=()=>send({type:"OBS600",frameId,evidence:null});
  image.onload=()=>{
    try{
      canvas.width=image.width;canvas.height=image.height;ctx.drawImage(image,0,0);
      const w=canvas.width,h=canvas.height,p=ctx.getImageData(0,0,w,h).data;
      const normal=findCandle(p,w,h),small=findCandle(p,w,h,true);
      let c=normal,bounds=null;
      if(small&&small.bodyHeight>=3&&small.bodyHeight<=4&&small.opticalQuality>=80&&
        (!normal||small.x>normal.x+2||(Math.abs(small.x-normal.x)<=2&&small.dir===normal.dir))){
        c=small;bounds={left:small.left583,right:small.right583};
      }
      const result=c?readOpticalChannel(p,w,h,c.x,bounds):null;
      send({type:"OBS600",frameId,evidence:result?.pattern709||null});
    }catch(_){send({type:"OBS600",frameId,evidence:null});}
  };
  image.src=url;
}

const file=process.argv[2];
if(!file)throw Error("Specify assembled HTML");
let html=readFileSync(file,"utf8");
const once=(a,b)=>{if(html.split(a).length!==2)throw Error("Unexpected anchor: "+a);html=html.replace(a,()=>b);};
// At least twenty contiguous completed candles; never infer structure from live colour.
// Legacy observers stay isolated from the sole active impulse strategy.
once('if(recent.length<13)return {status:"INSUFFICIENT_CANDLES",count:recent.length};',
     'const preview706=thinHistory?null:localTrendPreview706(recent,w,h);\n  if(recent.length<4)return {status:"INSUFFICIENT_CANDLES",count:recent.length,preview706};');
once('if(bars.length<13)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length};',
     'if(bars.length<4)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length,preview706};');
once('const recent=found.slice(Math.max(0,end-24),end+1);','const recent=found.slice(Math.max(0,end-30),end+1);');
const anchor='const detectedStair582=thinHistory?null:detectStaircase574(bars,w,h);';
once(anchor,'return {status:"SIMPLE632",count:bars.length,pattern709:thinHistory?null:cleanCandlePattern709(bars,w,h),preview706};\n  '+anchor);
const smallGate='var smallVerified=smallColors&&smallColors.current===small.dir&&\n              smallColors.previous===small.previousCandleDirection&&\n              smallObservation.staircase&&smallObservation.staircase.strictCount582>=13;';
once(smallGate,'var simple=smallObservation.pattern709;\n            var smallVerified=!!simple&&simple.mode==="CLEAN_CANDLE_709"&&simple.phase==="ENTRY"&&simple.side===small.dir&&simple.previous===small.previousCandleDirection;');
const rescue='return thin.status==="WATCH"?{...thin,';
once(rescue,'if(strict.scaritaV1?.history702)return strict;\n  '+rescue+'scaritaV1:thin.scaritaV1?{...thin.scaritaV1,side:"NONE"}:null,');
const entry='  window.ScalpAtlasAnalyze=function';
once(entry,cleanCandlePattern709.toString()+'\n'+breakoutLocalEvidence.toString()+'\n'+localTrendPreview706.toString()+'\n'+observeOnly600.toString()+'\n  window.ScaritaObserve600=observeOnly600;\n'+entry);
const script=html.match(/<script>([\s\S]*?)<\/script>/);
if(!script)throw Error("Missing script");
new Script(script[1]);
writeFileSync(file,html);
