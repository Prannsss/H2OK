package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;
import java.util.Objects;

/**
 * The kinds of system notification the person can switch on or off in Settings. Each kind belongs to
 * one role: the owner's phone only ever shows the owner kinds, the buyer's phone the buyer kinds.
 */
public enum NotificationType {

    /** The owner hears about a new customer order. */
    NEW_ORDERS(Audience.OWNER),

    /** The owner hears that an item dropped under its reorder level. */
    LOW_STOCK(Audience.OWNER),

    /** The owner is reminded of maintenance tasks that are due. */
    MAINTENANCE(Audience.OWNER),

    /** The buyer hears that the station updated an order. */
    ORDER_UPDATES(Audience.BUYER),

    /** The buyer is reminded of a scheduled delivery. */
    DELIVERY_REMINDERS(Audience.BUYER);

    /** Whose phone shows the notification. */
    public enum Audience {
        /** The station owner. */
        OWNER,
        /** A customer. */
        BUYER;

        /**
         * Reads an audience from a navigation argument; anything unknown means the owner.
         *
         * @param value the argument text, may be null
         * @return the audience
         */
        @NonNull
        public static Audience fromArgument(@Nullable String value) {
            return BUYER.name().equalsIgnoreCase(value) ? BUYER : OWNER;
        }

        /**
         * Returns the text that {@link #fromArgument} reads back.
         *
         * @return the argument text
         */
        @NonNull
        public String toArgument() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final Audience audience;

    NotificationType(Audience audience) {
        this.audience = audience;
    }

    /**
     * Returns whose phone shows this kind.
     *
     * @return the audience
     */
    @NonNull
    public Audience getAudience() {
        return audience;
    }

    /**
     * Returns the kind a system notification with this target belongs to.
     *
     * @param target where a tap on the notification leads, required
     * @return the kind the person can switch off
     */
    @NonNull
    public static NotificationType of(@NonNull AlertTarget target) {
        switch (Objects.requireNonNull(target, "target")) {
            case BUYER_TRACKING:
                return ORDER_UPDATES;
            case BUYER_SCHEDULES:
                return DELIVERY_REMINDERS;
            case OWNER_INVENTORY:
                return LOW_STOCK;
            case OWNER_MAINTENANCE:
                return MAINTENANCE;
            case OWNER_ORDERS:
            default:
                return NEW_ORDERS;
        }
    }
}
