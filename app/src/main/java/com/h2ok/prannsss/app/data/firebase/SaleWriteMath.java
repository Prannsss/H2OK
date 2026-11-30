package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.StockMovement;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure calculations behind the Firestore sale and void batches, kept free of Firestore types so
 * they can be unit tested: how much each inventory item changes, which numbers the counter hands
 * out, and where "today" starts and ends.
 */
final class SaleWriteMath {

    /** A half-open time range {@code [start, end)}. */
    static final class DayRange {

        private final Instant start;
        private final Instant end;

        private DayRange(Instant start, Instant end) {
            this.start = start;
            this.end = end;
        }

        @NonNull
        Instant getStart() {
            return start;
        }

        @NonNull
        Instant getEnd() {
            return end;
        }
    }

    /** The number a counter transaction hands out and the value to store back. */
    static final class NumberTake {

        private final int number;
        private final long nextToStore;

        private NumberTake(int number, long nextToStore) {
            this.number = number;
            this.nextToStore = nextToStore;
        }

        /** Returns the order number taken (1, 2, 3...). */
        int getNumber() {
            return number;
        }

        /** Returns the new {@code nextOrderNumber} to write: always {@link #getNumber()} plus one. */
        long getNextToStore() {
            return nextToStore;
        }
    }

    private SaleWriteMath() {
    }

    /**
     * Adds up the stock change per inventory item, in milli-units (negative for a sale, positive
     * for a void), keeping first-seen order. Items whose changes cancel out are kept with 0.
     *
     * @param movements the movements of one sale or void
     * @return item id to net milli-unit change
     */
    @NonNull
    static Map<String, Long> stockDeltas(@NonNull List<StockMovement> movements) {
        Objects.requireNonNull(movements, "movements");
        Map<String, Long> out = new LinkedHashMap<>();
        for (StockMovement m : movements) {
            out.merge(m.getItemId(), m.getQty().getMilli(), Math::addExact);
        }
        return out;
    }

    /**
     * Works out the number to hand out from the stored counter. {@code nextOrderNumber} is the
     * number the next sale takes, so a missing counter hands out 1 and stores 2.
     *
     * @param stored the stored {@code nextOrderNumber}, or null when the counter does not exist
     * @return the number taken and the value to store
     * @throws IllegalArgumentException if the stored value is below 1 or above the int range
     */
    @NonNull
    static NumberTake takeNumber(@Nullable Long stored) {
        long next = stored == null ? 1L : stored;
        if (next < 1L || next >= Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Order counter out of range: " + next);
        }
        return new NumberTake((int) next, next + 1L);
    }

    /**
     * Returns today's range in a zone: from midnight to the next midnight, so a day with a
     * daylight-saving change is still exact.
     *
     * @param zone the station's time zone
     * @param clock gives the current instant
     * @return the half-open range of today
     */
    @NonNull
    static DayRange today(@NonNull ZoneId zone, @NonNull Clock clock) {
        Objects.requireNonNull(zone, "zone");
        ZonedDateTime now = ZonedDateTime.ofInstant(clock.instant(), zone);
        ZonedDateTime start = now.toLocalDate().atStartOfDay(zone);
        return new DayRange(start.toInstant(), start.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant());
    }
}
