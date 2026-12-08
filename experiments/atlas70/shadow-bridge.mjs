import { observe } from "./atlas70.mjs";

export function createShadowBridge(detector) {
  // A read-only adapter for an independently verified OHLC feed, NOT chart pixels.
  // Caller must establish provenance; a source label alone cannot verify data.
  const seen=new Map();
  return function inspect(frame) {
    const reject=reason=>({mode:"SHADOW_ONLY",reason,matches:[]});
    if(!frame||frame.account!=="QT Demo"||frame.payout!==92||frame.timeframe!==5||
      typeof frame.pair!=="string"||!frame.pair.trim()||frame.pair!==frame.framePair)
      return reject("demo_preflight");
    if(frame.source!=="VERIFIED_OHLC"||frame.feedVerified!==true)
      return reject("verified_ohlc_required");
    if(!Number.isSafeInteger(frame.frameId)||frame.frameId<=0||
      !Number.isSafeInteger(frame.marketEpoch)||frame.marketEpoch<0||
      !Number.isSafeInteger(frame.capturedAt)||!Number.isSafeInteger(frame.receivedAt)||
      frame.receivedAt-frame.capturedAt<0||frame.receivedAt-frame.capturedAt>2500)
      return reject("frame_provenance_or_age");
    if(!Array.isArray(frame.candles)||frame.candles.length<12)return reject("insufficient_data");
    const a=frame.candles.slice(-36);
    if(a.some((c,i)=>!c||c.closed!==true||c.pair!==frame.pair||
      !Number.isSafeInteger(c.t)||c.t%300000!==0||
      ![c.o,c.h,c.l,c.c].every(Number.isFinite)||c.h<=c.l||
      c.h<Math.max(c.o,c.c)||c.l>Math.min(c.o,c.c)||
      (i>0&&c.t-a[i-1].t!==300000)))return reject("invalid_candles");
    const close=a.at(-1).t+300000;
    if(frame.capturedAt<close||frame.capturedAt-close>=300000)
      return reject("stale_or_future_candle");
    const prior=seen.get(frame.pair);
    if(prior!==undefined&&close<=prior)return reject("duplicate_or_older_candle");
    let result;
    try{result=detector({...frame,candles:a});}catch{return reject("detector_error");}
    if(!result||result.mode!=="SHADOW_ONLY"||!Array.isArray(result.matches))
      return reject("invalid_detector_output");
    if(result.reason)return reject(result.reason);
    if(result.matches.some(m=>!m||!Number.isInteger(m.id)||m.id<1||m.id>70||
      !["BUY","SELL","NONE"].includes(m.bias)||m.signalTime!==close))
      return reject("invalid_match");
    if(seen.size>=256&&!seen.has(frame.pair))seen.delete(seen.keys().next().value);
    seen.set(frame.pair,close);
    return {mode:"SHADOW_ONLY",reason:null,pair:frame.pair,frameId:frame.frameId,
      marketEpoch:frame.marketEpoch,candleClosedAt:close,
      matches:result.matches.map(m=>({id:m.id,bias:m.bias,evidence:String(m.evidence??"").slice(0,200),signalTime:m.signalTime}))};
  };
}

export const createAtlas70Bridge = () => createShadowBridge(observe);
