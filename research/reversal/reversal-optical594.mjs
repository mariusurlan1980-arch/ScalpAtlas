import {readFileSync,writeFileSync} from "node:fs";
import {fileURLToPath} from "node:url";
import {Script} from "node:vm";
// Closed optical history only; no fabricated quotes or timestamps; no order authority.
export function observeReversalOptical594(bars){
 const reject=reason=>({mode:"REVERSAL_OPTICAL_OBS_ONLY",quoteVerified:false,candidate:null,reason});
 if(!Array.isArray(bars)||bars.length<13||bars.length>100||bars.some((b,i)=>!b||![b.x,b.open,b.high,b.low,b.close].every(Number.isFinite)||b.high<=b.low||b.high<Math.max(b.open,b.close)||b.low>Math.min(b.open,b.close)||(i>0&&b.x<=bars[i-1].x)))return reject("HISTORY_UNCONFIRMED");
 const dx=bars.slice(1).map((b,i)=>b.x-bars[i].x),spacing=dx.slice().sort((a,b)=>a-b)[Math.floor(dx.length/2)];
 if(dx.some(d=>Math.abs(d-spacing)>Math.max(2,spacing*.18)))return reject("NONCONTIGUOUS_PIXELS");
 const inspect=direction=>{
  const sign=direction==="BUY"?1:-1;
  const a=bars.slice(-17,-1).map(b=>({x:b.x,o:sign*b.open,c:sign*b.close,h:sign===1?b.high:-b.low,l:sign===1?b.low:-b.high}));
  const n=a.length-1,ranges=a.slice(0,-1).map(b=>b.h-b.l).sort((a,b)=>a-b),typ=ranges[Math.floor(ranges.length/2)];
  const p=n-4,base=a[p],before=a.slice(Math.max(0,p-5),p),bounce=a[p+1],pull=a[p+2],prev=a[p+3],last=a[n];
  if(before.length<4||before.some(b=>b.l<=base.l)||before[0].c-base.l<2*typ||base.l>=bounce.l)return null;
  const top=bounce.h,span=top-base.l;
  if(span<typ||bounce.c<=bounce.o||pull.c>=pull.o||prev.c>=prev.o||Math.min(pull.l,prev.l,last.l)<=base.l)return null;
  const depth=(top-Math.min(pull.l,prev.l,last.l))/span;
  if(depth<.236||depth>.786||last.c<=last.o||last.c<=prev.h||last.c-last.o<.15*typ||last.c>top+.15*typ)return null;
  return {mode:"REVERSAL_OPTICAL_OBS_ONLY",quoteVerified:false,candidate:direction,reason:null,depth,extremeX:base.x};
 };
 const a=inspect("BUY"),b=inspect("SELL");return a&&!b?a:b&&!a?b:reject("NO_UNAMBIGUOUS_REVERSAL");
}
export function integrateReversal594(html){
 const once=(s,a,b)=>{if(s.split(a).length!==2)throw Error("unexpected anchor "+a);return s.replace(a,()=>b);};
 if(html.includes("REVERSAL_OPTICAL_594")||!html.includes("HISTORICAL_TALL_593"))throw Error("SA593 asset required");
 const a="function readOpticalChannelPass568(p,w,h,anchorX,thinHistory,smallBounds583=null){";
 let out=once(html,a,"// REVERSAL_OPTICAL_594\n"+observeReversalOptical594.toString()+"\n"+a);
 const b="if(!thinHistory){\n    try { stairField574.fibOptical=observeFibOptical(bars,stair574); }";
 out=once(out,b,`if(!thinHistory){
    try { stairField574.reversalOptical594=observeReversalOptical594(bars); }
    catch(_) { stairField574.reversalOptical594={mode:"REVERSAL_OPTICAL_OBS_ONLY",quoteVerified:false,candidate:null,reason:"OPTICAL_ERROR"}; }
    try { stairField574.fibOptical=observeFibOptical(bars,stair574); }`);
 const c='return thin.status==="WATCH"?{...thin,...(strict.fibOptical?';
 return once(out,c,'return thin.status==="WATCH"?{...thin,...(strict.reversalOptical594?{reversalOptical594:strict.reversalOptical594}:{}),...(strict.fibOptical?');
}
if(process.argv[1]===fileURLToPath(import.meta.url)){
 const [input,output]=process.argv.slice(2);
 if(!input||!output||input===output)throw Error("Distinct input and output required");
 const result=integrateReversal594(readFileSync(input,"utf8"));
 const scripts=[...result.matchAll(/<script>([\s\S]*?)<\/script>/g)];
 if(scripts.length!==1)throw Error("Expected one classic analyzer script");
 new Script(scripts[0][1]);writeFileSync(output,result);
}
