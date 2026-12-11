/**
 * Android MediaProjection → JPEG frame → same-candle optical SHOCK analyzer.
 * No broker credentials, network intercept, or order execution.
 * Unsupported charts fail closed; SHOCK percentage measures candle retracement only.
 */
export const SHOCK_NATIVE_HTML = `<!doctype html><html><head><meta name="viewport" content="width=device-width"></head><body><canvas id="c" style="display:none"></canvas><script>
(function(){
  'use strict';
  var canvas=document.getElementById('c');
  var ctx=canvas.getContext('2d',{willReadFrequently:true});
  var history=[],lastKey='',lastX=-1,lastSize='',lastFrame=-1,lastObservedAt=0,lastValidCandleAt=0,shockHold=null;
  function twoCandleShock(candle,history,now,tolerance,maxAge){
    if(candle.previousCandleDirection!==candle.dir||candle.previousBodyHeight<=0)return null;
    var sign=candle.dir==='BUY'?1:-1;
    var wick=sign===1?candle.connectedLowerWickPixels:candle.connectedUpperWickPixels;
    if(wick/candle.previousBodyHeight<.40)return null;
    var openY=candle.closeY+sign*candle.bodyHeight;
    var extreme=null,depth=0;
    for(var i=0;i<history.length-1;i++){
      var sample=history[i],age=now-sample.t;
      if(age<300||age>maxAge||sample.dir===candle.dir||Math.abs(sample.x-candle.x)>tolerance)continue;
      var adverse=sign*(sample.y-openY);
      if(adverse>depth){extreme=sample;depth=adverse;}
    }
    if(!extreme||depth/candle.previousBodyHeight<.40)return null;
    var recovery=sign*(extreme.y-candle.closeY)/depth;
    return recovery>=.30?{depth:Math.min(100,Math.round(wick*100/candle.previousBodyHeight)),
      recovery:Math.min(100,Math.round(recovery*100)),duration:now-extreme.t}:null;
  }
  // Reversal + continuation: two adjacent closed candles and the current body.
  // A smaller current body is a visual approximation of early formation,
  // not proof of seconds since the broker's candle opened.
  function reversalTwoCandle553(candle,tf){
    if(tf!=='M5'||candle.opticalQuality<75||candle.bodyHeight<5||
       candle.previousBodyHeight<=candle.bodyHeight||
       candle.previousCandleDirection!==candle.dir)return 'NONE';
    var opposite=candle.dir==='BUY'?'SELL':candle.dir==='SELL'?'BUY':'NONE';
    return opposite!=='NONE'&&candle.beforePreviousCandleDirection===opposite?
      candle.dir:'NONE';
  }
  function nearRejectionWick(candle,recovery,preShockBody,sameColorContinuation){
    var wick=candle.dir==='BUY'?candle.connectedLowerWickPixels:candle.connectedUpperWickPixels;
    return (sameColorContinuation || wick>=Math.max(5,preShockBody*.35)) &&
      recovery>=.20 && recovery<=.55;
  }
  function send(obj){try{AndroidBridge.postMessage(JSON.stringify(obj));}catch(e){}}
  function reset(){history=[];lastX=-1;lastValidCandleAt=0;shockHold=null;}
  function report(frameId,tf,pair,epoch,reason,quality,extra){
    var result={frameId:frameId,timeframe:tf,brokerPair:pair,marketEpoch:epoch,
      source:'ANDROID_SCREEN_CAPTURE',shockDirection:'NONE',signal:'NONE',
      strategy:'NONE',scalpDirection:'NONE',scalpOpticalVerified:false,
      scalpSameCandle:false,scalpRetracementPercent:0,scalpRecoveryPercent:0,
      scalpPullbackDurationMs:0,
      shockFrameId:frameId,shockOpticalVerified:false,shockSameCandle:false,
      shockRetraced:false,shockRecovered:false,quality:quality||0,
      shockBlocker:'AȘTEAPTĂ DATE',scalpBlocker:'AȘTEAPTĂ DATE',
      candidateDirection:'NONE',reason:reason};
    if(extra)Object.keys(extra).forEach(function(key){result[key]=extra[key];});
    send({type:'RESULT',result:result});
  }
  function isColor(p,i){
    var r=p[i],g=p[i+1],b=p[i+2];
    if(g>=78&&g>r*1.38&&g>b*1.15&&g-r>34)return 'BUY';
    if(r>=95&&r>g*1.42&&r>b*1.25&&r-g>34)return 'SELL';
    return '';
  }
  // Find actual filled candle bodies. A wick or an isolated colored pixel
  // cannot be used as a close price, and bottom BUY/SELL buttons are excluded.
  function findCandle(p,w,h,smallLive583=false){
    // Cropped chart excludes broker buttons; latest M10 candle can be low.
    var minY=Math.floor(h*.055),maxY=Math.floor(h*.96);
    var minX=Math.floor(w*.40),maxX=Math.floor(w*.91);
    var columns=[];
    for(var x=minX;x<maxX;x++){
      var green=0,red=0,lo=h,hi=0;
      for(var y=minY;y<maxY;y++){
        var color=isColor(p,(y*w+x)*4);
        if(color){if(color==='BUY')green++;else red++;lo=Math.min(lo,y);hi=Math.max(hi,y);}
      }
      var dominant=green>red*2?'BUY':red>green*2?'SELL':'';
      var amount=Math.max(green,red);
      // At least a small body rather than single colored wick.
      columns.push(amount>=(smallLive583?4:7)&&dominant?{x:x,dir:dominant,n:amount,lo:lo,hi:hi}:null);
    }
    var groups=[],open=null;
    for(var ci=0;ci<=columns.length;ci++){
      var col=ci<columns.length?columns[ci]:null;
      if(!col||open&&col.dir!==open.dir){
        if(open)groups.push(open);
        open=null;
      }
      if(col){
        if(!open)open={start:col.x,end:col.x,dir:col.dir,pixels:0};
        open.end=col.x;open.pixels+=col.n;
      }
    }
    var minWidth=Math.max(3,Math.round(w*.005));
    var maxWidth=Math.max(18,Math.round(w*.065));
    var viable=groups.filter(function(g){
      var gw=g.end-g.start+1;
      return gw>=minWidth&&gw<=maxWidth&&g.pixels>=gw*9;
    });
    if(!viable.length)return null;
    // 583: use the actual last group, never the older viable candle.
    var candle=smallLive583?groups[groups.length-1]:viable[viable.length-1];
    if(!candle)return null;
    if(smallLive583&&(candle.end-candle.start+1<5||candle.end-candle.start+1>maxWidth))return null;
    var width=candle.end-candle.start+1;
    // 404: a 1-2 pixel wick spanning a 3-5 pixel-wide candle must NOT
    // count as a filled body. Require >=80% horizontal color occupancy
    // and at least five CONNECTED rows; otherwise the live candle is doji
    // and no SHOCK signal is allowed. Calibrated on 403 G24 screenshots.
    var rowSupport=Math.max(2,Math.ceil(width*.8));
    var bodyRows=[],fillPixels=0;
    for(var yy=minY;yy<maxY;yy++){
      var count=0;
      for(var xx=candle.start;xx<=candle.end;xx++){
        if(isColor(p,(yy*w+xx)*4)===candle.dir)count++;
      }
      if(count>=rowSupport){bodyRows.push(yy);fillPixels+=count;}
    }
    if(bodyRows.length<(smallLive583?4:5))return null;
    var longestBodyRun=0,bodyRun=0,lastBodyY=-100;
    for(var ri=0;ri<bodyRows.length;ri++){
      bodyRun=bodyRows[ri]===lastBodyY+1?bodyRun+1:1;
      longestBodyRun=Math.max(longestBodyRun,bodyRun);
      lastBodyY=bodyRows[ri];
    }
    if(longestBodyRun<(smallLive583?4:5))return null;
    if(smallLive583&&(longestBodyRun>5||longestBodyRun!==bodyRows.length))return null;
    // Read the adjacent group so an unreadable candle cannot be skipped.
    var candleIndex=groups.indexOf(candle);
    var adjacent=groups[candleIndex-1],previousCandleDirection='NONE',previousBodyHeight=0;
    if(candleIndex===groups.length-1 && (smallLive583?
       adjacent&&adjacent.end-adjacent.start+1>=minWidth&&adjacent.end-adjacent.start+1<=maxWidth:
       viable.indexOf(adjacent)!==-1) &&
       candle.start-adjacent.end<=width*2){
      var previousWidth=adjacent.end-adjacent.start+1;
      var previousBodyRun=0;
      for(var py=minY;py<maxY;py++){
        var previousFill=0;
        for(var px=adjacent.start;px<=adjacent.end;px++){
          if(isColor(p,(py*w+px)*4)===adjacent.dir)previousFill++;
        }
        previousBodyRun=previousFill>=Math.ceil(previousWidth*.8)?previousBodyRun+1:0;
        previousBodyHeight=Math.max(previousBodyHeight,previousBodyRun-1);
      }
      if(previousBodyHeight>=4){
        previousCandleDirection=adjacent.dir;
      }
    }
    // Do not skip a missing or thin intervening group to invent a reversal.
    var beforePreviousCandleDirection='NONE',beforeAdjacent=groups[candleIndex-2];
    if(previousCandleDirection!=='NONE' && viable.indexOf(beforeAdjacent)!==-1){
      var bw=beforeAdjacent.end-beforeAdjacent.start+1;
      var aw=adjacent.end-adjacent.start+1;
      var gap1=candle.start-adjacent.end;
      var gap2=adjacent.start-beforeAdjacent.end;
      var spacing1=(candle.start+candle.end-adjacent.start-adjacent.end)/2;
      var spacing2=(adjacent.start+adjacent.end-beforeAdjacent.start-beforeAdjacent.end)/2;
      if(gap1>0&&gap2>0&&gap2<=aw*2&&spacing1>0&&spacing2>0&&
         Math.abs(spacing1-spacing2)<=Math.max(3,spacing1*.35)){
        var run=0,best=0;
        for(var by=minY;by<maxY;by++){
          var filled=0;
          for(var bx=beforeAdjacent.start;bx<=beforeAdjacent.end;bx++)
            if(isColor(p,(by*w+bx)*4)===beforeAdjacent.dir)filled++;
          run=filled>=Math.ceil(bw*.8)?run+1:0;
          best=Math.max(best,run);
        }
        if(best>=5)beforePreviousCandleDirection=beforeAdjacent.dir;
      }
    }
    var top=bodyRows[0],bottom=bodyRows[bodyRows.length-1];
    if(bottom-top>h*.35)return null; // large colored panels are not candles
    var close=candle.dir==='BUY'?top:bottom;
    // Observe the narrow center wick outside the filled candle body.
    // Do not fabricate a wick from unobserved highs or lows.
    var centerX=Math.round((candle.start+candle.end)/2);
    var wickMin=top,wickMax=bottom,connectedLowerWickPixels=0,connectedUpperWickPixels=0;
    for(var wy=minY;wy<maxY;wy++){
      var supported=false;
      for(var wx=Math.max(candle.start,centerX-1);wx<=Math.min(candle.end,centerX+1);wx++){
        if(isColor(p,(wy*w+wx)*4)===candle.dir){supported=true;break;}
      }
      if(wy<top)connectedUpperWickPixels=supported?connectedUpperWickPixels+1:0;
      if(supported && wy===bottom+connectedLowerWickPixels+1)connectedLowerWickPixels++;
      if(supported){wickMin=Math.min(wickMin,wy);wickMax=Math.max(wickMax,wy);}
    }
    var upperWickPixels=Math.max(0,top-wickMin),lowerWickPixels=Math.max(0,wickMax-bottom);
    var wickPixels=candle.dir==='BUY'?lowerWickPixels:upperWickPixels;
    var wickPercent=Math.min(100,Math.round(100*wickPixels/Math.max(1,bottom-top)));
    // Optical color-fill percentage, NEVER a trade win probability.
    var opticalQuality=Math.max(1,Math.min(99,
      Math.round(100*fillPixels/(width*bodyRows.length))));
    // A trend must be measured independently of the LIVE candle's color.
    // Previous three FILLED candle bodies are read in chronological order.
    // If any is missing or the slope is unclear, no trade trend is assumed.
    var previous=viable.slice(-4,-1),trend='NONE',pastCloses=[];
    var trendHistoryCount=previous.length;
    var trendStrengthPercent=null,trendVisualPoints=[],trendMeasured=false;
    if(previous.length===3){
      previous.forEach(function(g){
        var left=Math.round((g.start+g.end)/2),t=h,b=-1;
        for(var y2=minY;y2<maxY;y2++){
          var yes=0;
          for(var x2=g.start;x2<=g.end;x2++){
            if(isColor(p,(y2*w+x2)*4)===g.dir)yes++;
          }
          if(yes>=Math.max(2,Math.floor((g.end-g.start+1)*.5))){t=Math.min(t,y2);b=Math.max(b,y2);}
        }
        if(b>t+4)pastCloses.push({closeY:g.dir==='BUY'?t:b,dir:g.dir,bodyHeight:b-t});
      });
      trendHistoryCount=pastCloses.length;
      if(pastCloses.length===3){
        trendMeasured=true;
        var move=pastCloses[2].closeY-pastCloses[0].closeY;
        var greenCount=pastCloses.filter(function(z){return z.dir==='BUY';}).length;
        if(move<=-Math.max(7,h*.018)&&greenCount>=2)trend='BUY';
        if(move>=Math.max(7,h*.018)&&greenCount<=1)trend='SELL';
        var lo=Math.min.apply(null,pastCloses.map(function(z){return z.closeY;}));
        var hi=Math.max.apply(null,pastCloses.map(function(z){return z.closeY;}));
        var meanBody=pastCloses.reduce(function(acc,z){return acc+z.bodyHeight;},0)/3;
        // Bounded screen-relative displacement strength, NOT angle/price
        // percentage, signal probability or a measured financial return.
        var denom=Math.max(1,hi-lo+meanBody);
        trendStrengthPercent=Math.min(100,Math.round(100*Math.abs(move)/denom));
        // Preserve visual fluctuations while avoiding fabricated data.
        var visualScale=Math.max(45,hi-lo+meanBody*2);
        var mid=(hi+lo)/2;
        trendVisualPoints=pastCloses.map(function(z){
          return Math.max(0,Math.min(100,Math.round(50+(z.closeY-mid)*100/visualScale)));
        });
      }
    }
    return {x:(candle.start+candle.end)/2,closeY:close,dir:candle.dir,previousCandleDirection:previousCandleDirection,previousBodyHeight:previousBodyHeight,beforePreviousCandleDirection:beforePreviousCandleDirection,
      width:width,bodyHeight:bottom-top,wickPixels:wickPixels,wickPercent:wickPercent,
      topWickPixels:upperWickPixels,bottomWickPixels:lowerWickPixels,
      connectedLowerWickPixels:connectedLowerWickPixels,
      connectedUpperWickPixels:connectedUpperWickPixels,
      trendDirection:trend,trendMeasured:trendMeasured,
      trendStrengthPercent:trendStrengthPercent,trendVisualPoints:trendVisualPoints,
      trendHistoryCount:trendHistoryCount,
      opticalQuality:opticalQuality,...(smallLive583?{left583:candle.start,right583:candle.end}:{})};
  }
  // Experimental read-only geometry observer. Coordinates are normalized chart pixels, not quotes.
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
// 578: use the strict contiguous suffix, not a skipped or thin-history bar.
// 584: experimental entry-only veto; scan, geometry and order motor stay unchanged.
function antiImpulse584(bars,stair,direction,firstResume586=false){
  if(!Array.isArray(bars)||bars.length<13||!stair||stair.observationOnly!==true||
     stair.direction!==direction||!["BUY","SELL"].includes(direction))return false;
  const steps=stair.displaySteps,marker=stair.marker;
  if(!Array.isArray(steps)||steps.length!==16||!marker||
     ![...steps,marker.y].every(v=>Number.isFinite(v)&&v>=0&&v<=1))return false;
  const hi=steps[5],lo=steps[13],span=lo-hi;
  if(!(span>0))return false;
  const progress=(direction==="BUY"?lo-marker.y:marker.y-hi)/span;
  // 585: moderately relax the veto; still exclude the outermost 15%.
  if(progress<-.10||progress>.85)return false;
  const prior=firstResume586?bars.slice(-3,-1):bars.slice(-5,-2);
  // A recent opposing closed body must precede the existing two-color confirmation.
  return prior.some(c=>c&&[c.open,c.close].every(Number.isFinite)&&
    (direction==="BUY"?c.open-c.close:c.close-c.open)>=3);
}
// DEMO candidate only: compare both entry bodies to ten preceding closed bodies.
function shortEntryBodies597(bars){
  if(!Array.isArray(bars)||bars.length<12)return false;
  const body=c=>c&&[c.open,c.close].every(Number.isFinite)?Math.abs(c.close-c.open):NaN;
  const reference=bars.slice(-12,-2).map(body);
  const previous=body(bars[bars.length-2]),current=body(bars[bars.length-1]);
  if(reference.length!==10||![...reference,previous,current].every(Number.isFinite))return false;
  reference.sort((a,b)=>a-b);
  const median=(reference[4]+reference[5])/2;
  return median>0&&previous>0&&current>0&&previous<=1.5*median&&current<=1.5*median;
}
// SA599: count the actual contiguous same-direction run, including the forming candle.
function resumeOrdinal599(bars,direction){
  if(!Array.isArray(bars)||!["BUY","SELL"].includes(direction))return 0;
  let count=0;
  for(let i=bars.length-1;i>=0;i--){
    const c=bars[i];
    if(!c||![c.open,c.close].every(Number.isFinite))return 0;
    const signed=(c.close-c.open)*(direction==="BUY"?1:-1);
    if(signed>0){count++;continue;}
    // An ambiguous/doji body is not proof of a countertrend retracement.
    return signed<=-3?count:0;
  }
  return 0;
}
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
  const firstResume586=previous!==current&&stair?.status==="RESUMPTION"&&
    stair.direction===current&&antiImpulse584(bars,stair,current,true);
  const ordinal599=resumeOrdinal599(bars,current);
  const stairAligned=!!stair&&stair.observationOnly===true&&stair.direction===current;
  const shortBodies=shortEntryBodies597(bars);
  return {previous,current,matched:previous===current,stairAligned,firstResume586,
    resumeOrdinal599:ordinal599,shortBodies597:shortBodies,
    // Exact second candle replaces the old broad progress/lookback veto for matched colors.
    // firstResume586 is legacy observation evidence only; native execution also requires matched colors and ordinal 2.
    entryWindow584:(previous===current&&stairAligned&&ordinal599===2&&shortBodies)||firstResume586};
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
// 587: veto only a strong, independently measured opposite direction.
// Uses closed M5 candles from the same contiguous optical chart, not MTF or a win probability.
function dominantTrend587(bars){
  if(!Array.isArray(bars)||bars.length<19)return "NEUTRAL";
  const closed=bars.slice(-25,-1);
  if(!closed.every(c=>c&&[c.open,c.close,c.high,c.low].every(Number.isFinite)&&
    c.high>=Math.max(c.open,c.close)&&c.low<=Math.min(c.open,c.close)))return "NEUTRAL";
  const median=a=>{const b=a.slice().sort((x,y)=>x-y),i=Math.floor(b.length/2);return b.length%2?b[i]:(b[i-1]+b[i])/2;};
  const typical=median(closed.map(c=>c.high-c.low));
  if(!(typical>0))return "NEUTRAL";
  const n=closed.length,segment=5;
  const delta=median(closed.slice(-segment).map(c=>c.close))-median(closed.slice(0,segment).map(c=>c.close));
  const slopes=[];
  for(let i=0;i<n;i++)for(let j=i+Math.floor(n/3);j<n;j++)slopes.push((closed[j].close-closed[i].close)/(j-i));
  const drift=median(slopes)*(n-1);
  if(delta>=2*typical&&drift>=2*typical)return "BUY";
  if(delta<=-2*typical&&drift<=-2*typical)return "SELL";
  return "NEUTRAL";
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
  const stair574=detectedStair582?{...detectedStair582,strictCount582:bars.length,dominantDirection587:dominantTrend587(bars)}:null;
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
  window.ScalpAtlasAnalyze=function(url,tf,frameId,pair,epoch){
    pair=typeof pair==='string'?pair:'';
    epoch=Number.isFinite(epoch)?epoch:-1;
    if(!/^(M5|M10|M15)$/.test(tf)||!pair||epoch<0){
      reset();return report(frameId,tf,pair,epoch,'Pereche sau interval neconfirmat',0);
    }
    if(frameId<=lastFrame){reset();return report(frameId,tf,pair,epoch,'Cadru intarziat',0);}
    lastFrame=frameId;
    var image=new Image();
    image.onerror=function(){reset();send({type:'ERROR',frameId:frameId,message:'Captura JPEG indisponibila'});};
    image.onload=function(){
      try {
        canvas.width=image.width;canvas.height=image.height;
        ctx.drawImage(image,0,0);
        var w=canvas.width,h=canvas.height,now=Date.now(),p=ctx.getImageData(0,0,w,h).data;
        if(lastObservedAt>0&&now-lastObservedAt>3500)reset();
        lastObservedAt=now;
        var duration={M5:300000,M10:600000,M15:900000}[tf];
        // The bucket is a safety boundary, not proof of broker candle timing.
        var candleBucket=Math.floor(now/duration);
        var key=pair+'|'+epoch+'|'+tf+'|'+candleBucket;
        var size=w+'x'+h;
        if(key!==lastKey||size!==lastSize){reset();lastKey=key;lastSize=size;}
        var candle=findCandle(p,w,h);
        var tolerance=Math.max(7,w*.017);
        // 583: isolated M5 small-body path, with no legacy strategy signal.
        // Four connected filled rows, >=5 columns, intact strict history,
        // two independent color reads and a rightmost anchor are required.
        if(tf==='M5'){
          var small=findCandle(p,w,h,true);
          if(small&&small.bodyHeight>=3&&small.bodyHeight<=4&&
             small.previousBodyHeight>=5&&small.opticalQuality>=80&&
             (!candle||small.x>candle.x+2||(Math.abs(small.x-candle.x)<=2&&small.dir===candle.dir))){
            var smallObservation=readOpticalChannel(p,w,h,small.x,{left:small.left583,right:small.right583});
            var smallColors=smallObservation.twoCandle578;
            var smallVerified=smallColors&&smallColors.current===small.dir&&
              smallColors.previous===small.previousCandleDirection&&
              smallObservation.staircase&&smallObservation.staircase.strictCount582>=13;
            if(lastX>=0&&small.x<lastX-tolerance)smallVerified=false;
            reset();
            if(smallVerified){
              lastX=small.x;lastValidCandleAt=now;
              return report(frameId,tf,pair,epoch,'M5 • corp mic confirmat optic',0,{
                channelObservation:smallObservation,candleDetected:true,
                observedCandleDirection:small.dir,previousCandleDirection:small.previousCandleDirection,
                observedCandleX:Math.round(small.x),opticalQuality:small.opticalQuality,
                observedBodyHeightPx:small.bodyHeight,smallLiveVerified583:true,
                observedTopWickPx:small.topWickPixels,observedBottomWickPx:small.bottomWickPixels
              });
            }
            return report(frameId,tf,pair,epoch,'Corp mic • citire neconfirmată',0);
          }
        }
        // On a fast recovery the live body can briefly become a thin doji.
        // The finder may then see an OLD candle to its left. Do not mistake
        // that old candle for a fresh one, and do not invent optical evidence.
        // Keep the already observed same-candle history for at most 2.5 s.
        // Never emit a signal while the active candle is not visible.
        if(!candle){
          // Blank or unreadable plot: clear ALL history. Never recover an
          // old BUY/SELL after a full loss of optical evidence.
          reset();
          return report(frameId,tf,pair,epoch,'Grafic necitibil sau lumânări absente',0);
        }
        if(lastX>=0 && candle.x<lastX-tolerance){
          // A previously visible older candle took the rightmost position.
          // Ignore it briefly without treating it as a new live observation.
          if(!lastValidCandleAt||now-lastValidCandleAt>2500)reset();
          return report(frameId,tf,pair,epoch,'Lumânare activă temporar prea subțire',0);
        }
        if(lastX>=0&&Math.abs(candle.x-lastX)>tolerance){
          reset(); // rightward candle change or chart scroll
        }
        lastX=candle.x;
        lastValidCandleAt=now;
        var opticalInfo={candleDetected:true,observedCandleDirection:candle.dir,
          observedCandleX:Math.round(candle.x),opticalQuality:candle.opticalQuality,
          observedBodyHeightPx:candle.bodyHeight,
          observedTopWickPx:candle.topWickPixels,
          observedBottomWickPx:candle.bottomWickPixels,
          observedTrendDirection:candle.trendDirection,
          trendStrengthPercent:candle.trendStrengthPercent,
          trendVisualPoints:candle.trendVisualPoints};
        history=history.filter(function(o){return now-o.t<=24000&&o.t<=now;});
        history.push({t:now,y:candle.closeY,dir:candle.dir,x:candle.x,bodyHeight:candle.bodyHeight,wickPixels:candle.wickPixels});
        if(history.length>100)history.shift();
        // A shock is a temporal sequence inside ONE continuously tracked
        // candle, not a single JPEG or a guess from candle color alone.
        // The ONLY percentage exposed to the overlay is physical candle
        // retracement: opposed movement / body BEFORE the shock, in pixels.
        // It is NOT visual OCR quality, model confidence or a WIN forecast.
        var latest=history[history.length-1];
        // 452 G24: after the 520px chart downscale, genuine forming bodies
        // are often 8-16px tall. The previous 3.5% of crop height rejected
        // those observed candles before the SHOCK sequence was examined.
        // Keep an 8px hard floor: noise/one-pixel wicks still fail the
        // full-body, same-X, two-rebound-frame and real-wick safeguards.
        var minBody=Math.max(8,Math.min(16,h*.018));
        // A 30% retreat of a 12px body is just a few pixels after scaling.
        // Require at least FIVE physically measured pixels to avoid
        // generating signals from JPEG flicker; do not require 2% of
        // the entire crop, which silently excludes small candles.
        var minMove=Math.max(5,Math.min(10,h*.008));
        // 450 SIMPLE SHOCK: a measured quick retreat, a REAL rebound in
        // TWO successive LIVE samples, and a visible wick on the SAME candle.
        // No three-candle trend is required: this optical input proved too
        // fragile on G24 and could suppress every otherwise visible SHOCK.
        // A clearly observed OPPOSITE trend still vetoes the signal.
        // Screen-relative measurements are NOT win probabilities.
        var minShockFraction=.30,largeBodyShockFraction=.20;
        var maxDropMs=18000,minRecoveryFraction=.20;
        var minTrendStrengthPercent=25,scalpTrendThreshold=50;
        var displayedDepth=0,displayedDropDuration=0,confirmed=false,dir='NONE';
        var displayedThreshold=Math.round(minShockFraction*100);
        var confirmedDepth=0,confirmedRebound=0,confirmedDuration=0;
        var wickEntry=false,wickTurnY=0,wickPullback=0,wickPreShockBody=0,bodyContinuation=false;
        for(var i=0;i<history.length-1;i++){
          var start=history[i];
          if(start.dir!==candle.dir||start.bodyHeight<minBody)continue;
          // A retreat inside a green/red body does not create a lower/upper
          // wick beyond its opening price. Track the observed sequence instead.
          var sameColorContinuation=history.slice(i).every(function(o){return o.dir===candle.dir;});
          for(var j=i+1;j<history.length;j++){
            var bottom=history[j],fallMs=bottom.t-start.t;
            if(fallMs>maxDropMs)break; // slow movement is not a rapid shock
            // A pullback can cross the candle opening price and
            // temporarily reverse color. Require matching live candle X
            // across start, intermediate and recovery; all existing
            // duration, size, wick, trend and second-frame gates stay intact.
            if(fallMs<300||
              Math.abs(bottom.x-start.x)>tolerance||
              Math.abs(latest.x-start.x)>tolerance)continue;
            var drop=candle.dir==='BUY'?bottom.y-start.y:start.y-bottom.y;
            if(drop<minMove)continue;
            var fraction=drop/start.bodyHeight;
            var percent=Math.min(100,Math.max(0,Math.round(100*fraction)));
            var threshold=start.bodyHeight>=4*minBody?largeBodyShockFraction:minShockFraction;
            if(percent>=displayedDepth){
              displayedDepth=percent;
              displayedDropDuration=fallMs;
              displayedThreshold=Math.round(threshold*100);
            }
            if(percent<=threshold*100||j>=history.length-2)continue;
            var reboundMs=latest.t-bottom.t;
            if(reboundMs<300||reboundMs>9000)continue;
            // 450: require two independent, direction-consistent rebound
            // frames. One doji/color flash cannot trigger a broker order.
            var penultimate=history[history.length-2];
            if(!penultimate || penultimate.t<=bottom.t ||
               Math.abs(penultimate.x-start.x)>tolerance)continue;
            var firstRebound=candle.dir==='BUY'?
              bottom.y-penultimate.y:penultimate.y-bottom.y;
            var secondRebound=candle.dir==='BUY'?
              penultimate.y-latest.y:latest.y-penultimate.y;
            if(firstRebound<=0||secondRebound<=0)continue;
            var recovery=candle.dir==='BUY'?bottom.y-latest.y:latest.y-bottom.y;
            if(recovery/drop<minRecoveryFraction)continue;
            var nearWick=nearRejectionWick(candle,recovery/drop,start.bodyHeight,sameColorContinuation);
            // A shallow large-body retreat needs a verified early entry.
            if(percent<=minShockFraction*100&&!nearWick)continue;
            // Accept a visible wick or an observed same-color body continuation.
            // Body continuation requires the early recovery window as well.
            if(latest.wickPixels<start.bodyHeight*.20 && !(sameColorContinuation&&nearWick))continue;
            // Trend is an optional CONTRADICTION filter, not a requirement
            // for the measured shock. Missing three prior bodies is common
            // on the G24 chart and must never be fabricated as a trend.
            if(candle.trendMeasured && candle.trendDirection!=='NONE' &&
               candle.trendDirection!==candle.dir)continue;
            // Both ends must be the same live candle, detected in its
            // original direction after the recovery, not the opposite candle.
            confirmed=true;
            if(drop>=wickPullback){
              wickEntry=nearWick;
              wickTurnY=bottom.y;
              wickPullback=drop;
              wickPreShockBody=start.bodyHeight;
              bodyContinuation=sameColorContinuation&&nearWick;
            }
            if(percent>=confirmedDepth){
              confirmedDepth=percent;
              confirmedRebound=Math.min(100,Math.round(100*recovery/drop));
              confirmedDuration=fallMs;
              dir=candle.dir;
            }
          }
        }
        // 452: A SHOCK is already backed by TWO distinct rebound frames,
        // but Android also wants two independent confirmed analysis callbacks
        // >=1.5s apart. Without a short hold, a stable candle immediately
        // after the rebound yields only ONE callback and never reaches BIP.
        // Hold the SAME physically verified event for at most 3 seconds,
        // only while this fresh frame still shows the original direction,
        // candle X, original entry evidence and no significant reversal of the rebound.
        // Never create a signal from a static candle, missing pixels or
        // a stale/changed chart; reset() clears this hold on every boundary.
        if(confirmed){
          shockHold={at:now,dir:dir,x:candle.x,y:candle.closeY,
            body:candle.bodyHeight,depth:confirmedDepth,
            rebound:confirmedRebound,duration:confirmedDuration,
            wickTurnY:wickTurnY,wickPullback:wickPullback,wickPreShockBody:wickPreShockBody,bodyContinuation:bodyContinuation};
        }else if(shockHold){
          var held=shockHold;
          var against=held.dir==='BUY'?candle.closeY-held.y:held.y-candle.closeY;
          var matching=candle.dir===held.dir &&
            Math.abs(candle.x-held.x)<=tolerance &&
            (held.bodyContinuation || candle.wickPixels>=held.body*.20) &&
            against<=minMove &&
            !(candle.trendMeasured && candle.trendDirection!=='NONE' &&
              candle.trendDirection!==held.dir);
          if(now-held.at<=3000 && matching){
            confirmed=true;dir=held.dir;
            confirmedDepth=held.depth;
            confirmedRebound=held.rebound;
            confirmedDuration=held.duration;
            var heldRecovery=held.dir==='BUY'?
              held.wickTurnY-candle.closeY:candle.closeY-held.wickTurnY;
            wickEntry=held.wickPullback>0 && nearRejectionWick(candle,
              heldRecovery/held.wickPullback,held.wickPreShockBody,held.bodyContinuation);
            bodyContinuation=held.bodyContinuation&&wickEntry;
          }else{
            shockHold=null;
          }
        }
        // SCALP TREND is an independent DEMO strategy on M5 only:
        // confirmed three-closed-candle direction and strength >50%;
        // moderate (21..50%) same-candle pullback, then >=35% rebound
        // along that trend. It is not a mere color or trendline signal.
        // Prefer a confirmed SHOCK if both ever qualify in one frame.
        var scalpConfirmed=false,scalpDir='NONE',scalpDepth=0;
        var scalpRebound=0,scalpDuration=0;
        var strongTrend=candle.trendMeasured &&
          Number.isFinite(candle.trendStrengthPercent) &&
          candle.trendStrengthPercent>scalpTrendThreshold &&
          candle.trendDirection===candle.dir &&
          (candle.dir==='BUY'||candle.dir==='SELL');
        if(!confirmed && tf==='M5' && strongTrend){
          var scalpMinMove=Math.max(9,h*.022);
          for(var si=0;si<history.length-2;si++){
            var prior=history[si];
            if(prior.dir!==candle.dir||prior.bodyHeight<minBody)continue;
            for(var sj=si+1;sj<history.length-1;sj++){
              var trough=history[sj],pullMs=trough.t-prior.t;
              if(pullMs>15000)break;
              if(pullMs<700||trough.dir!==candle.dir)continue;
              var pull=candle.dir==='BUY'?trough.y-prior.y:prior.y-trough.y;
              if(pull<scalpMinMove)continue;
              var pct=Math.round(100*pull/prior.bodyHeight);
              // More than 20% but no more than 50%: distinct from SHOCK.
              if(pct<=20||pct>50)continue;
              var resumeMs=latest.t-trough.t;
              if(resumeMs<700||resumeMs>8000)continue;
              var resume=candle.dir==='BUY'?trough.y-latest.y:latest.y-trough.y;
              if(resume/pull<.35)continue;
              if(latest.wickPixels<prior.bodyHeight*.15)continue;
              if(pct>scalpDepth){
                scalpConfirmed=true;scalpDir=candle.dir;scalpDepth=pct;
                scalpRebound=Math.min(100,Math.round(100*resume/pull));
                scalpDuration=pullMs;
              }
            }
          }
        }
        var directShock=tf==='M5'?twoCandleShock(candle,history,now,tolerance,maxDropMs):null;
        if(directShock!==null){
          confirmed=true;
            dir=candle.dir;
            confirmedDepth=directShock.depth;
            confirmedRebound=directShock.recovery;
            confirmedDuration=directShock.duration;
            wickEntry=true;
            bodyContinuation=false;
        }
        // 553: DEMO-only continuation with verified previous trend and
        // current candle. No rare SHOCK wick required; no win prediction.
        var simpleTrend553=!confirmed&&!scalpConfirmed&&tf==='M5' &&
          candle.opticalQuality>=75 && candle.bodyHeight>=minBody &&
          candle.trendMeasured && candle.trendHistoryCount===3 &&
          candle.trendDirection===candle.dir &&
          Number.isFinite(candle.trendStrengthPercent) &&
          candle.trendStrengthPercent>=35 &&
          (candle.dir==='BUY'||candle.dir==='SELL');
        var strategy=confirmed?'SHOCK':scalpConfirmed?'SCALP_TREND':simpleTrend553?'SIMPLE_TREND':'NONE';
        var emittedDirection=confirmed?dir:scalpConfirmed?scalpDir:simpleTrend553?candle.dir:'NONE';
        // Show a short, grounded explanation for why a LIVE observed
        // percentage is NOT an entry. No direction is inferred from color.
        var shockBlocker=confirmed?'ȘOC CONFIRMAT':
          displayedDepth===0?'AȘTEAPTĂ ȘOC':
          displayedDepth<=displayedThreshold?'ȘOC ≤'+displayedThreshold+'%':
          candle.trendMeasured && candle.trendDirection!=='NONE' &&
            candle.trendDirection!==candle.dir?'CONTRA TREND':
          candle.wickPixels<minBody*.20?'FITIL SCURT':
          'REVENIRE/TIMP';
        // Diagnostic only: explain why independent M5 SCALP TREND did NOT
        // produce a trade alert. These are measured optical conditions,
        // not probabilities and not permission to trade.
        var scalpBlocker=scalpConfirmed?'SCALP CONFIRMAT':
          tf!=='M5'?'SCALP DOAR M5':
          !candle.trendMeasured||candle.trendDirection==='NONE'?'TREND NECLAR':
          candle.trendDirection!==candle.dir?'CONTRA TREND':
          !Number.isFinite(candle.trendStrengthPercent)||
            candle.trendStrengthPercent<=scalpTrendThreshold?'PANTĂ ≤50%':
          'AȘTEAPTĂ RETRAGERE + REVENIRE';
        // Separate optional observation. Failure never changes motor decisions.
        var channelObservation={status:'M5_REQUIRED'};
        if(tf==='M5'){
          try { channelObservation=readOpticalChannel(p,w,h,candle.x); }
          catch(channelError) { channelObservation={status:'OPTICAL_ERROR'}; }
        }
        var quality=strategy!=='NONE'?75:0; // internal optical gate only
        report(frameId,tf,pair,epoch,
          confirmed?'ȘOC rapid și revenire în aceeași lumânare':
          scalpConfirmed?'SCALP TREND: retragere moderată și reluare pe M5':
          'Aștept ȘOC SIMPLU: retragere 30%, revenire 20%, fitil',
          quality,{
            strategy:strategy,signal:emittedDirection,
            channelObservation:channelObservation,
             reversalDirection553:reversalTwoCandle553(candle,tf),
             beforePreviousCandleDirection:candle.beforePreviousCandleDirection,
             previousBodyHeight553:candle.previousBodyHeight,
             simpleOpticalVerified553:simpleTrend553,
            shockDirection:confirmed?dir:'NONE',
            scalpDirection:scalpConfirmed?scalpDir:'NONE',
            scalpOpticalVerified:scalpConfirmed,scalpSameCandle:scalpConfirmed,
            scalpRetracementPercent:scalpConfirmed?scalpDepth:0,
            scalpRecoveryPercent:scalpConfirmed?scalpRebound:0,
            scalpPullbackDurationMs:scalpConfirmed?scalpDuration:0,
            candidateDirection:emittedDirection,
            shockOpticalVerified:confirmed,shockSameCandle:confirmed,
            wickEntry:wickEntry,
            directTwoCandleShock:directShock!==null,
            sameColorContinuation:bodyContinuation,
            previousCandleDirection:candle.previousCandleDirection,
            oppositeWickToPreviousBodyRatio:candle.previousBodyHeight>0?
              (candle.dir==='BUY'?candle.connectedLowerWickPixels:candle.connectedUpperWickPixels)/
                candle.previousBodyHeight:0,
            shockRetraced:confirmed,shockRecovered:confirmed,
            // All percentages below refer to the observed forming candle.
            shockRetracementPercent:confirmed?confirmedDepth:displayedDepth,
            shockRecoveryPercent:confirmed?confirmedRebound:0,
            // A time is shown only when two LIVE frames actually measured
            // opposing movement; no fabricated seconds for blank/no-data.
            shockDropDurationMs:confirmed?confirmedDuration:0,
            shockObservedDurationMs:confirmed?confirmedDuration:displayedDropDuration,
            trendDirection:candle.trendDirection,
            trendMeasured:candle.trendMeasured,
            trendStrengthPercent:candle.trendStrengthPercent,
            trendHistoryCount:candle.trendHistoryCount,
            trendThresholdPercent:0, // informative slope, not a SHOCK gate
            trendVisualPoints:candle.trendVisualPoints,
            observedBodyHeightPx:candle.bodyHeight,
            observedTopWickPx:candle.topWickPixels,
            observedBottomWickPx:candle.bottomWickPixels,
            shockBlocker:shockBlocker,scalpBlocker:scalpBlocker,
            shockWickPercent:candle.wickPercent,
            shockWickPixels:candle.wickPixels,
            shockMaxWindowMs:maxDropMs,
            shockThresholdPercent:displayedThreshold,
            shockCandleX:Math.round(candle.x),expiry:5,
            candleDetected:true,observedCandleDirection:candle.dir,
            observedCandleX:Math.round(candle.x),opticalQuality:candle.opticalQuality
          });
      } catch(e){
        reset();send({type:'ERROR',frameId:frameId,message:String(e)});
      }
    };
    image.src=url;
  };
  send({type:'READY'});
})();
</script></body></html>`;
