package com.h2ok.prannsss.app.domain.customer;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Customer;

import java.util.Objects;

/**
 * How close a customer is to their utang limit, shown as a chip: nothing for OK, "Near" from 80 %
 * of the limit and "Limit" from 100 %.
 */
public enum CreditStatus {
    /** Utang is turned off for this customer. */
    OFF,
    /** Below 80 % of the limit. */
    OK,
    /** From 80 % up to (not including) 100 % of the limit. */
    NEAR,
    /** At or above the limit. */
    LIMIT,
    /** The utang was closed (it was paid in full and closed by the owner). */
    CLOSED;

    /** The percentage where the "Near" chip starts. */
    public static final int NEAR_PERCENT = 80;
    /** The percentage where the "Limit" chip starts. */
    public static final int LIMIT_PERCENT = 100;

    private static final long PERCENT = 100L;

    /**
     * Works out the status. CLOSED wins when the utang was closed and the balance is 0; then OFF
     * when credit is off (a customer who still owes with credit off shows OFF, and the screen shows
     * the balance on its own); then the limit steps. A balance above a limit of 0 is LIMIT.
     *
     * @param customer the customer, required
     * @return the status
     */
    @NonNull
    public static CreditStatus of(@NonNull Customer customer) {
        Objects.requireNonNull(customer, "customer");
        long balance = customer.getBalanceCentavos();
        if (customer.getUtangClosedAt() != null && balance == 0L) {
            return CLOSED;
        }
        if (!customer.isCreditEnabled()) {
            return OFF;
        }
        long limit = customer.getCreditLimitCentavos();
        if (balance <= 0L) {
            return OK;
        }
        long scaled = Math.multiplyExact(balance, PERCENT);
        if (scaled >= Math.multiplyExact(limit, (long) LIMIT_PERCENT)) {
            return LIMIT;
        }
        if (scaled >= Math.multiplyExact(limit, (long) NEAR_PERCENT)) {
            return NEAR;
        }
        return OK;
    }

    /**
     * Returns how much of the limit is used, for the progress bar.
     *
     * @param customer the customer, required
     * @return the percentage rounded down, 0 when nothing is owed, 100 when something is owed on a
     *         limit of 0; it can exceed 100 when the limit was lowered
     */
    public static int percentUsed(@NonNull Customer customer) {
        Objects.requireNonNull(customer, "customer");
        long balance = customer.getBalanceCentavos();
        if (balance <= 0L) {
            return 0;
        }
        long limit = customer.getCreditLimitCentavos();
        if (limit <= 0L) {
            return LIMIT_PERCENT;
        }
        return (int) Math.min(Integer.MAX_VALUE, Math.multiplyExact(balance, PERCENT) / limit);
    }
}
