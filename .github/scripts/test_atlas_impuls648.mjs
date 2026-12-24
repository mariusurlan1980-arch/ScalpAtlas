// SA702: mirrored trend continuations, opposing impulse and lateral rejection.
import {readFileSync} from 'node:fs';
import {runInNewContext} from 'node:vm';
import {execFileSync} from 'node:child_process';
import assert from 'node:assert/strict';
const src=readFileSync('.github/scripts/integrate_scarita_observer600.mjs','utf8');const ctx={};
runInNewContext(src.slice(src.indexOf('// SA702:'),src.indexOf('function observeOnly600(')),ctx);
const detect=ctx.breakoutLocalEvidence;
const closes=[-88,-86,-84,-82,-80,-83,-85,-82,-79,-76,-74,-72,-75,-77,-74,-71,-68,-66,-69,-71,-69,-67];
const frame=(live=-64.7,cs=closes)=>[...cs.map((c,i)=>{const open=i?cs[i-1]:c-2;return {open,close:c,high:Math.max(c,open)+.7,low:Math.min(c,open)-.7,x:5+i*7}}),{open:-67,close:live,high:Math.max(-67,live)+.2,low:Math.min(-67,live)-.2,x:5+cs.length*7}];
const mirror=bars=>bars.map(c=>({...c,open:-100-c.open,close:-100-c.close,high:-100-c.low,low:-100-c.high}));
for(const [transform,side,trend] of [[x=>x,'BUY','UP'],[mirror,'SELL','DOWN']]){
  const approach=detect(transform(frame(-66)),200,100),cross=detect(transform(frame()),200,100);
  assert.equal(approach.trend,trend);assert.equal(approach.side,'NONE');assert(approach.approach701);
  assert.equal(cross.trend,trend);assert.equal(cross.side,side);assert(cross.trend702&&cross.nearLine650&&!cross.late617);
  assert.equal(cross.closedCount702,22);assert.equal(cross.history702.length,12);
  assert.deepEqual(cross.level,approach.level);assert.deepEqual(cross.diagonal702,approach.diagonal702);
  assert.equal(cross.formingX701,approach.formingX701);assert.equal(cross.formingOpen701,approach.formingOpen701);
  const opposite=detect(transform(frame(-72)),200,100);assert.equal(opposite.trend,trend);assert.equal(opposite.side,'NONE');
  const tooLate=detect(transform(frame(-63)),200,100);assert(tooLate.late617);assert.equal(tooLate.side,'NONE');
  const longWick=frame();longWick.at(-1).high=-53;assert.equal(detect(transform(longWick),200,100).side,'NONE');
}
const sideways=Array.from({length:22},(_,i)=>[-70,-68,-66,-68,-70,-72][i%6]);
assert.equal(detect(frame(-64,sideways),200,100).trend,'NONE');
assert.equal(detect(frame(-64,sideways),200,100).side,'NONE');
assert.equal(detect(frame().slice(-20),200,100),null);
assert.equal(detect(frame().map((c,i)=>i===8?{...c,close:NaN}:c),200,100),null);
assert.equal(detect(frame(),Infinity,100),null);
const broken=frame();broken[10].x=0;assert.equal(detect(broken,200,100),null);
const touch=readFileSync('.github/native-overlay/TouchTestService.kt','utf8');
const overlay=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
assert(touch.includes('durations.size == 1 && durations.single() == "00:03:00"'));
assert(overlay.includes('val expiry = 180 // SA651 broker expiry'));
assert(overlay.includes('confirmedChannel557 = newCrossing701 && rawSignal==breakoutDirection701'));
assert(overlay.includes('breakout601.optInt("closedCount702",0)>=20'));
assert(overlay.includes('previous.approaching && previous.departure <= 0.0'));
assert(overlay.includes('frame == previous.frame + 1L'));
assert(overlay.includes('capturedAt - previous.capturedAt in 1L..2500L'));
assert(overlay.includes('line.matches(previous.line)'));
assert(overlay.includes('signalMarkerUntil702=android.os.SystemClock.elapsedRealtime()+180_000L'));
assert(overlay.includes('reprojectTrend702(pinned,fresh,rect)'));
assert(overlay.includes('markerFrame624=-1L;markerLine624=null'));
assert(overlay.includes('markerEpoch615 != marketEpoch'));
assert(overlay.includes('if (payout != 92) return'));
assert(overlay.includes('!TouchTestService.demoFxAccountInForeground()'));
const executor=touch.split('fun pressVerifiedDemoStakeOnce429(')[1].split('fun ')[0];
assert.equal(executor.split('requireExpiry649 && !confirmedThreeMinuteDemoExpiry651()').length-1,2);
assert.equal(overlay.split('requireExpiry649 = true').length-1,2);
assert(executor.indexOf('EXPIRARE 180 S SCHIMBATĂ')<executor.indexOf('dispatchGesture'));
if(process.env.SA702_LOCAL_SOURCE_ONLY!=='1'){
 const base='0eab6f155cb752d5cc28022b27e674746b988337';
 for(const file of ['TradePositionGate.kt','BrokerAdapterRegistry.kt','DemoRecoveryLedger.kt','DemoStakeEditor.kt']){
  const path='.github/native-overlay/'+file;assert.deepEqual(readFileSync(path),execFileSync('git',['show',base+':'+path]));
 }
 const oldOverlay=execFileSync('git',['show',base+':.github/native-overlay/ScalpOverlayService.kt'],{encoding:'utf8'});
 const section=s=>s.split('    fun seekChart()')[1]?.split('  private fun ')[0];
 assert(section(oldOverlay));
 // SA703 adds exactly one metadata cleanup for manual diagnostics in
 // this broad legacy section; all remaining bytes must stay identical.
 const allowed703='          .remove("expectedExpiryMs703")\n';
 const baseline703=execFileSync('git',['show','ddeb218e8458c0e7907eae0c78cda5c67038f468:.github/native-overlay/ScalpOverlayService.kt'],{encoding:'utf8'});
 assert.equal(section(baseline703).split(allowed703).length,2);
 assert.equal(section(baseline703).replace(allowed703,''),section(oldOverlay));
 // SA704 deliberately modifies only the scan/watch and selector-round
 // functions. Preserve all remaining legacy rotation/diagnostic bytes.
 const normalize704=s=>section(s)
   .replace('        extraSweep704 = false\n        clearSearchNext704 = false\n','')
   .replace(/      fun dwell\(pair: String, deadline: Long, retries: Int\) \{[\s\S]*?(?=      fun recoverNavigation\()/,'<SA704-dwell>\n')
   .replace(/      fun searchUnvisited506\(previous: String\?\) \{[\s\S]*?(?=    fxButton.setOnClickListener)/,'<SA704-selector-round>\n');
 const baseline704=execFileSync('git',['show','15acdc1872f955db3c2a7fa0ca69034b61f801d4:.github/native-overlay/ScalpOverlayService.kt'],{encoding:'utf8'});
 assert.equal(normalize704(baseline704),normalize704(baseline703));
 // SA705 changes navigation confirmation/recovery only, with the original
 // active-order guards and all other legacy UI/order sections held byte-for-byte.
 const normalize705=s=>section(s)
   .replace('verifyChart(checkNotNull(pair), 12)','verifyChart(checkNotNull(pair), 4)')
   .replace(/      fun verifyChart\([\s\S]*?(?=      fun dwell\()/,'<SA705-confirmation>\n')
   .replace(/      fun dwell\([\s\S]*?(?=      fun recoverNavigation\()/,'<SA705-dwell>\n')
   .replace(/      fun recoverNavigation\([\s\S]*?(?=      fun dockForSelector\()/,'<SA705-recovery>\n')
   .replace(/      fun confirmSelection\([\s\S]*?(?=    fxButton.setOnClickListener)/,'<SA705-selector>\n');
 const baseline705=execFileSync('git',['show','075b266a57dfcd7a65a4e419d67a0e93fb40692d:.github/native-overlay/ScalpOverlayService.kt'],{encoding:'utf8'});
 assert.equal(normalize705(baseline705),normalize705(baseline704));
 // SA707 adds only wall-clock selector bookkeeping to start/beginNavigation
 // outside the already-reviewed confirmation, dwell and selector blocks.
 const normalize707=s=>normalize705(s)
   .replace('        selectorStarted707 = 0\n','')
   .replace('        selectorStarted707 = 0L\n','')
   .replace('        if(!fxRotationNavigating || selectorStarted707==0L)\n          selectorStarted707=android.os.SystemClock.elapsedRealtime()\n','');
 assert.equal(normalize707(overlay),normalize707(baseline705));
 // Independent order validation and crossing logic were not replaced.
 const entryBlock=s=>s.split('    val sample701 =')[1].split('    val revEvidence595 =')[0];
 assert.equal(entryBlock(overlay),entryBlock(baseline704));
 const executorBlock=s=>s.split('        val readyForDemo =')[1].split('      val shockObserved =')[0];
 assert.equal(executorBlock(overlay),executorBlock(baseline704));
}
console.log('PASS SA702: BUY and SELL continuation, opposite impulses rejected, lateral/late/wick/invalid-frame rejection, 20 closed bars, 180 s signal marker, original safety wiring.');
