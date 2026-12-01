package com.h2ok.prannsss.app.work;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.schedule.Reminder;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The timing rules of reminder work, kept apart from WorkManager so they can be tested: when the
 * next run is due, how long to wait for it, and when a run came too late to be worth showing.
 */
public final class ReminderTiming {

    /** A reminder shown more than this long after its moment (phone was off) would only confuse. */
    public static final Duration MAX_LATE = Duration.ofHours(6);

    private static final Duration LOOK_BACK = Duration.ofSeconds(1);

    private ReminderTiming() {
    }

    /**
     * Finds when the next reminder run is due.
     *
     * @param batch the reminders for the next moment, as {@code ReminderPlanner.nextBatch} returns them
     * @return that moment, or empty when there is nothing to remind (paused schedules, nothing upcoming)
     */
    @NonNull
    public static Optional<Instant> nextFireAt(@NonNull List<Reminder> batch) {
        Objects.requireNonNull(batch, "batch");
        return batch.isEmpty() ? Optional.empty() : Optional.of(batch.get(0).getRemindAt());
    }

    /**
     * Works out how long WorkManager should wait.
     *
     * @param fireAt the due moment, required
     * @param now the current moment, required
     * @return the wait; zero when the moment has passed
     */
    @NonNull
    public static Duration delay(@NonNull Instant fireAt, @NonNull Instant now) {
        Duration wait = Duration.between(Objects.requireNonNull(now, "now"), Objects.requireNonNull(fireAt, "fireAt"));
        return wait.isNegative() ? Duration.ZERO : wait;
    }

    /**
     * Tells whether a run that was due at {@code fireAt} came too late to show.
     *
     * @param fireAt the due moment, required
     * @param now the current moment, required
     * @return true when more than {@link #MAX_LATE} has passed
     */
    public static boolean isTooLate(@NonNull Instant fireAt, @NonNull Instant now) {
        return Duration.between(Objects.requireNonNull(fireAt, "fireAt"), Objects.requireNonNull(now, "now"))
                .compareTo(MAX_LATE) > 0;
    }

    /**
     * Returns the moment to plan from so that the reminder due at {@code fireAt} is still "upcoming"
     * (the planner drops reminders whose time is not after the moment it is given).
     *
     * @param fireAt the due moment, required
     * @return a moment just before it
     */
    @NonNull
    public static Instant justBefore(@NonNull Instant fireAt) {
        return Objects.requireNonNull(fireAt, "fireAt").minus(LOOK_BACK);
    }
}
