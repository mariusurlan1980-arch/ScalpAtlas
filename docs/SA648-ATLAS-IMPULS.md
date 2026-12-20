# SA648 – ATLAS IMPULS (experimental QT Demo)

Based on SA647 commit 88e76e157b8a202c8b933e6f2534a94c7bf9c333.

The user's selected midpoint is temporal: 150 seconds into M5. Candidate confirmation
is allowed only at a broker candle countdown of 02:30 through 02:27, to accommodate
two independent fresh frames. Broker order expiry must read exactly 00:01:00.
No device-clock approximation is used. Neither the old five-minute signal lock nor
the position lock is shortened. Rotation, payout 92%, account restrictions, single
active-position protection and no-martingale behavior are retained.

Initial experimental impulse definition: six completed bars establish direction
(at least four matching bodies and net movement of at least one median body).
The forming body must agree with that direction, be at least 1.5 times the median
of those six bodies, and occupy at least 70% of its current high-low range.
These are implementation thresholds, not empirically validated trading parameters.
The old breakout condition is replaced; its internal evidence transport is reused
for frame and level coherence. A stable open-anchored threshold line is diagnostic.

## Important validation gap

The passive midpoint reader currently requires an accessibility label such as
`M5 02:30` within the chart region (25–63% of screen height), in the broker's own
window. Isolated times, order expiry values, ambiguous labels, real accounts and
unreadable layouts fail closed. There is NO evidence yet that the user's broker
exposes this combined label. Until verified on a real device this candidate may
correctly produce no entries. A successful CI build does not close this gap.

## Validation

Run `node .github/scripts/test_atlas_impuls648.mjs` for symmetric detector checks,
expiry/native wiring checks and clock parser cases. Assemble the HTML through the
existing optical integration chain to verify all injection anchors and JS syntax.
The SA648 branch workflow additionally compiles Android, verifies package identity,
versionCode 648 and the pre-existing signing certificate, then uploads a candidate
artifact. It does not publish a release or claim successful broker orders/profit.
