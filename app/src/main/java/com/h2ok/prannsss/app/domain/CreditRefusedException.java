package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

import java.util.Objects;

/** Thrown when a sale on utang is refused because credit is off or the limit would be exceeded. */
public final class CreditRefusedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient CreditCheck check;

    /**
     * Creates the exception.
     *
     * @param check the failed check, required (its outcome is not OK)
     */
    public CreditRefusedException(@NonNull CreditCheck check) {
        super(describe(Objects.requireNonNull(check, "check")));
        this.check = check;
    }

    private static String describe(CreditCheck check) {
        return check.getOutcome() == CreditCheck.Outcome.CREDIT_OFF
                ? "Credit is turned off for this customer"
                : "The sale would take the balance to " + check.getWouldBeBalanceCentavos()
                        + " centavos, above the limit of " + check.getLimitCentavos();
    }

    /**
     * Returns the failed check.
     *
     * @return the check, with outcome CREDIT_OFF or OVER_LIMIT
     */
    @NonNull
    public CreditCheck getCheck() {
        return check;
    }
}
