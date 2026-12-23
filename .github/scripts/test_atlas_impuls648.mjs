// SA701: preserve optical geometry and validate first-crossing timing.
import {readFileSync} from 'node:fs';
import {runInNewContext} from 'node:vm';
import {execFileSync} from 'node:child_process';
import assert from 'node:assert/strict';
const detector=readFileSync('.github/scripts/integrate_scarita_observer600.mjs','utf8');
const context={console};
runInNewContext(detector.slice(detector.indexOf('// SA650:'),detector.indexOf('function observeOnly600(')),context);
const detect=context.breakoutLocalEvidence;
const touch=readFileSync('.github/native-overlay/TouchTestService.kt','utf8');
const overlay=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
const rows=[[-70,-68,-67,-71],[-68,-66,-65,-69],[-66,-64,-63,-67],[-64,-66,-63,-67],[-66,-64,-63,-67],[-64,-62,-61,-65]];
const frame=(last=[-62,-60.4,-60.2,-62.2])=>[...rows,last].map(([open,close,high,low],i)=>({open,close,high,low,x:5+i*12}));
const mirror=bars=>bars.map(c=>({...c,open:-100-c.open,close:-100-c.close,high:-100-c.low,low:-100-c.high}));
for(const [transform,side,d] of [[x=>x,'BUY',1],[mirror,'SELL',-1]]){
 const approaching=detect(transform(frame([-62,-61.1,-60.9,-62.2])),100,100);
 assert.equal(approaching.side,'NONE');
 assert(approaching.approach701&&approaching.departure650<0);
 const first=detect(transform(frame()),100,100);
 assert(!first.approach701 && first.departure650>=first.minDeparture701);
 assert.equal(first.formingOpen701,approaching.formingOpen701);
 assert.equal(first.formingX701,approaching.formingX701);
 assert.equal(JSON.stringify(first.level),JSON.stringify(approaching.level));
 const moving=detect(transform(frame([-62,-59.7,-59.5,-62.2])),100,100);
 const frozen=detect(transform(frame()),100,100);
 const retreat=detect(transform(frame([-62,-60.6,-60.4,-62.2])),100,100);
 for(const q of [first,moving,frozen]){
  assert.equal(q.side,side);assert(q.earlyLine650&&q.nearLine650&&!q.late617);
 }
 assert(d*(moving.formingClose649-first.formingClose649)>.005);
 assert.equal(frozen.formingClose649,first.formingClose649);
 assert(d*(retreat.formingClose649-first.formingClose649)<0);
 assert.equal(JSON.stringify(first.level),JSON.stringify(moving.level),'live growth must not move the reference');
 assert(Math.abs(first.level.top+first.level.bottom- (d===1?1.22:.78))<1e-8,'level from completed extrema');
 // The early body is 1.6 px, less than the removed 3 px long-body gate.
 assert(Math.abs(frame()[6].close-frame()[6].open)<3);
 const late=detect(transform(frame([-62,-58.8,-58.6,-62.2])),100,100);
 assert.equal(late.side,'NONE');assert(late.late617&&!late.nearLine650);
 for(const last of [
  [-62,-61.1,-60.9,-62.2], // no crossing
  [-62,-60.8,-60.6,-62.2], // less than 0.5 source pixel beyond line
  [-60.3,-59.7,-59.5,-60.5], // opens wholly beyond the reference
  [-65,-60.4,-60.2,-65.2], // opens too far away
  [-62,-60.4,-50,-63], // long opposing wick / low body fraction
  [-62,-62,-61,-63], // doji
 ]) assert(!['BUY','SELL'].includes(detect(transform(frame(last)),100,100)?.side));
}
for(const bad of [frame().slice(1),frame().map((c,i)=>i===4?{...c,close:NaN}:c),frame().map((c,i)=>i===4?{...c,x:0}:c),frame().map((c,i)=>i===4?{...c,low:-101}:c)])assert.equal(detect(bad,100,100),null);
assert.equal(detect(frame(),Infinity,100),null);
assert(touch.includes('durations.size == 1 && durations.single() == "00:03:00"'));
assert(!touch.includes('confirmedOneMinuteDemoExpiry648'));
assert(!overlay.includes('confirmedM5Midpoint648'));
assert(!overlay.includes('AȘTEPT CORP LUNG'));
assert(overlay.includes('breakout601.optBoolean("nearLine650", false) && !breakoutLate617'));
assert(overlay.includes('val expiry = 180 // SA651 broker expiry'));
const executor=touch.split('fun pressVerifiedDemoStakeOnce429(')[1].split('fun ')[0];
assert.equal(executor.split('requireExpiry649 && !confirmedThreeMinuteDemoExpiry651()').length-1,2);
assert.equal(overlay.split('requireExpiry649 = true').length-1,2);
assert(executor.indexOf('EXPIRARE 180 S SCHIMBATĂ')<executor.indexOf('dispatchGesture'));
assert(overlay.includes('previous.approaching && previous.departure <= 0.0'));
assert(overlay.includes('departure >= minDeparture && previous.side == side'));
assert(overlay.includes('previous.pair == pair && previous.epoch == epoch'));
assert(overlay.includes('frame == previous.frame + 1L'));
assert(overlay.includes('capturedAt - previous.capturedAt in 1L..2500L'));
assert(overlay.includes('line.matches(previous.line)'));
assert(overlay.includes('previousCrossing701 = sample701'));
assert(overlay.includes('confirmedChannel557 = newCrossing701 &&'));
assert(!overlay.includes('if (advances649) candidateCount += 1'));
assert(!overlay.includes('freshRecheck610'));
assert(overlay.includes('autoDemoLockedAt = lockedAt'));
assert(overlay.includes('previousCrossing701 = null'));
assert(overlay.includes('val color=Color.rgb(40, 145, 220)'));
const base='0eab6f155cb752d5cc28022b27e674746b988337';
for(const file of ['TradePositionGate.kt','BrokerAdapterRegistry.kt','DemoRecoveryLedger.kt','DemoStakeEditor.kt']){
 const path='.github/native-overlay/'+file;
 assert.deepEqual(readFileSync(path),execFileSync('git',['show',base+':'+path]));
}
const oldOverlay=execFileSync('git',['show',base+':.github/native-overlay/ScalpOverlayService.kt'],{encoding:'utf8'});
const section=s=>s.split('    fun seekChart()')[1]?.split('  private fun ')[0];
assert(section(oldOverlay));assert.equal(section(overlay),section(oldOverlay));
console.log('PASS SA701: symmetric approach/crossing evidence, fixed line, late/gap/wick rejection, first-crossing wiring, 180s expiry, original rotation and position protections.');
