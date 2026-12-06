import {readFileSync} from 'node:fs';
import assert from 'node:assert/strict';
import {readOpticalChannel} from './optical.mjs';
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


 const draw=(f,remove=-1,shift=0)=>{
  const w=520,h=600,rgba=new Uint8ClampedArray(w*h*4);
  for(let i=0;i<rgba.length;i+=4){rgba[i]=24;rgba[i+1]=30;rgba[i+2]=44;rgba[i+3]=255;}
  const bars=[...f.candles,f.live],hi=Math.max(...bars.map(c=>c.high)),lo=Math.min(...bars.map(c=>c.low));
  const map=v=>Math.round(75+(hi-v)/(hi-lo)*420);
  function rect(l,t,r,b,col){for(let y=t;y<=b;y++)for(let x=l;x<=r;x++){const i=(y*w+x)*4;rgba[i]=col[0];rgba[i+1]=col[1];rgba[i+2]=col[2];}}
  bars.forEach((c,i)=>{
    if(i===remove)return;
    const x=45+i*19+(i===bars.length-1?shift:0),col=c.close>=c.open?[40,190,75]:[210,65,35];
    rect(x,map(c.high),x,map(c.low),col);
    rect(x-3,Math.min(map(c.open),map(c.close)),x+3,Math.max(map(c.open),map(c.close)),col);
  });
  return {rgba,w,h,anchor:45+(bars.length-1)*19+shift};
 };

for(const down of [false,true]){
 const f=syntheticFixture("A",down);
 const d=draw({candles:f.candles.slice(0,12),live:f.candles[12]});
 assert.ok(["WATCH","OBSERVED"].includes(readOpticalChannel(d.rgba,d.w,d.h,d.anchor).status));
 const dt=draw({candles:f.candles.map((c,i)=>i===9?{...c,open:c.close+(down?.04:-.04)}:c),live:f.live});
 assert.ok(["WATCH","OBSERVED"].includes(readOpticalChannel(dt.rgba,dt.w,dt.h,dt.anchor).status));
}
const k=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
assert.ok(k.includes('variant557 in listOf("A","B")'));
assert.ok(k.includes('val confirmedChannel557 = rawStrategy in listOf("CHANNEL_A","CHANNEL_B")'));
assert.ok(k.includes('activeStrategy in listOf("CHANNEL_A","CHANNEL_B") &&'));
assert.ok(k.includes('channel557.optInt("count",0)>=13'));
assert.ok(k.includes('payout429 != 92'));
console.log('PASS 4 optical scenarios and 5 source checks: edge-only execution');
