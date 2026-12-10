"""Offline QT Demo simulation. No broker, network, or order execution."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent

def next_step(step, result):
    if not isinstance(step, int) or isinstance(step, bool) or not 1 <= step <= 11:
        raise ValueError("Invalid step")
    if step == 11:
        return 11  # stopped after ten losses; no automatic restart
    if result == "WIN":
        return 1
    if result == "LOSS":
        return step + 1
    if result in ("UNKNOWN", "PENDING", "DRAW"):
        return step
    raise ValueError("Unrecognized result")

def amount_text(step):
    if step == 11:
        return None
    if not isinstance(step, int) or isinstance(step, bool) or not 1 <= step <= 10:
        raise ValueError("Invalid step")
    item = json.loads((ROOT / f"step_{step:02d}.json").read_text(encoding="utf-8"))
    if item["mode"] != "QT_DEMO_SIMULATION_ONLY" or item["step"] != step or item["consecutive_confirmed_losses"] != step - 1:
        raise ValueError("Invalid simulation configuration")
    cents = item["amount_usd_cents"]
    if type(cents) is not int or cents <= 0:
        raise ValueError("Invalid amount")
    return f"{cents // 100}.{cents % 100:02d}"

def self_test():
    expected = ["1.09", "2.28", "4.75", "9.92", "20.70", "43.20", "90.16", "188.16", "392.68", "819.50"]
    assert [amount_text(s) for s in range(1, 11)] == expected
    step = 1
    for _ in range(4):
        step = next_step(step, "LOSS")
    assert step == 5 and amount_text(step) == "20.70"
    assert next_step(step, "WIN") == 1
    assert next_step(step, "PENDING") == step
    assert next_step(step, "UNKNOWN") == step
    assert next_step(step, "DRAW") == step
    for _ in range(6):
        step = next_step(step, "LOSS")
    assert step == 11 and amount_text(step) is None
    assert next_step(step, "WIN") == 11
    print("Offline simulation tests passed")

if __name__ == "__main__":
    self_test()
