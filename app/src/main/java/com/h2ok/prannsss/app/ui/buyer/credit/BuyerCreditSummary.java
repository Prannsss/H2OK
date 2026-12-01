package com.h2ok.prannsss.app.ui.buyer.credit;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.customer.CreditStatus;
import com.h2ok.prannsss.app.domain.model.Customer;

import java.util.Objects;

/**
 * What the buyer sees of their own utang and borrowed gallons: immutable, made from the station's
 * {@link Customer} record of the buyer. Read-only.
 */
public final class BuyerCreditSummary {

    private final long owedCentavos;
    private final long limitCentavos;
    private final int percentUsed;
    private final CreditStatus status;
    private final boolean creditEnabled;
    private final int gallonsHeld;
    private final long depositHeldCentavos;

    private BuyerCreditSummary(Customer customer) {
        this.owedCentavos = Math.max(0L, customer.getBalanceCentavos());
        this.limitCentavos = customer.getCreditLimitCentavos();
        this.percentUsed = CreditStatus.percentUsed(customer);
        this.status = CreditStatus.of(customer);
        this.creditEnabled = customer.isCreditEnabled();
        this.gallonsHeld = customer.getGallonsHeld();
        this.depositHeldCentavos = customer.getDepositHeldCentavos();
    }

    /**
     * Makes the summary of a customer record.
     *
     * @param customer the buyer's customer record
     * @return the summary
     */
    @NonNull
    public static BuyerCreditSummary from(@NonNull Customer customer) {
        return new BuyerCreditSummary(Objects.requireNonNull(customer, "customer"));
    }

    /** Returns how much is owed, zero when nothing. */
    public long getOwedCentavos() {
        return owedCentavos;
    }

    /** Returns the credit limit. */
    public long getLimitCentavos() {
        return limitCentavos;
    }

    /** Returns how much of the limit is used, in percent, for the progress bar. */
    public int getPercentUsed() {
        return percentUsed;
    }

    /** Returns the credit status, for the chip. */
    @NonNull
    public CreditStatus getStatus() {
        return status;
    }

    /** Returns true when the owner allows this buyer utang. */
    public boolean isCreditEnabled() {
        return creditEnabled;
    }

    /** Returns true when the Utang card is shown: credit is on or something is still owed. */
    public boolean isUtangVisible() {
        return creditEnabled || owedCentavos > 0L;
    }

    /** Returns the station gallons the buyer holds. */
    public int getGallonsHeld() {
        return gallonsHeld;
    }

    /** Returns the deposit held for those gallons. */
    public long getDepositHeldCentavos() {
        return depositHeldCentavos;
    }

    /** Returns true when the gallons card is shown: gallons or a deposit are held. */
    public boolean isGallonsVisible() {
        return gallonsHeld > 0 || depositHeldCentavos > 0L;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof BuyerCreditSummary)) {
            return false;
        }
        BuyerCreditSummary other = (BuyerCreditSummary) o;
        return owedCentavos == other.owedCentavos && limitCentavos == other.limitCentavos
                && percentUsed == other.percentUsed && status == other.status
                && creditEnabled == other.creditEnabled && gallonsHeld == other.gallonsHeld
                && depositHeldCentavos == other.depositHeldCentavos;
    }

    @Override
    public int hashCode() {
        return Objects.hash(owedCentavos, limitCentavos, percentUsed, status, creditEnabled,
                gallonsHeld, depositHeldCentavos);
    }

    @NonNull
    @Override
    public String toString() {
        return "BuyerCreditSummary{owed=" + owedCentavos + ", limit=" + limitCentavos + ", "
                + status + ", gallons=" + gallonsHeld + ", deposit=" + depositHeldCentavos + '}';
    }
}
