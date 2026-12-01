package com.h2ok.prannsss.app.ui.buyer.orders;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.order.SlotRules;
import com.h2ok.prannsss.app.ui.components.StatusChip;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/** The words and colors a buyer sees for an order: status labels, payment text, dates and times. */
public final class BuyerOrderLabels {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH);

    private BuyerOrderLabels() {
    }

    /**
     * Returns the buyer's label of the order's status (spec section 5).
     *
     * @param order the order, required
     * @return the string resource
     */
    @StringRes
    public static int statusLabel(@NonNull Order order) {
        return statusLabel(order.getStatus(), order.getFulfilment());
    }

    /**
     * Returns the buyer's label of a status.
     *
     * @param status the status, required
     * @param fulfilment how the order is received, required
     * @return the string resource
     */
    @StringRes
    public static int statusLabel(@NonNull OrderStatus status, @NonNull Fulfilment fulfilment) {
        switch (Objects.requireNonNull(status, "status")) {
            case PENDING:
                return R.string.buyer_status_pending;
            case ACCEPTED:
                return R.string.buyer_status_accepted;
            case PREPARING:
                return R.string.buyer_status_preparing;
            case OUT_FOR_DELIVERY:
                return R.string.buyer_status_out_for_delivery;
            case READY_FOR_PICKUP:
                return R.string.buyer_status_ready_for_pickup;
            case COMPLETED:
                return Objects.requireNonNull(fulfilment, "fulfilment") == Fulfilment.PICKUP
                        ? R.string.buyer_status_completed_pickup : R.string.buyer_status_completed;
            case CANCELLED:
                return R.string.buyer_status_cancelled;
            case DECLINED:
                return R.string.buyer_status_declined;
            case VOIDED:
            default:
                return R.string.buyer_status_voided;
        }
    }

    /**
     * Returns the chip color for a status (spec section 8.1).
     *
     * @param status the status, required
     * @return the tone
     */
    @NonNull
    public static StatusChip.Tone tone(@NonNull OrderStatus status) {
        switch (Objects.requireNonNull(status, "status")) {
            case PENDING:
                return StatusChip.Tone.PRIMARY;
            case ACCEPTED:
            case PREPARING:
                return StatusChip.Tone.SECONDARY;
            case OUT_FOR_DELIVERY:
            case READY_FOR_PICKUP:
                return StatusChip.Tone.TERTIARY;
            case COMPLETED:
                return StatusChip.Tone.SUCCESS;
            case DECLINED:
            case VOIDED:
                return StatusChip.Tone.ERROR;
            case CANCELLED:
            default:
                return StatusChip.Tone.NEUTRAL;
        }
    }

    /**
     * Returns the name of the way the order is received.
     *
     * @param fulfilment the fulfilment, required
     * @return the string resource
     */
    @StringRes
    public static int fulfilmentLabel(@NonNull Fulfilment fulfilment) {
        switch (Objects.requireNonNull(fulfilment, "fulfilment")) {
            case PICKUP:
                return R.string.buyer_fulfilment_pickup;
            case DELIVERY:
                return R.string.buyer_fulfilment_delivery;
            case FETCH_REFILL:
            default:
                return R.string.buyer_fulfilment_fetch;
        }
    }

    /**
     * Returns the name of a payment method.
     *
     * @param method the method, required
     * @return the string resource
     */
    @StringRes
    public static int paymentMethodLabel(@NonNull PaymentMethod method) {
        switch (Objects.requireNonNull(method, "method")) {
            case CASH:
                return R.string.buyer_payment_cash;
            case GCASH:
                return R.string.buyer_payment_gcash;
            case MAYA:
                return R.string.buyer_payment_maya;
            case UTANG:
            default:
                return R.string.buyer_payment_utang;
        }
    }

    /**
     * Returns the words for the payment status, "Refunded (demo)" for a cancelled or declined
     * demo e-wallet order.
     *
     * @param order the order, required
     * @return the string resource
     */
    @StringRes
    public static int paymentStatusLabel(@NonNull Order order) {
        if (order.isRefundedDemo()) {
            return R.string.buyer_payment_refunded_demo;
        }
        switch (order.getPaymentStatus()) {
            case PAID:
                return R.string.buyer_payment_status_paid;
            case ON_CREDIT:
                return R.string.buyer_payment_status_on_credit;
            case PROCESSING:
                return R.string.buyer_payment_status_processing;
            case UNPAID:
            default:
                return R.string.buyer_payment_status_unpaid;
        }
    }

    /**
     * Returns the chip color for the payment status.
     *
     * @param order the order, required
     * @return the tone
     */
    @NonNull
    public static StatusChip.Tone paymentTone(@NonNull Order order) {
        if (order.isRefundedDemo()) {
            return StatusChip.Tone.WARNING;
        }
        return order.getPaymentStatus() == PaymentStatus.UNPAID
                || order.getPaymentStatus() == PaymentStatus.PROCESSING
                ? StatusChip.Tone.NEUTRAL : StatusChip.Tone.SUCCESS;
    }

    /**
     * Formats the date an order was placed, in the station's time zone.
     *
     * @param at the moment, required
     * @return text like {@code Nov 30, 2026}
     */
    @NonNull
    public static String date(@NonNull Instant at) {
        return DATE.format(at.atZone(SlotRules.STATION_ZONE));
    }

    /**
     * Formats a status time: just the time for today, otherwise the date and the time.
     *
     * @param at the moment, required
     * @param now the current moment, required
     * @return text like {@code 9:05 AM} or {@code Nov 29, 9:05 AM}
     */
    @NonNull
    public static String statusTime(@NonNull Instant at, @NonNull Instant now) {
        ZonedDateTime when = at.atZone(SlotRules.STATION_ZONE);
        ZonedDateTime today = now.atZone(SlotRules.STATION_ZONE);
        if (when.toLocalDate().equals(today.toLocalDate())) {
            return TIME.format(when);
        }
        return DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.ENGLISH).format(when);
    }

    /**
     * Describes the delivery window of an order, for example "Today, 10:00 AM to 12:00 PM".
     *
     * @param context supplies the strings
     * @param order the order, required
     * @param now the current moment, required
     * @return the text, or null when the order has no slot (pickup)
     */
    @Nullable
    public static String slotWindow(@NonNull Context context, @NonNull Order order,
            @NonNull Instant now) {
        Instant start = order.getSlotStart();
        Instant end = order.getSlotEnd();
        if (start == null || end == null) {
            return null;
        }
        ZonedDateTime from = start.atZone(SlotRules.STATION_ZONE);
        LocalDate today = now.atZone(SlotRules.STATION_ZONE).toLocalDate();
        String day;
        if (from.toLocalDate().equals(today)) {
            day = context.getString(R.string.buyer_day_today);
        } else if (from.toLocalDate().equals(today.plusDays(1))) {
            day = context.getString(R.string.buyer_day_tomorrow);
        } else {
            day = SHORT_DATE.format(from);
        }
        LocalTime to = end.atZone(SlotRules.STATION_ZONE).toLocalTime();
        return context.getString(R.string.buyer_slot_window, day, TIME.format(from),
                TIME.format(to));
    }
}
