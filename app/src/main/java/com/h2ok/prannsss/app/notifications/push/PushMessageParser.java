package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.OrderStatus;

import java.util.Map;

/**
 * Turns the data map of a push message into a {@link PushMessage}. Never throws: anything that is
 * not understood (no kind, an unknown kind, no order id, a missing or unknown status on an
 * {@link PushKind#ORDER_STATUS} message) gives null, so the message is ignored.
 */
public final class PushMessageParser {

    /** Data key: the kind. */
    public static final String KEY_KIND = "kind";
    /** Data key: the order id. */
    public static final String KEY_ORDER_ID = "orderId";
    /** Data key: the order number. */
    public static final String KEY_ORDER_NUMBER = "orderNumber";
    /** Data key: the order status name. */
    public static final String KEY_STATUS = "status";
    /** Data key: the buyer's name (owner kinds). */
    public static final String KEY_CUSTOMER_NAME = "customerName";
    /** Data key: the headline. */
    public static final String KEY_TITLE = "title";
    /** Data key: the detail text. */
    public static final String KEY_BODY = "body";

    private PushMessageParser() {
    }

    /**
     * Parses a message.
     *
     * @param data the data map of the push, may be null
     * @return the message, or null when it cannot be used
     */
    @Nullable
    public static PushMessage parse(@Nullable Map<String, String> data) {
        if (data == null) {
            return null;
        }
        PushKind kind = PushKind.fromWire(data.get(KEY_KIND));
        String orderId = text(data.get(KEY_ORDER_ID));
        if (kind == null || orderId == null) {
            return null;
        }
        OrderStatus status = status(data.get(KEY_STATUS));
        if (kind == PushKind.ORDER_STATUS && status == null) {
            return null;
        }
        return new PushMessage(kind, orderId, text(data.get(KEY_ORDER_NUMBER)), status,
                text(data.get(KEY_CUSTOMER_NAME)), text(data.get(KEY_TITLE)), text(data.get(KEY_BODY)));
    }

    @Nullable
    private static String text(@Nullable String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    @Nullable
    private static OrderStatus status(@Nullable String value) {
        String text = text(value);
        if (text == null) {
            return null;
        }
        try {
            return OrderStatus.valueOf(text);
        } catch (IllegalArgumentException unknown) {
            return null; // A status from a newer worker: the message is ignored, not a crash.
        }
    }
}
