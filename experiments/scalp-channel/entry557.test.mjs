import {readFileSync} from 'node:fs';
import assert from 'node:assert/strict';
const k=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
const main=k.split('private fun handleResult(result: JSONObject) {')[1].split('private fun formatSeconds')[0];
const exec=k.split('val eligibleSignal547 =')[1].split('setPulseRing(activeSignal)')[0];
assert.ok(main.includes('val rawSignal = if (channelWatchActive558() && scanValid558) stairDirection574 else "NONE"'));
assert.ok(main.includes('validStaircase582(stair574)'));
assert.ok(main.includes('channelDemo557 && result.optLong("frameId",-1L)==channelFrameId555'));
assert.ok(main.includes('val confirmedSignal = if (confirmedChannel557) rawSignal else if (confirmedReversal595) reversalObservation594 else "NONE"'));
assert.ok(main.includes('candidateChannelKey557 != channelKey557'));
assert.ok(main.includes('now - candidateLastAt >= CONFIRMATION_SPACING_MS'));
assert.ok(main.includes('candidateCount < REQUIRED_CONFIRMATIONS'));
assert.ok(!main.includes('val rawSignal = result.optString("reversalDirection553", "NONE")'));
assert.ok(exec.includes('activeStrategy == "STAIRCASE"'));
assert.ok(exec.includes('activeStrategy == "REVERSAL" && channelWatchActive558()'));
assert.ok(exec.includes('freshReversal594(now) && reversalObservation594 == activeSignal'));
assert.ok(exec.includes('tradePositionGate.state() == TradePositionGate.State.READY'));
assert.ok(exec.includes('!fxRotationTradePaused516 && !brokerOpenTradeHint516'));
assert.ok(exec.includes('!eligibleSignal547 || !channelDisplayAllowed555() || payout429 != 92'));
assert.ok(exec.includes('!TouchTestService.confirmedFiveMinuteDemoExpiry465()'));
assert.ok(exec.indexOf('tradePositionGate.beginAttempt()') < exec.indexOf('TouchTestService.pressVerifiedDemoStakeOnce429('));
assert.ok(exec.indexOf('.putBoolean("attempted", true)') < exec.indexOf('TouchTestService.pressVerifiedDemoStakeOnce429('));
assert.ok(k.includes('dwell(pair, channelScanDeadline558, 12)'));
assert.ok(main.includes('val confirmedChannel557 = rawStrategy == "STAIRCASE"'));
assert.ok(main.includes('twoColors578 && alignedStair578'));
assert.ok(main.includes('sameCandleColors'));
assert.ok(exec.includes('freshEntryColor578(entryFrameId,activeSignal)'));
assert.ok(main.includes('val scanValid558 = stairGeometry582 &&'));
assert.ok(exec.includes('PRECHECK_NO_GESTURE: CULOARE/CADRU EXPIRAT'));
assert.ok(k.includes('entryReasonFrame580 == frameCount'));
// Compact dock: preserve state and reason; counters stay in diagnostics, not the visible footer.
assert.ok(k.includes('touchProbeStatus?.text = state546 + "\\n" + compactReason580'));
assert.ok(!k.includes('touchProbeStatus?.text = state546 + "\\n" + compactReason580 + "\\n" + counts546'));
for (const name of ["demoConfirmedShocks546","demoConfirmedTrends547","demoConfirmedSimple553","demoObservedMaxDepth548"])
  assert.ok(k.includes('.putInt("'+name+'",'));

const raw=main.split('val rawSignal = if (channelWatchActive558()',1)[0];
const candidate=main.split('val rawSignal = if (channelWatchActive558()')[1].split('val score = 0')[0];
assert.ok(!candidate.includes('variant557'));
assert.ok(!candidate.includes('channel557.optString("status")'));
assert.ok(raw.includes('if (scanValid558) currentPair(now)+":"+marketEpoch+":"+stairDirection574 else ""'));
assert.ok(k.includes('stair.optInt("strictCount582",0) < 13'));
assert.ok(k.includes('stair.optInt("steps",0) < 2'));
assert.ok(k.includes('coords.length()==16'));
assert.ok(main.includes('result.optLong("frameId",-1L)==frameCount && now-lastFrameAt in 0L..2500L'));
console.log('PASS 31 source-level staircase entry and diagnostic guard checks (not device execution)');

 // SA597: reject the former opposite-color resumption exception in execution and visual candidate.
 assert.ok(main.includes('val twoColors578 = sameColor586\n'));
 assert.ok(!main.includes('val firstResume586 ='));
 const same=main.split('val sameColor586 =')[1].split('val alignedStair578 =')[0];
 for(const item of ['optBoolean("matched",false)','optString("previous") == rawSignal','optString("current") == rawSignal','sameCandleColors']) assert.ok(same.includes(item));
 assert.ok(main.includes('val sameCandleColors = rawDirectionValid && sameOpticalDirection &&\n      result.optString("previousCandleDirection") == rawSignal'));
 const marker=k.split('private fun updateChannelMarker555(')[1].split('val values = ArrayList<Double>()')[0];
 assert.ok(marker.includes('colorEvidence582?.optBoolean("matched",false) == true'));
 assert.ok(marker.includes('colorEvidence582?.optString("previous") == stairDir'));
 assert.ok(!marker.includes('firstResume586'));
 console.log('PASS SA597: same-color gate and candidate marker; opposite-color exception removed');
