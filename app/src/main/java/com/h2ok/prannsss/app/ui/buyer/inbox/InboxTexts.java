package com.h2ok.prannsss.app.ui.buyer.inbox;

import android.content.Context;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.RelativeAge;
import com.h2ok.prannsss.app.domain.order.SlotRules;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/** Words of the Inbox: the relative time of a notification. */
public final class InboxTexts {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);

    private InboxTexts() {
    }

    /**
     * Describes how long ago a notification arrived.
     *
     * @param context supplies the strings
     * @param at when it arrived, required
     * @param now the current moment, required
     * @return text like {@code Just now}, {@code 5 min ago}, {@code 2 hr ago}, {@code Yesterday} or {@code Nov 29}
     */
    @NonNull
    public static String age(@NonNull Context context, @NonNull Instant at, @NonNull Instant now) {
        Objects.requireNonNull(context, "context");
        RelativeAge age = RelativeAge.of(at, now, SlotRules.STATION_ZONE);
        switch (age.getUnit()) {
            case JUST_NOW:
                return context.getString(R.string.inbox_age_just_now);
            case MINUTES:
                return context.getResources().getQuantityString(R.plurals.inbox_age_minutes,
                        age.getAmount(), age.getAmount());
            case HOURS:
                return context.getResources().getQuantityString(R.plurals.inbox_age_hours,
                        age.getAmount(), age.getAmount());
            case YESTERDAY:
                return context.getString(R.string.inbox_age_yesterday);
            case DATE:
            default:
                return DATE.format(at.atZone(SlotRules.STATION_ZONE));
        }
    }
}
