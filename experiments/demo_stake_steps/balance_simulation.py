"""Offline balance-only experiment; does not operate a broker."""
from simulate import next_step, amount_text

def classify(before, after, stake, elapsed_seconds, *, demo, single_position, settled):
    # Settlement must be established separately: a debit while still open
    # has the same balance as a completed loss. A timer alone is not proof.
    if not (demo and single_position and settled) or elapsed_seconds < 300:
        return "UNKNOWN"
    if any(type(x) is not int or x < 0 for x in (before, after, stake)):
        return "UNKNOWN"
    if stake == 0 or before < stake:
        return "UNKNOWN"
    delta = after - before
    if delta == -stake:
        return "LOSS"
    if delta == 0:
        return "DRAW"
    if (stake * 92) // 100 <= delta <= (stake * 92 + 99) // 100:
        return "WIN"
    return "UNKNOWN"

def self_test():
    for step in range(1, 11):
        stake = int(amount_text(step).replace(".", ""))
        before = 200000
        common = dict(demo=True, single_position=True, settled=True)
        assert classify(before, before-stake, stake, 300, **common) == "LOSS"
        assert classify(before, before+(stake*92)//100, stake, 300, **common) == "WIN"
        assert classify(before, before, stake, 300, **common) == "DRAW"
        assert classify(before, before-stake, stake, 299, **common) == "UNKNOWN"
        assert classify(before, before-stake, stake, 300, **{**common,"settled":False}) == "UNKNOWN"
        assert classify(before, before-stake, stake, 300, **{**common,"demo":False}) == "UNKNOWN"
        assert classify(before, before-stake, stake, 300, **{**common,"single_position":False}) == "UNKNOWN"
        assert classify(before, before+stake*2, stake, 300, **common) == "UNKNOWN"
        assert next_step(step, "WIN") == 1
        assert next_step(step, "LOSS") == step+1
    print("PASS: 100 synthetic balance and transition checks")

if __name__ == "__main__":
    self_test()
