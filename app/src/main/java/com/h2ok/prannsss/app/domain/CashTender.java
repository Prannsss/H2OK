package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

/**
 * The cash side of a counter sale for a given total: change, whether the cash is enough, and the
 * quick-amount chips. Immutable; amounts are {@code long} centavos.
 */
public final class CashTender {

    /** Bills offered as quick amounts, smallest first: 50, 100, 200, 500 and 1,000 pesos. */
    public static final List<Long> DENOMINATIONS_CENTAVOS = List.of(5_000L, 10_000L, 20_000L, 50_000L, 100_000L);

    private final long totalCentavos;

    /**
     * Creates the tender for a total.
     *
     * @param totalCentavos the amount due, zero or more
     * @throws IllegalArgumentException if the total is negative
     */
    public CashTender(long totalCentavos) {
        if (totalCentavos < 0) {
            throw new IllegalArgumentException("total must be >= 0: " + totalCentavos);
        }
        this.totalCentavos = totalCentavos;
    }

    /**
     * Returns the amount due.
     *
     * @return centavos
     */
    public long getTotalCentavos() {
        return totalCentavos;
    }

    /**
     * Tells whether the cash covers the total.
     *
     * @param cashCentavos the cash handed over, zero or more
     * @return true when cash is at least the total
     */
    public boolean isEnough(long cashCentavos) {
        return ChangeCalculator.isEnough(totalCentavos, cashCentavos);
    }

    /**
     * Returns the change owed.
     *
     * @param cashCentavos the cash handed over, zero or more
     * @return cash minus total
     * @throws ChangeCalculator.InsufficientCashException if the cash is short
     */
    public long change(long cashCentavos) {
        return ChangeCalculator.change(totalCentavos, cashCentavos);
    }

    /**
     * Returns how much more cash is needed.
     *
     * @param cashCentavos the cash handed over, zero or more
     * @return the missing amount, 0 when the cash is enough
     */
    public long shortfall(long cashCentavos) {
        return ChangeCalculator.isEnough(totalCentavos, cashCentavos) ? 0L : totalCentavos - cashCentavos;
    }

    /**
     * Returns the "Exact" amount: the cash that gives no change.
     *
     * @return the total
     */
    public long exactAmount() {
        return totalCentavos;
    }

    /**
     * Returns the quick-amount chips in ascending order. The first entry is always Exact (the
     * total); the rest are the bills of {@link #DENOMINATIONS_CENTAVOS} that are strictly above the
     * total (a bill equal to the total is not repeated).
     *
     * @return an unmodifiable list, at least one entry
     */
    @NonNull
    public List<Long> quickAmounts() {
        List<Long> amounts = new ArrayList<>();
        amounts.add(totalCentavos);
        for (long bill : DENOMINATIONS_CENTAVOS) {
            if (bill > totalCentavos) {
                amounts.add(bill);
            }
        }
        return List.copyOf(amounts);
    }
}
