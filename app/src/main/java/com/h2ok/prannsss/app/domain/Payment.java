package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.util.Objects;

/**
 * How the customer pays a counter sale: the method, the cash handed over (cash only) and the
 * customer (required for utang, optional otherwise). Immutable. Create with {@link #cash},
 * {@link #eWallet} or {@link #utang}.
 */
public final class Payment {

    private final PaymentMethod method;
    private final Long cashReceivedCentavos;
    private final Customer customer;

    private Payment(PaymentMethod method, Long cashReceivedCentavos, Customer customer) {
        this.method = method;
        this.cashReceivedCentavos = cashReceivedCentavos;
        this.customer = customer;
    }

    /**
     * Pays in cash.
     *
     * @param cashReceivedCentavos the cash handed over, zero or more (checked against the total when
     *        the sale is built)
     * @return the payment, without a customer
     */
    @NonNull
    public static Payment cash(long cashReceivedCentavos) {
        if (cashReceivedCentavos < 0) {
            throw new IllegalArgumentException("cash must be >= 0: " + cashReceivedCentavos);
        }
        return new Payment(PaymentMethod.CASH, cashReceivedCentavos, null);
    }

    /**
     * Pays by demo e-wallet (no real money moves).
     *
     * @param method GCASH or MAYA, required
     * @return the payment, without a customer
     * @throws IllegalArgumentException for any other method
     */
    @NonNull
    public static Payment eWallet(@NonNull PaymentMethod method) {
        Objects.requireNonNull(method, "method");
        if (!method.isDemo()) {
            throw new IllegalArgumentException("Not an e-wallet: " + method);
        }
        return new Payment(method, null, null);
    }

    /**
     * Puts the sale on the customer's utang.
     *
     * @param customer the customer, required; credit rules are checked when the sale is built
     * @return the payment
     */
    @NonNull
    public static Payment utang(@NonNull Customer customer) {
        return new Payment(PaymentMethod.UTANG, null, Objects.requireNonNull(customer, "customer"));
    }

    /**
     * Records which customer bought, for a cash or e-wallet sale.
     *
     * @param value the customer, required
     * @return a new payment with the customer
     */
    @NonNull
    public Payment forCustomer(@NonNull Customer value) {
        return new Payment(method, cashReceivedCentavos, Objects.requireNonNull(value, "customer"));
    }

    /**
     * Returns the method.
     *
     * @return cash, GCash, Maya or utang
     */
    @NonNull
    public PaymentMethod getMethod() {
        return method;
    }

    /**
     * Returns the cash handed over.
     *
     * @return centavos, or null when the method is not cash
     */
    @Nullable
    public Long getCashReceivedCentavos() {
        return cashReceivedCentavos;
    }

    /**
     * Returns the customer.
     *
     * @return the customer, or null for an anonymous walk-in
     */
    @Nullable
    public Customer getCustomer() {
        return customer;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Payment)) {
            return false;
        }
        Payment other = (Payment) o;
        return method == other.method && Objects.equals(cashReceivedCentavos, other.cashReceivedCentavos)
                && Objects.equals(customer, other.customer);
    }

    @Override
    public int hashCode() {
        return Objects.hash(method, cashReceivedCentavos, customer);
    }

    @Override
    public String toString() {
        return "Payment{" + method + ", cash=" + cashReceivedCentavos + ", customer=" + customer + '}';
    }
}
