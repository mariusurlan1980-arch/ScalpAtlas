# Scalp Atlas Clean V1

Independent controller, no legacy source dependencies. The independent Android transport is now present under android/. It supports a diagnostic read-only mode and an explicitly enabled, guarded native currency-navigation path. No BUY/SELL dispatch, optical candle reading, or list scrolling is implemented yet. Explicit zero positions are required; missing badges alone are not proof. No APK is distributed until the actual Demo UI acceptance criteria are met.

The controller consumes fresh observations, uses monotonic time, and emits a single requested action. A successful Android dispatch is never proof of an open selector, a changed chart, or an active trade. Confirm each by observing broker state. A missing acknowledgment halts rather than repeating a click. Unknown account or position never permits action; Real latches stop. Android adapter must independently recheck Demo, action identity and position immediately before dispatch, persist uncertain order lock, and fail closed after restart. No raw header taps.

Acceptance: 10 distinct 92% pairs with real chart changes, visible 60-second countdown, one confirmed BUY and one confirmed SELL under the two-color strategy, 5-minute protection with no overlapping trade, no Real action. Device acceptance remains untested. Mock tests do not prove accessibility or image recognition.
