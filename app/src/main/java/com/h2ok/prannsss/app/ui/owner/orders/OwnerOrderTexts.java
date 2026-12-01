package com.h2ok.prannsss.app.ui.owner.orders;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.order.OrderAction;
import com.h2ok.prannsss.app.ui.buyer.orders.BuyerOrderLabels;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.core.AppError;

import java.time.Instant;
import java.util.Objects;

/** The words the owner sees on the order screens. Pure lookups from enums to string resources. */
public final class OwnerOrderTexts {

    private OwnerOrderTexts() {
    }

    /**
     * Returns the text of a message such as "WR-0043 accepted".
     *
     * @param context supplies the strings
     * @param notice the message, required
     * @return the text
     */
    @NonNull
    public static String notice(@NonNull Context context, @NonNull OrderNotice notice) {
        Objects.requireNonNull(context, "context");
        String number = Objects.requireNonNull(notice, "notice").getOrderNumber();
        switch (notice.getKind()) {
            case ACCEPTED:
                return context.getString(R.string.owner_orders_notice_accepted, number);
            case PREPARING:
                return context.getString(R.string.owner_orders_notice_preparing, number);
            case OUT_FOR_DELIVERY:
                return context.getString(R.string.owner_orders_notice_out, number);
            case READY_FOR_PICKUP:
                return context.getString(R.string.owner_orders_notice_ready, number);
            case COMPLETED:
                return context.getString(R.string.owner_orders_notice_completed, number);
            case DECLINED:
                return context.getString(R.string.owner_orders_notice_declined, number);
            case VOIDED:
                return context.getString(R.string.owner_orders_notice_voided, number);
            case RIDER_NOTE_SAVED:
                return context.getString(R.string.owner_orders_notice_rider_saved);
            case NEEDS_INTERNET:
                return context.getString(ErrorMessages.messageFor(AppError.Kind.NETWORK));
            case STALE:
                return context.getString(R.string.owner_orders_notice_stale);
            case CREDIT_REFUSED:
                return context.getString(R.string.owner_orders_notice_credit_refused);
            case FAILED:
            default:
                return context.getString(ErrorMessages.messageFor(AppError.Kind.UNKNOWN));
        }
    }

    /**
     * Returns the label of an action button.
     *
     * @param action the action, required
     * @return the string resource
     */
    @StringRes
    public static int actionLabel(@NonNull OrderAction action) {
        switch (Objects.requireNonNull(action, "action")) {
            case ACCEPT:
                return R.string.owner_orders_action_accept;
            case DECLINE:
                return R.string.owner_orders_action_decline;
            case START_PREPARING:
                return R.string.owner_orders_action_start_preparing;
            case OUT_FOR_DELIVERY:
                return R.string.owner_orders_action_out_for_delivery;
            case READY_FOR_PICKUP:
                return R.string.owner_orders_action_ready_for_pickup;
            case COMPLETE:
                return R.string.owner_orders_action_complete;
            case VOID:
            default:
                return R.string.owner_orders_action_void;
        }
    }

    /**
     * Returns the owner's name of a status, used on the status chip.
     *
     * @param status the status, required
     * @return the string resource
     */
    @StringRes
    public static int statusLabel(@NonNull OrderStatus status) {
        switch (Objects.requireNonNull(status, "status")) {
            case PENDING:
                return R.string.owner_orders_status_pending;
            case ACCEPTED:
                return R.string.owner_orders_status_accepted;
            case PREPARING:
                return R.string.owner_orders_status_preparing;
            case OUT_FOR_DELIVERY:
                return R.string.owner_orders_status_out_for_delivery;
            case READY_FOR_PICKUP:
                return R.string.owner_orders_status_ready_for_pickup;
            case COMPLETED:
                return R.string.owner_orders_status_completed;
            case CANCELLED:
                return R.string.owner_orders_status_cancelled;
            case DECLINED:
                return R.string.owner_orders_status_declined;
            case VOIDED:
            default:
                return R.string.owner_orders_status_voided;
        }
    }

    /**
     * Returns the name of a step on the order timeline.
     *
     * @param status the status of the step, required
     * @return the string resource
     */
    @StringRes
    public static int timelineLabel(@NonNull OrderStatus status) {
        return Objects.requireNonNull(status, "status") == OrderStatus.PENDING
                ? R.string.owner_orders_timeline_placed : statusLabel(status);
    }

    /**
     * Returns the short name of a payment method.
     *
     * @param method the method, required
     * @return the string resource
     */
    @StringRes
    public static int paymentMethodLabel(@NonNull PaymentMethod method) {
        switch (Objects.requireNonNull(method, "method")) {
            case CASH:
                return R.string.owner_orders_pay_cash;
            case GCASH:
                return R.string.owner_orders_pay_gcash;
            case MAYA:
                return R.string.owner_orders_pay_maya;
            case UTANG:
            default:
                return R.string.owner_orders_pay_utang;
        }
    }

    /**
     * Returns the payment status: Paid, Unpaid, On utang, or Refunded (demo).
     *
     * @param order the order, required
     * @return the string resource
     */
    @StringRes
    public static int paymentStatusLabel(@NonNull Order order) {
        if (Objects.requireNonNull(order, "order").isRefundedDemo()) {
            return R.string.owner_orders_pay_refunded_demo;
        }
        switch (order.getPaymentStatus()) {
            case PAID:
                return R.string.owner_orders_pay_paid;
            case ON_CREDIT:
                return R.string.owner_orders_pay_on_utang;
            case PROCESSING:
                return R.string.owner_orders_pay_processing;
            case UNPAID:
            default:
                return R.string.owner_orders_pay_unpaid;
        }
    }

    /**
     * Returns the text of the payment chip, for example {@code Cash · Unpaid}.
     *
     * @param context supplies the strings
     * @param order the order, required
     * @return the text
     */
    @NonNull
    public static String paymentChip(@NonNull Context context, @NonNull Order order) {
        return context.getString(R.string.owner_orders_pay_chip,
                context.getString(paymentMethodLabel(order.getPaymentMethod())),
                context.getString(paymentStatusLabel(order)));
    }

    /**
     * Returns the reason label shown on the decline chips and in the detail.
     *
     * @param reason the reason, required
     * @return the string resource
     */
    @StringRes
    public static int declineReasonLabel(@NonNull DeclineReason reason) {
        switch (Objects.requireNonNull(reason, "reason")) {
            case OUT_OF_STOCK:
                return R.string.owner_orders_decline_out_of_stock;
            case NO_RIDER:
                return R.string.owner_orders_decline_no_rider;
            case OUTSIDE_AREA:
                return R.string.owner_orders_decline_outside_area;
            case STATION_CLOSED:
                return R.string.owner_orders_decline_closed;
            case OTHER:
            default:
                return R.string.owner_orders_decline_other;
        }
    }

    /**
     * Returns the void reason label.
     *
     * @param reason the reason, required
     * @return the string resource
     */
    @StringRes
    public static int voidReasonLabel(@NonNull VoidReason reason) {
        switch (Objects.requireNonNull(reason, "reason")) {
            case WRONG_ITEM:
                return R.string.sales_void_reason_wrong_item;
            case WRONG_AMOUNT:
                return R.string.sales_void_reason_wrong_amount;
            case CUSTOMER_RETURNED:
                return R.string.sales_void_reason_customer_returned;
            case OTHER:
            default:
                return R.string.sales_void_reason_other;
        }
    }

    /**
     * Returns the label of an overflow menu entry.
     *
     * @param item the entry, required
     * @param order the order, required (the rider note entry says Add or Change)
     * @return the string resource
     */
    @StringRes
    public static int overflowLabel(@NonNull OrderDetail.Overflow item, @NonNull Order order) {
        switch (Objects.requireNonNull(item, "item")) {
            case RIDER_NOTE:
                return order.getRiderNote() == null || order.getRiderNote().isBlank()
                        ? R.string.owner_orders_menu_add_rider_note
                        : R.string.owner_orders_menu_edit_rider_note;
            case DECLINE:
                return R.string.owner_orders_action_decline;
            case VOID:
            default:
                return R.string.owner_orders_action_void;
        }
    }

    /**
     * Describes how and when the order is received, for example
     * {@code Delivery · Today, 10:00 AM to 12:00 PM} or {@code Pickup at the station}.
     *
     * @param context supplies the strings
     * @param order the order, required
     * @param now the current moment, required
     * @return the text
     */
    @NonNull
    public static String whenText(@NonNull Context context, @NonNull Order order,
            @NonNull Instant now) {
        String how = context.getString(BuyerOrderLabels.fulfilmentLabel(order.getFulfilment()));
        String slot = BuyerOrderLabels.slotWindow(context, order, now);
        return slot == null ? how : context.getString(R.string.owner_orders_when, how, slot);
    }

    /**
     * Returns the landmark of the delivery address.
     *
     * @param order the order, required
     * @return the landmark, or null when the order has no address or no landmark
     */
    @Nullable
    public static String landmark(@NonNull Order order) {
        if (order.getDeliveryAddress() == null) {
            return null;
        }
        String landmark = order.getDeliveryAddress().getLandmark();
        return landmark == null || landmark.isBlank() ? null : landmark.trim();
    }
}
