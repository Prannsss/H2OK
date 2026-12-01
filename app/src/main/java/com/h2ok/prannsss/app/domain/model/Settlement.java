package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/**
 * How the owner settles the payment when completing an app order. Immutable.
 *
 * <ul>
 *   <li>{@link #cash(Long)}: the owner collected the total in cash; the cash handed over is optional
 *       (when given it must cover the total and the change is worked out).</li>
 *   <li>{@link #utang()}: the total is charged to the customer's balance (needs credit on and room
 *       under the limit).</li>
 *   <li>{@link #alreadyPaid()}: a demo e-wallet order that was paid when it was placed.</li>
 * </ul>
 *
 * <p>Cash and utang may settle any UNPAID order (the owner can collect cash for an order the buyer
 * wanted on utang); a demo e-wallet order can only be settled with {@link #alreadyPaid()}.
 */
public final class Settlement {

    /** What kind of settlement it is. */
    public enum Kind {
        /** Cash collected at handover. */
        CASH,
        /** Charged to the customer's balance. */
        UTANG,
        /** Paid earlier with a demo e-wallet. */
        ALREADY_PAID
    }

    private final Kind kind;
    private final Long cashReceivedCentavos;

    private Settlement(Kind kind, Long cashReceivedCentavos) {
        this.kind = kind;
        this.cashReceivedCentavos = cashReceivedCentavos;
    }

    /**
     * Settles in cash.
     *
     * @param cashReceivedCentavos the cash handed over, or null when the owner just confirms
     *        "Collected" without the change helper
     * @return the settlement
     * @throws IllegalArgumentException if the cash is negative
     */
    @NonNull
    public static Settlement cash(@Nullable Long cashReceivedCentavos) {
        if (cashReceivedCentavos != null && cashReceivedCentavos < 0) {
            throw new IllegalArgumentException("cash must be >= 0: " + cashReceivedCentavos);
        }
        return new Settlement(Kind.CASH, cashReceivedCentavos);
    }

    /**
     * Settles on utang (charged to the customer's balance).
     *
     * @return the settlement
     */
    @NonNull
    public static Settlement utang() {
        return new Settlement(Kind.UTANG, null);
    }

    /**
     * Settles an order that a demo e-wallet already paid.
     *
     * @return the settlement
     */
    @NonNull
    public static Settlement alreadyPaid() {
        return new Settlement(Kind.ALREADY_PAID, null);
    }

    /**
     * Returns the kind.
     *
     * @return cash, utang or already paid
     */
    @NonNull
    public Kind getKind() {
        return kind;
    }

    /**
     * Returns the cash handed over.
     *
     * @return centavos, or null when not given or not a cash settlement
     */
    @Nullable
    public Long getCashReceivedCentavos() {
        return cashReceivedCentavos;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Settlement)) {
            return false;
        }
        Settlement other = (Settlement) o;
        return kind == other.kind && Objects.equals(cashReceivedCentavos, other.cashReceivedCentavos);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, cashReceivedCentavos);
    }

    @Override
    public String toString() {
        return "Settlement{" + kind + ", cash=" + cashReceivedCentavos + '}';
    }
}
