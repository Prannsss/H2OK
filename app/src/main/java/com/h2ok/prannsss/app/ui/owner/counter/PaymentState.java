package com.h2ok.prannsss.app.ui.owner.counter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.CreditCheck;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.util.List;
import java.util.Objects;

/** Immutable snapshot of the payment sheet: the method, the cash typed, the customer and what may be charged. */
public final class PaymentState {

    private final PaymentMethod method;
    private final long totalCentavos;
    private final String cashText;
    private final Long cashCentavos;
    private final List<Long> quickAmounts;
    private final long changeCentavos;
    private final long shortfallCentavos;
    private final Customer customer;
    private final CreditCheck creditCheck;
    private final boolean canCharge;
    private final int borrowedGallons;
    private final int maxBorrowedGallons;
    private final long depositPerGallonCentavos;

    PaymentState(@NonNull PaymentMethod method, long totalCentavos, @NonNull String cashText,
            @Nullable Long cashCentavos, @NonNull List<Long> quickAmounts, long changeCentavos,
            long shortfallCentavos, @Nullable Customer customer, @Nullable CreditCheck creditCheck,
            boolean canCharge, int borrowedGallons, int maxBorrowedGallons,
            long depositPerGallonCentavos) {
        this.method = Objects.requireNonNull(method, "method");
        this.totalCentavos = totalCentavos;
        this.cashText = Objects.requireNonNull(cashText, "cashText");
        this.cashCentavos = cashCentavos;
        this.quickAmounts = List.copyOf(quickAmounts);
        this.changeCentavos = changeCentavos;
        this.shortfallCentavos = shortfallCentavos;
        this.customer = customer;
        this.creditCheck = creditCheck;
        this.canCharge = canCharge;
        this.borrowedGallons = borrowedGallons;
        this.maxBorrowedGallons = maxBorrowedGallons;
        this.depositPerGallonCentavos = depositPerGallonCentavos;
    }

    /** Returns the chosen payment method. */
    @NonNull
    public PaymentMethod getMethod() {
        return method;
    }

    /** Returns the amount due in centavos, including the deposit of any borrowed gallons. */
    public long getTotalCentavos() {
        return totalCentavos;
    }

    /** Returns the station gallons being borrowed with this sale, zero for none. */
    public int getBorrowedGallons() {
        return borrowedGallons;
    }

    /** Returns the most gallons that can be borrowed: one per refilled container. */
    public int getMaxBorrowedGallons() {
        return maxBorrowedGallons;
    }

    /** Returns the deposit charged for each borrowed gallon. */
    public long getDepositPerGallonCentavos() {
        return depositPerGallonCentavos;
    }

    /** Returns the deposit added to the total for the borrowed gallons. */
    public long getDepositCentavos() {
        return depositPerGallonCentavos * borrowedGallons;
    }

    /** Returns the amount due without the deposit. */
    public long getSaleTotalCentavos() {
        return totalCentavos - getDepositCentavos();
    }

    /** Returns the cash text as typed. */
    @NonNull
    public String getCashText() {
        return cashText;
    }

    /** Returns the cash typed in centavos, or null when the text is empty or not an amount. */
    @Nullable
    public Long getCashCentavos() {
        return cashCentavos;
    }

    /** Returns the quick cash amounts, Exact first. */
    @NonNull
    public List<Long> getQuickAmounts() {
        return quickAmounts;
    }

    /** Returns the change owed; meaningful when the cash is enough. */
    public long getChangeCentavos() {
        return changeCentavos;
    }

    /** Returns how much more cash is needed; 0 when enough or nothing valid was typed. */
    public long getShortfallCentavos() {
        return shortfallCentavos;
    }

    /** Returns true when the cash typed covers the total. */
    public boolean isCashEnough() {
        return cashCentavos != null && shortfallCentavos == 0L;
    }

    /** Returns the customer chosen for utang, or null. */
    @Nullable
    public Customer getCustomer() {
        return customer;
    }

    /** Returns the credit check for the chosen customer, or null when no customer is chosen. */
    @Nullable
    public CreditCheck getCreditCheck() {
        return creditCheck;
    }

    /** Returns true when the Charge button may be enabled. */
    public boolean canCharge() {
        return canCharge;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PaymentState)) {
            return false;
        }
        PaymentState other = (PaymentState) o;
        return method == other.method && totalCentavos == other.totalCentavos
                && cashText.equals(other.cashText) && Objects.equals(cashCentavos, other.cashCentavos)
                && changeCentavos == other.changeCentavos && shortfallCentavos == other.shortfallCentavos
                && Objects.equals(customer, other.customer)
                && Objects.equals(creditCheck, other.creditCheck) && canCharge == other.canCharge
                && borrowedGallons == other.borrowedGallons
                && maxBorrowedGallons == other.maxBorrowedGallons
                && depositPerGallonCentavos == other.depositPerGallonCentavos;
    }

    @Override
    public int hashCode() {
        return Objects.hash(method, totalCentavos, cashText, cashCentavos, changeCentavos,
                shortfallCentavos, customer, creditCheck, canCharge, borrowedGallons, maxBorrowedGallons,
                depositPerGallonCentavos);
    }

    @NonNull
    @Override
    public String toString() {
        return "PaymentState{" + method + ", total=" + totalCentavos + ", cash=" + cashCentavos
                + ", customer=" + customer + ", borrow=" + borrowedGallons + ", canCharge=" + canCharge + '}';
    }
}
