# SA706 — visible local trend context / QT DEMO
Based on SA705 commit 075b266a57dfcd7a65a4e419d67a0e93fb40692d; versionCode 706, versionName 3.3.68.

## Device recording diagnosis
The user-provided 90-second SA705 screen recording contains repeated "LUMÂNĂRI 2/13", "FĂRĂ CADRU CHANNEL" states. Reconstructed the exact SA705 JS asset from the repo and processed sampled, chart-cropped recording frames locally: narrow/merged/unreadable bars break the contiguous suffix; many frames yield only 2–6 consecutive candles at recorded resolution, although more are visible. The 20 completed-bar entry criterion (21 including the live candle) stays unchanged. The displayed denominator is corrected to 21.

## Observation-only improvement
- On a verified M5/QT DEMO chart with exact 92% payout, preserve the original SA705 entry zone when valid. If there is no valid original zone, an independent local context rectangle may be rendered around 4 or 6 measured completed candles of a coherent directional movement. Never bridge unreadable candle gaps, infer missing prices, or use live color alone. Reject lateral, malformed or appreciably reversed context.
- Label explicitly BUY/SELL OBS. FĂRĂ INTRARE; no white entry line, order signal, entry history or watch extension. This rectangle describes observed movement, not an instruction or prediction of a future price. Clear on invalid/stale or different-pair data. Actual entry and 10s scan/20s near-zone watch, position safeguards, 180s expiration and exact 92% remain unchanged.
- Replay of the same captured frames through reconstructed JS (including 720px resampling approximating the device analyzer) produces local upward context on CHF/NOK OTC and downward context on EUR/JPY while the entry channel remains unconfirmed. This is offline video evidence only, not Android rendering or live trade validation. No video or account data committed to the repo.
