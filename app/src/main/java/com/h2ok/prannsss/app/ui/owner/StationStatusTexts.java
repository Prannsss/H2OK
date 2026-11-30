package com.h2ok.prannsss.app.ui.owner;

import android.content.Context;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.R;

import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Objects;

/** Words for the next change of the station status, shared by the owner and buyer screens. */
public final class StationStatusTexts {

    private StationStatusTexts() {
    }

    /**
     * Describes the next change, for example "Closes at 5:00 PM".
     *
     * @param context supplies the strings
     * @param status the live status
     * @return the sentence
     */
    @NonNull
    public static String nextChange(@NonNull Context context, @NonNull StationStatusUi status) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(status, "status");
        LocalTime time = status.getChangeTime();
        String formatted = time == null ? "" : TimeFormats.format(time);
        switch (status.getChange()) {
            case CLOSES:
                return context.getString(R.string.owner_next_closes, formatted);
            case BREAK_STARTS:
                return context.getString(R.string.owner_next_break_starts, formatted);
            case REOPENS:
                return context.getString(R.string.owner_next_reopens, formatted);
            case OPENS:
                if (status.getDaysAhead() == 0) {
                    return context.getString(R.string.owner_next_opens_today, formatted);
                }
                if (status.getDaysAhead() == 1) {
                    return context.getString(R.string.owner_next_opens_tomorrow, formatted);
                }
                return context.getString(R.string.owner_next_opens_day,
                        status.getChangeDay().getDisplayName(TextStyle.FULL, Locale.ENGLISH),
                        formatted);
            case NONE:
            default:
                return context.getString(R.string.owner_next_none);
        }
    }
}
