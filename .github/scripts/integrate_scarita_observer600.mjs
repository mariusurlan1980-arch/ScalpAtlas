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
  if(!Array.isArray(bars)||bars.length<6||!(w>0&&h>0))return null;
  bars=bars.slice(-9);
  if(!bars.every((c,i)=>c&&[c.open,c.close,c.high,c.low,c.x].every(Number.isFinite)&&c.high>=Math.max(c.open,c.close)&&c.low<=Math.min(c.open,c.close)&&(i===0||c.x>bars[i-1].x)))return null;
  const live=bars.at(-1),resume=bars.at(-2);
  const direction=resume.close>resume.open?1:resume.close<resume.open?-1:0;
  if(!direction)return null;
  const same=c=>direction*(c.close-c.open)>0;
  const opposite=c=>direction*(c.close-c.open)<0;
  let pattern=null;
  for(const rn of [2,1]){
    if(pattern)break;
    const run=bars.slice(-rn-1,-1);
    if(run.length!==rn||!run.every((c,i)=>same(c)&&(i===0||direction*(c.close-run[i-1].close)>0)))continue;
    for(const pn of [3,2]){
      if(pattern)break;
      const pull=bars.slice(-rn-pn-1,-rn-1);
      if(pull.length!==pn||!pull.every((c,i)=>opposite(c)&&(i===0||direction*(c.close-pull[i-1].close)<0)))continue;
      for(const tn of [3,2]){
        if(bars.length<tn+pn+rn+1)continue;
        const trend=bars.slice(-rn-pn-tn-1,-rn-pn-1);
        if(!trend.every((c,i)=>same(c)&&(i===0||direction*(c.close-trend[i-1].close)>0)))continue;
        const end=trend.at(-1).close,advance=direction*(end-trend[0].open);
        const extreme=direction===1?Math.min(...pull.map(c=>c.low)):Math.max(...pull.map(c=>c.high));
        const depth=direction*(end-extreme);
        if(!(advance>0&&depth>0&&depth<=advance*.6&&direction*(run[0].close-pull.at(-1).close)>0))continue;
        pattern={trend,pull,run};break;
      }
    }
  }
  if(!pattern)return null;
  const {trend,pull,run}=pattern,closed=[...trend,...pull,...run];
  const ranges=closed.map(c=>c.high-c.low).sort((a,b)=>a-b),t=ranges[Math.floor(ranges.length/2)]*.25;
  if(!(t>0))return null;
  // Only a closed resumption candle defines the local entry line.
  const v=direction===1?Math.max(...run.map(c=>c.high)):Math.min(...run.map(c=>c.low));
  const crossed=direction*(live.open-v)<=0&&direction*(live.close-v)>0;
  const sameColor=same(live),distance=Math.abs(live.close-v);
  if(distance>t)return null;
  const side=crossed&&sameColor?(direction===1?"BUY":"SELL"):"NONE";
  const level={left:run[0].x/w,right:live.x/w,top:-(v+t)/h,bottom:-(v-t)/h};
  return {breakout601:true,singleLine616:true,local627:true,local628:true,trend:direction===1?"UP":"DOWN",side,late617:false,mixed625:!sameColor,window627:closed.length+1,pullback628:pull.length,resumption628:run.length,level};
}
function tests628(){
  const mk=rows=>rows.map(([open,close,high,low],x)=>({open,close,high,low,x:x+1}));
  const mirror=bars=>bars.map(c=>({...c,open:-c.open,close:-c.close,high:-c.low,low:-c.high}));
  const two=mk([[10,13,14,9],[13,16,17,12],[16,15,16.3,14.8],[15,14.5,15.2,14],[14.5,16,17,14],[16,17.4,18,15.5]]);
  const three=mk([[8,10,11,7],[10,13,14,9],[13,16,17,12],[16,15.5,16.3,15],[15.5,15,15.7,14.8],[15,14.5,15.2,14],[14.5,15.5,16,14],[15.5,16,17,15],[16,17.4,18,15.5]]);
  for(const [bars,pn,rn] of [[two,2,1],[three,3,2]]){
    const e=breakoutLocalEvidence(bars,100,100),s=breakoutLocalEvidence(mirror(bars),100,100);
    if(e?.side!=="BUY"||s?.side!=="SELL"||e.pullback628!==pn||s.pullback628!==pn||e.resumption628!==rn)throw Error("Local pattern rejected "+JSON.stringify([e,s]));
    if(Math.abs(-(e.level.top+e.level.bottom)*50-17)>1e-8||Math.abs(-(s.level.top+s.level.bottom)*50+17)>1e-8)throw Error("Line not at local resumption extreme");
    const near=bars.map((c,i)=>i===bars.length-1?{...c,close:16.8}:c);
    const watch=breakoutLocalEvidence(near,100,100);
    if(watch?.side!=="NONE"||JSON.stringify(watch.level)!==JSON.stringify(e.level))throw Error("Watching moved level");
    const late=bars.map((c,i)=>i===bars.length-1?{...c,close:22,high:23}:c);
    if(breakoutLocalEvidence(late,100,100)!==null||breakoutLocalEvidence(mirror(late),100,100)!==null)throw Error("Far line displayed");
    const gap=bars.map((c,i)=>i===bars.length-1?{...c,open:17.2,close:17.4,high:18,low:17}:c);
    const red=bars.map((c,i)=>i===bars.length-1?{...c,open:17.5,close:16.5,high:18,low:16}:c);
    const deep=bars.map((c,i)=>i===bars.length-rn-2?{...c,low:8}:c);
    for(const v of [gap,red,deep])for(const test of [v,mirror(v)])if(["BUY","SELL"].includes(breakoutLocalEvidence(test,100,100)?.side))throw Error("Invalid entry accepted");
  }
  const short=mk([[10,13,14,9],[13,16,17,12],[16,14.5,16.5,14],[14.5,16,17,14],[16,17.4,18,15.5]]);
  if(breakoutLocalEvidence(short,100,100)!==null)throw Error("One candle pullback accepted");
  const old=mk([[50,55,90,49],...two.map(c=>[c.open,c.close,c.high,c.low])]);
  const e=breakoutLocalEvidence(old,100,100);
  if(e?.side!=="BUY"||Math.abs(-(e.level.top+e.level.bottom)*50-17)>1e-8)throw Error("Old level used");
  return "SA628 local 2-3 pullback: symmetric BUY/SELL, stable local line, wait, late, gap, deep and old-level checks passed";
}
console.log(tests628());

const file=process.argv[2];
if(!file)throw Error("Specify assembled HTML");
let html=readFileSync(file,"utf8");
const once=(a,b)=>{if(html.split(a).length!==2)throw Error("Unexpected anchor: "+a);html=html.replace(a,()=>b);};
// BREAKOUT uses a local 6-9 contiguous-candle continuation pattern with 2-3 pullback candles. The older
// channel/staircase observers still require thirteen; only the local
// breakout evidence is returned from the shorter strict suffix.
once('if(recent.length<13)return {status:"INSUFFICIENT_CANDLES",count:recent.length};',
     'if(recent.length<6)return {status:"INSUFFICIENT_CANDLES",count:recent.length};');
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
