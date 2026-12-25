import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {runInNewContext} from 'node:vm';
const detector=readFileSync('.github/scripts/integrate_scarita_observer600.mjs','utf8');
const service=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
const context={};
runInNewContext(detector.slice(detector.indexOf('// SA709:'),detector.indexOf('// SA702:')),context);
const detect=context.cleanCandlePattern709;
const bars=(points)=>points.slice(1).map((close,i)=>({x:10+8*i,width:5,open:points[i],close,high:Math.max(points[i],close)+1,low:Math.min(points[i],close)-1}));
const mirror=a=>a.map(c=>({...c,open:-100-c.open,close:-100-c.close,high:-100-c.low,low:-100-c.high}));
const entry=bars([-90,-80,-70,-60,-65,-60]);
for(const [transform,side] of [[a=>a,'BUY'],[mirror,'SELL']]){
  const evaluate=a=>detect(transform(a),200,100);
  assert.equal(evaluate(entry).side,side);
  assert.equal(evaluate(entry).phase,'ENTRY');
  assert.equal(evaluate(bars([-96,-89,-79,-69,-59,-64,-59])).side,side); // 4 trend candles
  assert.equal(evaluate(entry.slice(0,-1)).phase,'WATCH'); // retracement forming
  assert.equal(evaluate(entry.slice(0,-1)).side,'NONE');
  assert.notEqual(evaluate(bars([-90,-80,-70,-60,-65,-69,-64]))?.side,side); // two retracements
  assert.notEqual(evaluate(bars([-90,-80,-70,-60,-50]))?.side,side); // no pullback
  assert.notEqual(evaluate(bars([-90,-80,-70,-75,-70]))?.side,side); // only two trend candles
  assert.equal(evaluate(bars([-90,-80,-70,-60,-65,-54])).phase,'LATE');
  assert.notEqual(evaluate(bars([-90,-80,-70,-60,-65,-64]))?.side,side); // too small
  assert.notEqual(evaluate(bars([-90,-80,-70,-60,-92,-87]))?.side,side); // reversal
  assert.notEqual(evaluate(entry.map((c,i)=>({...c,x:c.x+(i>=3?16:0)})))?.side,side); // missing candle
  assert.notEqual(evaluate(entry.map((c,i)=>i===1?{...c,high:NaN}:c))?.side,side);
}
const section=(a,b)=>service.slice(service.indexOf(a),service.indexOf(b,service.indexOf(a)));
const handle=section('private fun handleResult(result: JSONObject)','private fun formatSeconds');
const gate=section('private fun freshEntryColor578','// V1 observation');
assert(handle.includes('optJSONObject("pattern709")'));
assert(handle.includes('val confirmedSignal = if (confirmedChannel557) rawSignal else "NONE"'));
assert(handle.includes('phase709=="ENTRY"'));
assert(handle.includes('result.optString("previousCandleDirection")==expectedPrevious709'));
assert(handle.includes('channelFrameId555==frameCount && now-lastFrameAt in 0L..2500L'));
assert(!handle.includes('updateChannelMarker555(result,now)'));
assert(!handle.includes('pinTrendSignal702(confirmedSignal)'));
assert(gate.includes('frame == entryColorFrame578 && frame == frameCount'));
assert(gate.includes('lockedEpoch610 == marketEpoch && lockedPair610 == currentPair(now)'));
assert(gate.includes('selectedTimeframe == "M5"'));
assert(!gate.includes('markerLine624'));
assert(service.includes('if (payout != 92) return'));
assert(service.includes('TouchTestService.demoFxAccountInForeground()'));
assert(service.includes('val expiry = 180'));
assert(service.includes('private val nearWatchLimit704 = 300_000L'));
console.log('PASS SA709: BUY/SELL mirrored 3+ trend bars + one pullback + early continuation; reject missing/gapped/late/invalid and repeated colors; fresh frame, pair, DEMO and payout safeguards present. Synthetic fixtures, not a live broker test.');

const opticalContext={};
runInNewContext(detector.slice(detector.indexOf('// Strict contiguous geometry'),detector.indexOf('function observeOnly600(')),opticalContext);
const o=opticalContext.cfOptical721(entry,100);
assert.equal(o.length,5);
assert.equal(o[0].forming,false);
assert.equal(o.at(-1).forming,true);
assert.equal(o[0].openY,.9);
assert.equal(o[0].closeY,.8);
assert.equal(opticalContext.cfOptical721(entry.map((c,i)=>i===1?{...c,high:NaN}:c),100),null);
console.log('PASS SA721: optical OHLC normalized geometry, forming vs closed, invalid frame rejected');
