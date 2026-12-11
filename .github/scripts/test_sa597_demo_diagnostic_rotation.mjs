// Static source regression checks; no broker interaction, no orders.
import { readFileSync } from 'node:fs';
import { strict as assert } from 'node:assert';
const overlay = readFileSync(new URL('../native-overlay/ScalpOverlayService.kt', import.meta.url), 'utf8');
const touch = readFileSync(new URL('../native-overlay/TouchTestService.kt', import.meta.url), 'utf8');
const checks = [
  [
    "Manual diagnostic checks OCR before pausing rotation",
    "overlay",
    "if (!pairReady(now552)",
    "fxRotation.stop(\"ROTAȚIE PAUZĂ • TEST DEMO\")"
  ],
  [
    "Manual diagnostic checks quote before pausing rotation",
    "overlay",
    "val quote552 = try",
    "fxRotation.stop(\"ROTAȚIE PAUZĂ • TEST DEMO\")"
  ],
  [
    "Manual diagnostic checks account before pausing rotation",
    "overlay",
    "!TouchTestService.demoFxAccountInForeground() ->",
    "fxRotation.stop(\"ROTAȚIE PAUZĂ • TEST DEMO\")"
  ],
  [
    "10 second scan retained",
    "overlay",
    "channelScanDeadline558 = android.os.SystemClock.elapsedRealtime()+10_000L",
    null
  ],
  [
    "5 minute observation retained",
    "overlay",
    "channelWatchUntil558 = elapsed+300_000L",
    null
  ],
  [
    "Exact 92% payout retained",
    "overlay",
    "(payout != null && payout != 92)",
    null
  ],
  [
    "Expiry must be five minutes",
    "touch",
    "return values.size == 1 && values.single() == \"00:05:00\"",
    null
  ],
  [
    "Expiry rejected before order target checks",
    "touch",
    "if (!confirmedFiveMinuteDemoExpiry465())",
    "val buy = checkOneDollarDemoTarget(\"BUY\", true, null)"
  ],
  [
    "Manual diagnostic still requires deliberate confirmation",
    "overlay",
    "tick552 - demoTapArmedAt552 in 0L..8_000L",
    null
  ]
];
for (const [name, which, a, b] of checks) {
  const s = which === 'overlay' ? overlay : touch;
  const i = s.indexOf(a);
  assert.ok(i >= 0 && (!b || s.indexOf(b, i + 1) > i), name);
  console.log('PASS: ' + name);
}
console.log('Static checks only; Android runtime and APK not validated.');
