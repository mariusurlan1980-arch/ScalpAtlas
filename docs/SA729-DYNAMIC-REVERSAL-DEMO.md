# SA729 – ATLAS ÎNTOARCERE DINAMICĂ (QT Demo)

Based on SA728, isolated branch. The native same-frame chart crop reads completed visible candle peaks/troughs; two successively higher highs and lows or lower highs and lows establish a staircase. The last two appropriate pivots define the moving support/resistance. The current candle must touch the tolerance zone, not break it, and four compatible samples over at least two seconds must confirm early departure in the trend direction. The initial prototype uses a verified M5 countdown within the first 60 s, 35% of median historical candle range as a touch tolerance, and a minimum 0.4% chart-height growth (at least 2 pixels). These are experimental engineering thresholds, not validated profitability.

- QT Demo only; explicit M5 and Demo identity, exact 180 seconds, independently matching BUY/SELL payout 92–100%.
- 10 s scan, single extension to 60 s total at a candidate; auto-start after fresh verified Demo; existing position guard, persistent attempt lock, exact broker stake, no automatic stake changes, no Martingale.
- Existing menu ⋮, CSV, bell and Alina recordings retained, including silent mode.
- Claudia is enabled only when the four approved recordings are supplied. No recording named Claudia or confirmed voice identifier is available in this repository. Do not relabel Alina as Claudia.
  Place the four verified MP3s in `.github/native-overlay/claudia`:
  - claudia_buy.mp3: Marius, am confirmat întoarcerea ascendentă. Am executat intrarea BUY.
  - claudia_sell.mp3: Marius, am confirmat întoarcerea descendentă. Am executat intrarea SELL.
  - claudia_win.mp3: Felicitări, Marius! Tranzacție câștigată.
  - claudia_loss.mp3: Marius, tranzacția s-a încheiat cu pierdere.
- Audio only after existing independent broker confirmation; result never inferred from gesture.
- Local JVM synthetic tests and static regression checks are not a physical G24 test. The supplied APK is published by CI only after compilation, APK package/version, signature, embedded engine, checksum and legacy audio checks pass. No empirical win rate has been established.
