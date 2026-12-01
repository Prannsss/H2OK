package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.util.Objects;

/**
 * One entry of a buyer's in-app inbox ({@code users/{uid}/notifications/{id}}). Immutable.
 *
 * <p>Design: the title and body are <b>prepared strings</b> written into the document by whoever
 * makes the status change (spec section 7). They are produced from a {@code StatusNotice} and the
 * string resources by a {@code NoticeTexts} implementation, so the inbox simply shows what is stored
 * and old entries never depend on today's resources.
 */
public final class BuyerNotification {

    /** Id of a notification that has not been saved yet. */
    public static final String NEW_ID = "new";

    private final String id;
    private final String title;
    private final String body;
    private final String orderId;
    private final boolean read;
    private final Instant createdAt;

    private BuyerNotification(String id, String title, String body, String orderId, boolean read,
            Instant createdAt) {
        this.id = ModelValidation.id(id, "id");
        this.title = Objects.requireNonNull(title, "title");
        this.body = Objects.requireNonNull(body, "body");
        this.orderId = orderId;
        this.read = read;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        if (title.isBlank()) {
            throw new IllegalArgumentException("title must not be blank");
        }
    }

    /**
     * Creates an unread notification for an order.
     *
     * @param title the headline, required, not blank
     * @param body the detail line, required (may be empty)
     * @param orderId the order it is about, required (tapping it opens the tracking screen)
     * @param createdAt when, required
     * @return a new unread notification with id {@link #NEW_ID}
     */
    @NonNull
    public static BuyerNotification forOrder(@NonNull String title, @NonNull String body,
            @NonNull String orderId, @NonNull Instant createdAt) {
        return new BuyerNotification(NEW_ID, title, body, Objects.requireNonNull(orderId, "orderId"), false,
                createdAt);
    }

    /**
     * Rebuilds a saved notification (used by data mappers and fakes).
     *
     * @param id the document id
     * @param title the headline
     * @param body the detail line
     * @param orderId the order, or null
     * @param read whether the buyer has read it
     * @param createdAt when it was created
     * @return the notification
     */
    @NonNull
    public static BuyerNotification restore(@NonNull String id, @NonNull String title, @NonNull String body,
            @Nullable String orderId, boolean read, @NonNull Instant createdAt) {
        return new BuyerNotification(id, title, body, orderId, read, createdAt);
    }

    /**
     * Returns a copy with another id, used after saving.
     *
     * @param value the id, required
     * @return a new notification
     */
    @NonNull
    public BuyerNotification withId(@NonNull String value) {
        return new BuyerNotification(value, title, body, orderId, read, createdAt);
    }

    /**
     * Returns a copy marked as read.
     *
     * @return a new notification with {@link #isRead()} true
     */
    @NonNull
    public BuyerNotification asRead() {
        return new BuyerNotification(id, title, body, orderId, true, createdAt);
    }

    /**
     * Returns the document id.
     *
     * @return the id, or {@link #NEW_ID}
     */
    @NonNull
    public String getId() {
        return id;
    }

    /**
     * Returns the headline.
     *
     * @return for example "Station said yes"
     */
    @NonNull
    public String getTitle() {
        return title;
    }

    /**
     * Returns the detail line.
     *
     * @return the body text, may be empty
     */
    @NonNull
    public String getBody() {
        return body;
    }

    /**
     * Returns the order the notification is about.
     *
     * @return the order id, or null
     */
    @Nullable
    public String getOrderId() {
        return orderId;
    }

    /**
     * Tells whether the buyer has read it.
     *
     * @return true when read
     */
    public boolean isRead() {
        return read;
    }

    /**
     * Returns when it was created.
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
        if (!(o instanceof BuyerNotification)) {
            return false;
        }
        BuyerNotification other = (BuyerNotification) o;
        return id.equals(other.id) && title.equals(other.title) && body.equals(other.body)
                && Objects.equals(orderId, other.orderId) && read == other.read && createdAt.equals(other.createdAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title, body, orderId, read, createdAt);
    }

    @Override
    public String toString() {
        return "BuyerNotification{" + id + " " + title + (read ? " read" : " unread") + " order=" + orderId + '}';
    }
}
