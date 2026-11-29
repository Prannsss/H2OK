package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

/**
 * The station's settings as stored in {@code station/settings}. Money is in centavos. Immutable.
 * Create with {@link #defaults()} or {@link #builder()}.
 */
public final class StationSettings {

    /** Whether the owner has closed the station for one day. */
    public enum OpenOverride {
        /** No override: the weekly hours apply. */
        NONE,
        /** The station is closed on {@link #getOverrideDate()}. */
        CLOSED_TODAY
    }

    private static final String DEFAULT_NAME = "H2OK";
    private static final String DEFAULT_PHONE = "+639953952134";
    private static final long DEFAULT_FEE_CENTAVOS = 1_000L;
    private static final long DEFAULT_DEPOSIT_CENTAVOS = 15_000L;
    private static final long DEFAULT_CREDIT_LIMIT_CENTAVOS = 50_000L;
    private static final int DEFAULT_REMINDER_HOUR = 19;

    private final String name;
    private final PhoneNumber phone;
    private final WeeklyHours hours;
    private final OpenOverride openOverride;
    private final LocalDate overrideDate;
    private final List<DeliverySlot> slots;
    private final long deliveryFeeCentavos;
    private final long fetchFeeCentavos;
    private final long depositCentavos;
    private final long defaultCreditLimitCentavos;
    private final LocalTime reminderTime;

    private StationSettings(Builder b) {
        this.name = b.name.trim();
        this.phone = b.phone;
        this.hours = b.hours;
        this.openOverride = b.openOverride;
        this.overrideDate = b.overrideDate;
        this.slots = List.copyOf(b.slots);
        this.deliveryFeeCentavos = b.deliveryFeeCentavos;
        this.fetchFeeCentavos = b.fetchFeeCentavos;
        this.depositCentavos = b.depositCentavos;
        this.defaultCreditLimitCentavos = b.defaultCreditLimitCentavos;
        this.reminderTime = b.reminderTime;
    }

    /**
     * Returns the seed settings: name H2OK, phone +63 995 395 2134, default weekly hours,
     * default delivery slots, fees of ₱10 each, deposit ₱150, credit limit ₱500, reminder at 19:00.
     *
     * @return the default settings
     */
    public static StationSettings defaults() {
        return new StationSettings(new Builder()
                .name(DEFAULT_NAME)
                .phone(PhoneNumber.parse(DEFAULT_PHONE))
                .hours(WeeklyHours.defaults())
                .openOverride(OpenOverride.NONE)
                .slots(DeliverySlot.defaults())
                .deliveryFeeCentavos(DEFAULT_FEE_CENTAVOS)
                .fetchFeeCentavos(DEFAULT_FEE_CENTAVOS)
                .depositCentavos(DEFAULT_DEPOSIT_CENTAVOS)
                .defaultCreditLimitCentavos(DEFAULT_CREDIT_LIMIT_CENTAVOS)
                .reminderTime(LocalTime.of(DEFAULT_REMINDER_HOUR, 0)));
    }

    /**
     * Starts a builder pre-filled with the default settings.
     *
     * @return a builder
     */
    public static Builder builder() {
        return defaults().toBuilder();
    }

    /**
     * Returns a builder pre-filled with these settings.
     *
     * @return a builder copy
     */
    public Builder toBuilder() {
        return new Builder()
                .name(name)
                .phone(phone)
                .hours(hours)
                .openOverride(openOverride)
                .overrideDate(overrideDate)
                .slots(slots)
                .deliveryFeeCentavos(deliveryFeeCentavos)
                .fetchFeeCentavos(fetchFeeCentavos)
                .depositCentavos(depositCentavos)
                .defaultCreditLimitCentavos(defaultCreditLimitCentavos)
                .reminderTime(reminderTime);
    }

    /**
     * Returns the station name.
     *
     * @return the name
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the station phone number.
     *
     * @return the phone number
     */
    public PhoneNumber getPhone() {
        return phone;
    }

    /**
     * Returns the weekly opening hours.
     *
     * @return the hours
     */
    public WeeklyHours getHours() {
        return hours;
    }

    /**
     * Returns the open/closed override.
     *
     * @return {@link OpenOverride#NONE} or {@link OpenOverride#CLOSED_TODAY}
     */
    public OpenOverride getOpenOverride() {
        return openOverride;
    }

    /**
     * Returns the date the {@link OpenOverride#CLOSED_TODAY} override applies to.
     *
     * @return the date, or null when there is no override
     */
    @Nullable
    public LocalDate getOverrideDate() {
        return overrideDate;
    }

    /**
     * Returns the delivery time slots.
     *
     * @return an unmodifiable list
     */
    public List<DeliverySlot> getSlots() {
        return slots;
    }

    /**
     * Returns the delivery fee per container.
     *
     * @return amount in centavos
     */
    public long getDeliveryFeeCentavos() {
        return deliveryFeeCentavos;
    }

    /**
     * Returns the Fetch and Refill fee per container.
     *
     * @return amount in centavos
     */
    public long getFetchFeeCentavos() {
        return fetchFeeCentavos;
    }

    /**
     * Returns the gallon deposit.
     *
     * @return amount in centavos
     */
    public long getDepositCentavos() {
        return depositCentavos;
    }

    /**
     * Returns the default credit limit for new customers.
     *
     * @return amount in centavos
     */
    public long getDefaultCreditLimitCentavos() {
        return defaultCreditLimitCentavos;
    }

    /**
     * Returns the daily reminder time.
     *
     * @return the time of day
     */
    public LocalTime getReminderTime() {
        return reminderTime;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof StationSettings)) {
            return false;
        }
        StationSettings other = (StationSettings) o;
        return deliveryFeeCentavos == other.deliveryFeeCentavos
                && fetchFeeCentavos == other.fetchFeeCentavos
                && depositCentavos == other.depositCentavos
                && defaultCreditLimitCentavos == other.defaultCreditLimitCentavos
                && name.equals(other.name)
                && phone.equals(other.phone)
                && hours.equals(other.hours)
                && openOverride == other.openOverride
                && Objects.equals(overrideDate, other.overrideDate)
                && slots.equals(other.slots)
                && reminderTime.equals(other.reminderTime);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, phone, hours, openOverride, overrideDate, slots,
                deliveryFeeCentavos, fetchFeeCentavos, depositCentavos, defaultCreditLimitCentavos,
                reminderTime);
    }

    @Override
    public String toString() {
        return "StationSettings{name=" + name + ", phone=" + phone + ", openOverride=" + openOverride
                + ", overrideDate=" + overrideDate + ", slots=" + slots.size() + "}";
    }

    /** Builder for {@link StationSettings}. Checked in {@link #build()}. */
    public static final class Builder {

        private String name;
        private PhoneNumber phone;
        private WeeklyHours hours;
        private OpenOverride openOverride = OpenOverride.NONE;
        private LocalDate overrideDate;
        private List<DeliverySlot> slots = List.of();
        private long deliveryFeeCentavos;
        private long fetchFeeCentavos;
        private long depositCentavos;
        private long defaultCreditLimitCentavos;
        private LocalTime reminderTime;

        private Builder() {
        }

        /**
         * Sets the station name.
         *
         * @param value the name, required, not blank
         * @return this builder
         */
        public Builder name(String value) {
            this.name = Objects.requireNonNull(value, "name");
            return this;
        }

        /**
         * Sets the station phone.
         *
         * @param value the phone number, required
         * @return this builder
         */
        public Builder phone(PhoneNumber value) {
            this.phone = Objects.requireNonNull(value, "phone");
            return this;
        }

        /**
         * Sets the weekly hours.
         *
         * @param value the hours, required
         * @return this builder
         */
        public Builder hours(WeeklyHours value) {
            this.hours = Objects.requireNonNull(value, "hours");
            return this;
        }

        /**
         * Sets the open/closed override.
         *
         * @param value the override, required
         * @return this builder
         */
        public Builder openOverride(OpenOverride value) {
            this.openOverride = Objects.requireNonNull(value, "openOverride");
            return this;
        }

        /**
         * Sets the date the override applies to.
         *
         * @param value the date, or null
         * @return this builder
         */
        public Builder overrideDate(@Nullable LocalDate value) {
            this.overrideDate = value;
            return this;
        }

        /**
         * Sets the delivery slots.
         *
         * @param value the slots, required
         * @return this builder
         */
        public Builder slots(List<DeliverySlot> value) {
            this.slots = Objects.requireNonNull(value, "slots");
            return this;
        }

        /**
         * Sets the delivery fee.
         *
         * @param value amount in centavos, zero or more
         * @return this builder
         */
        public Builder deliveryFeeCentavos(long value) {
            this.deliveryFeeCentavos = value;
            return this;
        }

        /**
         * Sets the Fetch and Refill fee.
         *
         * @param value amount in centavos, zero or more
         * @return this builder
         */
        public Builder fetchFeeCentavos(long value) {
            this.fetchFeeCentavos = value;
            return this;
        }

        /**
         * Sets the gallon deposit.
         *
         * @param value amount in centavos, zero or more
         * @return this builder
         */
        public Builder depositCentavos(long value) {
            this.depositCentavos = value;
            return this;
        }

        /**
         * Sets the default credit limit.
         *
         * @param value amount in centavos, zero or more
         * @return this builder
         */
        public Builder defaultCreditLimitCentavos(long value) {
            this.defaultCreditLimitCentavos = value;
            return this;
        }

        /**
         * Sets the reminder time.
         *
         * @param value the time of day, required
         * @return this builder
         */
        public Builder reminderTime(LocalTime value) {
            this.reminderTime = Objects.requireNonNull(value, "reminderTime");
            return this;
        }

        /**
         * Builds the settings.
         *
         * @return the immutable settings
         * @throws IllegalArgumentException if the name is blank, a money amount is negative, or a
         *         {@link OpenOverride#CLOSED_TODAY} override has no date
         * @throws IllegalStateException if a required field was never set
         */
        public StationSettings build() {
            if (name == null || phone == null || hours == null || reminderTime == null) {
                throw new IllegalStateException("name, phone, hours and reminderTime are required");
            }
            if (name.trim().isEmpty()) {
                throw new IllegalArgumentException("name must not be blank");
            }
            requireNonNegative(deliveryFeeCentavos, "deliveryFeeCentavos");
            requireNonNegative(fetchFeeCentavos, "fetchFeeCentavos");
            requireNonNegative(depositCentavos, "depositCentavos");
            requireNonNegative(defaultCreditLimitCentavos, "defaultCreditLimitCentavos");
            if (openOverride == OpenOverride.CLOSED_TODAY && overrideDate == null) {
                throw new IllegalArgumentException("CLOSED_TODAY needs an overrideDate");
            }
            return new StationSettings(this);
        }

        private static void requireNonNegative(long amount, String field) {
            if (amount < 0) {
                throw new IllegalArgumentException(field + " must be >= 0: " + amount);
            }
        }
    }
}
