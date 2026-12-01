package com.h2ok.prannsss.app.ui.buyer.schedules;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.ui.owner.TimeFormats;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/** Turns the parts of a schedule into display text. Stateless. */
public final class ScheduleTexts {

    private static final String LIST_SEPARATOR = ", ";
    private static final String WINDOW_SEPARATOR = " – ";

    private ScheduleTexts() {
    }

    /** Returns for example "Mon, Thu", in week order. */
    @NonNull
    public static String days(@NonNull Set<DayOfWeek> days) {
        StringBuilder text = new StringBuilder();
        for (DayOfWeek day : new TreeSet<>(Objects.requireNonNull(days, "days"))) {
            if (text.length() > 0) {
                text.append(LIST_SEPARATOR);
            }
            text.append(shortDay(day));
        }
        return text.toString();
    }

    /** Returns for example "Mon". */
    @NonNull
    public static String shortDay(@NonNull DayOfWeek day) {
        return day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
    }

    /** Returns the text id for "every week" or "every other week". */
    @StringRes
    public static int interval(int intervalWeeks) {
        return intervalWeeks == 1 ? R.string.schedules_every_week : R.string.schedules_every_other_week;
    }

    /** Returns for example "10:00 AM – 12:00 PM". */
    @NonNull
    public static String window(@NonNull DeliverySlot slot) {
        Objects.requireNonNull(slot, "slot");
        return TimeFormats.format(slot.getRange().getStart()) + WINDOW_SEPARATOR
                + TimeFormats.format(slot.getRange().getEnd());
    }

    /** Returns the text id of Delivery or Fetch and Refill. */
    @StringRes
    public static int fulfilment(@NonNull Fulfilment fulfilment) {
        return Objects.requireNonNull(fulfilment, "fulfilment") == Fulfilment.FETCH_REFILL
                ? R.string.order_how_fetch : R.string.order_how_delivery;
    }

    /** Returns the name of a payment method, for example "GCash (demo)". */
    @StringRes
    public static int paymentName(@NonNull PaymentMethod method) {
        switch (Objects.requireNonNull(method, "method")) {
            case GCASH:
                return R.string.order_pay_gcash;
            case MAYA:
                return R.string.order_pay_maya;
            case UTANG:
                return R.string.order_pay_utang;
            default:
                return R.string.order_pay_cash_delivery;
        }
    }

    /** Returns the payment line of a card: demo e-wallets add that the payment is held. */
    @NonNull
    public static String payment(@NonNull Context context, @NonNull PaymentMethod method) {
        String name = context.getString(paymentName(method));
        return method.isDemo() ? context.getString(R.string.schedules_payment_held, name) : name;
    }

    /** Returns "Today", "Tomorrow" or for example "Mon, Dec 7". */
    @NonNull
    public static String date(@NonNull Context context, @NonNull LocalDate date, @NonNull LocalDate today) {
        if (date.equals(today)) {
            return context.getString(R.string.order_date_today);
        }
        if (date.equals(today.plusDays(1))) {
            return context.getString(R.string.order_date_tomorrow);
        }
        return fullDate(context, date);
    }

    /** Returns for example "Thu, Dec 4". */
    @NonNull
    public static String fullDate(@NonNull Context context, @NonNull LocalDate date) {
        return DateTimeFormatter.ofPattern(context.getString(R.string.schedules_date_format), Locale.ENGLISH)
                .format(date);
    }

    /** Returns the second line of an address card: default tag, barangay, city and landmark. */
    @NonNull
    public static String addressDetail(@NonNull Context context, @NonNull Address address) {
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
}
