package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.order.StatusNotice;
import com.h2ok.prannsss.app.domain.schedule.OccurrenceSkip;
import com.h2ok.prannsss.app.domain.schedule.Schedule;

import java.time.LocalDate;
import java.util.List;

/**
 * Repeating-order schedules ({@code schedules/{id}}). A buyer creates, edits, pauses, skips and
 * deletes only their own; the owner reads all active ones (for the order-creation job) but never
 * edits them. Writes must call back when the write is accepted locally, so they work offline.
 *
 * <p>Creating the orders is not done here: see {@code OccurrencePlanner},
 * {@code ScheduleOrderBuilder} and {@link OrderRepository#createScheduledOrder}. Which order ids
 * already exist is taken from the orders the caller observes ({@code ScheduledOrderIds.of}); the
 * create-if-absent in {@code createScheduledOrder} is what guarantees "never twice".
 */
public interface ScheduleRepository {

    /** Id of a schedule that has not been saved yet; same value as {@link Schedule#NEW_ID}. */
    String NEW_ID = Schedule.NEW_ID;

    /**
     * Observes the buyer's own schedules, live, active and paused, newest first.
     *
     * @param buyerUid the buyer's Firebase uid, required (the rules need this filter)
     * @return the schedules; empty when there are none
     */
    @NonNull
    LiveData<Result<List<Schedule>>> observeMySchedules(@NonNull String buyerUid);

    /**
     * Observes every active schedule of every buyer, live. For the owner's job; a buyer is refused by
     * the rules.
     *
     * @return the active schedules
     */
    @NonNull
    LiveData<Result<List<Schedule>>> observeAllActive();

    /**
     * Saves a schedule. With id {@link #NEW_ID} it creates one (the implementation generates the id
     * and sets {@code createdAt} and {@code updatedAt}); otherwise it replaces the stored schedule
     * with the same id and updates {@code updatedAt}. The schedule's buyer must be the signed-in user.
     *
     * @param schedule the schedule to save, required
     * @param callback receives the saved schedule (real id) or an error
     */
    void save(@NonNull Schedule schedule, @NonNull Callback<Schedule> callback);

    /**
     * Turns a schedule on or off (pause and resume).
     *
     * @param id the schedule id, required
     * @param active false to pause
     * @param callback receives success, or {@code NOT_FOUND}
     */
    void setActive(@NonNull String id, boolean active, @NonNull Callback<Void> callback);

    /**
     * Sets or clears the one delivery date to leave out ("Skip next"). Compute the date with
     * {@code Schedule#skippingNext} or {@code Recurrence.nextSkippableDate}.
     *
     * @param id the schedule id, required
     * @param skipDate the date to skip, or null to clear the skip
     * @param callback receives success, or {@code NOT_FOUND}
     */
    void setSkipDate(@NonNull String id, @Nullable LocalDate skipDate,
            @NonNull Callback<Void> callback);

    /**
     * Deletes a schedule. Orders already created from it stay.
     *
     * @param id the schedule id, required
     * @param callback receives success (also when it was already gone) or an error
     */
    void delete(@NonNull String id, @NonNull Callback<Void> callback);

    /**
     * Writes the "your delivery was skipped" note into the buyer's inbox, create-if-absent with the
     * fixed id {@link OccurrenceSkip#getNotificationId()}, so that running the job again leaves one
     * note. The note text is {@code notice.toNotification(texts, now).withId(skip.getNotificationId())}
     * where the notice is {@code StatusNotice.skipped(skip)}.
     *
     * <p>The default implementation fails with {@code UNKNOWN}; real implementations override it.
     *
     * @param skip the skipped delivery, required (its schedule's buyer gets the note)
     * @param notice the message from {@code StatusNotice.skipped(skip)}, required
     * @param callback receives true when the note was written, false when it already existed
     */
    default void recordSkip(@NonNull OccurrenceSkip skip, @NonNull StatusNotice notice,
            @NonNull Callback<Boolean> callback) {
        callback.onResult(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "recordSkip is not supported")));
    }
}
