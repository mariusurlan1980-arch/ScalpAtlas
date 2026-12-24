"""Broker-independent, offline CANDLE FORCE research; never sends orders.

Input CSV: time_s,price[,payout] (strictly increasing seconds, positive prices).
One instrument per file; timestamps may be Unix seconds or elapsed video time.
Run: python candle_force.py quotes.csv --window 60 --step 60 --horizon 180
For streaming-like 1 Hz input, --metrics outputs causal 5/15/30 s metrics.
The baseline is direction over the selected lookback, NOT a validated strategy.
Exact timestamps required for signal and settlement; gaps are not interpolated.
"""
from __future__ import annotations

import argparse
import csv
import json
from bisect import bisect_left
from dataclasses import dataclass
from decimal import Decimal


@dataclass(frozen=True)
class Quote:
    time_s: int
    price: Decimal
    payout: Decimal | None = None  # optional percentage, e.g. 92


class CandleForce:
    def __init__(self, quotes: list[Quote]):
        if not quotes:
            raise ValueError("No quotes")
        if any(not q.price.is_finite() or q.price <= 0 for q in quotes):
            raise ValueError("Prices must be finite and positive")
        if any(b.time_s <= a.time_s for a, b in zip(quotes, quotes[1:])):
            raise ValueError("Timestamps must be strictly increasing")
        self.quotes = quotes
        self.times = [q.time_s for q in quotes]
        self.by_time = {q.time_s: q for q in quotes}

    def metrics(self, t: int, window: int, max_gap: int = 2):
        """Return causal metrics or None if observations are missing.
        Velocity: signed basis points per second, not currency units.
        Persistence: net movement / observed total movement, not probability.
        Pullbacks: distance from the observed high or low, in basis points.
        """
        if window <= 0 or max_gap <= 0:
            raise ValueError("window and max_gap must be positive")
        start = t - window
        if start not in self.by_time or t not in self.by_time:
            return None
        a = bisect_left(self.times, start)
        b = bisect_left(self.times, t)
        qs = self.quotes[a:b+1]
        if any(y.time_s - x.time_s > max_gap for x, y in zip(qs, qs[1:])):
            return None
        prices = [q.price for q in qs]
        initial, last = prices[0], prices[-1]
        net = last - initial
        path = sum((abs(y-x) for x, y in zip(prices, prices[1:])), Decimal(0))
        scale = Decimal(10000) / initial
        return {
            "velocity_bps_per_s": float(net * scale / window),
            "signed_persistence": float(net/path) if path else 0.0,
            "pullback_from_high_bps": float((max(prices)-last)*scale),
            "rebound_from_low_bps": float((last-min(prices))*scale),
            "range_bps": float((max(prices)-min(prices))*scale),
            "observations": len(qs),
        }

    def candle_state(self, t: int, candle_start: int, max_gap=2):
        """Actual sampled body and observed range from a known candle open.
        No inference when open or intra-candle samples are missing."""
        if t < candle_start or t not in self.by_time or candle_start not in self.by_time:
            return None
        a, b = bisect_left(self.times, candle_start), bisect_left(self.times, t)
        qs = self.quotes[a:b+1]
        if any(y.time_s-x.time_s > max_gap for x,y in zip(qs, qs[1:])):
            return None
        prices = [q.price for q in qs]
        start, end = prices[0], prices[-1]
        scale = Decimal(10000)/start
        return {"age_s": t-candle_start, "signed_body_bps": float((end-start)*scale),
                "observed_range_bps": float((max(prices)-min(prices))*scale),
                "observed_upper_wick_bps": float((max(prices)-max(start,end))*scale),
                "observed_lower_wick_bps": float((min(start,end)-min(prices))*scale)}

    def features(self, t: int):
        """Metrics only, no trading decision. Acceleration compares
        successive non-overlapping 5-second velocities."""
        result = {str(w): self.metrics(t, w) for w in (5, 15, 30)}
        current, previous = result["5"], self.metrics(t-5, 5)
        acceleration = None
        if current is not None and previous is not None:
            acceleration = (current["velocity_bps_per_s"] -
                            previous["velocity_bps_per_s"]) / 5
        return {"t": t, "windows": result, "accel_bps_per_s2": acceleration}

    def baseline(self, window=60, step=60, horizon=180, min_payout=None):
        """Directional comparison at fixed intervals, including losses.
        Independent counterfactual positions may overlap; not executable P&L.
        Missing quotes are counted as unavailable rather than guessed."""
        if min(window, step, horizon) <= 0:
            raise ValueError("window, step and horizon must be positive")
        results = []
        unavailable = excluded = flat = 0
        for t in range(self.times[0] + window, self.times[-1] - horizon + 1, step):
            prev, entry, end = (self.by_time.get(x) for x in (t-window, t, t+horizon))
            if prev is None or entry is None or end is None:
                unavailable += 1
                continue
            if min_payout is not None and (entry.payout is None or entry.payout < min_payout):
                excluded += 1
                continue
            if entry.price == prev.price:
                flat += 1
                continue
            side = 1 if entry.price > prev.price else -1
            delta = side * (end.price-entry.price)
            results.append({
                "time_s": t, "side": "BUY" if side == 1 else "SELL",
                "entry": str(entry.price), "exit": str(end.price),
                "outcome": "WIN" if delta > 0 else "LOSS" if delta < 0 else "TIE"
            })
        counts = {k: sum(r["outcome"] == k for r in results) for k in ("WIN","LOSS","TIE")}
        return {"results": results, "counts": counts, "missing": unavailable,
                "excluded": excluded, "flat": flat, "overlap_possible": step < horizon}

def read_csv(path):
    with open(path, newline="", encoding="utf-8-sig") as f:
        return [Quote(int(r["time_s"]), Decimal(r["price"]),
                      Decimal(r["payout"]) if r.get("payout") else None)
                for r in csv.DictReader(f)]

def selftest():
    D = Decimal
    rising = CandleForce([Quote(t, D(100) + D(t)/10, D(92)) for t in range(361)])
    assert rising.features(40)["windows"]["30"]["signed_persistence"] == 1
    assert rising.features(4)["windows"]["5"] is None
    assert all(r["outcome"] == "WIN" for r in rising.baseline()["results"])
    descending = CandleForce([Quote(t, D(200) - D(t)/10) for t in range(361)])
    assert descending.features(40)["windows"]["30"]["signed_persistence"] == -1
    assert all(r["side"] == "SELL" for r in descending.baseline()["results"])
    gapped = CandleForce([Quote(0,D(1)), Quote(5,D(2))])
    assert gapped.metrics(5,5) is None
    flat = CandleForce([Quote(t,D(1)) for t in range(241)])
    assert flat.baseline()["flat"] == 1
    reversal = CandleForce([Quote(t,D(100+t if t<=60 else 190-t//2)) for t in range(241)])
    assert reversal.baseline()["counts"]["LOSS"] == 1
    assert rising.baseline(min_payout=D(93))["excluded"] > 0
    assert rising.features(35) == CandleForce(rising.quotes[:36]).features(35)
    assert rising.candle_state(35,0)["signed_body_bps"] == 350.0
    assert gapped.candle_state(5,0) is None
    print("11 checks passed (no order submission).")

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("csv", nargs="?")
    parser.add_argument("--window", type=int, default=60)
    parser.add_argument("--step", type=int, default=60)
    parser.add_argument("--horizon", type=int, default=180)
    parser.add_argument("--min-payout", type=Decimal)
    parser.add_argument("--metrics", action="store_true")
    parser.add_argument("--candle-origin", type=int, help="known M5 boundary in input timestamp coordinates")
    parser.add_argument("--selftest", action="store_true")
    args = parser.parse_args()
    if args.selftest:
        selftest()
        return
    if not args.csv:
        parser.error("Provide a CSV file or --selftest")
    engine = CandleForce(read_csv(args.csv))
    result = engine.baseline(args.window, args.step, args.horizon, args.min_payout)
    if args.metrics:
        result["features"] = [engine.features(t) for t in engine.times]
        if args.candle_origin is not None:
            for f in result["features"]:
                t = f["t"]
                start = args.candle_origin + ((t-args.candle_origin)//300)*300
                f["candle"] = engine.candle_state(t,start)
    print(json.dumps(result, indent=2))

if __name__ == "__main__":
    main()
