import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {runInNewContext} from 'node:vm';
const o=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
const t=readFileSync('.github/native-overlay/TouchTestService.kt','utf8');
const source=readFileSync('.github/scripts/integrate_scarita_observer600.mjs','utf8');
const ctx={};runInNewContext(source.slice(source.indexOf('// SA702:'),source.indexOf('function observeOnly600(')),ctx);
const detect=ctx.breakoutLocalEvidence;
const closes=[-88,-86,-84,-82,-80,-83,-85,-82,-79,-76,-74,-72,-75,-77,-74,-71,-68,-66,-69,-71,-69,-67];
const frame=(live,open=-67)=>[...closes.map((c,i)=>{const a=i?closes[i-1]:c-2;return {open:a,close:c,high:Math.max(c,a)+.7,low:Math.min(c,a)-.7,x:5+i*7}}),{open,close:live,high:Math.max(open,live)+.2,low:Math.min(open,live)-.2,x:5+closes.length*7}];
const mirror=bars=>bars.map(c=>({...c,open:-100-c.open,close:-100-c.close,high:-100-c.low,low:-100-c.high}));
const kotlin=o.split('private fun watchCandidate707(')[1].split('private var channelScanKey558')[0];
assert(kotlin.includes('departure in (-4.0*maxDeparture)..maxDeparture'));
assert(!kotlin.includes('approach701'));
assert(kotlin.includes('evidence.optBoolean("late617",false)'));
const watch=e=>!!e?.trend702 && !e.late617 && Number.isFinite(e.departure650) &&
 Number.isFinite(e.maxDeparture650) && e.maxDeparture650>0 && ['UP','DOWN'].includes(e.trend) &&
 e.departure650>=-4*e.maxDeparture650 && e.departure650<=e.maxDeparture650;
for(const transform of [a=>a,mirror]){
 const early=detect(transform(frame(-66,-78)),200,100),far=detect(transform(frame(-95,-96)),200,100),late=detect(transform(frame(-63)),200,100);
 assert(early.trend702&&!early.late617&&!early.approach701&&early.side==='NONE');
 assert(watch(early),'watch an eligible near zone before approach; still no signal');
 assert(!watch(far));assert(!watch(late));
}
assert(!watch({trend702:true,trend:'UP',departure650:0,maxDeparture650:0}));
assert(!watch({trend702:false,trend:'UP',departure650:0,maxDeparture650:1}));
const dwell=o.split('      fun dwell(pair: String, deadline: Long, retries: Int) {')[1].split('      fun recoverNavigation(')[0];
assert(dwell.startsWith('\n        if (stopOnReal517() || pauseForTrade516()) return'.replace('\\n','\n')));
assert(o.includes('nearWatchLimit704 = 60_000L'));
assert(o.includes('nearWatchGrace704 = 8_000L'));
assert(o.includes('zoneRecheckLimit707 = 8_000L'));
assert(dwell.includes('!zoneRecheckUsed707 && strictZoneAt707>0L'));
assert(dwell.includes('strictZoneFirst707>0L'));
assert(dwell.includes('markerPreviewLine705!=null && markerFrame624==frameCount'));
assert(dwell.includes('zoneRecheckUsed707=true'));
assert(dwell.includes('lockedPair610==pair && lockedEpoch610==marketEpoch'));
assert(dwell.indexOf('if(recentCross707 && remaining > -5_000L)')<dwell.indexOf('if (!zoneRecheckUsed707'));
assert(dwell.includes('channelScanDeadline558=elapsed+zoneRecheckLimit707'));
assert(o.includes('strictZoneLine707?.matches(line624)!=true'));
assert(o.includes('val watchZone707=strictObserved707 && watchCandidate707(breakout601)'));
assert(o.includes('val strictObserved707=scanValid558 && previewAligned705 && !breakoutLate617'));
assert(o.includes('val stairScanKey595 = if (watchZone707)'));
assert(o.includes('channelWatchDirection561==direction707'));
assert(!dwell.includes('elapsed+300_000L'));
const sel=o.split('      fun select(previous: String?, rowChecks: Int = 5) {')[1].split('    fxButton.setOnClickListener')[0];
assert(sel.includes('selectorNow707-selectorStarted707>=20_000L && TouchTestService.fxListVisible(false)'));
assert(sel.includes('TouchTestService.closeVisibleFxList506(false)'));
assert(sel.includes('TouchTestService.readFxChartPayout(actual,false)==92'));
assert(sel.includes('verifyChart(actual,4)'));
assert(sel.includes('actual !in rejectedPairs'));
assert(!sel.split('val seeking506')[0].includes('visited.clear()'));
const nav=t.split('fun navigateOpenFxList(')[1].split('private fun historyPageIdentity454')[0];
assert(nav.includes('val next = visible707.firstOrNull'));
assert(nav.includes('observedEligible?.add(it.quote.pair)'));
assert(nav.includes('val viewport = visible707.map'));
assert(nav.includes('!overlayBounds.contains(x,y)'));
assert(nav.includes('freshRow.bounds.centerX() - x'));
assert(nav.includes('next.quote.payout')||nav.includes('it.quote.payout == 92'));
if(process.env.SA702_LOCAL_SOURCE_ONLY!=='1'){
 const {execFileSync}=await import('node:child_process');
 const base='bf743ae87320233ebb03a03c18d2987c67900c77';
 const old=execFileSync('git',['show',base+':.github/native-overlay/ScalpOverlayService.kt'],{encoding:'utf8'});
 const oldT=execFileSync('git',['show',base+':.github/native-overlay/TouchTestService.kt'],{encoding:'utf8'});
 for(const [a,b] of [['    val sample701 =','    val revEvidence595 ='],['        val readyForDemo =','      val shockObserved =']])assert.equal(o.split(a)[1].split(b)[0],old.split(a)[1].split(b)[0]);
 const executor=s=>s.split('fun pressVerifiedDemoStakeOnce429(')[1].split('fun ')[0];
 assert.equal(executor(t),executor(oldT));
 assert.equal(source,execFileSync('git',['show',base+':.github/scripts/integrate_scarita_observer600.mjs'],{encoding:'utf8'}));
}
console.log('PASS SA707: mirrored real-detector early-watch fixtures, no signal promotion, 10+8s bounded recheck, 60s watch/8s invalidation grace, 20s selector recovery, verified viewport and unchanged entry executor.');
