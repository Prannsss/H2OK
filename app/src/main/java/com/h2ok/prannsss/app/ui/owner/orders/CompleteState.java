package com.h2ok.prannsss.app.ui.owner.orders;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.CreditCheck;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.util.List;
import java.util.Objects;

/** What the Complete sheet shows: how the order is settled, the cash helper and the utang check. Immutable. */
public final class CompleteState {

    /** How the payment is settled. */
    public enum Mode {
        /** The owner collects cash. */
        CASH,
        /** The total is charged to the customer's utang. */
        UTANG,
        /** A demo e-wallet already paid. */
        ALREADY_PAID
    }

    private final Order order;
    private final Customer customer;
    private final Mode mode;
    private final String cashText;
    private final Long cashCentavos;
    private final List<Long> quickAmounts;
    private final long changeCentavos;
    private final long shortfallCentavos;
    private final CreditCheck creditCheck;
    private final boolean switchedToCash;
    private final boolean canComplete;

    /**
     * Creates the state; {@link CompleteViewModel} builds it.
     *
     * @param order the order, required
     * @param customer the order's customer, required
     * @param mode how the order is settled, required
     * @param cashText the cash typed, required, may be blank
     * @param cashCentavos the cash typed as centavos, or null when blank or invalid
     * @param quickAmounts the cash chips, the exact amount first, required
     * @param changeCentavos the change for the typed cash, 0 when none or short
     * @param shortfallCentavos how much the typed cash is short, 0 when enough or none
     * @param creditCheck the utang check for utang orders, null for other orders
     * @param switchedToCash true when an utang order is being collected in cash
     * @param canComplete true when the Complete button may be used
     */
    public CompleteState(@NonNull Order order, @NonNull Customer customer, @NonNull Mode mode,
            @NonNull String cashText, @Nullable Long cashCentavos, @NonNull List<Long> quickAmounts,
            long changeCentavos, long shortfallCentavos, @Nullable CreditCheck creditCheck,
            boolean switchedToCash, boolean canComplete) {
        this.order = Objects.requireNonNull(order, "order");
        this.customer = Objects.requireNonNull(customer, "customer");
        this.mode = Objects.requireNonNull(mode, "mode");
        this.cashText = Objects.requireNonNull(cashText, "cashText");
        this.cashCentavos = cashCentavos;
        this.quickAmounts = List.copyOf(Objects.requireNonNull(quickAmounts, "quickAmounts"));
        this.changeCentavos = changeCentavos;
        this.shortfallCentavos = shortfallCentavos;
        this.creditCheck = creditCheck;
        this.switchedToCash = switchedToCash;
        this.canComplete = canComplete;
    }

    /**
     * Returns the order.
     *
     * @return the order
     */
    @NonNull
    public Order getOrder() {
        return order;
    }

    /**
     * Returns the order's customer.
     *
     * @return the customer
     */
    @NonNull
    public Customer getCustomer() {
        return customer;
    }

    /**
     * Returns how the order is settled now.
     *
     * @return cash, utang or already paid
     */
    @NonNull
    public Mode getMode() {
        return mode;
    }

    /**
     * Returns the cash text typed.
     *
     * @return the text, blank when nothing was typed
     */
    @NonNull
    public String getCashText() {
        return cashText;
    }

    /**
     * Returns the cash typed.
     *
     * @return centavos, or null when blank or not a valid amount
     */
    @Nullable
    public Long getCashCentavos() {
        return cashCentavos;
    }

    /**
     * Returns the cash chips.
     *
     * @return amounts in centavos, the exact amount first
     */
    @NonNull
    public List<Long> getQuickAmounts() {
        return quickAmounts;
    }

    /**
     * Returns the change to give back.
     *
     * @return centavos, 0 when no cash was typed or it is short
     */
    public long getChangeCentavos() {
        return changeCentavos;
    }

    /**
     * Returns how much the typed cash is short.
     *
     * @return centavos, 0 when enough or nothing typed
     */
    public long getShortfallCentavos() {
        return shortfallCentavos;
    }

    /**
     * Returns the utang check of an order placed on utang.
     *
     * @return the check, or null for cash and demo orders
     */
    @Nullable
    public CreditCheck getCreditCheck() {
        return creditCheck;
    }

    /**
     * Returns the order total.
     *
     * @return the total in centavos
     */
    public long getTotalCentavos() {
        return order.getTotalCentavos();
    }

    /**
     * Tells whether the order was placed on utang and may be collected in cash instead.
     *
     * @return true for an utang order
     */
    public boolean isUtangOrder() {
        return order.getPaymentMethod() == PaymentMethod.UTANG;
    }

    /**
     * Tells whether an utang order is being collected in cash.
     *
     * @return true after "Collect cash instead"
     */
    public boolean isSwitchedToCash() {
        return switchedToCash;
    }

    /**
     * Tells whether the utang check refuses the order (credit off or over the limit).
     *
     * @return true when the order cannot go on utang
     */
    public boolean isBlockedByCredit() {
        return mode == Mode.UTANG && creditCheck != null && !creditCheck.isAllowed();
    }

    /**
     * Tells whether the Complete button may be used.
     *
     * @return true when the order can be completed as shown
     */
    public boolean canComplete() {
        return canComplete;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CompleteState)) {
            return false;
        }
        CompleteState other = (CompleteState) o;
        return order.equals(other.order) && customer.equals(other.customer) && mode == other.mode
                && cashText.equals(other.cashText) && Objects.equals(cashCentavos, other.cashCentavos)
                && quickAmounts.equals(other.quickAmounts) && changeCentavos == other.changeCentavos
                && shortfallCentavos == other.shortfallCentavos
                && Objects.equals(creditCheck, other.creditCheck)
                && switchedToCash == other.switchedToCash && canComplete == other.canComplete;
    }

    @Override
    public int hashCode() {
        return Objects.hash(order, customer, mode, cashText, cashCentavos, quickAmounts,
                changeCentavos, shortfallCentavos, creditCheck, switchedToCash, canComplete);
    }

    @NonNull
    @Override
    public String toString() {
        return "CompleteState{" + order.getNumber() + " " + mode + " canComplete=" + canComplete + '}';
    }
}
