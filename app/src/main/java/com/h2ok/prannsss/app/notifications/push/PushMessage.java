package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.OrderStatus;

import java.util.Objects;

/** A parsed push message. Immutable. Only the kind and the order id are certain; the rest may be missing. */
public final class PushMessage {

    private final PushKind kind;
    private final String orderId;
    private final String orderNumber;
    private final OrderStatus status;
    private final String customerName;
    private final String title;
    private final String body;

    /**
     * Creates a message.
     *
     * @param kind the kind, required
     * @param orderId the order it is about, required
     * @param orderNumber the order number such as WR-0142, or null
     * @param status the order status, or null (always set for {@link PushKind#ORDER_STATUS})
     * @param customerName the buyer's name for owner kinds, or null
     * @param title the headline to show, or null to use the app's own words
     * @param body the detail text to show, or null to use the app's own words
     */
    public PushMessage(@NonNull PushKind kind, @NonNull String orderId, @Nullable String orderNumber,
            @Nullable OrderStatus status, @Nullable String customerName, @Nullable String title,
            @Nullable String body) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.orderId = Objects.requireNonNull(orderId, "orderId");
        this.orderNumber = orderNumber;
        this.status = status;
        this.customerName = customerName;
        this.title = title;
        this.body = body;
    }

    /**
     * Returns the kind.
     *
     * @return the kind
     */
    @NonNull
    public PushKind getKind() {
        return kind;
    }

    /**
     * Returns the order the message is about.
     *
     * @return the order id
     */
    @NonNull
    public String getOrderId() {
        return orderId;
    }

    /**
     * Returns the order number.
     *
     * @return for example WR-0142, or null
     */
    @Nullable
    public String getOrderNumber() {
        return orderNumber;
    }

    /**
     * Returns the order status.
     *
     * @return the status, or null for owner kinds that carry none
     */
    @Nullable
    public OrderStatus getStatus() {
        return status;
    }

    /**
     * Returns the buyer's name.
     *
     * @return the name, or null
     */
    @Nullable
    public String getCustomerName() {
        return customerName;
    }

    /**
     * Returns the headline sent by the worker.
     *
     * @return the title, or null
     */
    @Nullable
    public String getTitle() {
        return title;
    }

    /**
     * Returns the detail text sent by the worker.
     *
     * @return the body, or null
     */
    @Nullable
    public String getBody() {
        return body;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PushMessage)) {
            return false;
        }
        PushMessage other = (PushMessage) o;
        return kind == other.kind && orderId.equals(other.orderId)
                && Objects.equals(orderNumber, other.orderNumber) && status == other.status
                && Objects.equals(customerName, other.customerName) && Objects.equals(title, other.title)
                && Objects.equals(body, other.body);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, orderId, orderNumber, status, customerName, title, body);
    }

    @NonNull
    @Override
    public String toString() {
        return "PushMessage{" + kind + " " + orderId + " " + status + "}";
    }
}
