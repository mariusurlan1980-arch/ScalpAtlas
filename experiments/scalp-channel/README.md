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
## V2: offline replay journal
Run `node experiments/scalp-channel/replay.test.mjs` (25 additional deterministic checks), or `node experiments/scalp-channel/run.mjs input.json report.json`.

Input is a chronological JSON array. For entry observations provide account="QT Demo", timeframe="M5", pair (exact instrument including OTC if applicable), payout=92, time (Unix milliseconds), price (equal to live.close), candles (16–24 fully closed OHLC bars with start timestamps at 300000ms intervals), live (forming OHLC bar with start timestamp). A quote-only expiry observation needs account, timeframe, pair, time and price. All timestamps must be chronological; the forming candle must contain the observation time. No broker connection or account authentication is implemented; the metadata is supplied by the recording source.

V2 requires two consistent signal observations at least 1500 ms apart within 10 seconds, as an experimental confirmation rule. One virtual position at a time; no repeated entries on the same pair/candle. The expiry quote must be exactly 300000 ms after the confirmation; missing, interrupted or pending observations are excluded from resolved statistics and reported separately. The replay runner records each simulated signal and computes A/B statistics with a target of 100 resolved outcomes per variant. Draws are reported separately and excluded from WIN rate denominator; assumed unit stake and 92% payout. No fabricated market quotes, real trade activity, Android screen integration, rotation control or broker button presses. The 60-second rotation and visual marker are intended Android features, not yet implemented.

Both test suites exercise synthetic data only. The new confirmation interval is a design choice and not empirically optimized. Real QT Demo observations are required to evaluate the strategy.
