package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Customer;

import java.util.Objects;

/**
 * Whether a customer may take a sale on utang. Immutable; amounts are {@code long} centavos.
 * Credit off wins over over-limit when both apply.
 */
public final class CreditCheck {

    /** The result of the check. */
    public enum Outcome {
        /** The sale may go on credit. */
        OK,
        /** The customer's credit is turned off. */
        CREDIT_OFF,
        /** The sale would take the balance above the credit limit. */
        OVER_LIMIT
    }

    private final Outcome outcome;
    private final long saleTotalCentavos;
    private final long wouldBeBalanceCentavos;
    private final long limitCentavos;

    private CreditCheck(Outcome outcome, long saleTotalCentavos, long wouldBeBalanceCentavos, long limitCentavos) {
        this.outcome = outcome;
        this.saleTotalCentavos = saleTotalCentavos;
        this.wouldBeBalanceCentavos = wouldBeBalanceCentavos;
        this.limitCentavos = limitCentavos;
    }

    /**
     * Checks a sale against a customer's credit.
     *
     * @param customer the customer, required
     * @param saleTotalCentavos the sale total, zero or more
     * @return the check, always with the balance the sale would leave
     * @throws IllegalArgumentException if the total is negative
     */
    @NonNull
    public static CreditCheck evaluate(@NonNull Customer customer, long saleTotalCentavos) {
        Objects.requireNonNull(customer, "customer");
        if (saleTotalCentavos < 0) {
            throw new IllegalArgumentException("sale total must be >= 0: " + saleTotalCentavos);
        }
        long wouldBe = Math.addExact(customer.getBalanceCentavos(), saleTotalCentavos);
        Outcome outcome;
        if (!customer.isCreditEnabled()) {
            outcome = Outcome.CREDIT_OFF;
        } else if (wouldBe > customer.getCreditLimitCentavos()) {
            outcome = Outcome.OVER_LIMIT;
        } else {
            outcome = Outcome.OK;
        }
        return new CreditCheck(outcome, saleTotalCentavos, wouldBe, customer.getCreditLimitCentavos());
    }

    /**
     * Returns the result.
     *
     * @return OK, CREDIT_OFF or OVER_LIMIT
     */
    @NonNull
    public Outcome getOutcome() {
        return outcome;
    }

    /**
     * Tells whether the sale may go on credit.
     *
     * @return true for OK
     */
    public boolean isAllowed() {
        return outcome == Outcome.OK;
    }

    /**
     * Returns the balance the customer would owe after the sale.
     *
     * @return centavos (current balance plus the sale total)
     */
    public long getWouldBeBalanceCentavos() {
        return wouldBeBalanceCentavos;
    }

    /**
     * Returns the sale total that was checked.
     *
     * @return centavos
     */
    public long getSaleTotalCentavos() {
        return saleTotalCentavos;
    }

    /**
     * Returns the customer's credit limit.
     *
     * @return centavos
     */
    public long getLimitCentavos() {
        return limitCentavos;
    }

    /**
     * Returns how far over the limit the sale would go.
     *
     * @return centavos above the limit, 0 when within it
     */
    public long getOverLimitByCentavos() {
        return Math.max(0L, wouldBeBalanceCentavos - limitCentavos);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CreditCheck)) {
            return false;
        }
        CreditCheck other = (CreditCheck) o;
        return outcome == other.outcome && saleTotalCentavos == other.saleTotalCentavos
                && wouldBeBalanceCentavos == other.wouldBeBalanceCentavos && limitCentavos == other.limitCentavos;
    }

    @Override
    public int hashCode() {
        return Objects.hash(outcome, saleTotalCentavos, wouldBeBalanceCentavos, limitCentavos);
    }

    @Override
    public String toString() {
        return "CreditCheck{" + outcome + ", wouldBe=" + wouldBeBalanceCentavos + ", limit=" + limitCentavos + '}';
    }
}
