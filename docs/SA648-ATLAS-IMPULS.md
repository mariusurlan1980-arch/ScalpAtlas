# SA649 – ATLAS IMPULS: forming-body entry, 60-second QT Demo expiry

Based on the compiled SA648 revision 6fb9712c0d210fe67dd96c648c26e3355ddbb5c8.

## Behavior

The user clarified with marked screenshots that “middle of the candle” refers to
price movement during formation, not elapsed M5 time. The previous 02:30 countdown
requirement was a mistaken interpretation and is removed entirely. This is a body
size proxy, NOT the unknowable midpoint of a candle's future final body.

The initial detector stays the same: six completed bars establish direction
(at least four matching bodies and net movement of at least one median body).
The forming body must agree with that direction, reach at least 1.5 times the
median body of those six bars, and occupy at least 70% of its current high-low
range. Two distinct fresh frames must show further movement in that direction
by more than half a source-chart pixel; a frozen or retreating body restarts the
confirmation. No final candle size or future price is used.

Actual broker order duration must still display exactly 00:01:00 and is checked
again before an automated gesture. The clock of the M5 candle is irrelevant to
entry. Existing rotation, QT Demo-only account checks, payout 92%, single-position
protection, explicit manual test button and five-minute safety locks are retained.
Internal BREAKOUT transport keys remain solely for compatibility; the sole entry
detector is ATLAS IMPULS. User-facing waiting text identifies the impulse.

## Validation and limits

`node .github/scripts/test_atlas_impuls648.mjs` exercises the detector, symmetric
BUY/SELL motion, frozen/retreating frame evidence, absence of the old clock gate,
expiry enforcement, manual path and unchanged rotation/position safeguards.
The workflow assembles the actual optical HTML and compiles Android versionCode
649 / versionName 3.3.59 with the existing package and certificate.

The available 90-second video and marked stills do not validate historical signal
accuracy or 60-second outcomes for the marked forming impulses. These thresholds
remain experimental. No device-confirmed order or profitability is claimed.
