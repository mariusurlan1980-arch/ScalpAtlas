import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {runInNewContext} from 'node:vm';
const src=readFileSync('.github/scripts/integrate_scarita_observer600.mjs','utf8');
const kotlin=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
const ctx={};runInNewContext(src.slice(src.indexOf('// SA709:'),src.indexOf('// SA702:')),ctx);
const detect=ctx.cleanCandlePattern709;
// The two patterns illustrated to the user, normalized into negative pixel-price space.
const bars=points=>points.slice(1).map((close,i)=>({x:10+8*i,width:5,open:points[i]-100,close:close-100,high:Math.max(points[i],close)-99,low:Math.min(points[i],close)-101}));
const mirror=a=>a.map(c=>({...c,open:-100-c.open,close:-100-c.close,high:-100-c.low,low:-100-c.high}));
for(const [transform,side] of [[a=>a,'BUY'],[mirror,'SELL']]){
  const evalBars=a=>detect(transform(a),200,100);
  const run=[34,46,58,71,84],good=bars([...run,77,85]),bad=bars([...run,57,61]);
  const g=evalBars(good);assert.equal(g.side,side);assert.equal(g.phase,'ENTRY');assert.equal(g.shallow712,true);assert(g.recovery712>=.8);
  const b=evalBars(bad);assert.equal(b.side,'NONE');assert.equal(b.phase,'REJECT');assert.equal(b.shallow712,false);
  assert.equal(evalBars(bars([...run,77])).phase,'WATCH'); // closed candle not yet established
  assert.equal(evalBars(bars([...run,77,80])).phase,'WATCH'); // 3px only, insufficient recovery
  assert.equal(evalBars(bars([...run,77,82])).phase,'WATCH'); // <80% recovery
  assert.equal(evalBars(bars([...run,77,90])).phase,'LATE'); // don't chase mature continuation
  const wick=good.map((c,i)=>i===4?{...c,low:-46}:c);assert.equal(evalBars(wick).phase,'REJECT'); // shallow body, deep wick
  const gap=good.map((c,i)=>i===5?{...c,open:c.open-4,low:c.low-4}:c);assert.equal(evalBars(gap).phase,'REJECT');
  const adverse=good.map((c,i)=>i===5?{...c,low:c.low-7}:c);assert.notEqual(evalBars(adverse).side,side);
  assert.notEqual(evalBars(bars([34,46,58,71,84,77,74,85]))?.side,side);
}
// Check the Android dispatch gate's independent frame provenance, identity and reset.
const section=(a,b)=>{const i=kotlin.indexOf(a), j=kotlin.indexOf(b,i+1);assert(i>=0&&j>i,a);return kotlin.slice(i,j)};
const sam=section('private data class ResumeSample712','private var previousResume712');
for(const v of ['frame == previous.frame + 1L','at-previous.at in 700L..3500L','pair == previous.pair','epoch == previous.epoch','side == previous.side','width == previous.width','height == previous.height','kotlin.math.abs(x-previous.x) <= 2.0/width','kotlin.math.abs(open-previous.open) <= 2.0/height'])assert(sam.includes(v),v);
const gate=section('val eligibleResume712','val revEvidence595');
for(const v of ['shallow712','in 0.0..0.65','in 0.0..0.30','>=0.80','validLiveBody583(result)','currentResume712.confirms(it)','previousResume712 = if (confirmedChannel557) null else currentResume712','freshPattern709'])assert(gate.includes(v),v);
assert(section('private fun resetSignalState()','private fun clearOnInstrumentChange()').includes('previousResume712 = null'));
assert(kotlin.includes('val confirmedSignal = if (confirmedChannel557) rawSignal else "NONE"'));
assert(kotlin.includes('freshEntryColor578(entryFrameId,activeSignal)'));
console.log('PASS SA712: approved mirrored simulation, deep/wick pullback rejection, tiny/bad/late recovery rejection, two-frame native source guards. Synthetic geometry tests, not device/broker replay or proof of trading profitability.');
