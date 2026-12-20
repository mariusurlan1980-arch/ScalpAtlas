import {readFileSync} from 'node:fs';
import {runInNewContext} from 'node:vm';
import {execFileSync} from 'node:child_process';
import assert from 'node:assert/strict';
const detector=readFileSync('.github/scripts/integrate_scarita_observer600.mjs','utf8');
const context={console};
runInNewContext(detector.slice(detector.indexOf('// SA649:'),detector.indexOf('function observeOnly600(')),context);
const touch=readFileSync('.github/native-overlay/TouchTestService.kt','utf8');
const overlay=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
assert(touch.includes('durations.single() == "00:01:00"'));
assert(!touch.includes('confirmedM5Midpoint648'));
assert(!overlay.includes('confirmedM5Midpoint648'));
assert(!overlay.includes('CRONOMETRU NECONFIRMAT'));
assert(!overlay.includes('02:30'));
assert(!overlay.includes('requireMidpoint648'));
assert(overlay.includes('formingClose649.isFinite() && breakout601?.optBoolean("impuls648", false) == true'));
assert(overlay.includes('val expiry = 60 // SA648 broker expiry'));
const executor=touch.split('fun pressVerifiedDemoStakeOnce429(')[1].split('fun ')[0];
assert(executor.includes('requireExpiry649: Boolean = false'));
assert.equal(executor.split('requireExpiry649 && !confirmedOneMinuteDemoExpiry648()').length-1,2);
assert.equal(overlay.split('requireExpiry649 = true').length-1,2);
assert(executor.indexOf('EXPIRARE 60 S SCHIMBATĂ')<executor.indexOf('dispatchGesture'));
// Native confirmation must consume a distinct, spaced frame, and reset on no advance.
assert(overlay.includes('confirmationFrame611 > candidateFrame611'));
assert(overlay.includes('capturedAt611 - candidateCapturedAt611 >='));
assert(overlay.includes('advance649 > 0.5 / channelFrameRect555.height().coerceAtLeast(1)'));
assert(overlay.includes('if (advances649) candidateCount += 1 else {\n        candidateCount = 1'));
// Real detector output: upward movement increases normalized close; mirrored
// downward movement decreases it. Six completed reference bodies are held fixed.
const rows=[[-70,-68,-67,-71],[-68,-66,-65,-69],[-66,-64,-63,-67],[-64,-66,-63,-67],[-66,-64,-63,-67],[-64,-62,-61,-65]];
const frame=close=>[...rows,[-62,close,close+.5,-62.5]].map(([open,close,high,low],i)=>({open,close,high,low,x:5+i*12}));
const mirror=bars=>bars.map(c=>({...c,open:-100-c.open,close:-100-c.close,high:-100-c.low,low:-100-c.high}));
for(const [transform,side,d] of [[x=>x,'BUY',1],[mirror,'SELL',-1]]){
 const first=context.breakoutLocalEvidence(transform(frame(-58.5)),100,100);
 const moving=context.breakoutLocalEvidence(transform(frame(-58)),100,100);
 const frozen=context.breakoutLocalEvidence(transform(frame(-58.5)),100,100);
 const retreat=context.breakoutLocalEvidence(transform(frame(-58.8)),100,100);
 for(const q of [first,moving,frozen,retreat]) assert.equal(q.side,side);
 assert(d*(moving.formingClose649-first.formingClose649)>.005);
 assert.equal(frozen.formingClose649,first.formingClose649);
 assert(d*(retreat.formingClose649-first.formingClose649)<0);
}
// Rotation, account restrictions, stake handling and position gates stay on the reviewed base.
const base='6fb9712c0d210fe67dd96c648c26e3355ddbb5c8';
for(const file of ['TradePositionGate.kt','BrokerAdapterRegistry.kt','DemoRecoveryLedger.kt','DemoStakeEditor.kt']){
 const path='.github/native-overlay/'+file;
 assert.deepEqual(readFileSync(path),execFileSync('git',['show',base+':'+path]));
}
const oldOverlay=execFileSync('git',['show',base+':.github/native-overlay/ScalpOverlayService.kt'],{encoding:'utf8'});
const section=s=>s.split('    fun seekChart()')[1]?.split('  private fun ')[0];
assert(section(oldOverlay));assert.equal(section(overlay),section(oldOverlay));
console.log('SA649 body progression, removal of time gate, expiry, manual path and unchanged rotation/position checks passed. Device testing still required.');
