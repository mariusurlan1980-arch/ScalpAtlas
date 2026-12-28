import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const s=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
const touch=readFileSync('.github/native-overlay/TouchTestService.kt','utf8');
const part=(a,b)=>{const i=s.indexOf(a), j=s.indexOf(b,i+1);assert(i>=0&&j>i,a);return s.slice(i,j)};
assert(s.includes('private val cfResearch713 = false'));
assert(s.includes('private val cfCollect720 = true'));
assert(s.includes('robotArmedContinuously513 = !cfResearch713'));
assert(s.includes('startBrokerAccountMonitor()'));
assert(s.includes('fxRotation.start()'));
assert(s.includes('tapTestButton552.setOnClickListener{saveCfCsv713()}'));
assert(s.includes('minimizeToggle.text="⋮"'));
const frame=part('private fun processLatestImage(', 'private fun ',);
assert(frame.includes('val trendDue720')&&frame.includes('val cfDue720'));
assert(frame.includes('if(!trendDue720 && !cfDue720 && !recDue740)return'));
assert(frame.includes('try{cfFrame713(fullFrame,now)}'));
assert(frame.includes('if(!trendDue720){'));
const cf=part('private fun cfFrame713(', 'private fun cfCsvDirectory716(');
assert(cf.includes('if(cfResearch713) { lastAnalysisResultAt=now;resultCount+=1 }'));
assert(cf.includes('if(cfResearch713) updateOverlay("AȘTEAPTĂ", "CF OBS", "FĂRĂ ORDINE")'));
for(const forbidden of ['pressVerified','pressAuto','tradePositionGate.','autoDemoArmed =','lockedAt =','frameCount+=']) assert(!cf.includes(forbidden),forbidden);
const identity=part('private fun cfIdentityReason725(', 'private fun cfPriceBadge713(');
assert(identity.includes('TouchTestService.demoFxAccountInForeground()')&&identity.includes('TouchTestService.realFxAccountVisible()')&&identity.includes('TouchTestService.readVisibleDemoPair()!=pair')&&identity.includes('else -> null'));
assert(s.includes('if (payout != 92) return'));
assert(s.includes('if (cfResearch713) { stop("CF OBS • ALEGE PERECHE MANUAL"); return }'));
assert(touch.includes('BLOCAT: QT DEMO NECONFIRMAT')&&touch.includes('BLOCAT: TIMP QT DEMO 00:03:00 NECONFIRMAT'));
console.log('PASS SA720: independent read-only CF, legacy verified-demo rotation/executor, CSV and menu retained.');

// SA721 diagnostics remain separate from the verified order eligibility.
assert(s.includes('CandleForceCore.SAMPLE_MS'));
assert(s.includes('CandleForceCore.SAMPLE_INTERVAL_MS'));
assert(s.includes('cfCore713.sampleReady(pair,marketEpoch,payoutClock559)'));
assert(s.includes('CandleForceCore.sentimentStripTop'));
assert(s.includes('exportCfOptical721(result,channel557,now)'));
const e=part('private fun exportCfOptical721(', 'private fun handleResult(');
assert(e.includes('cfIdentity713(now,frameMarket)')&&e.includes('!=92)return'));
for(const prohibited of ['pressVerified','pressAuto','autoDemoArmed =','lockedAt ='])assert(!e.includes(prohibited));
console.log('PASS SA721 diagnostic-only bounded sample and optical export wiring');

assert(s.includes('private val pressureVirtual722 = true'));
assert(s.includes('CandleForceCore(pressureVirtual722, true, true).apply { observeOnly756() }'));
assert(s.includes('autoDemoSessionRequested = !pressureVirtual722 && !cfResearch713'));
assert(s.includes('if(cfResearch713 || pressureVirtual722) return'));
assert(s.includes('if(!pressureVirtual722 && cfCollect720 && identityGeneration560'));
assert(s.includes('cfCore713.pressureUntil(pair,marketEpoch,payoutClock559)'));
assert(s.includes('if(pressureVirtual722 && !b.optBoolean("forming",false))continue'));
assert(s.includes('if(pressureVirtual722){\n      updateOverlay("AȘTEAPTĂ",cfStatus713,"PRESIUNE VIRTUALĂ")\n      return'));
assert(s.includes('if(cfResearch713 || pressureVirtual722){') && s.includes('compactStatusText?.text=if(!pressureVirtual722)'));
console.log('PASS SA722 virtual-only pressure, rotation hold, no sentiment input');

// SA723: direct, virtual-only forming body; no legacy analyzer in live mode.
assert(s.includes('val trendDue720 = !pressureVirtual722 && !cfResearch713'));
assert(cf.includes('CandleForceCore.findLiveBody(pixels,w,bottom-top'));
assert(cf.includes('cfCore713.ingestLive(pair,epoch,wall,tick,quote,'));
assert(cf.includes('if(ocrAge<=1200L)liveBody723 else null'));
for(const name of ['pressAnyPairDemoBuyOnce','pressAnyPairDemoSellOnce','pressVerifiedFollowupDemoSell','pressAutoOneDollarDemoOrderOnce','pressOneDollarDemoOrderOnce','setVerifiedDemoRecoveryStakeOnBroker']){
  const start=touch.indexOf('fun '+name+'(');
  assert(start>=0&&touch.slice(start,touch.indexOf('{',start)+120).includes('if (virtualOnly723) return'),name);
}
assert(touch.includes('private val virtualOnly723 = true'));
console.log('PASS SA723 native live-only source and hard legacy order guards');

// Adaptive watch is a single extension, not a new order signal.
assert(s.includes('val watchDeadline723=if(!watch723 && payoutMissingSince559==0L'));
assert(s.includes('cfCore713.liveWatchDeadline(pair,marketEpoch,payoutClock559,deadline)'));
assert(s.includes('dwell(pair,watchDeadline723,retries,true)'));
assert(s.includes('dwell(pair,deadline,retries,watch723)'));
assert(s.includes('channelScanDeadline558 = android.os.SystemClock.elapsedRealtime()+10_000L'));
console.log('PASS SA723 adaptive 10s/60s watch wiring, one bounded extension');

// SA724: exactly one isolated, explicitly armed, freshly verified QT Demo path.
// The old virtual-only strategy/executor guards still remain in place.
const live=part('private fun sendLiveDemo724(', '@Volatile private var cfM5At713');
const gesture=touch.slice(touch.indexOf('fun pressVerifiedDemoStakeOnce429('),touch.indexOf('fun previewOneDollarDemoOrder('));
assert(live.includes('if(!liveDemoEnabled724 || diagnosticDispatch775){reject("AUTO_OFF / TEST");return}'));
assert(live.includes('cfIdentity713(System.currentTimeMillis(),pair)'));
assert(live.includes('order.second !in 92..100'));
assert(live.includes('tradePositionGate.beginAttempt()'));
assert(live.indexOf('.putBoolean("attempted",true)')<live.indexOf('TouchTestService.pressVerifiedDemoStakeOnce429'));
assert(live.includes('requireExpiry649=true,liveDemo724=true,signalTick724=entry.tick'));
assert(live.includes('tradePositionGate.uncertainResult()'));
assert(live.includes('result.startsWith("PRECHECK_NO_GESTURE:")'));
assert(gesture.includes('if (virtualOnly723 && !liveDemo724)'));
for(const condition of ['brokerPayout !in 92..100','!requireExpiry649','!demoFxAccountInForeground()','realFxAccountVisible()','!confirmedThreeMinuteDemoExpiry651()','else age in 0L..1500L'])
  assert(gesture.includes(condition),condition);
assert(cf.includes('cfCore713.takeLiveEntry(pair,epoch,tick)?.let{sendLiveDemo724(it,generation)}'));
assert(s.includes('liveDemoEnabled724 = false // arm only after LIVE and verified QT Demo'));
assert(s.includes('if (pressureVirtual722 && prefs.getBoolean("attempted",false))'));
assert(s.includes('val trendDue720 = !pressureVirtual722 && !cfResearch713'));
console.log('PASS SA724 single fresh, explicit QT Demo 180s path; previous attempt blocks; no timer-only rearm or legacy order');

assert(s.includes('cfCore713.sampleReady(pair,marketEpoch,elapsed)'));
assert(s.includes('if(pressureVirtual722)15_000L else 9_000L'));
assert(s.includes('"LIVE_SCAN_10S"'));
assert(s.includes('"IDENTITY_"+identityReason725'));
assert(s.includes('reject("AUTO_OFF / TEST")'));
assert(s.includes('recordVisibleTimeframe(values[0], now, "ECRAN")'));
console.log('PASS SA725: 10s scan starts after confirmed M5 and fresh quote; explicit off and identity diagnostics.');

assert(s.includes('liveDemoAutoPending726 = (!manualOnly784 && pressureVirtual722)'));
assert(cf.includes('if(liveDemoAutoPending726 && pressureVirtual722 && !realAccountSafetyStop517'));
assert(cf.includes('cfCore713.sampleReady(pair,epoch,android.os.SystemClock.elapsedRealtime())'));
assert(cf.includes('cfDiagnostic717(pair,now,tick,"LIVE_AUTO_ARM_DEMO")'));
assert(s.includes('if(liveDemoEnabled724 || liveDemoAutoPending726 || resumeAfterChooser771)'));
assert(cf.includes('TouchTestService.realFxAccountVisible()'));
console.log('PASS SA726 auto arm only after fresh verified QT Demo, pause and Real cancel pending arm');

assert(cf.includes("tick-cfLastTimerAttempt727<1250L"));
assert(cf.includes("LIVE_PRICE_BODY_FRAME"));
assert(identity.includes('selectedTimeframe != "M5"'));
console.log("PASS SA727 periodic timer, independent M5/Demo verification and live body collection");

// SA728: only one 180 s candidate; rejected preflight cannot lock rotation.
// An unknown historical attempt is released only after new independent,
// explicit empty-Open readings; a known OPEN ID and legacy SELL stay locked.
assert(live.includes('cfCore713.rejectLiveEntry(entry)'));
assert(live.includes('reject("ORDIN ANTERIOR NECONFIRMAT")'));
assert(live.includes('reject("INDICATOR NECITIT")'));
assert(live.includes('reject("INDICATOR POZIȚII ACTIV")'));
const recover=part('private fun inspectPassiveDemoProof463(', 'private fun maybeRearmExpiredDemoPilot464(');
for(const expected of ['lastEmptyOpenOcrAt<=demoEmptyReviewFirstOcr728',
  'inspectExplicitEmptyOpenDemoTabReadOnly','demoRecoveryLedger.verifiedOpenPositionId429()!=null',
  'state==TradePositionGate.State.OPEN','state==TradePositionGate.State.SUBMITTING',
  'wallAge<minAge','elapsedAge<minAge','priorDemoGestureCooldownComplete()',
  'tradePositionGate.brokerVerifiedEmptyDemoReview(true)',
  'getSharedPreferences(sell404TestPrefs, Context.MODE_PRIVATE)'])
  assert(recover.includes(expected),expected);
const unknown=recover.slice(recover.indexOf('if(closed==null && pressureVirtual722)'),recover.indexOf('if(closed==null)return'));
assert(!unknown.includes('onVerifiedDemoClosed('));
assert(!unknown.includes('playResult'));
assert(unknown.indexOf('brokerVerifiedEmptyDemoReview(true)')<unknown.indexOf('putBoolean("attempted",false)'));
assert(gesture.split('inspectVisibleDemoOpenBadgeReadOnly()!="QT DEMO • NR. TRANZACȚII NEVERIFICAT • NU DUBLEZ"').length===3);
console.log('PASS SA728 no-gesture release, explicit empty proof, legacy locks and final Demo guards');

assert(s.includes('private val manualPairRapid731 = false'));
assert(s.includes('if (manualPairRapid731) { fxButton.text="PERECHE MANUALĂ • FĂRĂ ROTAȚIE"; return }'));
assert(s.includes('if(manualPairRapid731 || cfResearch713)return@setOnClickListener'));
assert(s.includes('if (!manualPairRapid731 && overlayView === root'));
console.log('PASS SA738 payout-driven rotation, existing Demo safeguards');

// SA740: recorder never authorizes or retries an order; it observes submitted gestures.
assert(live.includes('if(result.contains("TRANSMIS • AȘTEPT ID OPEN")){'));
assert(live.indexOf('startTradeDiagnosticRec618(pair,entry.side,diagnostic732)')>live.indexOf('if(result.contains("TRANSMIS • AȘTEPT ID OPEN")){'));
assert(live.split('startTradeDiagnosticRec618(').length===2);
assert(frame.includes('val recDue740=diagnosticRec566?.sampleDue740()==true'));
assert(frame.includes('if(!trendDue720 && !cfDue720) { fullFrame.recycle(); return }'));
assert(frame.includes('TouchTestService.demoFxAccountInForeground() && !TouchTestService.realFxAccountVisible()'));
assert(s.includes('Environment.DIRECTORY_MOVIES+"/ScalpAtlas"'));
assert(s.includes('Deschide ultima filmare Demo'));
console.log('PASS SA740 automatic recording and independent frame sampling');

