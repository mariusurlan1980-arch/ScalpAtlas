import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const t=readFileSync('.github/native-overlay/TouchTestService.kt','utf8');
const s=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
const dispatch=t.slice(t.indexOf('fun pressVerifiedDemoStakeOnce429('),t.indexOf('fun previewOneDollarDemoOrder('));
const order=s.slice(s.indexOf('private fun sendLiveDemo724('),s.indexOf('@Volatile private var cfM5At713'));
assert.equal((dispatch.match(/svc\.dispatchGesture\(/g)||[]).length,1);
for(const x of ['Rect.intersects(panel737, currentRect737)','currentRect737 != rect','finalCheck737.stakeCents != stakeCents','finalCheck737.payoutPercent != brokerPayout','realFxAccountVisible()','ANDROID_COMPLETED','ANDROID_CANCELLED'])assert(dispatch.includes(x),x);
assert(dispatch.indexOf('Rect.intersects(panel737, currentRect737)')<dispatch.indexOf('svc.dispatchGesture('));
for(const x of ['ANDROID_CALLBACK_TIMEOUT','callbackSeen737','tradePositionGate.uncertainResult()','prefs.getLong("attemptedWallAt454",-1L)==attemptedWall','overlayBounds737=','FĂRĂ REPETARE'])assert(order.includes(x),x);
assert(s.includes('LIVE_DEMO_BROKER_BADGE_2_OF_2_NOT_OPEN_ID'));
assert(s.includes('LIVE_DEMO_BROKER_BADGE_TIMEOUT_NO_OPEN_ID'));
assert(s.includes('LIVE_DEMO_BROKER_OPEN_ID_VERIFIED_2_OF_2'));
assert(s.includes('private val manualPairRapid731 = false'));
console.log('PASS SA737 source invariants: one gesture, current overlay/target checks, callback & broker-confirmation separation, no retry, demo only.');

const seek=s.slice(s.indexOf('fun seekChart()'),s.indexOf('fun start() {',s.indexOf('fun seekChart()')));
assert(seek.includes('LIVE_ROTATE_60S756'));
assert(seek.includes('age>=60_000L'));
assert(!seek.includes('CandleForceCore.rotationWatchMs744(run)'));
assert(!seek.includes('LIVE_ROTATE_NO_SAME_COLOR_RUN'));
assert(seek.includes('rotationBlocked744()'));
assert(seek.includes('rotationTarget744=null;rotationEvidence744=null'));
const nav=s.slice(s.indexOf('fun rotationBlocked744()'),s.indexOf('fun leavePair744('));
for(const x of ['state==TradePositionGate.State.OPEN','state==TradePositionGate.State.SUBMITTING','demoRecoveryLedger.verifiedOpenPositionId429()!=null','(readDemoBadgeForEffect512() ?: 0)>0','wallAge<minAge','attemptExpiry703(prefs)+60_000L','if(!sameClock && elapsed<minAge)return true','proof.attempt==attemptWall'])assert(nav.includes(x),x);
for(const x of ['putBoolean("attempted",false)','releaseChartResultDemo742','brokerVerifiedEmptyDemoReview','pressVerified'])assert(!nav.includes(x),x);
assert(order.includes('if(prefs.getBoolean("attempted",false))'));
assert(order.includes('tradePositionGate.state()!=TradePositionGate.State.READY'));
assert(seek.indexOf('val payout738=')<seek.indexOf('if(rotationBlocked744())'));
console.log('PASS SA747: expired unknown permits currency navigation only; no order reset or active position navigation');
assert(seek.indexOf('if(rotationBlocked744())')<seek.indexOf('LIVE_ROTATE_60S756'));
assert(seek.includes('if(pressureVirtual722 && (!TouchTestService.demoFxAccountInForeground()'));
assert(seek.includes('LIVE_ROTATE_LOW_PAYOUT758'));
assert(seek.includes('lowPayoutReads738>=2 && age>=3000L && !retryCooling759'));
assert(seek.indexOf('if(rotationBlocked744())')<seek.indexOf('LIVE_ROTATE_LOW_PAYOUT758'));
assert(t.includes('Rect.intersects(overlayBounds, bounds)'));
assert(s.includes('dockInset738=(downInset738+'));
assert(s.includes('LIVE_DEMO_TEST_SINGLE_TAP779_') && s.includes('LIVE_DEMO_TEST_REJECT_STALE_OR_IDENTITY'));
assert(order.includes('_ANDROID_SUBMITTED'));
console.log('PASS SA756: fixed 60s scan, order locks preserved, no switch with active or newly expired position');
const rotation=t.slice(t.indexOf('fun reopenFxList('),t.indexOf('fun searchVisibleFxPair506('));
for(const unsafe of ['performGlobalAction(', 'generateSequence('])assert(!rotation.includes(unsafe),unsafe);
assert(rotation.includes('DESCHIDE MANUAL VALUTE'));
assert(rotation.includes('return false'));
assert.equal((rotation.match(/node\.performAction\(/g)||[]).length,1);
for(const x of ['pairText.matches(it)','accountFreeTarget629(node)','singleOrNull()','!node.refresh()','realOption748(active790)!=false','realLatch754','accountBounds.all','!Rect.intersects(r,overlayBounds)'])assert(rotation.includes(x),x);
const start=s.slice(s.indexOf('fun start() {',s.indexOf('fun seekChart()')),s.indexOf('fun beginNavigation()'));
assert(start.includes('running = true') && start.includes('seekChart()') && !start.includes('stopOnReal517()'));
assert(t.includes('demoIdentityDiagnostic755') && s.includes('DEMO_UNCONFIRMED_'));
assert(!s.includes('selectorPhysicalUsed753'));
assert(!s.includes('verifiedLabelTap635=tap753'));
assert(s.includes('manualSelectorWait754=pair'));
assert(t.includes('realOption748(state.second) != false'));
assert(t.includes('if (realLatch754) return false'));
assert(t.includes('val current = realOption748(connected?.rootInActiveWindow)') && t.includes('return realLatch754 || current == true'));
assert.equal((t.match(/realLatch754 = false/g)||[]).length,3,'initial, explicit restart, verified transient chooser return');
assert(s.includes('TouchTestService.restartVerifiedDemo754()'));
assert(t.includes('if (realLatch754) return null'));
const stop=s.slice(s.indexOf('fun stopOnReal517('),s.indexOf('fun restoreOverlay()'));
for(const x of ['realAccountSafetyStop517 = true','liveDemoEnabled724=false','liveDemoAutoPending726=false','realFxAccountVisible()'])assert(stop.includes(x),x);
assert(!stop.includes('start()'));
assert(stop.includes('!TouchTestService.demoFxAccountInForeground()'));
assert(stop.includes('CONT NECONFIRMAT • FĂRĂ ACȚIUNI'));
assert(s.includes('retryDemoRotationAfterLiveRestart = null'));
console.log('PASS SA748: strict Demo account check, unique exact semantic selector, manual fallback, immediate Real stop, no auto-resume');

// SA757: small stable panel, automatic rotation retries, and conservative timed DEMO recovery.
assert(!nav.includes('tradeBadgeMissingReads516<2'));
assert(seek.includes('selectorRetryAt750'));
assert(s.includes('dockFooter553.visibility=View.GONE'));
assert(s.includes('Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL'));
assert(!s.includes('if(pressureVirtual722 && chartCache463 && demoChart463)revealChartFooter753('));
assert(s.includes('startDiagnosticRec566(TREND_EXPIRY_MS_703, null)'));
const rearm=s.slice(s.indexOf('private fun recoverSimpleExpiredDemo757('),s.indexOf('private fun maybeRearmExpiredDemoPilot464('));
for (const x of ['expectedExpiryMs703','age<190_000L','elapsed>=190_000L','realAccountSafetyStop517','TouchTestService.realFxAccountVisible()','!TouchTestService.demoFxAccountInForeground()','tradePositionGate.state()!=TradePositionGate.State.UNKNOWN','verifiedOpenPositionId429()!=null','requireClearFooter757=true','tick-simpleClearTick757<2000L','releaseUnknownGestureForExpiredDemoPilot464(true,true,true)'])assert(rearm.includes(x),x);
assert(!rearm.includes('pressVerifiedDemoStakeOnce429')&&!rearm.includes('playResult'));
assert(rotation.includes('label.parent')&&rotation.includes('bounds.contains(r)')&&rotation.includes('candidates757(fresh.third,freshAccounts).singleOrNull()'));
console.log('PASS SA757: compact bottom dock, bounded automatic selector retry, no read-only rotation dependency on absent badge, expiry plus two verified clear footer reads before timed demo-only UNKNOWN release');

assert(rotation.includes('if(alternateClickable519) containers.ifEmpty { direct }'));
assert(s.includes('alternateClickable519=selectorAlternate752'));
assert(s.includes('awaitList(pair,7,physicalOnly)'));
assert(t.includes('else demoRotationNodes629()'));
assert(t.includes('val visible = activeDemoHistoryNodes(false, realAccount) ?: return false'));
assert(s.includes('Rect.intersects(screenBounds758,overlay758)'));
assert(s.includes('TouchTestService.readVisibleDemoPair()!=cropPair758'));
assert(dispatch.includes('brokerPayout !in 92..100'));
assert(dispatch.includes('!confirmedThreeMinuteDemoExpiry651()'));
console.log('PASS SA758: guarded semantic selector retry, low payout skip, strict foreground and M5 OCR isolation; BUY/SELL unchanged.');

const chip=rotation.slice(rotation.indexOf('if(verifiedLabelTap635)'),rotation.indexOf('val match=candidates757'));
for(const x of ['exactLabels759(labels,accounts).singleOrNull()','exactLabels759(fresh.third,freshAccounts).singleOrNull()','accountFreeTarget629(second.first)','isolated(bounds,freshAccounts)','active790!=fresh.second','!demoFxAccountInForeground()','realFxAccountVisible()','realOption748(active790)!=false','realLatch754','moveTo(bounds.exactCenterX(),bounds.exactCenterY())'])assert(chip.includes(x),x);
assert.equal((chip.match(/svc\.dispatchGesture\(/g)||[]).length,1);
assert(chip.indexOf('realOption748(active790)!=false')<chip.indexOf('svc.dispatchGesture('));
assert(s.includes('verifiedLabelTap635=true'));
assert(seek.includes('recordVisiblePair(pair,System.currentTimeMillis())'));
assert(seek.includes('age>=60_000L && !retryCooling759'));
assert(s.includes('SA791 • DEMO') && !s.includes('SA757 • DEMO'));
console.log('PASS SA759: exact fresh currency chip only, unchanged Real veto, separate 60s chart scan cooldown, no change to BUY/SELL.');

// SA760: list acknowledgement is not pair confirmation; bounded safe back,
// fresh semantic row proof and alternate target retry, no change to strategy/tap path.
const close=t.slice(t.indexOf('fun closeVisibleFxList506('),t.indexOf('fun navigateOpenFxList('));
for(const x of ['demoRotationNodes629()', 'fresh.second != root','realLatch754','realOption748(root) != false','svc.rootInActiveWindow != root','GLOBAL_ACTION_BACK'])assert(close.includes(x),x);
assert.equal((close.match(/performGlobalAction\(/g)||[]).length,1);
assert(!close.includes('dispatchGesture('));
const rows=t.slice(t.indexOf('fun navigateOpenFxList('),t.indexOf('private fun historyPageIdentity454('));
for(const x of ['alternateRow759','freshCandidates','freshTarget != target','accountFreeTarget629(node)','realOption748(svc.rootInActiveWindow) == false'])assert(rows.includes(x),x);
const confirm=s.slice(s.indexOf('fun confirmSelection('),s.indexOf('fun searchUnvisited506('));
for(const x of ['actual==optical.pair || actual==null','alternateRow759=true','rotationBlocked744()','selectorBackAt759<15_000L','realFxAccountVisible()'])assert(confirm.includes(x),x);
assert(s.includes('recordVisiblePair(pair,System.currentTimeMillis())'));
assert(seek.includes('retryCooling759'));
console.log('PASS SA760: bounded selector recovery, fresh Demo/Real checks, alternate semantic row, no blind coordinate actions');

// SA761: user video demonstrates semantic row clicks do not change charts.
// A real Android tap is restricted to the freshly re-verified pair label itself.
const rowTap=rows.slice(rows.indexOf('val account761='),rows.indexOf('val freshCandidates = rowTargets759'));
for(const x of ['fxPairLabel.matchEntire','normalized==next.quote.pair','accountRects.isEmpty()','headers.isEmpty()','row.bounds.contains(r.centerX(),r.centerY())','r.top>=h*.24f','r.bottom<=h*.70f','!Rect.intersects(r,overlayBounds)','physicalRow761(labels,next)','physicalRow761(beforeClick.third,freshRow)','first761.first==second761.first','first761.second==second761.second','first761.first.refresh()','hit==first761.second','next.quote.payout in 92..100','!realLatch754','!realFxAccountVisible()','demoFxAccountInForeground()','realOption748(svc.rootInActiveWindow)==false','svc.rootInActiveWindow==root','moveTo(hit.exactCenterX(),hit.exactCenterY())'])assert(rowTap.includes(x),x);
assert.equal((rowTap.match(/svc\.dispatchGesture\(/g)||[]).length,1);
assert(rowTap.indexOf('realOption748(svc.rootInActiveWindow)==false')<rowTap.indexOf('svc.dispatchGesture('));
assert(rowTap.includes('if(sent)return DemoFxNavigation(pair=next.quote.pair'));
assert(s.includes('LIVE_ROTATE_ROW_GESTURE761')&&s.includes('after(1_250L) { confirmSelection(pair, previous, true) }'));
console.log('PASS SA761: one freshly verified isolated Demo currency label tap, confirm actual chart before any orders; existing BUY/SELL path unchanged.');

// SA763: recognize the same exact pair when OTC is a separate on-chip token.
const match763=rotation.slice(rotation.indexOf('fun labelMatches757'),rotation.indexOf('fun clickable757'));
for(const x of ['pairText.matches(it)','baseText763.matches(it)','otcText763.matches(it)','isolated(tr,accountRects)','token.packageName==root.packageName','accountFreeTarget629(token)','tr.left<=r.right+(w*.075f).toInt()'])assert(match763.includes(x),x);
assert(chip.includes('labelMatches757(second.first,bounds,fresh.third,freshAccounts)'));
assert(s.includes('selectorRetryAt750=android.os.SystemClock.elapsedRealtime()+10_000L'));
assert(s.includes('LIVE_ROTATE_SELECTOR_REJECTED763_'));
console.log('PASS SA763: suffix proof on isolated fresh chip only; 10s retry after a failed 60s rotation; no change to Demo veto');

// SA764: independent optical chart-chip recovery can navigate only.
const visualTap764=t.slice(t.indexOf('fun openVisualFxList764('),t.indexOf('fun searchVisibleFxPair506('));
for(const x of ['lastTick-firstTick !in 500L..6500L','tick-lastTick !in 0L..2200L','scale764=minOf(frameW.toFloat()/w,frameH.toFloat()/h)','padX764>frameW*.09f||padY764>frameH*.09f','bounds.left<padX764','demoRotationNodes629()','realLatch754','realFxAccountVisible()','!demoFxAccountInForeground()','realOption748(root)!=false','svc.rootInActiveWindow!=root','!Rect.intersects(mapped764,overlayBounds)','accounts.all','actual!=null && actual!=pair','moveTo(mapped764.exactCenterX(),mapped764.exactCenterY())'])assert(visualTap764.includes(x),x);
assert.equal((visualTap764.match(/svc\.dispatchGesture\(/g)||[]).length,1);
assert(!visualTap764.includes('pressVerifiedDemo'));
for(const x of ['freshVisualFx764()','tick-visualScanStarted764>=60_000L','pauseForTrade516()','!rotationBlocked744()','TouchTestService.openVisualFxList764','awaitVisualList764(proof.pair,7)'])assert(seek.includes(x),x);
const visualProof764=s.slice(s.indexOf('private fun rememberVisualFx764('),s.indexOf('private fun schedulePairHeaderOcr('));
for(const x of ['actual!=null&&actual!=pair','captureTick<=previous.lastTick','captureTick-previous.lastTick in 500L..6500L','it.reads==2','it.generation==chartIdentityGeneration560','it.lastTick in 0L..2200L'])assert(visualProof764.includes(x),x);
assert(order.includes('cfIdentity713(System.currentTimeMillis(),pair)'));
console.log('PASS SA764: two fresh isolated visual chip proofs, one-minute scan-only recovery, strict independent order/Real gates');

const retry766=seek.slice(seek.indexOf('if(manualSelectorWait754==pair && !retryCooling759)'),seek.indexOf('// During backoff'));
for(const x of ['freshVisualFx764()','proof766.pair==pair','!rotationBlocked744()','TouchTestService.demoFxAccountInForeground()','!TouchTestService.realFxAccountVisible()','TouchTestService.readVisibleDemoPair()==pair','TouchTestService.openVisualFxList764','awaitVisualList764(pair,7)'])assert(retry766.includes(x),x);
assert(retry766.indexOf('TouchTestService.openVisualFxList764')<retry766.indexOf('beginNavigation()'));
assert(s.includes('LIVE_ROTATE_VISUAL_NO_LIST766'));
assert(s.includes('rotationPayout766(pair,TouchTestService.readFxChartPayout(pair,false))'));
assert(s.includes('if(liveDemoEnabled724 && snapshotPayout in 92..100 && !visualPayoutVeto766(pair))body else null'));
assert(order.includes('if(visualPayoutVeto766(pair))'));
assert(s.includes('if(a==null || a!=b)'));
assert(s.includes('it.reads>=2'));
console.log('PASS SA766: guarded visual retry after selector failure and two-sided optical low payout veto, no visual order authorization.');


// SA768: accepted selector is the only point that retires the current identity.
const leave768=s.slice(s.indexOf('fun leavePair744('),s.indexOf('// One explicitly bounded CF sample'));
assert(!leave768.includes('beginNavigation()'));
const open768=s.slice(s.indexOf('fun openList('),s.indexOf('fun awaitVisualList764('));
assert(open768.includes('if(accepted759) {\n          if(!fxRotationNavigating)beginNavigation()'));
assert(dispatch.includes('!currentTarget737.node.refresh()'));
assert(dispatch.includes('freshRect768!=rect'));
assert(dispatch.indexOf('!currentTarget737.node.refresh()')<dispatch.indexOf('svc.dispatchGesture('));
assert(order.includes('verifyNewVisualDemoBadge512(pair,attemptedWall,badge728)'));
console.log('PASS SA768: rejected selector preserves identity; refreshed exact Demo order target and actual baseline.');

// SA769: bounded unknown-pair recovery, fresh M5 proof, actual wick diagnostics.
assert(seek.includes('LIVE_ROTATE_WAIT_PAIR769'));
assert(seek.includes('android.os.SystemClock.elapsedRealtime()-selectorStarted707>=3_000L'));
assert(confirm.includes('android.os.SystemClock.elapsedRealtime()-selectorStarted707>=20_000L'));
assert(s.includes('found=="M5" && cfM5At713>0L'));
assert(s.includes('pendingTf=null;pendingTfCount=0;pendingTfAt=0L'));
for(const marker of ['WICK769_BODY_UNREADABLE','WICK769_BODY_OK_NO_SETUP','WICK769_PAYOUT_BLOCKED','WICK769_SETUP_OBSERVED'])assert(s.includes(marker));
console.log('PASS SA769: bounded selector recovery and explicit M5 conflict recovery; wick diagnostics separate from quote OCR.');

// SA770: unique semantic CLICK OR original physical dispatch; no fallback after false/exception.
const semantic770=dispatch.slice(dispatch.indexOf('if(liveDemo724 && !manualTest778 && currentTarget737!=null'),dispatch.indexOf('val path = Path()',dispatch.indexOf('if(liveDemo724 && !manualTest778 && currentTarget737!=null')));
assert.equal((semantic770.match(/\.performAction\(/g)||[]).length,1);
assert(semantic770.includes('AccessibilityNodeInfo.ACTION_CLICK') && semantic770.includes('ACCESSIBILITY_CLICK_ACCEPTED'));
assert(semantic770.includes('FĂRĂ REPETARE') && !semantic770.includes('dispatchGesture('));
assert(order.includes('feedback=="ACCESSIBILITY_CLICK_ACCEPTED"'));
assert(s.includes('masked770.intersect(currentOverlayBounds488())'));
assert(s.includes('DEMO REVERIFICAT • CADRE NOI'));
assert(t.includes('tabCounts770') && t.includes('svc.rootInActiveWindow!=root'));
console.log('PASS SA770: one-shot semantic or physical transport, no automatic retry, footer count and masked timeframe crop, explicit Demo restart');

