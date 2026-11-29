package com.h2ok.prannsss.app.ui.owner;

import androidx.annotation.NonNull;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/** Formats times for the owner screens. */
public final class TimeFormats {

    private static final DateTimeFormatter TWELVE_HOUR =
            DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private TimeFormats() {
    }

    /**
     * Formats a time in 12-hour form.
     *
     * @param time the time
     * @return text like {@code 8:00 AM}
     */
    @NonNull
    public static String format(@NonNull LocalTime time) {
        return TWELVE_HOUR.format(Objects.requireNonNull(time, "time"));
    }
}
