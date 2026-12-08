import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { ATLAS, observe, observeOpticalShapes } from "./atlas70.mjs";
import { integrateOpticalAtlas70 } from "./integrate-optical-asset.mjs";

const close=1800000000000;
const candles=Array.from({length:13},(_,i)=>({t:close-(13-i)*300000,pair:"TEST OTC",closed:true,o:100,h:102,l:99,c:101}));
const bars=candles.map((c,i)=>({x:i*8,open:c.o,high:c.h,low:c.l,close:c.c}));
const f={account:"QT Demo",payout:92,timeframe:5,pair:"TEST OTC",framePair:"TEST OTC",candles};
assert.equal(ATLAS.length,70);
assert.equal(observe(f).mode,"SHADOW_ONLY");
const o=observeOpticalShapes(bars);
assert.equal(o.mode,"OPTICAL_OBSERVATION_ONLY");
assert.equal(o.quoteVerified,false);
assert.equal(o.count,12);
assert.deepEqual(o,observeOpticalShapes(bars.map((b,i)=>i===12?{...b,high:180,close:175}:b)));
assert.equal(observeOpticalShapes(bars.map((b,i)=>i>=6?{...b,x:b.x+8}:b)).reason,"noncontiguous_pixels");
assert.equal(observe({...f,account:"Real"}).matches.length,0);
const src=readFileSync(new URL("../../scalp-atlas-new/shockNativeEngine.ts",import.meta.url),"utf8");
// Only evaluate the checked-in literal engine template in this development test.
const engine=new Function(src.replace("export const SHOCK_NATIVE_HTML","const SHOCK_NATIVE_HTML")+"\nreturn SHOCK_NATIVE_HTML;")();
const html=integrateOpticalAtlas70(engine);
assert.ok(html.includes("stairField574.atlas70Optical=observeOpticalShapes(bars)"));
assert.ok(html.includes("entry=detectChannel(past,live,false,12,false,true,true)"));
assert.ok(html.includes("signal:emittedDirection"));
assert.throws(()=>integrateOpticalAtlas70(html));
console.log("Atlas70 optical integration smoke checks passed");
