package com.h2ok.prannsss.app.ui.owner.orders;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/**
 * Something the order screens must do once: show a message, or open a sheet for an order.
 * Immutable.
 */
public final class OrderEvent {

    private final OrderNotice notice;
    private final OrderSheetKind sheet;
    private final String orderId;

    private OrderEvent(@Nullable OrderNotice notice, @Nullable OrderSheetKind sheet,
            @Nullable String orderId) {
        this.notice = notice;
        this.sheet = sheet;
        this.orderId = orderId;
    }

    /**
     * Creates an event that shows a message.
     *
     * @param notice the message, required
     * @return the event
     */
    @NonNull
    public static OrderEvent showing(@NonNull OrderNotice notice) {
        return new OrderEvent(Objects.requireNonNull(notice, "notice"), null, null);
    }

    /**
     * Creates an event that opens a sheet.
     *
     * @param sheet which sheet, required
     * @param orderId the order the sheet works on, required
     * @return the event
     */
    @NonNull
    public static OrderEvent opening(@NonNull OrderSheetKind sheet, @NonNull String orderId) {
        return new OrderEvent(null, Objects.requireNonNull(sheet, "sheet"),
                Objects.requireNonNull(orderId, "orderId"));
    }

    /**
     * Returns the message to show.
     *
     * @return the message, or null when the event opens a sheet
     */
    @Nullable
    public OrderNotice getNotice() {
        return notice;
    }

    /**
     * Returns the sheet to open.
     *
     * @return the sheet, or null when the event shows a message
     */
    @Nullable
    public OrderSheetKind getSheet() {
        return sheet;
    }

    /**
     * Returns the order the sheet works on.
     *
     * @return the order id, or null when the event shows a message
     */
    @Nullable
    public String getOrderId() {
        return orderId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrderEvent)) {
            return false;
        }
        OrderEvent other = (OrderEvent) o;
        return Objects.equals(notice, other.notice) && sheet == other.sheet
                && Objects.equals(orderId, other.orderId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(notice, sheet, orderId);
    }

    @NonNull
    @Override
    public String toString() {
        return notice != null ? "OrderEvent{" + notice + '}'
                : "OrderEvent{open " + sheet + ' ' + orderId + '}';
    }
}
