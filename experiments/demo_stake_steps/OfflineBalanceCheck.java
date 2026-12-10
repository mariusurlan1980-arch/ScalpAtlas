/**
 * Offline synthetic balance classification only.
 * No broker access, Android permissions, stake selection, or order dispatch.
 * Settlement must be supplied by an independent verified source.
 */
public final class OfflineBalanceCheck {
    public enum Result { WIN, LOSS, DRAW, UNKNOWN }
    private OfflineBalanceCheck() {}

    public static Result classify(long before, long after, long simulatedStake,
                                  long elapsedSeconds, boolean demo,
                                  boolean singlePosition, boolean settled) {
        if (!demo || !singlePosition || !settled || elapsedSeconds < 300
                || before < 0 || after < 0 || simulatedStake <= 0
                || before < simulatedStake) {
            return Result.UNKNOWN;
        }
        // Avoid overflow and reject balances outside the synthetic test range.
        if (simulatedStake > Long.MAX_VALUE / 100) return Result.UNKNOWN;
        long delta = after - before;
        if (delta == -simulatedStake) return Result.LOSS;
        if (delta == 0) return Result.DRAW;
        long profitTimes100 = simulatedStake * 92;
        long low = profitTimes100 / 100;
        long high = (profitTimes100 + 99) / 100;
        if (delta > 0 && delta >= low && delta <= high) return Result.WIN;
        return Result.UNKNOWN;
    }

    private static void expect(Result actual, Result expected) {
        if (actual != expected) throw new AssertionError(actual + " != " + expected);
    }

    public static void main(String[] args) {
        // Fixed fictional amounts: never select or alter an order amount.
        long before = 100000L, stake = 109L;
        expect(classify(before, before - stake, stake, 300, true, true, true), Result.LOSS);
        expect(classify(before, before + 100, stake, 300, true, true, true), Result.WIN);
        expect(classify(before, before + 101, stake, 300, true, true, true), Result.WIN);
        expect(classify(before, before, stake, 300, true, true, true), Result.DRAW);
        expect(classify(before, before - stake, stake, 299, true, true, true), Result.UNKNOWN);
        expect(classify(before, before - stake, stake, 300, true, true, false), Result.UNKNOWN);
        expect(classify(before, before - stake, stake, 300, false, true, true), Result.UNKNOWN);
        expect(classify(before, before - stake, stake, 300, true, false, true), Result.UNKNOWN);
        expect(classify(before, before + 99, stake, 300, true, true, true), Result.UNKNOWN);
        expect(classify(before, before + 200, stake, 300, true, true, true), Result.UNKNOWN);
        expect(classify(before, -1, stake, 300, true, true, true), Result.UNKNOWN);
        expect(classify(before, before, 0, 300, true, true, true), Result.UNKNOWN);
        expect(classify(1, 0, stake, 300, true, true, true), Result.UNKNOWN);
        System.out.println("PASS: 13 offline Java balance classification cases");
    }
}
