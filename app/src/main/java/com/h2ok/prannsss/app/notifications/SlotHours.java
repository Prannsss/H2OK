package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.order.SlotRules;

import java.time.Instant;
import java.time.LocalTime;
import java.util.Locale;
import java.util.Objects;

/** Writes a delivery slot as short hours, such as {@code 10–12}, in the station's time zone. */
public final class SlotHours {

    private static final int HALF_DAY = 12;
    private static final String DASH = "–";
    private static final String DOT = " · ";

    private SlotHours() {
    }

    /**
     * Formats a slot.
     *
     * @param start the slot start, or null
     * @param end the slot end, or null
     * @return for example {@code 10–12} or {@code 1:30–3}; null when either end is missing
     */
    @Nullable
    public static String of(@Nullable Instant start, @Nullable Instant end) {
        if (start == null || end == null) {
            return null;
        }
        return hour(start) + DASH + hour(end);
    }

    /**
     * Joins the parts of a new-order body.
     *
     * @param items the item summary, required
     * @param fulfilment the fulfilment label, required
     * @param hours the slot hours, or null
     * @return for example {@code 3× Round 5-gal · Delivery 10–12}
     */
    @NonNull
    public static String body(@NonNull String items, @NonNull String fulfilment, @Nullable String hours) {
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(fulfilment, "fulfilment");
        String how = hours == null ? fulfilment : fulfilment + " " + hours;
        return items.isEmpty() ? how : items + DOT + how;
    }

    @NonNull
    private static String hour(@NonNull Instant at) {
        LocalTime time = at.atZone(SlotRules.STATION_ZONE).toLocalTime();
        int hour = time.getHour() % HALF_DAY;
        if (hour == 0) {
            hour = HALF_DAY;
        }
        return time.getMinute() == 0 ? String.valueOf(hour)
                : hour + ":" + String.format(Locale.ROOT, "%02d", time.getMinute());
    }
}
