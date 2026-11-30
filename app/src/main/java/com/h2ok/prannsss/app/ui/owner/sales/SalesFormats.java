package com.h2ok.prannsss.app.ui.owner.sales;

import androidx.annotation.NonNull;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/** Formats the dates and times shown on receipts and in the sales list. */
public final class SalesFormats {

    /** The station's time zone: every sale time is shown in Philippine time. */
    public static final ZoneId ZONE = ZoneId.of("Asia/Manila");

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private SalesFormats() {
    }

    /**
     * Formats a moment as date and time, such as {@code Nov 30, 2026 · 4:05 PM}.
     *
     * @param at the moment
     * @param zone the zone to show it in
     * @return the text
     */
    @NonNull
    public static String dateTime(@NonNull Instant at, @NonNull ZoneId zone) {
        return DATE_TIME.format(Objects.requireNonNull(at, "at").atZone(zone));
    }

    /**
     * Formats a moment as a time of day, such as {@code 4:05 PM}.
     *
     * @param at the moment
     * @param zone the zone to show it in
     * @return the text
     */
    @NonNull
    public static String time(@NonNull Instant at, @NonNull ZoneId zone) {
        return TIME.format(Objects.requireNonNull(at, "at").atZone(zone));
    }
}
