import {readFileSync} from 'node:fs';
import assert from 'node:assert/strict';
import {detectChannel} from './channel.mjs';
function syntheticFixture(variant="A",down=false){
 const make=(i,o,c,h,l)=>({open:100+i*.2+o,close:100+i*.2+c,high:100+i*.2+h,low:100+i*.2+l});
 const pat=[[.65,1.15,1.3,.5],[1.15,1.7,1.9,1],[1.7,.95,1.8,.85],[.95,.25,1.05,.05]];
 const candles=Array.from({length:18},(_,i)=>make(i,...pat[i%4]));
 candles[16]=make(16,1.5,.9,1.65,.8);
 candles[17]=make(17,.9,.25,1.05,.05);
 const live=variant==="A"?make(18,.22,.59,.65,.1):make(18,.23,1.05,1.15,.1);
 const flip=c=>({open:300-c.open,close:300-c.close,high:300-c.low,low:300-c.high});
 return down?{candles:candles.map(flip),live:flip(live)}:{candles,live};
}


for(const down of [false,true]){
 const f=syntheticFixture("A",down);
 assert.ok(detectChannel(f.candles,f.live,true));
 const make=i=>{const a=100+(down?-1:1)*i*2;return {open:a,close:a+(down?-.8:.8),high:a+1,low:a-1}};
 assert.equal(detectChannel(Array.from({length:18},(_,i)=>make(i)),make(18),true),null);
}
const k=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
assert.ok(k.includes('channelScanDeadline558 = android.os.SystemClock.elapsedRealtime()+10_000L'));
assert.ok(k.includes('channelWatchUntil558 = elapsed+300_000L'));
assert.ok(k.includes('if (stopOnReal517() || pauseForTrade516()) return'));
assert.ok(k.includes('elapsed-channelScanFirst558 >= 1500L'));
assert.ok(k.includes('elapsed-channelScanLast558 in 0L..2500L'));
assert.ok(k.includes('val rawSignal = if (channelWatchActive558() &&'));
const eligibility=k.split('val eligibleSignal547 =')[1].split('val freshShockForPreflight =')[0];
// Both strategy branches require a live WATCH, and the shared M5 gate applies to both.
assert.ok(eligibility.includes('((activeStrategy == "STAIRCASE" && channelWatchActive558()) ||'));
assert.ok(eligibility.includes('(activeStrategy == "REVERSAL" && channelWatchActive558() &&'));
assert.ok(eligibility.includes('freshReversal594(now) && reversalObservation594 == activeSignal)) &&'));
assert.ok(eligibility.includes('selectedTimeframe == "M5" &&'));
assert.ok(eligibility.includes('try { channelDisplayAllowed555() } catch (_: Throwable) { false }'));
assert.ok(k.includes('if (frame == channelScanFrame558) return'));
assert.ok(k.includes('if (key.isEmpty()) { resetChannelScan558(); return }'));
assert.ok(k.includes('beginNavigation()\n          openList(pair,false)'));
console.log('PASS 4 synthetic structure tests and 14 source-level scan checks');
