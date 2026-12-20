# SA650 — early blue-line entry, 120-second QT Demo expiry

Replaces the SA649 long-body condition with the departure behavior approved in the
interactive simulation. Based on commit 0eab6f155cb752d5cc28022b27e674746b988337.

The automatic blue line is the highest wick of the last three completed candles
for BUY and the lowest wick for SELL. Six completed candles provide the median
body size used to normalize the near-line band. The live candle never changes
that reference until a new candle starts. This is a local reference calculation,
not image recognition of arbitrary lines drawn by another application.

A forming body may qualify before becoming long. It must start on or just before
the reference, within max(3 source pixels, one median body), and move beyond it by
at least max(0.5 source pixels, 0.1 median body). It must remain within
max(2 source pixels, 0.5 median body) beyond the line. Body fraction must be at
least 55%. These are experimental engineering thresholds, not fitted predictions.
Late movement, unconfirmed geometry, long opposing wicks and gaps are rejected.
There is no four-of-six color gate or 1.5-median long-body requirement.

Native confirmation still requires two distinct spaced fresh frames showing
forward motion of more than half a source-chart pixel, the same pair/epoch and
reference line. The final dispatch uses the existing fresh-frame and locked-line
checks. The broker duration must explicitly read 00:02:00, including the final
pre-gesture recheck; setting this in the broker remains the user's action.

The existing QT Demo-only account validation, exact 92% payout, no martingale,
position gates, original rotation, manual test and five-minute anti-repeat locks
remain. The five-minute direction/cooldown lock is separate from the 120-second
broker order. An Android gesture is not proof of broker order acceptance, and an
elapsed countdown is not proof of settlement.

Validation: detector BUY/SELL symmetry; early bodies accepted; no crossing,
insufficient departure, gap, distant start, doji, bad geometry and late entries
rejected; line stable across growing frames; forward/frozen/retreating evidence;
expiry and native dispatch wiring; unchanged rotation and position/account files.
The full optical HTML integration chain is assembled and syntax checked. CI builds
the standalone arm64 release, verifies package/version/certificate and the actual
bundled detector. No phone-confirmed trade or profitable performance is claimed.
