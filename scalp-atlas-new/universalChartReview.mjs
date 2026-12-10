// Historical chart review only. Reuses the SA597 geometry, not execution gates.
// Accepts fully closed, equally spaced candles, with epoch timestamps in ms.
// No account, broker, signal dispatch, live screen access or order interface.
function detectStaircase574(bars,w=0,h=0){
  if(!Array.isArray(bars)||bars.length<13)return null;
  const closed=bars.slice(-25,-1),live=bars[bars.length-1];
  if(![...closed,live].every(c=>c&&[c.open,c.close,c.high,c.low].every(Number.isFinite)&&c.high>=Math.max(c.open,c.close)&&c.low<=Math.min(c.open,c.close)))return null;
  const ranges=closed.map(c=>c.high-c.low).sort((a,b)=>a-b);
  const typical=ranges[Math.floor(ranges.length/2)];
  if(!(typical>0))return null;
  const minStep=typical*.20,minSwing=typical*.45;
  const pivots=[];
  for(let i=1;i<closed.length-1;i++){
    const c=closed[i],p=closed[i-1],n=closed[i+1];
    const peak=c.high>p.high&&c.high>=n.high,trough=c.low<p.low&&c.low<=n.low;
    if(peak===trough)continue;
    const type=peak?"H":"L",value=peak?c.high:c.low,prev=pivots[pivots.length-1];
    if(prev&&prev.type===type){
      if(type==="H"?value>prev.value:value<prev.value)pivots[pivots.length-1]={i,type,value};
    }else pivots.push({i,type,value});
  }
  const last=pivots.slice(-4);
  if(last.length<4||last[last.length-1].i<closed.length-5)return null;
  const highs=last.filter(p=>p.type==="H"),lows=last.filter(p=>p.type==="L");
  if(highs.length!==2||lows.length!==2)return null;
  if(last.slice(1).some((p,i)=>Math.abs(p.value-last[i].value)<minSwing))return null;
  const up=highs[1].value-highs[0].value>=minStep&&lows[1].value-lows[0].value>=minStep;
  const down=highs[0].value-highs[1].value>=minStep&&lows[0].value-lows[1].value>=minStep;
  if(!up&&!down)return null;
  const direction=up?"BUY":"SELL";
  const recentLow=lows[1].value,recentHigh=highs[1].value;
  if(up?live.close<recentLow-typical*.15:live.close>recentHigh+typical*.15)return null;
  const prev=closed[closed.length-1],body=c=>up?c.close-c.open:c.open-c.close;
  const resumed=body(prev)<=-typical*.10&&body(live)>=typical*.15&&
    (up?live.close>prev.close:live.close<prev.close)&&
    (up?live.low>=recentLow-typical*.15:live.high<=recentHigh+typical*.15)&&
    (up?live.close<=recentHigh+typical*.15:live.close>=recentLow-typical*.15);
  // 575: render two actual confirmed pivot levels as step paths.
  // Never extrapolate the last level beyond the current candle.
  const path=ps=>{
    const a=ps[0],b=ps[1],x1=closed[a.i].x/w,x2=closed[b.i].x/w,x3=live.x/w,y1=-a.value/h,y2=-b.value/h;
    return [x1,y1,x2,y1,x2,y2,x3,y2];
  };
  const display=w>0&&h>0?[...path(highs),...path(lows)]:null;
  const marker={x:live.x/w,y:-live.close/h};
  const geometry=display&&display.every(v=>Number.isFinite(v)&&v>=0&&v<=1)&&
    [marker.x,marker.y].every(v=>Number.isFinite(v)&&v>=0&&v<=1)?{displaySteps:display,marker,coordinateSpace:"NORMALIZED_CHART_PIXELS"}:{};
  // 576: descriptive optical structure score, never a probability or order input.
  const clamp=v=>Math.max(0,Math.min(1,v));
  const highStep=Math.abs(highs[1].value-highs[0].value),lowStep=Math.abs(lows[1].value-lows[0].value);
  const recentSwing=Math.abs(last[3].value-last[2].value);
  const priorSwing=Math.abs(last[2].value-last[1].value);
  const swingRatio=priorSwing>0?recentSwing/priorSwing:0;
  const retracement=clamp(swingRatio/.35)*clamp(1.25/Math.max(swingRatio,.01));
  const elapsedHigh=highs[1].i-highs[0].i,elapsedLow=lows[1].i-lows[0].i;
  const regularity=(Math.min(highStep,lowStep)/Math.max(highStep,lowStep)+
    Math.min(elapsedHigh,elapsedLow)/Math.max(elapsedHigh,elapsedLow))/2;
  const scoreParts={
    highs:Math.round(25*clamp(highStep/(typical*.8))),
    lows:Math.round(25*clamp(lowStep/(typical*.8))),
    pullback:Math.round(20*retracement),
    resumption:resumed?Math.round(10+10*clamp(body(live)/(typical*.45))):0,
    regularity:Math.round(10*clamp(regularity))
  };
  const qualityScore=Object.values(scoreParts).reduce((a,b)=>a+b,0);
  return {status:resumed?"RESUMPTION":"STRUCTURE",direction,steps:2,observationOnly:true,...geometry,qualityScore,scoreParts};
}

export function reviewClosedStaircase(candles, intervalMs) {
  if (!Number.isSafeInteger(intervalMs) || intervalMs <= 0 ||
      !Array.isArray(candles) || candles.length < 13) return {status:"UNKNOWN"};
  const bars = candles.slice(-25);
  for (let i=0;i<bars.length;i++) {
    const b=bars[i];
    if (!b || b.closed!==true || !Number.isSafeInteger(b.time) ||
        ![b.open,b.high,b.low,b.close].every(Number.isFinite) ||
        b.high<Math.max(b.open,b.close) || b.low>Math.min(b.open,b.close) ||
        (i>0 && b.time-bars[i-1].time!==intervalMs)) return {status:"UNKNOWN"};
  }
  const observation=detectStaircase574(bars);
  if (!observation) return {status:"NO_STRUCTURE"};
  return {status:observation.status, structure:observation.direction==="BUY"?"ASCENDING":"DESCENDING",
    qualityScore:observation.qualityScore, observationOnly:true};
}
