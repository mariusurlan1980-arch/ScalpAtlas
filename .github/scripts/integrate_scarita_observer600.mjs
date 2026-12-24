import {readFileSync,writeFileSync} from "node:fs";
import {Script} from "node:vm";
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
      send({type:"OBS600",frameId,evidence:result?.scaritaV1||null});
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
     'if(recent.length<21)return {status:"INSUFFICIENT_CANDLES",count:recent.length};');
once('if(bars.length<13)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length};',
     'if(bars.length<13)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length,scaritaV1:thinHistory?null:breakoutLocalEvidence(bars,w,h)};');
once('const recent=found.slice(Math.max(0,end-24),end+1);','const recent=found.slice(Math.max(0,end-30),end+1);');
const anchor='const detectedStair582=thinHistory?null:detectStaircase574(bars,w,h);';
once(anchor,'return {status:"SIMPLE632",count:bars.length,scaritaV1:thinHistory?null:breakoutLocalEvidence(bars,w,h)};\n  '+anchor);
const smallGate='var smallVerified=smallColors&&smallColors.current===small.dir&&\n              smallColors.previous===small.previousCandleDirection&&\n              smallObservation.staircase&&smallObservation.staircase.strictCount582>=13;';
once(smallGate,'var simple=smallObservation.scaritaV1;\n            var smallVerified=!!simple&&simple.simple632===true&&smallObservation.count>=21&&\n              (simple.trend==="UP"?"BUY":"SELL")===small.dir&&\n              simple.mode644==="ATLAS_TREND_702";');
const rescue='return thin.status==="WATCH"?{...thin,';
once(rescue,'if(strict.scaritaV1?.history702)return strict;\n  '+rescue+'scaritaV1:thin.scaritaV1?{...thin.scaritaV1,side:"NONE"}:null,');
const entry='  window.ScalpAtlasAnalyze=function';
once(entry,breakoutLocalEvidence.toString()+'\n'+observeOnly600.toString()+'\n  window.ScaritaObserve600=observeOnly600;\n'+entry);
const script=html.match(/<script>([\s\S]*?)<\/script>/);
if(!script)throw Error("Missing script");
new Script(script[1]);
writeFileSync(file,html);
