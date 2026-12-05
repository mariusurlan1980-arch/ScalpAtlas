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

## V3: passive optical capture integration
`optical.mjs` reads a contiguous sequence of at least 16 historical candle bodies plus the currently visible candle from a cropped chart image. It rejects ambiguous live anchors, insufficient candles and spacing gaps. The price-axis coordinate is a pixel proxy, not a financial quote. The result is a candidate observation containing A/B, BUY/SELL orientation, two normalized channel boundary lines, and the current candle marker position. It does not determine the true price, expiry P/L, or broker time from pixels. No trade permission or settlement is derived from these fields.

The experimental branch's existing `scalp-atlas-new/shockNativeEngine.ts` now attaches a separate `channelObservation` field to successful analyzer results on M5. Existing strategy, signal and other motor fields are unchanged in four deterministic synthetic capture comparisons against the pinned 554 base. M10 returns M5_REQUIRED. Exceptions in the added observer are caught separately. This does not yet draw onto the live Android display or authenticate the account/payout; the Android consumer and DEMO-only display gating remain unimplemented. At this stage observations must not be used for automatic execution. No new APK has been generated.

Tests: `node experiments/scalp-channel/optical.test.mjs` (12 synthetic raster checks); `node experiments/scalp-channel/capture.test.mjs` (5 synthetic integration checks; requires base git object). Together with V1/V2: 66 deterministic synthetic checks. These are mechanics and regression checks, not 66 market trades. Real screenshots, diverse chart layouts, JPEG artifacts and actual timing/profitability remain unvalidated. Keep the stable 554 branch and APK unchanged.

## V4 / build 556: pair watch and 5-minute rotation
Five-minute dwell starts on each verified 92% pair, retaining existing account/trade guards and visited-pair selection. WATCH flags a geometrically valid unbroken trend channel without requiring an A/B entry impulse; it draws neutral dashed boundaries, with no circle until an entry candidate passes the existing two-frame confirmation. This is an experimental geometric filter, not an expected-return ranking. Every eligible pair is observed for five minutes; no early skip or watch extension is introduced. Existing motor order policy is unchanged. No CHANNEL auto-orders added. 7 new deterministic structure checks. Actual display and timer require device validation.

## 558 smart scan
Ten-second screening after pair/payout verification; two fresh structure observations separated by 1500ms, same verified pair/epoch/direction. If confirmed, start five-minute watch; otherwise move on, including unreadable frames. No automatic entry during scan. A/B entry and all prior DEMO guards still apply during watch. Structure filter requires two countertrend swings of at least 30% of channel width and limits per-bar slope to 30% of width; experimental heuristics, not win probability. No device or market validation yet.

## 568 — chart detail and conservative narrow-history recovery
The G24 chart capture is capped at 720px rather than 520px and JPEG quality is 88 rather than 52. This preserves more detail but may increase WebView decoding cost; device performance remains unverified. If the strict optical channel pass cannot read enough contiguous bars or find a channel, a second pass accepts narrow historical bodies with at least two adjacent columns and three filled rows. It may return WATCH only, never OBSERVED; the existing live-anchor, 13 contiguous bars, and five-minute watch/entry/DEMO guards are preserved. No strategy threshold, accessibility service identity, payout gate, OCR deadline, Martingale, position gate or WIN renderer changes. The 10-second scan begins after verified identity, as in 560. Synthetic raster checks cover both directions, missing history and stale anchors. Actual phone results and APK build are not yet verified.
