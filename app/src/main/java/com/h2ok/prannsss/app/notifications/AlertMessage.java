package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/** One system notification to post. Immutable. */
public final class AlertMessage {

    private final NotificationChannelId channel;
    private final AlertTarget target;
    private final String orderId;
    private final String title;
    private final String body;
    private final int notificationId;

    /**
     * Creates a message.
     *
     * @param channel the channel to post on, required
     * @param target where a tap leads, required
     * @param orderId the order a tap opens, or null for {@link AlertTarget#OWNER_ORDERS}
     * @param title the headline, required
     * @param body the detail line, required
     * @param notificationId a stable id, so a later message about the same thing replaces this one
     */
    public AlertMessage(@NonNull NotificationChannelId channel, @NonNull AlertTarget target,
            @Nullable String orderId, @NonNull String title, @NonNull String body, int notificationId) {
        this.channel = Objects.requireNonNull(channel, "channel");
        this.target = Objects.requireNonNull(target, "target");
        this.orderId = orderId;
        this.title = Objects.requireNonNull(title, "title");
        this.body = Objects.requireNonNull(body, "body");
        this.notificationId = notificationId;
    }

    /**
     * Returns the channel.
     *
     * @return the channel
     */
    @NonNull
    public NotificationChannelId getChannel() {
        return channel;
    }

    /**
     * Returns where a tap leads.
     *
     * @return the target
     */
    @NonNull
    public AlertTarget getTarget() {
        return target;
    }

    /**
     * Returns the order a tap opens.
     *
     * @return the order id, or null
     */
    @Nullable
    public String getOrderId() {
        return orderId;
    }

    /**
     * Returns the headline.
     *
     * @return the title
     */
    @NonNull
    public String getTitle() {
        return title;
    }

    /**
     * Returns the detail line.
     *
     * @return the body
     */
    @NonNull
    public String getBody() {
        return body;
    }

    /**
     * Returns the id used to post and replace the notification.
     *
     * @return the notification id
     */
    public int getNotificationId() {
        return notificationId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof AlertMessage)) {
            return false;
        }
        AlertMessage other = (AlertMessage) o;
        return channel == other.channel && target == other.target && Objects.equals(orderId, other.orderId)
                && title.equals(other.title) && body.equals(other.body) && notificationId == other.notificationId;
    }

    @Override
    public int hashCode() {
        return Objects.hash(channel, target, orderId, title, body, notificationId);
    }

    @NonNull
    @Override
    public String toString() {
        return "AlertMessage{" + target + " " + orderId + " '" + title + "'}";
    }
}
