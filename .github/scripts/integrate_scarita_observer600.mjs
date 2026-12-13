import {readFileSync,writeFileSync} from "node:fs";
import {Script} from "node:vm";

// Read-only evidence based on the same contiguous optical candles.
function breakoutLocalEvidence(bars,w,h){
  if(bars.length<7||!(w>0&&h>0))return null;
  bars=bars.slice(-7);
  const past=bars.slice(0,-1),live=bars.at(-1),recent=past.slice(-3);
  if(!bars.every(c=>[c.open,c.close,c.high,c.low,c.x].every(Number.isFinite)&&c.high>=Math.max(c.open,c.close)&&c.low<=Math.min(c.open,c.close)))return null;
  if(!bars.every((c,i)=>i===0||c.x>bars[i-1].x))return null;
  const ranges=past.map(c=>c.high-c.low).sort((a,b)=>a-b);
  const t=ranges[Math.floor(ranges.length/2)]*.25;
  if(!(t>0))return null;
  // Choose the closest repeatedly observed local level on the appropriate
  // side of the opening price, rather than the widest recent extremes.
  const highs=recent.map(c=>c.high).filter(v=>v>=live.open&&past.filter(c=>Math.abs(c.high-v)<=t).length>=2);
  const lows=recent.map(c=>c.low).filter(v=>v<=live.open&&past.filter(c=>Math.abs(c.low-v)<=t).length>=2);
  const r=highs.length?Math.min(...highs):NaN,s=lows.length?Math.max(...lows):NaN;
  const early=past.slice(0,3),late=past.slice(3);
  const up=Math.min(...late.map(c=>c.low))>Math.min(...early.map(c=>c.low));
  const down=Math.max(...late.map(c=>c.high))<Math.max(...early.map(c=>c.high));
  const resistance=past.filter(c=>Math.abs(c.high-r)<=t).length>=2;
  const support=past.filter(c=>Math.abs(c.low-s)<=t).length>=2;
  const buy=up&&resistance&&live.open<=r&&live.close>r;
  const sell=down&&support&&live.open>=s&&live.close<s;
  const zone=(v)=>({left:bars[0].x/w,right:live.x/w,top:-(v+t)/h,bottom:-(v-t)/h});
  return {breakout601:true,trend:up&&!down?"UP":down&&!up?"DOWN":"FLAT",side:buy?"BUY":sell?"SELL":"NONE",support:support?zone(s):null,resistance:resistance?zone(r):null};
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

// Deterministic local detector regression checks before HTML integration.
const fixture=[[10,13,14,9],[13,16,17,12],[16,15,17,13],[15,17,18,14],[17,16,18,15],[16,17,18,15],[17,21,22,16]].map(([open,close,high,low],x)=>({open,close,high,low,x:x+1}));
const mirror=fixture.map(c=>({...c,open:-c.open,close:-c.close,high:-c.low,low:-c.high}));
const invalid=fixture.map((c,i)=>i===6?{...c,high:c.close-1}:c);
if(breakoutLocalEvidence(invalid,100,100)!==null)throw Error("Invalid OHLC accepted");
if(breakoutLocalEvidence(fixture.slice(1),100,100)!==null)throw Error("Six-bar breakout accepted");
const shallow=fixture.map((c,i)=>i===6?{...c,close:18.1,high:19}:c);
if(breakoutLocalEvidence(shallow,100,100)?.side!=="BUY")throw Error("Central line breakout rejected");
const waiting=fixture.map((c,i)=>i===6?{...c,close:17,high:18}:c);
for(const [bars,expected] of [[fixture,"BUY"],[mirror,"SELL"],[waiting,"NONE"]]){
  const actual=breakoutLocalEvidence(bars,100,100)?.side;
  if(actual!==expected)throw Error("BREAKOUT LOCAL regression: expected "+expected+" got "+actual);
}

const file=process.argv[2];
if(!file)throw Error("Specify assembled HTML");
let html=readFileSync(file,"utf8");
const once=(a,b)=>{if(html.split(a).length!==2)throw Error("Unexpected anchor: "+a);html=html.replace(a,()=>b);};
// BREAKOUT uses seven contiguous, strictly detected candles. The older
// channel/staircase observers still require thirteen; only the local
// breakout evidence is returned from the shorter strict suffix.
once('if(recent.length<13)return {status:"INSUFFICIENT_CANDLES",count:recent.length};',
     'if(recent.length<7)return {status:"INSUFFICIENT_CANDLES",count:recent.length};');
once('if(bars.length<13)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length};',
     'if(bars.length<13)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length,scaritaV1:thinHistory?null:breakoutLocalEvidence(bars,w,h)};');
const anchor='const stairField574={...(stair574?{staircase:stair574}:{}),...(colors578?{twoCandle578:colors578}:{})};';
once(anchor,anchor+'\n  stairField574.scaritaV1=breakoutLocalEvidence(bars,w,h);');
const rescue='return thin.status==="WATCH"?{...thin,';
once(rescue,'if(strict.scaritaV1&&(strict.scaritaV1.support||strict.scaritaV1.resistance))return strict;\n  '+rescue+'scaritaV1:thin.scaritaV1?{...thin.scaritaV1,side:"NONE"}:null,');
const entry='  window.ScalpAtlasAnalyze=function';
once(entry,breakoutLocalEvidence.toString()+'\n'+observeOnly600.toString()+'\n  window.ScaritaObserve600=observeOnly600;\n'+entry);
const script=html.match(/<script>([\s\S]*?)<\/script>/);
if(!script)throw Error("Missing script");
new Script(script[1]);
writeFileSync(file,html);
