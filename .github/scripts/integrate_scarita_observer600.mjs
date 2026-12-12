import {readFileSync,writeFileSync} from "node:fs";
import {Script} from "node:vm";

// Read-only evidence based on the same contiguous optical candles.
function scaritaEvidence600(bars,stair,w,h){
  if(bars.length<7||!(w>0&&h>0))return null;
  bars=bars.slice(-7);
  const past=bars.slice(0,-1),live=bars.at(-1),recent=past.slice(-3);
  if(!bars.every(c=>[c.open,c.close,c.high,c.low,c.x].every(Number.isFinite)))return null;
  const ranges=past.map(c=>c.high-c.low).sort((a,b)=>a-b);
  const t=ranges[Math.floor(ranges.length/2)]*.25;
  if(!(t>0))return null;
  const highs=[],lows=[];
  for(let i=1;i<past.length-1;i++){
    const c=past[i],a=past[i-1],b=past[i+1];
    if(c.high>=a.high&&c.high>b.high)highs.push(c.high);
    if(c.low<=a.low&&c.low<b.low)lows.push(c.low);
  }
  if(!highs.length&&!lows.length)return null;
  const r=highs.length?Math.max(...highs):Math.max(...past.map(c=>c.high)),s=lows.length?Math.min(...lows):Math.min(...past.map(c=>c.low));
  const early=past.slice(0,3),late=past.slice(3);
  const up=Math.min(...late.map(c=>c.low))>Math.min(...early.map(c=>c.low));
  const down=Math.max(...late.map(c=>c.high))<Math.max(...early.map(c=>c.high));
  const resistance=past.filter(c=>Math.abs(c.high-r)<=t).length>=2;
  const support=past.filter(c=>Math.abs(c.low-s)<=t).length>=2;
  const buy=up&&resistance&&recent.filter(c=>c.high>=r-t&&c.close<=r+t).length>=2&&live.open<=r+t&&live.close>r+t;
  const sell=down&&support&&recent.filter(c=>c.low<=s+t&&c.close>=s-t).length>=2&&live.open>=s-t&&live.close<s-t;
  const zone=(v)=>({left:bars[0].x/w,right:live.x/w,top:-(v+t)/h,bottom:-(v-t)/h});
  return {breakout601:true,side:buy?"BUY":sell?"SELL":"NONE",support:support?zone(s):null,resistance:resistance?zone(r):null};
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
const anchor='const stairField574={...(stair574?{staircase:stair574}:{}),...(colors578?{twoCandle578:colors578}:{})};';
once(anchor,anchor+'\n  stairField574.scaritaV1=scaritaEvidence600(bars,null,w,h);');
const rescue='return thin.status==="WATCH"?{...thin,';
once(rescue,rescue+'...(strict.scaritaV1?{scaritaV1:strict.scaritaV1}:{}),');
const entry='  window.ScalpAtlasAnalyze=function';
once(entry,scaritaEvidence600.toString()+'\n'+observeOnly600.toString()+'\n  window.ScaritaObserve600=observeOnly600;\n'+entry);
const script=html.match(/<script>([\s\S]*?)<\/script>/);
if(!script)throw Error("Missing script");
new Script(script[1]);
writeFileSync(file,html);
