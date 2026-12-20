import {readFileSync} from 'node:fs';
import {runInNewContext} from 'node:vm';
import assert from 'node:assert/strict';
const detector=readFileSync('.github/scripts/integrate_scarita_observer600.mjs','utf8');
runInNewContext(detector.slice(detector.indexOf('// SA648:'),detector.indexOf('function observeOnly600(')),{console});
const touch=readFileSync('.github/native-overlay/TouchTestService.kt','utf8');
const overlay=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
assert(touch.includes('durations.single() == "00:01:00"'));
assert(!touch.includes('confirmedTwentySecondDemoExpiry647'));
assert(overlay.includes('val expiry = 60 // SA648 broker expiry'));
assert(overlay.includes('midpoint648 && breakout601?.optBoolean("impuls648", false) == true'));
const guard=touch.split('fun confirmedM5Midpoint648(): Boolean {')[1].split('fun confirmedOneMinuteDemoExpiry648')[0];
assert(!guard.includes('System.currentTimeMillis'));
assert(guard.includes('readVisibleDemoPair() == null || realFxAccountVisible()'));
assert(guard.includes('values.size == 1 && values.single() in 147..150'));
const executor=touch.split('fun pressVerifiedDemoStakeOnce429(')[1].split('fun ')[0];
assert.equal(executor.split('confirmedM5Midpoint648()').length-1,2);
assert(executor.includes('requireMidpoint648: Boolean = false'));
assert.equal(executor.split('requireMidpoint648 && (!confirmedM5Midpoint648() || !confirmedOneMinuteDemoExpiry648())').length-1,2);
assert.equal(overlay.split('requireMidpoint648 = true').length-1,2);
assert(executor.indexOf('FEREASTRA M5 EXPIRATĂ')<executor.indexOf('dispatchGesture'));
// Exercise the exact Kotlin label regular expression using equivalent JS flags.
const raw=guard.match(/Regex\("""\(\?i\)(.*?)"""\)/s)[1];
const label=new RegExp(raw,'i');
const remaining=text=>{
 const m=label.exec(text.trim());
 if(!m)return null;
 const minutes=Number(m[1]),seconds=Number(m[2]);
 return minutes<=4&&seconds<60?minutes*60+seconds:null;
};
for(const text of ['M5 02:30','M5 · 02:29','m5: 02:28','M5 | 02:27']){
 const value=remaining(text);assert(value>=147&&value<=150);
}
for(const text of ['02:30','Time 00:01:00','M1 02:30','M5 02:60','M5 05:00','QT Real M5 02:30'])assert.equal(remaining(text),null);
for(const text of ['M5 02:31','M5 02:26','M5 00:00'])assert(!(remaining(text)>=147&&remaining(text)<=150));
console.log('SA648 expiry, native wiring and countdown parser checks passed; Android/device validation still required.');
