package com.h2ok.prannsss.app.notifications;

import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.ui.buyer.BuyerActivity;
import com.h2ok.prannsss.app.ui.owner.OwnerActivity;

import java.util.Objects;

/**
 * Builds and reads the intents behind system notifications. Both activities handle them in
 * {@code onCreate} (cold start) and {@code onNewIntent} (already open).
 */
public final class NotificationIntents {

    /** String extra of {@link BuyerActivity}: the id of the order whose tracking screen to open. */
    public static final String EXTRA_ORDER_ID = "com.h2ok.prannsss.app.extra.TRACK_ORDER_ID";

    /** Boolean extra of {@link BuyerActivity}: select the Schedules tab (a delivery reminder without an order yet). */
    public static final String EXTRA_OPEN_BUYER_SCHEDULES = "com.h2ok.prannsss.app.extra.OPEN_BUYER_SCHEDULES";

    /** Boolean extra of {@link OwnerActivity}: select the Orders tab. */
    public static final String EXTRA_OPEN_OWNER_ORDERS = "com.h2ok.prannsss.app.extra.OPEN_OWNER_ORDERS";

    /** Boolean extra of {@link OwnerActivity}: open the Inventory screen. */
    public static final String EXTRA_OPEN_OWNER_INVENTORY =
            "com.h2ok.prannsss.app.extra.OPEN_OWNER_INVENTORY";

    /** Boolean extra of {@link OwnerActivity}: open the Maintenance screen. */
    public static final String EXTRA_OPEN_OWNER_MAINTENANCE =
            "com.h2ok.prannsss.app.extra.OPEN_OWNER_MAINTENANCE";

    private NotificationIntents() {
    }

    /**
     * Builds the intent a tap on an alert fires. It reuses an open activity instead of stacking a new one.
     *
     * @param context any context, required
     * @param message the alert, required
     * @return the intent for the buyer or the owner activity
     */
    @NonNull
    public static Intent forAlert(@NonNull Context context, @NonNull AlertMessage message) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(message, "message");
        Intent intent;
        if (message.getTarget() == AlertTarget.OWNER_ORDERS) {
            intent = new Intent(context, OwnerActivity.class).putExtra(EXTRA_OPEN_OWNER_ORDERS, true);
        } else if (message.getTarget() == AlertTarget.OWNER_INVENTORY) {
            intent = new Intent(context, OwnerActivity.class).putExtra(EXTRA_OPEN_OWNER_INVENTORY, true);
        } else if (message.getTarget() == AlertTarget.OWNER_MAINTENANCE) {
            intent = new Intent(context, OwnerActivity.class).putExtra(EXTRA_OPEN_OWNER_MAINTENANCE, true);
        } else {
            intent = new Intent(context, BuyerActivity.class);
            if (message.getTarget() == AlertTarget.BUYER_SCHEDULES) {
                intent.putExtra(EXTRA_OPEN_BUYER_SCHEDULES, true);
            } else if (message.getOrderId() != null) {
                intent.putExtra(EXTRA_ORDER_ID, message.getOrderId());
            }
        }
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }

    /**
     * Reads the order to track from an intent.
     *
     * @param intent the activity intent, required
     * @return the order id, or null when the intent does not ask for one
     */
    @Nullable
    public static String trackingOrderId(@NonNull Intent intent) {
        return Objects.requireNonNull(intent, "intent").getStringExtra(EXTRA_ORDER_ID);
    }

    /**
     * Tells whether an intent asks for the buyer's Schedules tab.
     *
     * @param intent the activity intent, required
     * @return true when it does
     */
    public static boolean opensBuyerSchedules(@NonNull Intent intent) {
        return Objects.requireNonNull(intent, "intent").getBooleanExtra(EXTRA_OPEN_BUYER_SCHEDULES, false);
    }

    /**
     * Tells whether an intent asks for the owner's Orders tab.
     *
     * @param intent the activity intent, required
     * @return true when it does
     */
    public static boolean opensOwnerOrders(@NonNull Intent intent) {
        return Objects.requireNonNull(intent, "intent").getBooleanExtra(EXTRA_OPEN_OWNER_ORDERS, false);
    }

    /**
     * Tells whether an intent asks for the owner's Inventory screen.
     *
     * @param intent the activity intent, required
     * @return true when it does
     */
    public static boolean opensOwnerInventory(@NonNull Intent intent) {
        return Objects.requireNonNull(intent, "intent").getBooleanExtra(EXTRA_OPEN_OWNER_INVENTORY, false);
    }

    /**
     * Tells whether an intent asks for the owner's Maintenance screen.
     *
     * @param intent the activity intent, required
     * @return true when it does
     */
    public static boolean opensOwnerMaintenance(@NonNull Intent intent) {
        return Objects.requireNonNull(intent, "intent").getBooleanExtra(EXTRA_OPEN_OWNER_MAINTENANCE, false);
    }

    /**
     * Removes the notification extras so a recreated activity does not act on them twice.
     *
     * @param intent the activity intent, required
     */
    public static void consume(@NonNull Intent intent) {
        Objects.requireNonNull(intent, "intent");
        intent.removeExtra(EXTRA_ORDER_ID);
        intent.removeExtra(EXTRA_OPEN_BUYER_SCHEDULES);
        intent.removeExtra(EXTRA_OPEN_OWNER_ORDERS);
        intent.removeExtra(EXTRA_OPEN_OWNER_INVENTORY);
        intent.removeExtra(EXTRA_OPEN_OWNER_MAINTENANCE);
    }
}
