package com.h2ok.prannsss.app.ui.buyer.order;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.order.SlotOption;
import com.h2ok.prannsss.app.ui.owner.TimeFormats;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/** Turns dates, slots, addresses and choices of the new-order screen into display text. */
final class OrderTexts {

    private static final DateTimeFormatter WEEKDAY_DAY = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH);
    private static final DateTimeFormatter FULL_DATE = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH);

    private OrderTexts() {
    }

    /** Returns "Today", "Tomorrow" or for example "Wed 3". */
    @NonNull
    static String dateChip(@NonNull Context context, @NonNull LocalDate date, @NonNull LocalDate today) {
        Objects.requireNonNull(context, "context");
        if (date.equals(today)) {
            return context.getString(R.string.order_date_today);
        }
        if (date.equals(today.plusDays(1))) {
            return context.getString(R.string.order_date_tomorrow);
        }
        return WEEKDAY_DAY.format(Objects.requireNonNull(date, "date"));
    }

    /** Returns "Today", "Tomorrow" or for example "Wed, Dec 2", for the review. */
    @NonNull
    static String dateFull(@NonNull Context context, @NonNull LocalDate date, @NonNull LocalDate today) {
        if (date.equals(today) || date.equals(today.plusDays(1))) {
            return dateChip(context, date, today);
        }
        return FULL_DATE.format(date);
    }

    /** Returns for example "10:00 AM – 12:00 PM". */
    @NonNull
    static String slot(@NonNull SlotOption option) {
        Objects.requireNonNull(option, "option");
        return TimeFormats.format(option.getSlot().getRange().getStart()) + " – "
                + TimeFormats.format(option.getSlot().getRange().getEnd());
    }

    /** Returns the second line of an address card: default tag, barangay, city and landmark. */
    @NonNull
    static String addressDetail(@NonNull Context context, @NonNull Address address) {
        StringBuilder text = new StringBuilder();
        if (address.isDefault()) {
            text.append(context.getString(R.string.order_address_default)).append(" · ");
        }
        text.append(address.getBarangay()).append(", ").append(address.getCity());
        if (!address.getLandmark().isEmpty()) {
            text.append(" · ").append(address.getLandmark());
        }
        return text.toString();
    }

    /** Returns the name of a fulfilment option. */
    @StringRes
    static int fulfilmentName(@NonNull Fulfilment fulfilment) {
        switch (Objects.requireNonNull(fulfilment, "fulfilment")) {
            case DELIVERY:
                return R.string.order_how_delivery;
            case FETCH_REFILL:
                return R.string.order_how_fetch;
            default:
                return R.string.order_how_pickup;
        }
    }

    /** Returns the sentence that explains a fulfilment option. */
    @StringRes
    static int fulfilmentHelp(@NonNull Fulfilment fulfilment) {
        switch (Objects.requireNonNull(fulfilment, "fulfilment")) {
            case DELIVERY:
                return R.string.order_how_delivery_help;
            case FETCH_REFILL:
                return R.string.order_how_fetch_help;
            default:
                return R.string.order_how_pickup_help;
        }
    }

    /** Returns the name of a payment method for the choice list and the review. */
    @StringRes
    static int paymentName(@NonNull PaymentMethod method, @NonNull Fulfilment fulfilment) {
        switch (Objects.requireNonNull(method, "method")) {
            case GCASH:
                return R.string.order_pay_gcash;
            case MAYA:
                return R.string.order_pay_maya;
            case UTANG:
                return R.string.order_pay_utang;
            default:
                return Objects.requireNonNull(fulfilment, "fulfilment") == Fulfilment.PICKUP
                        ? R.string.order_pay_cash_pickup : R.string.order_pay_cash_delivery;
        }
    }
}
