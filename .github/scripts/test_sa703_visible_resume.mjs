import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const o=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
const t=readFileSync('.github/native-overlay/TouchTestService.kt','utf8');
assert(o.includes('TREND_EXPIRY_MS_703 = 180_000L'));
assert(o.includes('SETTLE_MARGIN_MS_703 = 5_000L'));
assert(o.includes('val lockMinutes = 3'));
assert(o.includes('.putLong("expectedExpiryMs703", TREND_EXPIRY_MS_703)'));
assert(o.includes('.remove("expectedExpiryMs703")'));
assert(o.includes('wallAge < minAge || elapsedAge < minAge'));
assert(o.includes('kotlin.math.abs(wallAge - elapsedAge) > 10_000L'));
const rearm=o.split('private fun maybeRearmExpiredDemoPilot464(')[1].split('private fun demoOrderVerificationStatus()')[0];
assert(rearm.indexOf('verifiedOpenPositionId429() != null')<rearm.indexOf('releaseUnknownGestureForExpiredDemoPilot464('));
assert(rearm.indexOf('readDemoBadgeForEffect512() != 0')<rearm.indexOf('releaseUnknownGestureForExpiredDemoPilot464('));
assert(rearm.includes('badgeAge703 < 2_000L'));
assert(t.includes('requireExpiry649 && brokerPayout == 92) 185_000L else DEMO_TEST_LOCK_MS'));
assert(t.includes('lastAcceptedWindow703'));
assert(t.includes('else DEMO_TEST_LOCK_MS'));
assert(t.includes('INDICATOR AMBIGUU'));
assert(o.includes('val brokerOpenTradeHint516'));
assert(o.includes('!fxRotationTradePaused516 && !brokerOpenTradeHint516'));
assert(o.includes('tradePositionGate.state() == TradePositionGate.State.READY'));
assert(o.includes('strokeWidth=1.5f*density'));
assert(o.includes('canvas.drawRect(zoneLeft'));
assert(o.includes('alpha=.75f'));
assert(o.includes('markerFrame624=-1L;markerLine624=null'));
assert(o.includes('signalMarkerUntil702=android.os.SystemClock.elapsedRealtime()+180_000L'));
assert(o.includes('history702(evidence)'));
assert(o.includes('channelWatchDirection561=="ASC" && breakout601?.optString("trend")=="DOWN"'));
assert(o.includes('channelWatchDirection561=="DESC" && breakout601?.optString("trend")=="UP"'));
const candle=([r,g,b])=>g>=78&&g>r*1.38&&g>b*1.15&&g-r>34?'BUY':r>=95&&r>g*1.42&&r>b*1.25&&r-g>34?'SELL':'NONE';
for(const bg of [[13,18,30],[20,28,44],[35,43,59],[0,0,0]]){
 for(const fg of [[190,255,192],[255,190,190]]){
  assert.equal(candle(fg),'NONE');
  for(const alpha of [.65,.75]) assert.equal(candle(fg.map((v,i)=>Math.round(v*alpha+bg[i]*(1-alpha)))),'NONE');
 }
}
console.log('PASS SA703 source guards: 180 s signal, 185 s verified-expiry cooldown, legacy fallback, two absence-of-positive-hint reads, visible non-candle contrast, trend watch direction.');
