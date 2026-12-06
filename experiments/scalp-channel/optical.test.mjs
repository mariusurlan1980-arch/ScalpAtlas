import {readOpticalChannel, visualWatchLines570, detectStaircase574, twoCandleEvidence578} from './optical.mjs';
import {detectChannel} from './channel.mjs';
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

function testOptical(){
 const checks=[],check=(name,ok)=>{if(!ok)throw Error(name);checks.push(name)};
 const draw=(f,remove=-1,shift=0,thinHistory=false)=>{
  const w=520,h=600,rgba=new Uint8ClampedArray(w*h*4);
  for(let i=0;i<rgba.length;i+=4){rgba[i]=24;rgba[i+1]=30;rgba[i+2]=44;rgba[i+3]=255;}
  const bars=[...f.candles,f.live],hi=Math.max(...bars.map(c=>c.high)),lo=Math.min(...bars.map(c=>c.low));
  const map=v=>Math.round(75+(hi-v)/(hi-lo)*420);
  function rect(l,t,r,b,col){for(let y=t;y<=b;y++)for(let x=l;x<=r;x++){const i=(y*w+x)*4;rgba[i]=col[0];rgba[i+1]=col[1];rgba[i+2]=col[2];}}
  bars.forEach((c,i)=>{
    if(i===remove)return;
    const x=45+i*19+(i===bars.length-1?shift:0),col=c.close>=c.open?[40,190,75]:[210,65,35];
    rect(x,map(c.high),x,map(c.low),col);
    const narrow=thinHistory&&i<bars.length-1;
    rect(narrow?x:x-3,Math.min(map(c.open),map(c.close)),narrow?x+1:x+3,Math.max(map(c.open),map(c.close)),col);
  });
  return {rgba,w,h,anchor:45+(bars.length-1)*19+shift};
 };
 for(const v of ["A","B"])for(const down of [false,true]){
   const f=draw(syntheticFixture(v,down)),r=readOpticalChannel(f.rgba,f.w,f.h,f.anchor);
   check(v+" "+(down?"SELL":"BUY"),r.status==="OBSERVED"&&r.variant===v&&r.direction===(down?"SELL":"BUY"));
   check("geometry "+v+down,r.lines.length===2&&r.quoteVerified===false&&r.marker.x>0);
 }
 const f=draw(syntheticFixture());
 check("wrong live anchor",readOpticalChannel(f.rgba,f.w,f.h,f.anchor-19).status==="LIVE_CANDLE_UNVERIFIED");
 const gap=draw(syntheticFixture(),9);
 check("gap rejected",readOpticalChannel(gap.rgba,gap.w,gap.h,gap.anchor).status==="INSUFFICIENT_CONTIGUOUS_CANDLES");
 for(const down of [false,true]){
   const thin=draw(syntheticFixture("A",down),-1,0,true);
   const observed=readOpticalChannel(thin.rgba,thin.w,thin.h,thin.anchor);
   check("thin history WATCH only "+down,observed.status==="WATCH"&&observed.variant==="WATCH"&&observed.direction===(down?"SELL":"BUY")&&observed.count>=13);
   const missing=draw(syntheticFixture("A",down),9,0,true);
   check("thin history gap not bridged "+down,readOpticalChannel(missing.rgba,missing.w,missing.h,missing.anchor).status!=="WATCH");
   check("thin history stale anchor rejected "+down,readOpticalChannel(thin.rgba,thin.w,thin.h,thin.anchor-19).status!=="OBSERVED"&&readOpticalChannel(thin.rgba,thin.w,thin.h,thin.anchor-19).status!=="WATCH");
 }
 const blank=new Uint8ClampedArray(f.rgba.length);
 check("blank rejected",readOpticalChannel(blank,f.w,f.h,f.anchor).status==="LIVE_CANDLE_UNVERIFIED");
 check("invalid pixels rejected",readOpticalChannel([],f.w,f.h,f.anchor).status==="INVALID_FRAME");

 // 573: early first resumption; strict channel and edge unchanged.
 for(const down of [false,true]){
   const f=syntheticFixture("A"),h=f.candles,n=h.length,p=h[n-1];
   const typical=h.slice(0,-2).reduce((a,c)=>a+c.high-c.low,0)/(n-2);
   const live={open:p.close,close:p.close+typical*.175,high:p.close+typical*.175+.025,low:p.close-.025};
   const flip=c=>down?{open:300-c.open,close:300-c.close,high:300-c.low,low:300-c.high}:c;
   const hh=h.map(flip),ll=flip(live);
   check("573 early original rejects "+down,detectChannel(hh,ll,false,12,false,true)===null);
   const signal=detectChannel(hh,ll,false,12,false,true,true);
   check("573 early opt in "+down,signal?.variant==="A"&&signal.entryMode==="EARLY_RESUME_573"&&signal.direction===(down?"SELL":"BUY"));
   const tiny={...live,close:p.close+typical*.08,high:p.close+typical*.08+.025};
   check("573 rejects tiny "+down,detectChannel(hh,flip(tiny),false,12,false,true,true)===null);
   const wrong={...live,close:p.close-typical*.175,high:p.close+.025,low:p.close-typical*.175-.025};
   check("573 rejects wrong color "+down,detectChannel(hh,flip(wrong),false,12,false,true,true)===null);
   const broken={...live,low:live.low-1};
   check("573 rejects broken edge "+down,detectChannel(hh,flip(broken),false,12,false,true,true)===null);
   const gap={open:live.open+.3,close:live.close+.3,high:live.high+.3,low:live.low+.3};
   check("573 rejects gap "+down,detectChannel(hh,flip(gap),false,12,false,true,true)===null);
   const raster=draw({candles:hh,live:ll});
   const observed=readOpticalChannel(raster.rgba,raster.w,raster.h,raster.anchor);
   check("573 optical early "+down,observed.status==="OBSERVED"&&observed.variant==="A"&&observed.entryMode==="EARLY_RESUME_573"&&observed.direction===(down?"SELL":"BUY"));
   const thin=draw({candles:hh,live:ll},-1,0,true);
   const passive=readOpticalChannel(thin.rgba,thin.w,thin.h,thin.anchor);
   check("573 thin read cannot authorize "+down,passive.status!=="OBSERVED"&&passive.entryMode===undefined);
 }

 const stairPrices=[100,102,105,103,101,104,108,106,104,107,112,109,107,110,114,112,110,111];
 const stairBars=stairPrices.map((p,i)=>({open:i?stairPrices[i-1]:p-.4,close:p,high:Math.max(p,i?stairPrices[i-1]:p-.4)+.15,low:Math.min(p,i?stairPrices[i-1]:p-.4)-.15}));
 for(const down of [false,true]){
   const flip=c=>down?{open:300-c.open,close:300-c.close,high:300-c.low,low:300-c.high}:c;
   const bb=stairBars.map(flip),result=detectStaircase574(bb);
   check("574 staircase resume "+down,result?.status==="RESUMPTION"&&result.direction===(down?"SELL":"BUY")&&result.observationOnly===true);
   const max576={highs:25,lows:25,pullback:20,resumption:20,regularity:10};
   check("576 score bound "+down,Number.isInteger(result.qualityScore)&&result.qualityScore>=0&&result.qualityScore<=100);
   check("576 score component bounds "+down,Object.keys(max576).every(key=>Number.isInteger(result.scoreParts[key])&&result.scoreParts[key]>=0&&result.scoreParts[key]<=max576[key]));
   check("576 sum "+down,Object.values(result.scoreParts).reduce((a,b)=>a+b,0)===result.qualityScore);
   check("576 mirror "+down,result.qualityScore===detectStaircase574(stairBars).qualityScore);
   const still=[...stairBars.slice(0,-1),{open:110,close:109.8,high:110.15,low:109.65}].map(flip);
   check("574 no premature resume "+down,detectStaircase574(still)?.status==="STRUCTURE");
   check("576 no resumption points "+down,detectStaircase574(still)?.scoreParts.resumption===0&&detectStaircase574(still).qualityScore<result.qualityScore);
   const broken=[...stairBars.slice(0,-1),{open:110,close:99,high:110.15,low:98.85}].map(flip);
   check("574 broken staircase "+down,detectStaircase574(broken)===null);
   const raster=draw({candles:bb.slice(0,-1),live:bb.at(-1)});
   const ro=readOpticalChannel(raster.rgba,raster.w,raster.h,raster.anchor);
   check("574 independent optical result "+down,ro.staircase?.status==="RESUMPTION"&&ro.staircase.observationOnly===true);
   const p=ro.staircase.displaySteps;
   check("575 bounded steps "+down,p?.length===16&&p.every(v=>Number.isFinite(v)&&v>=0&&v<=1));
   check("576 optical score "+down,Number.isInteger(ro.staircase.qualityScore)&&ro.staircase.qualityScore>=0&&ro.staircase.qualityScore<=100);
   for(const i of [0,8]){
     check("575 horizontal vertical geometry "+down+" "+i,p[i+1]===p[i+3]&&p[i+2]===p[i+4]&&p[i+5]===p[i+7]&&p[i]<p[i+2]&&p[i+4]<p[i+6]);
     check("575 actual direction "+down+" "+i,down?p[i+5]>p[i+1]:p[i+5]<p[i+1]);
   }
   check("575 observation marker "+down,ro.staircase.coordinateSpace==="NORMALIZED_CHART_PIXELS"&&ro.staircase.marker.x===raster.anchor/raster.w);
   const missing=draw({candles:bb.slice(0,-1),live:bb.at(-1)},bb.length-4);
   check("574 optical gap not bridged "+down,!readOpticalChannel(missing.rgba,missing.w,missing.h,missing.anchor).staircase);
   const thin=draw({candles:bb.slice(0,-1),live:bb.at(-1)},-1,0,true);
   check("574 thin history no staircase "+down,!readOpticalChannel(thin.rgba,thin.w,thin.h,thin.anchor).staircase);
 }
 check("574 flat",detectStaircase574(Array.from({length:18},()=>({open:100,close:100,high:101,low:99})))===null);
 check("574 insufficient",detectStaircase574(stairBars.slice(-10))===null);
 check("574 invalid bar",detectStaircase574([...stairBars.slice(0,-1),{...stairBars.at(-1),high:NaN}])===null);

 // 578 strict color evidence on actual raster and synthetic bars.
 for(const down of [false,true]){
   const flip=c=>down?{...c,open:300-c.open,close:300-c.close,high:300-c.low,low:300-c.high}:c;
   const bb=stairBars.map(flip),f=draw({candles:bb.slice(0,-1),live:bb.at(-1)});
   const ro=readOpticalChannel(f.rgba,f.w,f.h,f.anchor),dir=down?"SELL":"BUY";
   check("578 first resumption opposite colors "+down,ro.twoCandle578?.current===dir&&ro.twoCandle578?.previous!==dir&&ro.twoCandle578?.matched===false);
   const p=stairBars.slice(0,-1).map(c=>({...c})),last=p.at(-1);
   p[p.length-1]={...last,open:109.8,close:110,low:109.65,high:110.15};
   const next={open:110,close:111,low:109.9,high:111.15};
   const d=draw({candles:p.map(flip),live:flip(next)});
   const obs=readOpticalChannel(d.rgba,d.w,d.h,d.anchor);
   check("578 two same-color optical "+down,obs.twoCandle578?.matched===true&&obs.twoCandle578?.current===dir&&obs.twoCandle578?.previous===dir);
   const no=draw({candles:p.map(flip),live:flip(next)},-1,0,true);
   check("578 thin fallback no color permission "+down,!readOpticalChannel(no.rgba,no.w,no.h,no.anchor).twoCandle578);
   const q=Array.from({length:13},(_,i)=>({x:i*8,width:5,open:100,close:106})).map(flip);
   check("578 aligned evidence "+down,twoCandleEvidence578(q,{direction:dir,observationOnly:true})?.stairAligned===true);
   check("578 no stair "+down,twoCandleEvidence578(q,null)?.stairAligned===false);
   check("578 wrong stair "+down,twoCandleEvidence578(q,{direction:down?"BUY":"SELL",observationOnly:true})?.stairAligned===false);
   check("578 doji rejected "+down,twoCandleEvidence578([...q.slice(0,-1),{...q.at(-1),close:q.at(-1).open}],{direction:dir,observationOnly:true})===null);
 }

 // 582: strict independent staircase evidence, regardless of parallel-channel status.
 for(const down of [false,true]){
   const flip=c=>down?{...c,open:300-c.open,close:300-c.close,high:300-c.low,low:300-c.high}:c;
   const bb=stairBars.map(flip),f=draw({candles:bb.slice(0,-1),live:bb.at(-1)});
   const ro=readOpticalChannel(f.rgba,f.w,f.h,f.anchor);
   check("582 strict stair count "+down,ro.staircase?.strictCount582>=13);
   check("582 real stair geometry "+down,ro.staircase?.displaySteps?.length===16&&ro.staircase?.coordinateSpace==="NORMALIZED_CHART_PIXELS");
   const p=stairBars.slice(0,-1).map(c=>({...c})),last=p.at(-1);
   p[p.length-1]={...last,open:109.8,close:110,low:109.65,high:110.15};
   const next={open:110,close:111,low:109.9,high:111.15};
   const dd=draw({candles:p.map(flip),live:flip(next)}),q=readOpticalChannel(dd.rgba,dd.w,dd.h,dd.anchor);
   check("582 strict same-color evidence "+down,q.staircase?.strictCount582>=13&&q.twoCandle578?.matched===true&&q.twoCandle578?.stairAligned===true);
   const thin=draw({candles:p.map(flip),live:flip(next)},-1,0,true);
   const th=readOpticalChannel(thin.rgba,thin.w,thin.h,thin.anchor);
   check("582 thin cannot authorize "+down,!th.staircase?.strictCount582&&!th.twoCandle578);
 }

 // 583: controlled small current body; preceding candle remains strict.
 for(const down of [false,true]){
   const flip=c=>down?{...c,open:300-c.open,close:300-c.close,high:300-c.low,low:300-c.high}:c;
   const p=stairBars.slice(0,-1).map(c=>({...c})),last=p.at(-1);
   p[p.length-1]={...last,open:109.8,close:110,low:109.65,high:110.15};
   const next={open:110,close:111,low:109.9,high:111.15};
   const f=draw({candles:p.map(flip),live:flip(next)}),x=f.anchor;
   function tiny(rows,width=7){
     const rgba=new Uint8ClampedArray(f.rgba),c=down?[210,65,35]:[40,190,75];
     let bottom=0,top=f.h;
     for(let y=0;y<f.h;y++)for(let xx=x-3;xx<=x+3;xx++){
       const i=(y*f.w+xx)*4;if(rgba[i]===c[0]&&rgba[i+1]===c[1]&&rgba[i+2]===c[2]){top=Math.min(top,y);bottom=Math.max(bottom,y);}
       rgba[i]=24;rgba[i+1]=30;rgba[i+2]=44;
     }
     const cy=Math.round((top+bottom)/2);
     for(let y=cy;y<cy+rows;y++)for(let xx=x-Math.floor(width/2);xx<=x+Math.floor(width/2);xx++){
       const i=(y*f.w+xx)*4;rgba[i]=c[0];rgba[i+1]=c[1];rgba[i+2]=c[2];
     }
     return rgba;
   }
   const small=readOpticalChannel(tiny(4),f.w,f.h,x,{left:x-3,right:x+3});
   check("583 four filled rows "+down,small.twoCandle578?.matched===true&&small.twoCandle578?.stairAligned===true);
   check("583 three rows rejected "+down,!readOpticalChannel(tiny(3),f.w,f.h,x,{left:x-3,right:x+3}).twoCandle578);
   check("583 narrow wick rejected "+down,!readOpticalChannel(tiny(8,1),f.w,f.h,x,{left:x,right:x}).twoCandle578);
   check("583 wrong anchor rejected "+down,!readOpticalChannel(tiny(4),f.w,f.h,x-19,{left:x-3,right:x+3}).twoCandle578);
   check("583 no relaxed bounds no new permission "+down,!readOpticalChannel(tiny(4),f.w,f.h,x).twoCandle578);
 }
 return checks;
}
const checks=testOptical();
// Approximate wick coordinates measured in the supplied AUD/CAD frame at 44s.
// Screen pixels, not actual market quotes or a trade-performance test.
const rows=[[228,532,573,569,548],[235,524,549,548,544],[241,528,571,543,568],[247,558,587,569,566],[254,526,583,567,527],[260,508,535,527,517],[266,498,527,517,514],[272,501,527,514,527],[279,494,535,517,500],[285,464,524,501,468],[291,464,531,469,510],[298,462,537,510,469],[304,440,487,469,444]];
const bars=rows.map(([x,hi,lo,o,c])=>({x,high:-hi,low:-lo,open:-o,close:-c}));
const check=(name,ok)=>{if(!ok)throw Error(name);checks.push(name);};
const guide=visualWatchLines570(bars,480,960,"BUY");
check("AUD/CAD frame visual guide",Array.isArray(guide)&&guide.length===2);
check("upper line near observed highs at live X",guide[0].y2*960>=420&&guide[0].y2*960<=465);
check("parallel actual X slopes",Math.abs((guide[0].y2-guide[0].y1)-(guide[1].y2-guide[1].y1))<1e-10);
const flipped=bars.map(c=>({...c,open:-960-c.open,close:-960-c.close,high:-960-c.low,low:-960-c.high}));
const down=visualWatchLines570(flipped,480,960,"SELL");
check("mirror descending guide",down&&Math.abs(down[0].y2-(1-guide[1].y2))<1e-10);
check("reject direction mismatch",visualWatchLines570(bars,480,960,"SELL")===null);
check("reject insufficient history",visualWatchLines570(bars.slice(-10),480,960,"BUY")===null);
check("reject broken live close",visualWatchLines570([...bars.slice(0,-1),{...bars.at(-1),close:-800}],480,960,"BUY")===null);
console.log(checks);
