package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;

/** The notification channels of the app. The ids are stored by Android, so they never change. */
public enum NotificationChannelId {

    /** New orders for the owner and status changes for the buyer. Loud, with sound. */
    ORDERS("orders", R.string.channel_orders_name, R.string.channel_orders_description, true),

    /** Reminders such as scheduled refills (Stage 6). */
    REMINDERS("reminders", R.string.channel_reminders_name, R.string.channel_reminders_description, false),

    /** Owner alerts when an item drops under its reorder level. */
    STOCK_ALERTS("stock_alerts", R.string.channel_stock_alerts_name,
            R.string.channel_stock_alerts_description, false),

    /** Maintenance reminders for the owner (and other station notes). Default importance. */
    STOCK_MAINTENANCE("stock_maintenance", R.string.channel_stock_name,
            R.string.channel_stock_description, false);

    private final String id;
    @StringRes
    private final int nameRes;
    @StringRes
    private final int descriptionRes;
    private final boolean high;

    NotificationChannelId(String id, @StringRes int nameRes, @StringRes int descriptionRes, boolean high) {
        this.id = id;
        this.nameRes = nameRes;
        this.descriptionRes = descriptionRes;
        this.high = high;
    }

    /**
     * Returns the id Android knows the channel by.
     *
     * @return the channel id
     */
    @NonNull
    public String getId() {
        return id;
    }

    /**
     * Returns the channel name shown in system settings.
     *
     * @return a string resource
     */
    @StringRes
    public int getNameRes() {
        return nameRes;
    }

    /**
     * Returns the channel description shown in system settings.
     *
     * @return a string resource
     */
    @StringRes
    public int getDescriptionRes() {
        return descriptionRes;
    }

    /**
     * Tells whether the channel interrupts with a sound and a heads-up banner.
     *
     * @return true for high importance, false for default importance
     */
    public boolean isHighImportance() {
        return high;
    }
}
