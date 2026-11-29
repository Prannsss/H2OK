package com.h2ok.prannsss.app.domain;

/**
 * Cash-payment helpers. Amounts are {@code long} centavos. No Android dependencies.
 */
public final class ChangeCalculator {

    private ChangeCalculator() {
    }

    /**
     * Returns the change owed for a cash payment.
     *
     * @param totalCentavos amount due, zero or more
     * @param cashReceivedCentavos cash handed over, zero or more
     * @return {@code cashReceivedCentavos - totalCentavos}
     * @throws IllegalArgumentException if either amount is negative
     * @throws InsufficientCashException if the cash is less than the total
     */
    public static long change(long totalCentavos, long cashReceivedCentavos) {
        requireNonNegative(totalCentavos, "total");
        requireNonNegative(cashReceivedCentavos, "cash");
        if (cashReceivedCentavos < totalCentavos) {
            throw new InsufficientCashException(totalCentavos - cashReceivedCentavos);
        }
        return cashReceivedCentavos - totalCentavos;
    }

    /**
     * Tells whether the cash covers the total.
     *
     * @param totalCentavos amount due, zero or more
     * @param cashCentavos cash handed over, zero or more
     * @return true when {@code cashCentavos >= totalCentavos}
     * @throws IllegalArgumentException if either amount is negative
     */
    public static boolean isEnough(long totalCentavos, long cashCentavos) {
        requireNonNegative(totalCentavos, "total");
        requireNonNegative(cashCentavos, "cash");
        return cashCentavos >= totalCentavos;
    }

    private static void requireNonNegative(long amount, String name) {
        if (amount < 0) {
            throw new IllegalArgumentException(name + " must be >= 0: " + amount);
        }
    }

    /** Thrown when the cash received does not cover the total. */
    public static final class InsufficientCashException extends IllegalArgumentException {

        private static final long serialVersionUID = 1L;

        private final long shortfallCentavos;

        /**
         * Creates the exception.
         *
         * @param shortfallCentavos how much is still missing, in centavos
         */
        public InsufficientCashException(long shortfallCentavos) {
            super("cash is short by " + shortfallCentavos + " centavos");
            this.shortfallCentavos = shortfallCentavos;
        }

        /**
         * Returns the missing amount.
         *
         * @return how much is still missing, in centavos
         */
        public long getShortfall() {
            return shortfallCentavos;
        }
    }
}
