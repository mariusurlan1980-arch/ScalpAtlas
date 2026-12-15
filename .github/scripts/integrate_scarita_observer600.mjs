import {readFileSync,writeFileSync} from "node:fs";
import {Script} from "node:vm";

// Read-only evidence based on the same contiguous optical candles.
function breakoutLocalEvidenceBase625(bars,w,h){
  if(bars.length<7||!(w>0&&h>0))return null;
  bars=bars.slice(-7);
  const past=bars.slice(0,-1),live=bars.at(-1),recent=past.slice(-3);
  if(!bars.every(c=>[c.open,c.close,c.high,c.low,c.x].every(Number.isFinite)&&c.high>=Math.max(c.open,c.close)&&c.low<=Math.min(c.open,c.close)))return null;
  if(!bars.every((c,i)=>i===0||c.x>bars[i-1].x))return null;
  const ranges=past.map(c=>c.high-c.low).sort((a,b)=>a-b);
  const t=ranges[Math.floor(ranges.length/2)]*.25;
  if(!(t>0))return null;
  // A single level determined exclusively from closed candles.
  // Choose the closest repeatedly tested high or low to the last close.
  // A forming candle cannot move the level by changing its direction.
  const ref=past.at(-1).close;
  const candidates=[...new Set(recent.flatMap(c=>[c.high,c.low]))]
    .filter(v=>past.filter(c=>Math.abs(c.high-v)<=t||Math.abs(c.low-v)<=t).length>=2)
    .sort((a,b)=>Math.abs(a-ref)-Math.abs(b-ref)||a-b);
  if(!candidates.length)return null;
  const v=candidates[0];
  // DEMO: the same tolerance used to draw the line bounds also limits
  // the observable crossing distance. Never chase a candle beyond it.
  const crossedUp=live.open<v&&live.close>v;
  const crossedDown=live.open>v&&live.close<v;
  const distance=Math.abs(live.close-v);
  const late617=(crossedUp||crossedDown)&&distance>t;
  // SA621: veto a strongly opposing direction measured exclusively
  // on the six closed optical candles; leave neutral structure eligible.
  const changes=past.slice(1).map((c,i)=>c.close-past[i].close);
  const net=past.at(-1).close-past[0].close;
  const rising=changes.filter(d=>d>0).length>=4&&net>=4*t;
  const falling=changes.filter(d=>d<0).length>=4&&net<=-4*t;
  const opposing621=(crossedUp&&falling)||(crossedDown&&rising);
  const buy=crossedUp&&!late617&&!opposing621;
  const sell=crossedDown&&!late617&&!opposing621;
  const level={left:bars[0].x/w,right:live.x/w,top:-(v+t)/h,bottom:-(v-t)/h};
  return {breakout601:true,singleLine616:true,trend:rising?"UP":falling?"DOWN":"FLAT",side:buy?"BUY":sell?"SELL":"NONE",late617,opposing621,level};
}
// SA625: require the two most recent CLOSED candles and the current
// crossing candle to have the same strict direction. Doji is not a color.
// Earlier candles still determine the breakout level, not entry color.
function breakoutLocalEvidence625(bars,w,h){
  const evidence=breakoutLocalEvidenceBase625(bars,w,h);
  if(!evidence)return null;
  const entryCandles=bars.slice(-3);
  const allGreen=entryCandles.every(c=>c.close>c.open);
  const allRed=entryCandles.every(c=>c.close<c.open);
  const mixed625=(evidence.side==="BUY"&&!allGreen)||(evidence.side==="SELL"&&!allRed);
  return {...evidence,side:mixed625?"NONE":evidence.side,mixed625,entryColors625:allGreen?"GREEN":allRed?"RED":"MIXED"};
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
const fixture=[[10,13,14,9],[13,16,17,12],[16,15,17,13],[15,17,18,14],[17,16,18,15],[16,17,18,15],[17,18.5,19,16]].map(([open,close,high,low],x)=>({open,close,high,low,x:x+1}));
const mirror=fixture.map(c=>({...c,open:-c.open,close:-c.close,high:-c.low,low:-c.high}));
const invalid=fixture.map((c,i)=>i===6?{...c,high:c.close-1}:c);
if(breakoutLocalEvidenceBase625(invalid,100,100)!==null)throw Error("Invalid OHLC accepted");
if(breakoutLocalEvidenceBase625(fixture.slice(1),100,100)!==null)throw Error("Six-bar breakout accepted");
const shallow=fixture.map((c,i)=>i===6?{...c,close:18.1,high:19}:c);
if(breakoutLocalEvidenceBase625(shallow,100,100)?.side!=="BUY")throw Error("Central line breakout rejected");
const waiting=fixture.map((c,i)=>i===6?{...c,close:17,high:18}:c);
const reverse616=fixture.map((c,i)=>i===6?{...c,open:19,close:17.5,high:20,low:15}:c);
if(breakoutLocalEvidenceBase625(reverse616,100,100)?.side!=="SELL"||JSON.stringify(breakoutLocalEvidenceBase625(reverse616,100,100)?.level)!==JSON.stringify(breakoutLocalEvidenceBase625(fixture,100,100)?.level))throw Error("Same level bidirectional regression");
const far617=fixture.map((c,i)=>i===6?{...c,close:21,high:22}:c);
const farDown617=far617.map(c=>({...c,open:-c.open,close:-c.close,high:-c.low,low:-c.high}));
const boundary617=fixture.map((c,i)=>i===6?{...c,close:19,high:20}:c);
const touch617=fixture.map((c,i)=>i===6?{...c,close:18,high:19}:c);
for(const bars of [far617,farDown617]){
  const evidence=breakoutLocalEvidenceBase625(bars,100,100);
  if(evidence?.side!=="NONE"||evidence?.late617!==true)throw Error("Late breakout accepted");
}
if(JSON.stringify(breakoutLocalEvidenceBase625(far617,100,100)?.level)!==JSON.stringify(breakoutLocalEvidenceBase625(fixture,100,100)?.level))throw Error("Late breakout moved line");
for(const [bars,expected] of [[fixture,"BUY"],[mirror,"SELL"],[waiting,"NONE"],[boundary617,"BUY"],[touch617,"NONE"]]){
  const actual=breakoutLocalEvidenceBase625(bars,100,100)?.side;
  if(actual!==expected)throw Error("BREAKOUT LOCAL regression: expected "+expected+" got "+actual);
}

// Synthetic countertrend and aligned cases share the same closed candles.
const falling621=[[25,25,26,23],[25,23,25,21],[23,21,23,19],[21,19,21,17],[19,18,19,16],[18,17,18,15],[16.5,17.5,18,16]].map(([open,close,high,low],x)=>({open,close,high,low,x:x+1}));
const aligned621=falling621.map((c,i)=>i===6?{...c,open:17.5,close:16.5}:c);
const rising621=falling621.map(c=>({...c,open:-c.open,close:-c.close,high:-c.low,low:-c.high}));
const alignedUp621=aligned621.map(c=>({...c,open:-c.open,close:-c.close,high:-c.low,low:-c.high}));
for(const bars of [falling621,rising621]){
  const e=breakoutLocalEvidenceBase625(bars,100,100);
  if(e?.side!=="NONE"||e?.opposing621!==true||e?.late617!==false)throw Error("Countertrend veto regression");
}
if(breakoutLocalEvidenceBase625(aligned621,100,100)?.side!=="SELL"||breakoutLocalEvidenceBase625(alignedUp621,100,100)?.side!=="BUY")throw Error("Aligned breakout rejected");
if(JSON.stringify(breakoutLocalEvidenceBase625(falling621,100,100)?.level)!==JSON.stringify(breakoutLocalEvidenceBase625(aligned621,100,100)?.level))throw Error("Trend veto changed line");

// SA625 tests: preserve the old breakout geometry and reject mixed or
// neutral entry colors, symmetrically for BUY and SELL.
const green625=fixture.map((c,i)=>i===4?{...c,open:15}:c);
const red625=green625.map(c=>({...c,open:-c.open,close:-c.close,high:-c.low,low:-c.high}));
const doji625=green625.map((c,i)=>i===5?{...c,open:c.close}:c);
const mixedRed625=fixture.map(c=>({...c,open:-c.open,close:-c.close,high:-c.low,low:-c.high}));
for(const [bars,side] of [[green625,"BUY"],[red625,"SELL"]]){
  const e=breakoutLocalEvidence625(bars,100,100);
  if(e?.side!==side||e?.mixed625!==false)throw Error("Same-color entry rejected: "+side);
}
for(const bars of [fixture,mixedRed625,doji625]){
  const base=breakoutLocalEvidenceBase625(bars,100,100);
  const e=breakoutLocalEvidence625(bars,100,100);
  if(!["BUY","SELL"].includes(base?.side)||e?.side!=="NONE"||e?.mixed625!==true)throw Error("Mixed or doji entry accepted");
  if(JSON.stringify(e.level)!==JSON.stringify(base.level))throw Error("Color gate moved level");
}

function breakoutLocalEvidence(bars,w,h){
  if(!Array.isArray(bars)||bars.length<5||!(w>0&&h>0))return null;
  bars=bars.slice(-6);
  if(!bars.every((c,i)=>c&&[c.open,c.close,c.high,c.low,c.x].every(Number.isFinite)&&c.high>=Math.max(c.open,c.close)&&c.low<=Math.min(c.open,c.close)&&(i===0||c.x>bars[i-1].x)))return null;
  const live=bars.at(-1),resume=bars.at(-2),pullback=bars.at(-3);
  const direction=resume.close>resume.open?1:resume.close<resume.open?-1:0;
  if(!direction||direction*(pullback.close-pullback.open)>=0)return null;
  let trend=null;
  for(const n of [3,2]){
    if(bars.length<n+3)continue;
    const run=bars.slice(-n-3,-3);
    if(run.every((c,i)=>direction*(c.close-c.open)>0&&(i===0||direction*(c.close-run[i-1].close)>0))){
      trend=run;break;
    }
  }
  if(!trend)return null;
  const end=trend.at(-1).close,advance=direction*(end-trend[0].open);
  const depth=direction*(end-(direction===1?pullback.low:pullback.high));
  // Local pullback must be real and shallow, not a reversal of the prior move.
  if(!(advance>0&&depth>0&&depth<=advance*.6&&direction*(resume.close-pullback.close)>0))return null;
  const closed=[...trend,pullback,resume],ranges=closed.map(c=>c.high-c.low).sort((a,b)=>a-b);
  const t=ranges[Math.floor(ranges.length/2)]*.25;
  if(!(t>0))return null;
  // No historic level search: only the last CLOSED resumption candle.
  const v=direction===1?resume.high:resume.low;
  const crossed=direction*(live.open-v)<=0&&direction*(live.close-v)>0;
  const sameColor=direction*(live.close-live.open)>0;
  const distance=Math.abs(live.close-v),late617=crossed&&distance>t;
  // A far-away level is not a displayed entry opportunity.
  if(distance>t&&!crossed)return null;
  if(late617)return null;
  const side=crossed&&sameColor?(direction===1?"BUY":"SELL"):"NONE";
  const level={left:resume.x/w,right:live.x/w,top:-(v+t)/h,bottom:-(v-t)/h};
  return {breakout601:true,singleLine616:true,local627:true,trend:direction===1?"UP":"DOWN",side,late617:false,mixed625:!sameColor,window627:trend.length+3,level};
}
function tests627(){
  const mk=rows=>rows.map(([open,close,high,low],x)=>({open,close,high,low,x:x+1}));
  const mirror=bars=>bars.map(c=>({...c,open:-c.open,close:-c.close,high:-c.low,low:-c.high}));
  const buy=mk([[10,13,14,9],[13,16,17,12],[16,14.5,16.5,14],[14.5,16,17,14],[16,17.4,18,15.5]]);
  const six=mk([[8,10,11,7],[10,13,14,9],[13,16,17,12],[16,14.5,16.5,14],[14.5,16,17,14],[16,17.4,18,15.5]]);
  for(const [bars,n] of [[buy,5],[six,6]]){
    const e=breakoutLocalEvidence(bars,100,100),s=breakoutLocalEvidence(mirror(bars),100,100);
    if(e?.side!=="BUY"||s?.side!=="SELL"||e.window627!==n||s.window627!==n)throw Error("Local pattern rejected "+JSON.stringify([e,s]));
    if(Math.abs(-(e.level.top+e.level.bottom)*50-bars.at(-2).high)>1e-8)throw Error("Line not at local high");
    if(Math.abs(-(s.level.top+s.level.bottom)*50-mirror(bars).at(-2).low)>1e-8)throw Error("Line not at local low");
    const variants=[
      bars.map((c,i)=>i===bars.length-1?{...c,close:22,high:23}:c),
      bars.map((c,i)=>i===bars.length-1?{...c,open:17.5,close:16.5,high:18,low:16}:c),
      bars.map((c,i)=>i===bars.length-1?{...c,open:17.2,close:17.4,high:18,low:17}:c),
      bars.map((c,i)=>i===bars.length-3?{...c,low:9}:c),
      bars.map((c,i)=>i===bars.length-3?{...c,open:14,close:15}:c),
      bars.map((c,i)=>i===bars.length-2?{...c,open:c.close}:c)
    ];
    for(const v of variants)for(const test of [v,mirror(v)])if(["BUY","SELL"].includes(breakoutLocalEvidence(test,100,100)?.side))throw Error("Invalid local entry accepted");
    const near=bars.map((c,i)=>i===bars.length-1?{...c,close:16.8}:c);
    const watch=breakoutLocalEvidence(near,100,100);
    if(watch?.side!=="NONE"||JSON.stringify(watch.level)!==JSON.stringify(e.level))throw Error("Watching moved level");
    if(breakoutLocalEvidence(variants[0],100,100)!==null)throw Error("Far line displayed");
  }
  if(breakoutLocalEvidence(buy.slice(1),100,100)!==null)throw Error("Short pattern accepted");
  const old=mk([[50,55,90,49],...buy.map(c=>[c.open,c.close,c.high,c.low])]);
  const e=breakoutLocalEvidence(old,100,100);
  if(e?.side!=="BUY"||Math.abs(-(e.level.top+e.level.bottom)*50-17)>1e-8)throw Error("Old level used");
  return "local 2/3 trend candles, shallow pullback, 2 same-color resume candles, exact local level, late/mixed/deep/gap rejection passed";
}
tests627();

const file=process.argv[2];
if(!file)throw Error("Specify assembled HTML");
let html=readFileSync(file,"utf8");
const once=(a,b)=>{if(html.split(a).length!==2)throw Error("Unexpected anchor: "+a);html=html.replace(a,()=>b);};
// BREAKOUT uses a local 5-6 contiguous-candle continuation pattern. The older
// channel/staircase observers still require thirteen; only the local
// breakout evidence is returned from the shorter strict suffix.
once('if(recent.length<13)return {status:"INSUFFICIENT_CANDLES",count:recent.length};',
     'if(recent.length<5)return {status:"INSUFFICIENT_CANDLES",count:recent.length};');
once('if(bars.length<13)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length};',
     'if(bars.length<13)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length,scaritaV1:thinHistory?null:breakoutLocalEvidence(bars,w,h)};');
const anchor='const stairField574={...(stair574?{staircase:stair574}:{}),...(colors578?{twoCandle578:colors578}:{})};';
once(anchor,anchor+'\n  stairField574.scaritaV1=thinHistory?null:breakoutLocalEvidence(bars,w,h);');
const rescue='return thin.status==="WATCH"?{...thin,';
once(rescue,'if(strict.scaritaV1?.level)return strict;\n  '+rescue+'scaritaV1:thin.scaritaV1?{...thin.scaritaV1,side:"NONE"}:null,');
const entry='  window.ScalpAtlasAnalyze=function';
once(entry,breakoutLocalEvidence.toString()+'\n'+observeOnly600.toString()+'\n  window.ScaritaObserve600=observeOnly600;\n'+entry);
const script=html.match(/<script>([\s\S]*?)<\/script>/);
if(!script)throw Error("Missing script");
new Script(script[1]);
writeFileSync(file,html);
