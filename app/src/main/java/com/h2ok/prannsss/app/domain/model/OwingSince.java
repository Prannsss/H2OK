package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.util.Objects;

/**
 * The rule for a customer's "owing since" time: it is the moment the balance last went from 0 to
 * above 0. It is set at that moment, kept while the balance stays above 0, and cleared when the
 * balance returns to 0 (or below).
 */
public final class OwingSince {

    private OwingSince() {
    }

    /**
     * Works out the owing-since time after a balance change.
     *
     * @param current the time kept so far, or null
     * @param oldBalanceCentavos the balance before the change
     * @param newBalanceCentavos the balance after the change
     * @param now when the change happened
     * @return {@code now} when the balance rose from 0 (or less) to above 0, null when the new
     *         balance is 0 or less, otherwise {@code current}
     */
    @Nullable
    public static Instant next(@Nullable Instant current, long oldBalanceCentavos, long newBalanceCentavos,
            @NonNull Instant now) {
        Objects.requireNonNull(now, "now");
        if (newBalanceCentavos <= 0) {
            return null;
        }
        if (oldBalanceCentavos <= 0) {
            return now;
        }
        return current;
    }
}
