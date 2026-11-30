package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.util.Objects;

/**
 * A customer of the station, with an optional utang (credit) account. Immutable. All amounts are
 * {@code long} centavos. {@code balance} is what the customer owes now.
 */
public final class Customer {

    /** Id of a customer that has not been saved yet; the repository replaces it with a real id. */
    public static final String NEW_ID = "new";

    /** Credit limit offered by default when adding a customer: PHP 500. */
    public static final long DEFAULT_CREDIT_LIMIT_CENTAVOS = 50_000L;

    private final String id;
    private final String name;
    private final PhoneNumber mobile;
    private final boolean creditEnabled;
    private final long creditLimitCentavos;
    private final long balanceCentavos;
    private final long totalSpentCentavos;
    private final int orderCount;
    private final Instant createdAt;

    private Customer(String id, String name, PhoneNumber mobile, boolean creditEnabled,
            long creditLimitCentavos, long balanceCentavos, long totalSpentCentavos, int orderCount,
            Instant createdAt) {
        if (creditLimitCentavos < 0) {
            throw new IllegalArgumentException("creditLimitCentavos must be >= 0: " + creditLimitCentavos);
        }
        if (totalSpentCentavos < 0) {
            throw new IllegalArgumentException("totalSpentCentavos must be >= 0: " + totalSpentCentavos);
        }
        if (orderCount < 0) {
            throw new IllegalArgumentException("orderCount must be >= 0: " + orderCount);
        }
        this.id = ModelValidation.id(id, "id");
        this.name = ModelValidation.name(name, "name");
        this.mobile = mobile;
        this.creditEnabled = creditEnabled;
        this.creditLimitCentavos = creditLimitCentavos;
        this.balanceCentavos = balanceCentavos;
        this.totalSpentCentavos = totalSpentCentavos;
        this.orderCount = orderCount;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    /**
     * Creates a customer to be saved: id {@link #NEW_ID}, no balance, no orders.
     *
     * @param name the name, required, at most 40 characters
     * @param mobile the mobile number, or null
     * @param creditEnabled whether utang is allowed
     * @param creditLimitCentavos the most the customer may owe, zero or more
     * @param createdAt when the customer was added, required
     * @return the customer
     * @throws IllegalArgumentException if a rule is broken
     */
    @NonNull
    public static Customer create(@NonNull String name, @Nullable PhoneNumber mobile, boolean creditEnabled,
            long creditLimitCentavos, @NonNull Instant createdAt) {
        return new Customer(NEW_ID, name, mobile, creditEnabled, creditLimitCentavos, 0L, 0L, 0, createdAt);
    }

    /**
     * Rebuilds a stored customer exactly as saved (for the data layer).
     *
     * @param id the stored id, required
     * @param name the name, required
     * @param mobile the mobile number, or null
     * @param creditEnabled whether utang is allowed
     * @param creditLimitCentavos the credit limit, zero or more
     * @param balanceCentavos what the customer owes now
     * @param totalSpentCentavos the total of all their sales, zero or more
     * @param orderCount the number of their orders, zero or more
     * @param createdAt when they were added, required
     * @return the customer
     */
    @NonNull
    public static Customer of(@NonNull String id, @NonNull String name, @Nullable PhoneNumber mobile,
            boolean creditEnabled, long creditLimitCentavos, long balanceCentavos, long totalSpentCentavos,
            int orderCount, @NonNull Instant createdAt) {
        return new Customer(id, name, mobile, creditEnabled, creditLimitCentavos, balanceCentavos,
                totalSpentCentavos, orderCount, createdAt);
    }

    /**
     * Returns a copy with the document id, used after the customer is saved.
     *
     * @param value the id, required, not blank
     * @return a new customer
     */
    @NonNull
    public Customer withId(@NonNull String value) {
        return new Customer(value, name, mobile, creditEnabled, creditLimitCentavos, balanceCentavos,
                totalSpentCentavos, orderCount, createdAt);
    }

    /**
     * Returns how much more this customer may still take on credit.
     *
     * @return zero when credit is off or the limit is reached, else limit minus balance
     */
    public long availableCredit() {
        if (!creditEnabled) {
            return 0L;
        }
        return Math.max(0L, Math.subtractExact(creditLimitCentavos, balanceCentavos));
    }

    /**
     * Returns the document id.
     *
     * @return the id, or {@link #NEW_ID} before saving
     */
    @NonNull
    public String getId() {
        return id;
    }

    /**
     * Returns the name.
     *
     * @return the trimmed name
     */
    @NonNull
    public String getName() {
        return name;
    }

    /**
     * Returns the mobile number.
     *
     * @return the number, or null when none was given
     */
    @Nullable
    public PhoneNumber getMobile() {
        return mobile;
    }

    /**
     * Tells whether utang is allowed for this customer.
     *
     * @return true when credit is on
     */
    public boolean isCreditEnabled() {
        return creditEnabled;
    }

    /**
     * Returns the most this customer may owe.
     *
     * @return centavos
     */
    public long getCreditLimitCentavos() {
        return creditLimitCentavos;
    }

    /**
     * Returns what the customer owes now.
     *
     * @return centavos
     */
    public long getBalanceCentavos() {
        return balanceCentavos;
    }

    /**
     * Returns the total of all this customer's sales.
     *
     * @return centavos
     */
    public long getTotalSpentCentavos() {
        return totalSpentCentavos;
    }

    /**
     * Returns the number of this customer's orders.
     *
     * @return zero or more
     */
    public int getOrderCount() {
        return orderCount;
    }

    /**
     * Returns when the customer was added.
     *
     * @return the instant
     */
    @NonNull
    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Customer)) {
            return false;
        }
        Customer other = (Customer) o;
        return id.equals(other.id) && name.equals(other.name) && Objects.equals(mobile, other.mobile)
                && creditEnabled == other.creditEnabled && creditLimitCentavos == other.creditLimitCentavos
                && balanceCentavos == other.balanceCentavos && totalSpentCentavos == other.totalSpentCentavos
                && orderCount == other.orderCount && createdAt.equals(other.createdAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, mobile, creditEnabled, creditLimitCentavos, balanceCentavos,
                totalSpentCentavos, orderCount, createdAt);
    }

    @Override
    public String toString() {
        return "Customer{" + id + " " + name + " balance=" + balanceCentavos + " limit=" + creditLimitCentavos
                + " credit=" + creditEnabled + '}';
    }
}
