package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.util.Objects;

/**
 * A customer of the station, with an optional utang (credit) account and station gallons on loan.
 * Immutable. All amounts are {@code long} centavos. {@code balance} is what the customer owes now.
 *
 * <p>Besides the account, a customer has an optional free-text {@code address} and
 * {@code landmark} (empty when not given), the number of station gallons they hold with the deposit
 * paid for them, the date they started owing ({@code owingSince}, set when the balance goes from 0 to
 * above 0 and cleared at 0), the time their utang was closed, the app account {@code uid} when they
 * are an app buyer, and {@code linkedInto}, the id of the app buyer a walk-in record was merged into.
 *
 * <p>Create with {@link #create} or {@link #of} (kept from earlier stages), or with
 * {@link #builder()} / {@link #toBuilder()} for the Stage 7 fields.
 */
public final class Customer {

    /** Id of a customer that has not been saved yet; the repository replaces it with a real id. */
    public static final String NEW_ID = "new";

    /** Credit limit offered by default when adding a customer: PHP 500. */
    public static final long DEFAULT_CREDIT_LIMIT_CENTAVOS = 50_000L;

    /** Longest address or landmark text. */
    public static final int MAX_TEXT_LENGTH = 120;

    private final String id;
    private final String name;
    private final PhoneNumber mobile;
    private final boolean creditEnabled;
    private final long creditLimitCentavos;
    private final long balanceCentavos;
    private final long totalSpentCentavos;
    private final int orderCount;
    private final Instant createdAt;
    private final String address;
    private final String landmark;
    private final int gallonsHeld;
    private final long depositHeldCentavos;
    private final Instant owingSince;
    private final Instant utangClosedAt;
    private final String uid;
    private final String linkedInto;

    private Customer(Builder b) {
        if (b.creditLimitCentavos < 0) {
            throw new IllegalArgumentException("creditLimitCentavos must be >= 0: " + b.creditLimitCentavos);
        }
        if (b.totalSpentCentavos < 0) {
            throw new IllegalArgumentException("totalSpentCentavos must be >= 0: " + b.totalSpentCentavos);
        }
        if (b.orderCount < 0) {
            throw new IllegalArgumentException("orderCount must be >= 0: " + b.orderCount);
        }
        if (b.gallonsHeld < 0) {
            throw new IllegalArgumentException("gallonsHeld must be >= 0: " + b.gallonsHeld);
        }
        if (b.depositHeldCentavos < 0) {
            throw new IllegalArgumentException("depositHeldCentavos must be >= 0: " + b.depositHeldCentavos);
        }
        this.id = ModelValidation.id(b.id, "id");
        this.name = ModelValidation.name(b.name, "name");
        this.mobile = b.mobile;
        this.creditEnabled = b.creditEnabled;
        this.creditLimitCentavos = b.creditLimitCentavos;
        this.balanceCentavos = b.balanceCentavos;
        this.totalSpentCentavos = b.totalSpentCentavos;
        this.orderCount = b.orderCount;
        this.createdAt = Objects.requireNonNull(b.createdAt, "createdAt");
        this.address = text(b.address, "address");
        this.landmark = text(b.landmark, "landmark");
        this.gallonsHeld = b.gallonsHeld;
        this.depositHeldCentavos = b.depositHeldCentavos;
        this.owingSince = b.owingSince;
        this.utangClosedAt = b.utangClosedAt;
        this.uid = blankToNull(b.uid);
        this.linkedInto = blankToNull(b.linkedInto);
    }

    private static String text(String value, String field) {
        String trimmed = Objects.requireNonNull(value, field).trim();
        if (trimmed.length() > MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException(field + " must be at most " + MAX_TEXT_LENGTH + " characters");
        }
        return trimmed;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /**
     * Creates a new customer that has not been saved yet (id {@link #NEW_ID}, no balance).
     *
     * @param name the name, required, at most 40 characters
     * @param mobile the mobile number, or null
     * @param creditEnabled whether utang is allowed
     * @param creditLimitCentavos the utang limit, zero or more
     * @param createdAt when the customer was created
     * @return the new customer
     */
    @NonNull
    public static Customer create(@NonNull String name, @Nullable PhoneNumber mobile, boolean creditEnabled,
            long creditLimitCentavos, @NonNull Instant createdAt) {
        return builder().name(name).mobile(mobile).creditEnabled(creditEnabled)
                .creditLimitCentavos(creditLimitCentavos).createdAt(createdAt).build();
    }

    /**
     * Restores a saved customer (Stage 4 fields only; the Stage 7 fields take their empty values).
     *
     * @param id the id
     * @param name the name
     * @param mobile the mobile number, or null
     * @param creditEnabled whether utang is allowed
     * @param creditLimitCentavos the limit
     * @param balanceCentavos what the customer owes now
     * @param totalSpentCentavos everything they have spent
     * @param orderCount how many orders they placed
     * @param createdAt when they were created
     * @return the customer
     */
    @NonNull
    public static Customer of(@NonNull String id, @NonNull String name, @Nullable PhoneNumber mobile,
            boolean creditEnabled, long creditLimitCentavos, long balanceCentavos, long totalSpentCentavos,
            int orderCount, @NonNull Instant createdAt) {
        return builder().id(id).name(name).mobile(mobile).creditEnabled(creditEnabled)
                .creditLimitCentavos(creditLimitCentavos).balanceCentavos(balanceCentavos)
                .totalSpentCentavos(totalSpentCentavos).orderCount(orderCount).createdAt(createdAt).build();
    }

    /**
     * Starts a builder with id {@link #NEW_ID}, no balance, credit off and no limit. Name and
     * createdAt must be set before {@link Builder#build()}.
     *
     * @return a new builder
     */
    @NonNull
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Starts a builder holding every value of this customer.
     *
     * @return a builder to change some values
     */
    @NonNull
    public Builder toBuilder() {
        return new Builder().id(id).name(name).mobile(mobile).creditEnabled(creditEnabled)
                .creditLimitCentavos(creditLimitCentavos).balanceCentavos(balanceCentavos)
                .totalSpentCentavos(totalSpentCentavos).orderCount(orderCount).createdAt(createdAt)
                .address(address).landmark(landmark).gallonsHeld(gallonsHeld)
                .depositHeldCentavos(depositHeldCentavos).owingSince(owingSince)
                .utangClosedAt(utangClosedAt).uid(uid).linkedInto(linkedInto);
    }

    /**
     * Returns a copy with the saved id.
     *
     * @param value the new id
     * @return the copy
     */
    @NonNull
    public Customer withId(@NonNull String value) {
        return toBuilder().id(value).build();
    }

    /**
     * Returns the copy after the balance changed by {@code deltaCentavos} at {@code now}. The
     * owing-since date is set when the balance goes from 0 (or less) to above 0, cleared when it
     * reaches 0 and kept otherwise; a rise in the balance reopens a closed utang. This is the one
     * place that rule lives, so every writer (sales, payments, adjustments, links) agrees.
     *
     * @param deltaCentavos the signed change in what is owed
     * @param now when it happened
     * @return the customer with the new balance, owing-since and closed time
     * @throws ArithmeticException if the new balance overflows
     */
    @NonNull
    public Customer withBalanceChange(long deltaCentavos, @NonNull Instant now) {
        Objects.requireNonNull(now, "now");
        long next = Math.addExact(balanceCentavos, deltaCentavos);
        Instant since = OwingSince.next(owingSince, balanceCentavos, next, now);
        Instant closed = deltaCentavos > 0 ? null : utangClosedAt;
        return toBuilder().balanceCentavos(next).owingSince(since).utangClosedAt(closed).build();
    }

    /**
     * Returns how much more utang the customer may take.
     *
     * @return the limit minus the balance (never below 0), or 0 when credit is off
     */
    public long availableCredit() {
        if (!creditEnabled) {
            return 0L;
        }
        return Math.max(0L, Math.subtractExact(creditLimitCentavos, balanceCentavos));
    }

    /**
     * Tells whether this customer has an app account.
     *
     * @return true when {@link #getUid()} is set
     */
    public boolean isAppBuyer() {
        return uid != null;
    }

    /**
     * Tells whether this walk-in record was merged into an app buyer and is hidden.
     *
     * @return true when {@link #getLinkedInto()} is set
     */
    public boolean isLinked() {
        return linkedInto != null;
    }

    /**
     * Returns the id.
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
     * @return the number, or null
     */
    @Nullable
    public PhoneNumber getMobile() {
        return mobile;
    }

    /**
     * Returns whether utang is allowed.
     *
     * @return true when the customer may buy on utang
     */
    public boolean isCreditEnabled() {
        return creditEnabled;
    }

    /**
     * Returns the utang limit.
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
     * Returns everything the customer has spent.
     *
     * @return centavos
     */
    public long getTotalSpentCentavos() {
        return totalSpentCentavos;
    }

    /**
     * Returns the number of orders.
     *
     * @return the count
     */
    public int getOrderCount() {
        return orderCount;
    }

    /**
     * Returns when the customer was created.
     *
     * @return the time
     */
    @NonNull
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the address as one line of text.
     *
     * @return the address, empty when none was given
     */
    @NonNull
    public String getAddress() {
        return address;
    }

    /**
     * Returns the landmark.
     *
     * @return the landmark, empty when none was given
     */
    @NonNull
    public String getLandmark() {
        return landmark;
    }

    /**
     * Returns how many station gallons the customer holds.
     *
     * @return zero or more
     */
    public int getGallonsHeld() {
        return gallonsHeld;
    }

    /**
     * Returns the deposit paid for the gallons held.
     *
     * @return centavos, zero or more
     */
    public long getDepositHeldCentavos() {
        return depositHeldCentavos;
    }

    /**
     * Returns the day the balance last went above 0.
     *
     * @return the time, or null while nothing is owed
     */
    @Nullable
    public Instant getOwingSince() {
        return owingSince;
    }

    /**
     * Returns when the utang was closed.
     *
     * @return the time, or null when it is open
     */
    @Nullable
    public Instant getUtangClosedAt() {
        return utangClosedAt;
    }

    /**
     * Returns the app account id.
     *
     * @return the Firebase uid, or null for a walk-in customer
     */
    @Nullable
    public String getUid() {
        return uid;
    }

    /**
     * Returns the app buyer this walk-in record was linked into.
     *
     * @return the buyer's customer id, or null when not linked
     */
    @Nullable
    public String getLinkedInto() {
        return linkedInto;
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
                && orderCount == other.orderCount && createdAt.equals(other.createdAt)
                && address.equals(other.address) && landmark.equals(other.landmark)
                && gallonsHeld == other.gallonsHeld && depositHeldCentavos == other.depositHeldCentavos
                && Objects.equals(owingSince, other.owingSince)
                && Objects.equals(utangClosedAt, other.utangClosedAt) && Objects.equals(uid, other.uid)
                && Objects.equals(linkedInto, other.linkedInto);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, mobile, creditEnabled, creditLimitCentavos, balanceCentavos,
                totalSpentCentavos, orderCount, createdAt, address, landmark, gallonsHeld, depositHeldCentavos,
                owingSince, utangClosedAt, uid, linkedInto);
    }

    @Override
    public String toString() {
        return "Customer{" + id + " " + name + " balance=" + balanceCentavos + " limit=" + creditLimitCentavos
                + " credit=" + creditEnabled + " gallons=" + gallonsHeld + '}';
    }

    /** Builds a {@link Customer}; every setter returns the builder. */
    public static final class Builder {
        private String id = NEW_ID;
        private String name;
        private PhoneNumber mobile;
        private boolean creditEnabled;
        private long creditLimitCentavos;
        private long balanceCentavos;
        private long totalSpentCentavos;
        private int orderCount;
        private Instant createdAt;
        private String address = "";
        private String landmark = "";
        private int gallonsHeld;
        private long depositHeldCentavos;
        private Instant owingSince;
        private Instant utangClosedAt;
        private String uid;
        private String linkedInto;

        private Builder() {
        }

        /**
         * Sets the id.
         *
         * @param value the id
         * @return this builder
         */
        public Builder id(@NonNull String value) {
            this.id = Objects.requireNonNull(value, "id");
            return this;
        }

        /**
         * Sets the name.
         *
         * @param value the name
         * @return this builder
         */
        public Builder name(@NonNull String value) {
            this.name = Objects.requireNonNull(value, "name");
            return this;
        }

        /**
         * Sets the mobile number.
         *
         * @param value the number, or null
         * @return this builder
         */
        public Builder mobile(@Nullable PhoneNumber value) {
            this.mobile = value;
            return this;
        }

        /**
         * Sets whether utang is allowed.
         *
         * @param value true to allow utang
         * @return this builder
         */
        public Builder creditEnabled(boolean value) {
            this.creditEnabled = value;
            return this;
        }

        /**
         * Sets the utang limit.
         *
         * @param value centavos
         * @return this builder
         */
        public Builder creditLimitCentavos(long value) {
            this.creditLimitCentavos = value;
            return this;
        }

        /**
         * Sets the balance.
         *
         * @param value centavos
         * @return this builder
         */
        public Builder balanceCentavos(long value) {
            this.balanceCentavos = value;
            return this;
        }

        /**
         * Sets the total spent.
         *
         * @param value centavos
         * @return this builder
         */
        public Builder totalSpentCentavos(long value) {
            this.totalSpentCentavos = value;
            return this;
        }

        /**
         * Sets the order count.
         *
         * @param value the count
         * @return this builder
         */
        public Builder orderCount(int value) {
            this.orderCount = value;
            return this;
        }

        /**
         * Sets the creation time.
         *
         * @param value the time
         * @return this builder
         */
        public Builder createdAt(@NonNull Instant value) {
            this.createdAt = Objects.requireNonNull(value, "createdAt");
            return this;
        }

        /**
         * Sets the address line.
         *
         * @param value the address, empty for none
         * @return this builder
         */
        public Builder address(@NonNull String value) {
            this.address = Objects.requireNonNull(value, "address");
            return this;
        }

        /**
         * Sets the landmark.
         *
         * @param value the landmark, empty for none
         * @return this builder
         */
        public Builder landmark(@NonNull String value) {
            this.landmark = Objects.requireNonNull(value, "landmark");
            return this;
        }

        /**
         * Sets the gallons held.
         *
         * @param value zero or more
         * @return this builder
         */
        public Builder gallonsHeld(int value) {
            this.gallonsHeld = value;
            return this;
        }

        /**
         * Sets the deposit held.
         *
         * @param value centavos, zero or more
         * @return this builder
         */
        public Builder depositHeldCentavos(long value) {
            this.depositHeldCentavos = value;
            return this;
        }

        /**
         * Sets the owing-since time.
         *
         * @param value the time, or null
         * @return this builder
         */
        public Builder owingSince(@Nullable Instant value) {
            this.owingSince = value;
            return this;
        }

        /**
         * Sets the utang-closed time.
         *
         * @param value the time, or null for an open utang
         * @return this builder
         */
        public Builder utangClosedAt(@Nullable Instant value) {
            this.utangClosedAt = value;
            return this;
        }

        /**
         * Sets the app account id.
         *
         * @param value the uid, or null for a walk-in customer
         * @return this builder
         */
        public Builder uid(@Nullable String value) {
            this.uid = value;
            return this;
        }

        /**
         * Sets the buyer this walk-in was linked into.
         *
         * @param value the buyer's customer id, or null
         * @return this builder
         */
        public Builder linkedInto(@Nullable String value) {
            this.linkedInto = value;
            return this;
        }

        /**
         * Builds the customer.
         *
         * @return the customer
         * @throws IllegalArgumentException if a value is invalid
         * @throws NullPointerException if name or createdAt is missing
         */
        @NonNull
        public Customer build() {
            return new Customer(this);
        }
    }
}
