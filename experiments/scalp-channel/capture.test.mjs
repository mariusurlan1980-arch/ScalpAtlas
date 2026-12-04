import {readFileSync} from 'node:fs';
import {execFileSync} from 'node:child_process';
const path='scalp-atlas-new/shockNativeEngine.ts';
const current=readFileSync(path,'utf8');
const old=execFileSync('git',['show','6aa68c5d16e537aac50adf2ce733f66e617ba31a:'+path],{encoding:'utf8'});
function syntheticFixture(variant="A",down=false){
 const make=(i,o,c,h,l)=>({open:100+i*.2+o,close:100+i*.2+c,high:100+i*.2+h,low:100+i*.2+l});
 const pat=[[.65,1.15,1.3,.5],[1.15,1.7,1.9,1],[1.7,.95,1.8,.85],[.95,.25,1.05,.05]];
 const candles=Array.from({length:18},(_,i)=>make(i,...pat[i%4]));
 candles[16]=make(16,1.5,.9,1.65,.8);
 candles[17]=make(17,.9,.25,1.05,.05);
 const live=variant==="A"?make(18,.22,.59,.65,.1):make(18,.23,1.05,1.15,.1);
 const flip=c=>({open:300-c.open,close:300-c.close,high:300-c.low,low:300-c.high});
 return down?{candles:candles.map(flip),live:flip(live)}:{candles,live};
}

function makeRaster(f){
 const w=520,h=600,rgba=new Uint8ClampedArray(w*h*4);
 for(let i=0;i<rgba.length;i+=4){rgba[i]=24;rgba[i+1]=30;rgba[i+2]=44;rgba[i+3]=255;}
 const bars=[...f.candles,f.live],hi=Math.max(...bars.map(c=>c.high)),lo=Math.min(...bars.map(c=>c.low));
 const map=v=>Math.round(75+(hi-v)/(hi-lo)*420);
 function rect(l,t,r,b,col){for(let y=t;y<=b;y++)for(let x=l;x<=r;x++){const i=(y*w+x)*4;rgba[i]=col[0];rgba[i+1]=col[1];rgba[i+2]=col[2];}}
 bars.forEach((c,i)=>{
   const x=45+i*19,col=c.close>=c.open?[40,190,75]:[210,65,35];
   rect(x,map(c.high),x,map(c.low),col);
   rect(x-3,Math.min(map(c.open),map(c.close)),x+3,Math.max(map(c.open),map(c.close)),col);
 });
 return {w,h,rgba};
}
function runEngine(source,frame,tf="M5"){
 const script=source.slice(source.indexOf("<script>")+8,source.indexOf("</script>"));
 const ctx={drawImage(){},getImageData(){return {data:frame.rgba}}};
 const canvas={width:frame.w,height:frame.h,getContext(){return ctx}};
 const reports=[],win={};
 class FakeImage{constructor(){this.width=frame.w;this.height=frame.h;}set src(v){this.onload();}}
 const clock={now(){return 1800000000000;}};
 new Function("document","window","Image","AndroidBridge","Date",script)({getElementById(){return canvas}},win,FakeImage,{postMessage(v){reports.push(JSON.parse(v));}},clock);
 win.ScalpAtlasAnalyze("data:",tf,1,"EUR/JPY OTC",1);
 return reports.find(r=>r.type==="RESULT")?.result??reports;
}
const checks=[];for(const v of ["A","B"])for(const down of [false,true]){const f=makeRaster(syntheticFixture(v,down)),before=runEngine(old,f),after=runEngine(current,f);const {channelObservation,...rest}=after;if(JSON.stringify(before)!==JSON.stringify(rest)||channelObservation?.status!=="OBSERVED"||channelObservation?.variant!==v||channelObservation?.direction!==(down?"SELL":"BUY"))throw Error("Regression "+v+" "+down);checks.push(v+" "+down);}
if(runEngine(current,makeRaster(syntheticFixture()),"M10").channelObservation?.status!=="M5_REQUIRED")throw Error("Wrong timeframe");console.log("PASS "+(checks.length+1)+" capture integration checks");