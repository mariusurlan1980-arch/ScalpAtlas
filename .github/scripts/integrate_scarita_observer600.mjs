import {readFileSync,writeFileSync} from "node:fs";
import {Script} from "node:vm";
// SA650: early departure from a completed-candle level; never wait for a long body.
function breakoutLocalEvidence(bars,w,h){
  if(!Array.isArray(bars)||bars.length<7||!Number.isFinite(w)||!Number.isFinite(h)||!(w>0&&h>0))return null;
  const recent=bars.slice(-7);
  if(!recent.every((c,i,a)=>c&&[c.open,c.close,c.high,c.low,c.x].every(Number.isFinite)&&
    c.high>=Math.max(c.open,c.close)&&c.low<=Math.min(c.open,c.close)&&c.high>c.low&&
    c.x>=0&&c.x<=w&&c.high<=0&&c.low>=-h&&
    (i===0||c.x>a[i-1].x)))return null;
  const closed=recent.slice(0,-1),l=recent[6];
  const body=l.close-l.open,d=Math.sign(body);
  if(!d)return null;
  const bodies=closed.map(c=>Math.abs(c.close-c.open)).sort((a,b)=>a-b);
  const reference=(bodies[2]+bodies[3])/2;
  if(!(reference>0))return null;
  // The blue reference uses ONLY the three completed candles before the live one.
  // It cannot chase the growing live body or use the future final candle.
  const local=closed.slice(-3);
  const v=d===1?Math.max(...local.map(c=>c.high)):Math.min(...local.map(c=>c.low));
  const departure=d*(l.close-v),startDistance=d*(l.open-v);
  const minDeparture=Math.max(.5,.10*reference);
  const maxDeparture=Math.max(2,.50*reference);
  const nearStart=Math.abs(startDistance)<=Math.max(3,reference)&&startDistance<=.5;
  const ratio=Math.abs(body)/(l.high-l.low);
  const crossed=departure>=minDeparture;
  const late=crossed&&departure>maxDeparture;
  const nearLine=nearStart&&crossed&&!late;
  const side=nearLine&&ratio>=.55?(d===1?'BUY':'SELL'):'NONE';
  const t=Math.max(.5,.10*reference);
  if(-(v+t)/h<0||-(v-t)/h>1)return null;
  return {breakout601:true,singleLine616:true,simple632:true,impuls648:true,
    earlyLine650:true,nearLine650:nearLine,trend:d===1?'UP':'DOWN',side,
    late617:late,mode644:'ATLAS_LINIE_120',formingClose649:l.close/h,
    departure650:departure/h,maxDeparture650:maxDeparture/h,
    approach701:nearStart&&departure<=0&&departure>=-Math.max(3,reference),
    minDeparture701:minDeparture/h,formingOpen701:l.open/h,formingX701:l.x/w,
    level:{left:local[0].x/w,right:l.x/w,top:-(v+t)/h,bottom:-(v-t)/h}};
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
// The local level uses completed candles; six bars provide a robust size reference.
// Legacy observers stay isolated from the sole active impulse strategy.
once('if(recent.length<13)return {status:"INSUFFICIENT_CANDLES",count:recent.length};',
     'if(recent.length<7)return {status:"INSUFFICIENT_CANDLES",count:recent.length};');
once('if(bars.length<13)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length};',
     'if(bars.length<13)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length,scaritaV1:thinHistory?null:breakoutLocalEvidence(bars,w,h)};');
const anchor='const detectedStair582=thinHistory?null:detectStaircase574(bars,w,h);';
once(anchor,'return {status:"SIMPLE632",count:bars.length,scaritaV1:thinHistory?null:breakoutLocalEvidence(bars,w,h)};\n  '+anchor);
const smallGate='var smallVerified=smallColors&&smallColors.current===small.dir&&\n              smallColors.previous===small.previousCandleDirection&&\n              smallObservation.staircase&&smallObservation.staircase.strictCount582>=13;';
once(smallGate,'var simple=smallObservation.scaritaV1;\n            var smallVerified=!!simple&&simple.simple632===true&&smallObservation.count>=7&&\n              (simple.trend==="UP"?"BUY":"SELL")===small.dir&&\n              simple.mode644==="ATLAS_LINIE_120";');
const rescue='return thin.status==="WATCH"?{...thin,';
once(rescue,'if(strict.scaritaV1?.level)return strict;\n  '+rescue+'scaritaV1:thin.scaritaV1?{...thin.scaritaV1,side:"NONE"}:null,');
const entry='  window.ScalpAtlasAnalyze=function';
once(entry,breakoutLocalEvidence.toString()+'\n'+observeOnly600.toString()+'\n  window.ScaritaObserve600=observeOnly600;\n'+entry);
const script=html.match(/<script>([\s\S]*?)<\/script>/);
if(!script)throw Error("Missing script");
new Script(script[1]);
writeFileSync(file,html);
