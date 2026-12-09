import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {integrateOpticalAtlas70} from "../../experiments/atlas70/integrate-optical-asset.mjs";
import {assembleFibResearchAsset} from "./integrate-fib-optical.mjs";
import {testFibOptical} from "./fib-optical.mjs";
const src=readFileSync(new URL("../../scalp-atlas-new/shockNativeEngine.ts",import.meta.url),"utf8");
const engine=new Function(src.replace("export const SHOCK_NATIVE_HTML","const SHOCK_NATIVE_HTML")+"\nreturn SHOCK_NATIVE_HTML;")();
const baseline=integrateOpticalAtlas70(engine), integrated=assembleFibResearchAsset(baseline);
for(const [name,pass] of testFibOptical())assert.ok(pass,name);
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
 const f=raster(down,missing,thin),b=runEngine(baseline,f,tf),n=runEngine(integrated,f,tf),obs=n.channelObservation?.fibOptical;
 if(kind==="normal"){assert.equal(obs?.mode,"FIB_OPTICAL_OBSERVATION_ONLY");assert.equal(obs.quoteVerified,false);}
 if(kind==="M10"||kind==="gap")assert.equal(obs,undefined);
 if(obs)delete n.channelObservation.fibOptical;
 assert.deepEqual(n,b,kind+" "+down);
}
assert.throws(()=>assembleFibResearchAsset(integrated));
console.log("9 optical checks, 8 comparative analyzer cases, duplicate integration rejected");
