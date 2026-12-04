# SCALP CHANNEL V1 — experimental, offline only

Base restore point: stable/554-galactic-win-2026-12-04, commit 6aa68c5d16e537aac50adf2ce733f66e617ba31a. Do not merge this experiment into the stable branch.

## Test protocol
- M5, five-minute observation after the simulated entry, 92% payout assumption, fixed unit stake, no Martingale.
- Intended later environment: QT Demo only, rotation 60 seconds, white circle at the signal. No Android integration, chart overlay, automated taps, broker access or actual orders in V1.
- A: early trend resumption near the relevant channel edge. B: confirmation in the interior. Record 100 resolved observations in each variant before comparison. Count DRAW separately and retain missing/invalid observations rather than imputing results.
- Store entry timestamp, pair, direction, variant, entry quote, quote at expiry and outcome. Do not choose historical signals after seeing the outcome. Compare by date, instrument and time of day. Do not trigger actual orders on this detector.
- Inputs: 16–24 equally spaced completed OHLC M5 candles, plus a separately observed forming candle. Caller is responsible for ensuring timestamp alignment and real data provenance. The pure detector does not authenticate data or enforce account type.
- Initial heuristic defaults chosen for experimentation: fit parallel slopes to historical extrema, reject nearly flat/nonparallel channels, A uses edge pullback <=30% and entry <40% of directional width; B entry 40–65%; body >=25% of historical mean range. These are engineering hypotheses, not validated trading thresholds.
- Settlement uses an exact observation at entry+300000ms; missing or misaligned samples produce null. WIN +0.92 units, LOSS -1, DRAW 0.
- The 24 deterministic checks verify mechanics on synthetic fixtures, not predictive performance. No live sample, empirical win rate, or profitability result yet.
- Run locally: node experiments/scalp-channel/channel.test.mjs

The existing Android APK, detector WIN, Galactic renderer and trading motor are unchanged.