# SA703 — VISIBLE TREND SCALPING / QT DEMO
Based on SA702 (`7080d642de56133c25083d9f32174522f4c2a4cd`), app package unchanged, versionCode 703/versionName 3.3.65.

- Display: thick 3.5 dp dashed outline, mint BUY / pink-red SELL, transparent inside. Thin white centre is the actual analysed price reference. Minimum visual height is padding for legibility, not a second price trigger. Overlay alpha 0.65, under Android's single-window 0.8 obscured-touch threshold. Optical palette checks are synthetic; test visibility and candle reading on G24.
- Same 180-second historical marker on the same pair/epoch; if reprojection is uncertain hide the price geometry and retain the history label, never fabricate a level.
- Same M5, exact 92% payout, fresh first crossing with the trend, no Martingale, no changes to decision engine or position-gate/ledger code. No QT Real orders.
- New verified automatic 180-second orders persist their window; wait 185 s (including 5 s margin), require both clocks and fresh preflight plus two visible chart reads without a positive position hint before chart-only DEMO timed rearm. Known OPEN IDs and uncertain time remain blocked. Old/manual attempts retain 5 min. Absence of the chart badge is NOT authoritative closure proof; UNKNOWN results remain UNKNOWN, no P/L booking.
- Signal display/direction lock shortened from 5 to 3 min. Auto recording 185 s. Navigation pause uses the persisted order window; existing badge is still only a navigation hint. Watch direction now comes from actual detected trend so a sustained opposite structure can leave the watch early.
- Test on QT Demo only. No frequency, win-rate or profit promise. The on-device behavior, Android touch pass-through, overlay legibility, and actual trade outcomes require validation after build.
