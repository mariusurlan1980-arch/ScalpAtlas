// SCALP CHANNEL — offline experimental signal detector only.
function detectChannel(candles, live, structureOnly=false, minHistory=16, relaxedWatch=false, pilotEdge=false, earlyResume573=false) {
  // Candles must be time-ordered, closed, and equally spaced M5 observations.
  const valid = c => c && [c.open,c.high,c.low,c.close].every(Number.isFinite) &&
    c.low <= Math.min(c.open,c.close) && c.high >= Math.max(c.open,c.close);
  if (!Array.isArray(candles) || candles.length < Math.max(12,minHistory) || !candles.every(valid) || !valid(live)) return null;
  const relaxed=structureOnly && relaxedWatch;
  const history = candles.slice(-24);
  const n = history.length;
  // Exclude the last two completed candles from the fit, so the pullback/trigger
  // cannot itself manufacture the channel.
  const fit = history.slice(0,-2);
  const mean = a => a.reduce((s,v)=>s+v,0)/a.length;
  const typical = mean(fit.map(c=>c.high-c.low));
  if (typical<=0) return null;
  const linear = (points) => {
    const x=mean(points.map(p=>p.x)), y=mean(points.map(p=>p.y));
    const den=points.reduce((s,p)=>s+(p.x-x)**2,0);
    if (!den) return null;
    const slope=points.reduce((s,p)=>s+(p.x-x)*(p.y-y),0)/den;
    return {slope,intercept:y-slope*x};
  };
  const peaks=[], troughs=[];
  for(let i=1;i<fit.length-1;i++){
    if(fit[i].high>=fit[i-1].high && fit[i].high>fit[i+1].high) peaks.push({x:i,y:fit[i].high});
    if(fit[i].low<=fit[i-1].low && fit[i].low<fit[i+1].low) troughs.push({x:i,y:fit[i].low});
  }
  if(peaks.length<2||troughs.length<2) return null;
  const hi=linear(peaks),lo=linear(troughs);
  if(!hi||!lo||hi.slope*lo.slope<=0) return null;
  const slope=(hi.slope+lo.slope)/2;
  if(Math.abs(slope)<typical*.035 || Math.abs(hi.slope-lo.slope)>Math.abs(slope)*(relaxed?1.0:.65)) return null;
  const top=mean(peaks.map(p=>p.y-slope*p.x)), bottom=mean(troughs.map(p=>p.y-slope*p.x));
  const width=top-bottom;
  if(width<typical*.8) return null;
  const zone=(p,i)=>(p-(bottom+slope*i))/width;
  const inside=fit.filter((c,i)=>zone(c.close,i)>=-.12&&zone(c.close,i)<=1.12).length/fit.length;
  if(inside<(relaxed?.65:.85)) return null;
  const bullish=slope>0, dir=bullish?"BUY":"SELL";
  if(structureOnly){
    // A staircase needs repeated meaningful counter-trend swings, not a
    // nearly vertical run with isolated tiny opposing candles.
    const turns=(bullish?peaks:troughs).map(p=>p.x);
    const opposite=bullish?troughs:peaks;
    let pullbacks=0,lastEnd=-1;
    for(const i of turns){
      if(i<=lastEnd)continue;
      const next=opposite.find(p=>p.x>i&&p.x-i<=6);
      if(!next)continue;
      const depth=bullish?fit[i].high-next.y:next.y-fit[i].low;
      if(depth>=width*.30){pullbacks++;lastEnd=next.x;}
    }
    if(pullbacks<(pilotEdge&&!relaxed?1:2)||Math.abs(slope)>width*.30)return null;
    // WATCH is independent of entry color. Reject already broken channels.
    const recent=[history[n-2],history[n-1],live];
    if(recent.some((c,j)=>zone(c.close,n-2+j)<(relaxed?-.30:-.12)||zone(c.close,n-2+j)>(relaxed?1.30:1.12)))return null;
    return {variant:"WATCH",direction:dir,channel:{slope,bottom,top,width,fitCount:fit.length},inside};
  }
  const progress=(p,i)=>bullish?zone(p,i):1-zone(p,i);
  const prev=history[n-1],prev2=history[n-2];
  const body=(c)=>bullish?c.close-c.open:c.open-c.close;
  // Either first resumption after a pullback, or second same-direction candle.
  const pullback=body(prev)<0?prev:body(prev2)<0&&body(prev)>0?prev2:null;
  if(!pullback) return null;
  // 573: opt-in early first resumption only, not a second trend candle.
  // Normal A and B behavior and the strict fitted channel stay unchanged.
  const weakFirst=pilotEdge && earlyResume573 && !relaxedWatch && pullback===prev &&
    body(live)<typical*.20 && body(live)>=typical*.15 &&
    body(live)>=Math.max(width*.04,-body(prev)*.10);
  if(body(live)<typical*(pilotEdge?.20:.25) && !weakFirst) return null;
  const pi=pullback===prev?n-1:n-2;
  const pullZone=progress(bullish?pullback.low:pullback.high,pi);
  const entryZone=progress(live.close,n);
  if(pullZone<-.12||pullZone>.62||entryZone<0||entryZone>.78) return null;
  if(progress(live.close,n)<=progress(live.open,n)) return null;
  if(weakFirst){
    const liveEdge=progress(bullish?live.low:live.high,n);
    const openGap=Math.abs(live.open-prev.close);
    if(pullZone>.30 || entryZone<.03 || entryZone>=.32 ||
       liveEdge<-.12 || liveEdge>.30 || openGap>typical*.12 ||
       (bullish?live.close-prev.close:prev.close-live.close)<typical*.10) return null;
  }
  // A is a return from the trend-side edge with early confirmation.
  // B is a continuation confirmed in the interior. Mutually exclusive.
  // 565: modest DEMO pilot relaxation, still no middle-channel A entry.
  const early= !pilotEdge || (entryZone-pullZone<=.45 && body(live)<=width*.45 &&
    (pullback===prev || body(prev)+body(live)<=width*.45));
  const variant=pullZone<=(pilotEdge?.36:.30)&&entryZone<.40&&early?"A":entryZone>=.40&&entryZone<=.65?"B":null;
  if(!variant) return null;
  return {variant, direction:dir, channel:{slope,bottom,top,width,fitCount:fit.length},pullZone,entryZone,entryPrice:live.close,...(weakFirst?{entryMode:"EARLY_RESUME_573"}:{})};
}

function settleSimulation(signal, entryTime, observation, stake=1) {
  if(!signal||!["BUY","SELL"].includes(signal.direction)||!Number.isFinite(signal.entryPrice)||
     !Number.isFinite(entryTime)||!observation||!Number.isFinite(observation.price)||
     observation.time!==entryTime+300000||!Number.isFinite(stake)||stake<=0)return null;
  const delta=(observation.price-signal.entryPrice)*(signal.direction==="BUY"?1:-1);
  const outcome=delta>0?"WIN":delta<0?"LOSS":"DRAW";
  return {variant:signal.variant,outcome,pnl:outcome==="WIN"?stake*.92:outcome==="LOSS"?-stake:0};
}

export {detectChannel, settleSimulation};
