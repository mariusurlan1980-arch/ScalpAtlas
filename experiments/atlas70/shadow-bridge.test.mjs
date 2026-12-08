import assert from "node:assert/strict";
import { ATLAS, observe } from "./atlas70.mjs";
import { createShadowBridge, createAtlas70Bridge } from "./shadow-bridge.mjs";

const close=1800000000000;
const frame={account:"QT Demo",payout:92,timeframe:5,pair:"TEST OTC",framePair:"TEST OTC",source:"VERIFIED_OHLC",feedVerified:true,frameId:1,marketEpoch:0,capturedAt:close+50,receivedAt:close+100,candles:Array.from({length:12},(_,i)=>({t:close-(12-i)*300000,pair:"TEST OTC",closed:true,o:100,h:102,l:99,c:101}))};
const stub=x=>({mode:"SHADOW_ONLY",reason:null,matches:[{id:17,bias:"NONE",signalTime:x.candles.at(-1).t+300000}]});
const cases=[["accept",frame,null],["real",{...frame,account:"Real"},"demo_preflight"],["payout",{...frame,payout:91},"demo_preflight"],["pair",{...frame,framePair:"OTHER"},"demo_preflight"],["pixel",{...frame,source:"ANDROID_SCREEN_CAPTURE"},"verified_ohlc_required"],["unverified",{...frame,feedVerified:false},"verified_ohlc_required"],["old frame",{...frame,receivedAt:close+4000},"frame_provenance_or_age"],["open candle",{...frame,candles:frame.candles.map((c,i)=>i===11?{...c,closed:false}:c)},"invalid_candles"],["missing candle",{...frame,candles:frame.candles.filter((_,i)=>i!==5).concat({...frame.candles.at(-1),t:close})},"invalid_candles"],["future",{...frame,capturedAt:close-1,receivedAt:close},"stale_or_future_candle"],["stale",{...frame,capturedAt:close+300000,receivedAt:close+300001},"stale_or_future_candle"]];
for(const [name,input,expected] of cases)assert.equal(createShadowBridge(stub)(input).reason,expected,name);
const bridge=createShadowBridge(stub);bridge(frame);assert.equal(bridge({...frame,frameId:2}).reason,"duplicate_or_older_candle");
assert.equal(createShadowBridge(()=>{throw Error("x")})(frame).reason,"detector_error");
assert.equal(createShadowBridge(()=>({mode:"SHADOW_ONLY",matches:[{id:71,bias:"BUY",signalTime:close}]}))(frame).reason,"invalid_match");

// Real module smoke tests (not proof of all 70 detector patterns).
assert.equal(ATLAS.length,70);
assert.deepEqual(ATLAS.map(x=>x.id),Array.from({length:70},(_,i)=>i+1));
assert.ok(ATLAS.every(x=>x.status==="prototype"));
const accepted=createAtlas70Bridge()(frame);
assert.equal(accepted.reason,null);
assert.equal(accepted.mode,"SHADOW_ONLY");
assert.deepEqual(accepted.matches,observe(frame).matches);
const breakout={...frame,candles:frame.candles.map((c,i)=>i===11?{...c,o:101,h:105,l:100.8,c:104}:c)};
assert.ok(createAtlas70Bridge()(breakout).matches.some(m=>m.id===21&&m.bias==="BUY"));
assert.equal(createAtlas70Bridge()({...frame,account:"Real"}).matches.length,0);
console.log("Atlas70 shadow bridge and module smoke checks passed");
