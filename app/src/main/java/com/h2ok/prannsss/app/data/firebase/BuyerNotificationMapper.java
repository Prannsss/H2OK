package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.BuyerNotification;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Converts {@link BuyerNotification} to and from a {@code users/{uid}/notifications/{id}} document:
 * title, body, orderId (when it belongs to an order), read and createdAt.
 */
public final class BuyerNotificationMapper {

    private BuyerNotificationMapper() {
    }

    /**
     * Converts a notification to stored fields. The order id is omitted when absent.
     *
     * @param notification the notification
     * @return a mutable map
     */
    @NonNull
    public static Map<String, Object> toMap(@NonNull BuyerNotification notification) {
        Objects.requireNonNull(notification, "notification");
        Map<String, Object> map = new HashMap<>();
        map.put(FirestorePaths.NOTICE_TITLE, notification.getTitle());
        map.put(FirestorePaths.NOTICE_BODY, notification.getBody());
        if (notification.getOrderId() != null) {
            map.put(FirestorePaths.NOTICE_ORDER_ID, notification.getOrderId());
        }
        map.put(FirestorePaths.NOTICE_READ, notification.isRead());
        map.put(FirestorePaths.CREATED_AT, FieldCodec.timestamp(notification.getCreatedAt()));
        return map;
    }

    /**
     * Rebuilds a notification. A missing {@code read} counts as unread and a missing body as empty.
     *
     * @param id the document id
     * @param data the document data
     * @return the notification
     * @throws IllegalArgumentException if the title or time is missing or invalid
     */
    @NonNull
    public static BuyerNotification fromMap(@NonNull String id, @NonNull Map<String, Object> data) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        return BuyerNotification.restore(id, MapReader.requireString(data, FirestorePaths.NOTICE_TITLE),
                MapReader.string(data, FirestorePaths.NOTICE_BODY, ""),
                MapReader.optionalString(data, FirestorePaths.NOTICE_ORDER_ID),
                MapReader.bool(data, FirestorePaths.NOTICE_READ, false),
                FieldCodec.instant(data, FirestorePaths.CREATED_AT));
    }
}
