import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {integrateOpticalAtlas70} from "../../experiments/atlas70/integrate-optical-asset.mjs";
import {assembleFibResearchAsset} from "../fibonacci/integrate-fib-optical.mjs";
import {integrateHistorical593} from "../fibonacci/historical-body593.mjs";
import {observeReversalOptical594,integrateReversal594} from "./reversal-optical594.mjs";
const raw=[[114,115,112,113],[113,114,110,111],[110,111,108,109],[109,110,106,107],[107,108,104,105],[105,106,102,103],[103,104,100.8,102],[102,103,99,100],[100,104,99.5,103.7],[103.7,103.8,101.5,102],[102,102.2,101,101.7],[101.7,103.6,101.5,103.3],[103.3,104,103,103.5]];
const bars=raw.map(([open,high,low,close],i)=>({x:i*12,open,high,low,close}));
const mirror=bars.map(b=>({...b,open:220-b.open,high:220-b.low,low:220-b.high,close:220-b.close}));
const mod=(i,p)=>bars.map((b,j)=>j===i?{...b,...p}:b);
assert.equal(observeReversalOptical594(bars).candidate,"BUY");
assert.equal(observeReversalOptical594(mirror).candidate,"SELL");
assert.equal(observeReversalOptical594(bars.map((b,i)=>i>=6?{...b,x:b.x+12}:b)).candidate,null);
assert.equal(observeReversalOptical594(mod(10,{low:98})).candidate,null);
assert.equal(observeReversalOptical594(mod(11,{high:105.2,close:105})).candidate,null);
assert.equal(observeReversalOptical594(mod(11,{close:101.6})).candidate,null);
assert.deepEqual(observeReversalOptical594(bars),observeReversalOptical594(mod(12,{high:150,close:149})));
assert.equal(observeReversalOptical594(bars.slice(1)).candidate,null);
const src=readFileSync(new URL("../../scalp-atlas-new/shockNativeEngine.ts",import.meta.url),"utf8");
const engine=new Function(src.replace("export const SHOCK_NATIVE_HTML","const SHOCK_NATIVE_HTML")+"\nreturn SHOCK_NATIVE_HTML;")();
const baseline=integrateHistorical593(assembleFibResearchAsset(integrateOpticalAtlas70(engine))),integrated=integrateReversal594(baseline);
function raster(down=false,missing=-1,thin=false){
 const prices=[100,102,105,103,101,104,108,106,104,107,112,109,107,110,114,112,110,111];
 const bars=prices.map((p,i)=>{const o=i?prices[i-1]:p-.4;return {open:o,close:p,high:Math.max(p,o)+.15,low:Math.min(p,o)-.15}});
 bars[16]={open:109.8,close:110,low:109.65,high:110.15};bars[17]={open:110,close:111,low:109.9,high:111.15};
 if(down)for(const b of bars){const {open,close,high,low}=b;Object.assign(b,{open:300-open,close:300-close,high:300-low,low:300-high});}
 const w=520,h=600,rgba=new Uint8ClampedArray(w*h*4);
 for(let i=0;i<rgba.length;i+=4){rgba[i]=24;rgba[i+1]=30;rgba[i+2]=44;rgba[i+3]=255;}
 const hi=Math.max(...bars.map(c=>c.high)),lo=Math.min(...bars.map(c=>c.low)),map=v=>Math.round(75+(hi-v)/(hi-lo)*420);
 const rect=(l,t,r,b,col)=>{for(let y=t;y<=b;y++)for(let x=l;x<=r;x++){const i=(y*w+x)*4;rgba[i]=col[0];rgba[i+1]=col[1];rgba[i+2]=col[2];}};
 bars.forEach((c,i)=>{if(i===missing)return;const x=45+i*19,col=c.close>=c.open?[40,190,75]:[210,65,35];rect(x,map(c.high),x,map(c.low),col);const narrow=thin&&i<bars.length-1;rect(narrow?x:x-3,Math.min(map(c.open),map(c.close)),narrow?x+1:x+3,Math.max(map(c.open),map(c.close)),col);});
 return {w,h,rgba};
}
function runEngine(source,frame,tf="M5"){
 const script=source.slice(source.indexOf("<script>")+8,source.indexOf("</script>"));
 const ctx={drawImage(){},getImageData(){return {data:frame.rgba}}};
 const canvas={width:frame.w,height:frame.h,getContext(){return ctx}};
 const reports=[],win={};
 class FakeImage{constructor(){this.width=frame.w;this.height=frame.h;}set src(v){this.onload();}}
 new Function("document","window","Image","AndroidBridge","Date",script)({getElementById(){return canvas}},win,FakeImage,{postMessage(v){reports.push(JSON.parse(v));}},{now(){return 1800000000000;}});
 win.ScalpAtlasAnalyze("data:",tf,1,"EUR/JPY OTC",1);
 return reports.find(r=>r.type==="RESULT")?.result??reports;
}

for(const down of [false,true])for(const [kind,missing,thin,tf] of [["normal",-1,false,"M5"],["gap",9,false,"M5"],["thin",-1,true,"M5"],["M10",-1,false,"M10"]]){
 const fr=raster(down,missing,thin),a=runEngine(baseline,fr,tf),b=runEngine(integrated,fr,tf),obs=b.channelObservation?.reversalOptical594;
 if(kind==="normal")assert.equal(obs?.mode,"REVERSAL_OPTICAL_OBS_ONLY");else assert.equal(obs,undefined);
 if(obs)delete b.channelObservation.reversalOptical594;
 assert.deepEqual(b,a,kind+" "+down);
}
console.log("SA594: 8 reversal optical cases and 8 analyzer comparisons passed");
