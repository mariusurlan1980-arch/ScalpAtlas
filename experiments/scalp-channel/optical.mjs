import {detectChannel} from './channel.mjs';

// 578: use the strict contiguous suffix, not a skipped or thin-history bar.
function twoCandleEvidence578(bars,stair){
  if(!Array.isArray(bars)||bars.length<13)return null;
  const prev=bars[bars.length-2],live=bars[bars.length-1];
  // 583: only the independently located live body may use the 3px span.
  const readable=c=>c&&[c.open,c.close,c.x,c.width].every(Number.isFinite)&&c.width>=3;
  if(!readable(prev)||!readable(live)||Math.abs(prev.close-prev.open)<5||live.x<=prev.x)return null;
  const small=live.smallLive583===true&&live.width>=5;
  if(Math.abs(live.close-live.open)<(small?3:5))return null;
  const dir=c=>c.close>c.open?"BUY":"SELL";
  const previous=dir(prev),current=dir(live);
  return {previous,current,matched:previous===current,stairAligned:!!stair&&stair.observationOnly===true&&stair.direction===current};
}
// 574: independent observation, not an order or channel authorization.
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
// Visual WATCH guide only. Fit recent closed bars in actual pixel X,
// using a median of separated slopes and robust wick boundaries.
// Never replace the geometry or thresholds used for execution.
function visualWatchLines570(bars,w,h,direction){
  const closed=bars.slice(0,-1).slice(-12),live=bars[bars.length-1];
  if(closed.length<12||!live)return null;
  const median=a=>{const s=a.slice().sort((x,y)=>x-y),i=Math.floor(s.length/2);return s.length%2?s[i]:(s[i-1]+s[i])/2;};
  const slopes=[];
  for(let i=0;i<closed.length;i++)for(let j=i+3;j<closed.length;j++){
    const dx=closed[j].x-closed[i].x;
    if(dx>0)slopes.push(((closed[j].high+closed[j].low)-(closed[i].high+closed[i].low))/(2*dx));
  }
  if(!slopes.length)return null;
  const slope=median(slopes);
  if(!Number.isFinite(slope)||(direction==="BUY"?slope<=0:direction==="SELL"?slope>=0:true))return null;
  const quantile=(a,q)=>{const s=a.slice().sort((x,y)=>x-y),i=(s.length-1)*q,j=Math.floor(i);return s[j]+(s[Math.min(j+1,s.length-1)]-s[j])*(i-j);};
  const top=quantile(closed.map(c=>c.high-slope*c.x),.90)+1;
  const bottom=quantile(closed.map(c=>c.low-slope*c.x),.10)-1;
  const width=top-bottom;
  if(!Number.isFinite(width)||width<3)return null;
  const zone=c=>(c.close-(bottom+slope*c.x))/width;
  if(closed.filter(c=>zone(c)>=-.10&&zone(c)<=1.10).length<10||zone(live)<-.25||zone(live)>1.25)return null;
  const x1=closed[0].x,x2=live.x;
  const line=b=>({x1:x1/w,y1:-(b+slope*x1)/h,x2:x2/w,y2:-(b+slope*x2)/h});
  const result=[line(top),line(bottom)];
  return result.every(l=>[l.x1,l.y1,l.x2,l.y2].every(v=>Number.isFinite(v)&&v>=0&&v<=1))?result:null;
}
function readOpticalChannel(p,w,h,anchorX,smallBounds583=null){
  const strict=readOpticalChannelPass568(p,w,h,anchorX,false,smallBounds583);
  if(smallBounds583)return strict; // never rescue entry with a thin-history read
  // A denser historical read may rescue the five-minute WATCH, never an entry.
  // The existing live anchor and strict execution geometry are unchanged.
  if(!["INSUFFICIENT_CANDLES","INSUFFICIENT_CONTIGUOUS_CANDLES","NO_CHANNEL_SIGNAL"].includes(strict.status))return strict;
  const thin=readOpticalChannelPass568(p,w,h,anchorX,true);
  // 582: keep all strict staircase evidence together; thin history cannot create it.
  return thin.status==="WATCH"?{...thin,...(strict.staircase?{staircase:strict.staircase,...(strict.twoCandle578?{twoCandle578:strict.twoCandle578}:{})}:{})}:strict;
}
function readOpticalChannelPass568(p,w,h,anchorX,thinHistory,smallBounds583=null){
  if(!Number.isInteger(w)||!Number.isInteger(h)||w<150||h<100||!p||p.length!==w*h*4||!Number.isFinite(anchorX))return {status:"INVALID_FRAME"};
  const y0=Math.floor(h*.055),y1=Math.floor(h*.96),x0=Math.floor(w*.035),x1=Math.floor(w*.91);
  const color=(x,y)=>{
    const i=(y*w+x)*4,r=p[i],g=p[i+1],b=p[i+2];
    return g>=78&&g>r*1.38&&g>b*1.15&&g-r>34?1:r>=95&&r>g*1.42&&r>b*1.25&&r-g>34?-1:0;
  };
  const groups=[];
  let run=null;
  for(let x=x0;x<=x1;x++){
    let green=0,red=0;
    if(x<x1)for(let y=y0;y<y1;y++){const c=color(x,y);if(c===1)green++;else if(c===-1)red++;}
    const smallColumn583=!thinHistory&&smallBounds583&&x>=smallBounds583.left&&x<=smallBounds583.right;
    const minColumn=thinHistory?3:smallColumn583?4:5;
    const dir=green>=minColumn&&green>2*red?1:red>=minColumn&&red>2*green?-1:0;
    if(run&&dir!==run.dir){groups.push(run);run=null;}
    if(dir){if(!run)run={l:x,r:x,dir};else run.r=x;}
  }
  const found=[];
  for(const g of groups){
    const gw=g.r-g.l+1;
    if(gw<(thinHistory?2:3)||gw>Math.max(18,w*.055))continue;
    const small583=!thinHistory&&smallBounds583&&g.l===smallBounds583.left&&g.r===smallBounds583.right;
    if(small583&&gw<5)continue;
    let best=0,bestStart=-1,start=-1,len=0;
    for(let y=y0;y<y1;y++){
      let n=0;for(let x=g.l;x<=g.r;x++)if(color(x,y)===g.dir)n++;
      if(n>=Math.ceil(gw*(small583?.8:.75))){if(!len)start=y;len++;if(len>best){best=len;bestStart=start;}}
      else len=0;
    }
    if(best<(small583?4:thinHistory&&gw===2?3:2)||best>h*.25)continue;
    if(small583&&best>5)continue;
    const top=bestStart,bottom=top+best-1,cx=Math.round((g.l+g.r)/2);
    let hi=top,lo=bottom;
    const wick=y=>color(cx,y)===g.dir||color(cx-1,y)===g.dir||color(cx+1,y)===g.dir;
    while(hi>y0&&wick(hi-1))hi--;
    while(lo<y1-1&&wick(lo+1))lo++;
    if(lo-hi>h*.30)continue;
    found.push({x:(g.l+g.r)/2,width:gw,open:g.dir===1?-bottom:-top,close:g.dir===1?-top:-bottom,high:-hi,low:-lo,...(small583?{smallLive583:true}:{})});
  }
  const end=found.findIndex(c=>Math.abs(c.x-anchorX)<=Math.max(2,c.width*.55));
  if(end<0||end!==found.length-1||found[end].width<3||
     (smallBounds583&&(!found[end].smallLive583||groups.at(-1)?.l!==smallBounds583.left)))return {status:"LIVE_CANDLE_UNVERIFIED"};
  const recent=found.slice(Math.max(0,end-24),end+1);
  if(recent.length<13)return {status:"INSUFFICIENT_CANDLES",count:recent.length};
  // Keep the contiguous suffix only. A gap means an unreadable candle;
  // never create a false staircase by silently skipping it.
  const spacings=recent.slice(1).map((c,i)=>c.x-recent[i].x);
  const sorted=spacings.slice().sort((a,b)=>a-b),spacing=sorted[Math.floor(sorted.length/2)];
  if(spacing<=0)return {status:"AMBIGUOUS_SPACING"};
  let start=0;
  for(let i=0;i<spacings.length;i++)if(Math.abs(spacings[i]-spacing)>Math.max(2,spacing*.18))start=i+1;
  let bars=recent.slice(start);
  if(bars.length<13)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length};
  const detectedStair582=thinHistory?null:detectStaircase574(bars,w,h);
  const stair574=detectedStair582?{...detectedStair582,strictCount582:bars.length}:null;
  const colors578=thinHistory?null:twoCandleEvidence578(bars,stair574);
  const stairField574={...(stair574?{staircase:stair574}:{}),...(colors578?{twoCandle578:colors578}:{})};
  // Prefer a long structure, then a recent 16/12-bar structure; never bridge missing bars.
  let structure=null,entry=null;
  for(const size of [...new Set([bars.length,17,13])].filter(n=>n<=bars.length&&n>=13)){
    const candidate=bars.slice(-size),live=candidate[candidate.length-1],past=candidate.slice(0,-1);
    structure=detectChannel(past,live,true,12,false,true);
    if(structure){bars=candidate;if(!thinHistory)entry=detectChannel(past,live,false,12,false,true,true);break;}
  }
  // Relaxed geometries authorize observation only. Strict search above is unchanged.
  if(!structure){
    for(const size of [...new Set([bars.length,17,13])].filter(n=>n<=bars.length&&n>=13)){
      const candidate=bars.slice(-size),live=candidate[candidate.length-1],past=candidate.slice(0,-1);
      structure=detectChannel(past,live,true,12,true);
      if(structure){bars=candidate;break;}
    }
  }
  const live=bars[bars.length-1],past=bars.slice(0,-1);
  const signal=entry||structure;
  if(!signal)return {status:"NO_CHANNEL_SIGNAL",count:bars.length,...stairField574};
  const c=signal.channel,n=past.length,first=bars[0].x;
  const y=(v)=>-v/h;
  const lines=[
    {x1:first/w,y1:y(c.top),x2:live.x/w,y2:y(c.top+c.slope*n)},
    {x1:first/w,y1:y(c.bottom),x2:live.x/w,y2:y(c.bottom+c.slope*n)}
  ];
  const marker={x:live.x/w,y:y(live.close)};
  if(!lines.every(l=>[l.x1,l.y1,l.x2,l.y2].every(v=>Number.isFinite(v)&&v>=0&&v<=1))||
     marker.y<0||marker.y>1)return {status:"CHANNEL_OUTSIDE_FRAME",...stairField574};
  return {status:entry?"OBSERVED":"WATCH",direction:signal.direction,variant:signal.variant,count:bars.length,lines,marker,coordinateSpace:"NORMALIZED_CHART_PIXELS",quoteVerified:false,...stairField574,...(!entry?{displayLines:visualWatchLines570(bars,w,h,signal.direction)}:entry.entryMode?{entryMode:entry.entryMode}:{})};
}

export {readOpticalChannel, visualWatchLines570, detectStaircase574, twoCandleEvidence578};
