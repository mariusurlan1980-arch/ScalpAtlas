# ScalpAtlas SA717 – CANDLE FORCE 180 (research)

This branch is based on the SA711 Alina build. The SA717 Android build is deliberately **observation only**: it does not arm orders, rotate broker pairs, run the legacy gesture test or update the order ledger. The original source and Alina audio assets remain in the repository; the old release is not modified. The new core is independent of brokers; this first quote adapter is for the verified QT Demo mobile chart and its blue live quote label.

## SA715 OCR revision
Recording 25356 shows SA714 with no recognized badge. SA715 relaxes the fixed screen-edge assumption, scans the full right chart region for a uniquely shaped filled blue badge, and OCRs the original and contrast-normalized label in separate image bands. Conflicting decimal OCR results are rejected, and the optional candle timer is separately read. Only the complete price line is accepted; unreadable glyphs are rejected, with a short crop-specific status for diagnosis. Recordings 25387 and 25396 confirmed that SA715 accepts quotes on the Motorola G24; the timing and accuracy of all accepted readings still require CSV analysis. No order path changes.

## Phone test (Android 10+)

1. Start LIVE / screen capture, with Accessibility enabled and QT Demo open.
2. Select one pair and M5; keep the quote label and candle timer visible, and optionally the BUY/SELL sentiment bar. Keep the same pair for at least 10 minutes.
3. In the compact dock observe CF price and quote count. A missing, ambiguous or stale read is not filled with a synthetic price. If there are no quotes, capture a screen recording showing the status and chart.
4. Tap **CF CSV** before stopping LIVE. SA716 also offers **Trimite CSV** from the LIVE notification. An explicit tap saves a verified public CSV (Downloads/ScalpAtlas, or Downloads root if vendor rejects the folder), provides visible status, and attempts the Android share chooser. If the chooser is blocked, the public file or private checkpoint remains available.
5. The first five accepted quotes and each following 30-second interval trigger a private atomic checkpoint; public snapshots are attempted at the first checkpoint and every five minutes thereafter. Later public files are distinct, not overwrites. An export after a new service start with zero current quotes can recover the latest SA716 checkpoint. SA715's prior in-memory data cannot be recovered by this revision if the old process has stopped.
6. The CSV contains no balance, account ID, screenshots or keys. Send the CSV for review. No capture is sent automatically to any online service. This export change is not yet validated on the physical phone.

## What is measured

5/15/30-second causal velocities in basis points/s, signed displacement efficiency, sampled retracements, acceleration, and an approximate body only after an observed M5 boundary. The optional sentiment percentage is retained with its age, not used as an entry filter. Cut off data on identity changes or gaps over 2.5 seconds; pending hypothetical results then become UNKNOWN. Quote cadence is best effort around 1 second, not exchange tick data. Candle open, sentiment and payout may be blank if not verifiable.

The fixed reference program compares the past 60 seconds each minute, logs hypothetical entries only at 92% payout and evaluates their outcomes at 180s (first available sample within 2.5 seconds; otherwise UNKNOWN). Results overlap and do not represent actual order execution, a one-position policy or validated profitability. Future research must compare pre-registered candidate rules on separate data, include costs where appropriate and retain out-of-sample testing. No actual trading API or order path is connected to this analysis engine.

## SA717 diagnostic revision

The SA716 CSV (40 quotes, 67 seconds) replayed exactly in the original Java core. Three gaps above 2500 ms prevented a continuous 60-second baseline; all timer/body fields were missing. SA717 scans a slightly wider timer ROI with raw and contrast representations, accepting only one distinct parsed countdown, and schedules quote OCR at the next available frame (650 ms minimum between attempts, frame capture unchanged). This is a candidate OCR improvement, not a physical-phone validation; no missing timer, price or open is fabricated. The body remains unavailable until an observed M5 boundary. The 2500 ms gap guard, 60s baseline, exact payout 92%, 180s hypothetical horizon and observation-only account guards remain unchanged.

The 26-column schema is retained. QUOTE note now reports baseline wait/eligibility/rejection and timer/body state; gaps annotate the next accepted quote. DIAGNOSTIC rows record throttled OCR errors without a price and are not quotes or signals. For a live Demo test keep the same asset and timer visible through an M5 boundary, then export CSV after at least 6 minutes. Do not use the build to place orders.


## SA719 – quote-gap recovery (Demo observation only)

Based on SA718 and the 25 December 01:28 export: 394 accepted quotes, 74 quote OCR rejections, 16 unreadable badges, 13 identity diagnostics and 12 quote gaps of 2550–5658 ms. All quotes met payout 92%; only nine had an observed M5 body. This build retains the 2500 ms strict quote-window and hypothetical settlement guard. A gap clears strict price history and invalidates pending hypothetical results, but does not keep postponing the periodic 60s reference check; insufficient coverage is explicitly reported as NO_CONTINUOUS_60S. An already observed open may survive a gap up to 6000 ms only after a fresh, plausible same-candle timer confirms it. A missed rollover or an identity/format change still invalidates it. Unreadable countdowns and prices remain blank; no synthetic quote or open.

Price OCR rejection triggers one price-only retry on the next fresh capture, alternating with full timer reads. Identity OCR is less frequent only while verified identity is fresh; strict per-frame QT Demo and pair checks remain in place. The visible three-dot menu gives access to existing audio settings and CSV export. No new order or navigation paths are enabled; the same-pair research collection still needs at least six minutes. Legacy strategy sources, 92% payout and 180s hypothetical horizon are unchanged. Physical G24 validation is necessary before calling the issue resolved.
