package com.h2ok.prannsss.app.ui.buyer.schedules;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.schedule.Schedule;

import java.time.LocalDate;
import java.util.Objects;

/** What one schedule card on the Schedules tab shows. Immutable. */
public final class ScheduleCardModel {

    private final Schedule schedule;
    private final String itemsSummary;
    private final LocalDate nextDelivery;
    private final LocalDate skippingDate;
    private final boolean canSkip;

    /**
     * Creates a card model.
     *
     * @param schedule the schedule
     * @param itemsSummary the items in words, for example "3 × Round 5-gal · Purified"
     * @param nextDelivery the next delivery date, or null when paused or none is left
     * @param skippingDate the delivery that is being skipped, or null
     * @param canSkip true when "Skip next" has a delivery to skip
     */
    public ScheduleCardModel(@NonNull Schedule schedule, @NonNull String itemsSummary,
            @Nullable LocalDate nextDelivery, @Nullable LocalDate skippingDate, boolean canSkip) {
        this.schedule = Objects.requireNonNull(schedule, "schedule");
        this.itemsSummary = Objects.requireNonNull(itemsSummary, "itemsSummary");
        this.nextDelivery = nextDelivery;
        this.skippingDate = skippingDate;
        this.canSkip = canSkip;
    }

    /** Returns the schedule. */
    @NonNull
    public Schedule getSchedule() {
        return schedule;
    }

    /** Returns the items in words. */
    @NonNull
    public String getItemsSummary() {
        return itemsSummary;
    }

    /** Returns the next delivery date, or null when the schedule is paused or has none left. */
    @Nullable
    public LocalDate getNextDelivery() {
        return nextDelivery;
    }

    /** Returns the delivery that is being skipped, or null. */
    @Nullable
    public LocalDate getSkippingDate() {
        return skippingDate;
    }

    /** Returns true when "Skip next" has a delivery to skip. */
    public boolean canSkip() {
        return canSkip;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ScheduleCardModel)) {
            return false;
        }
        ScheduleCardModel other = (ScheduleCardModel) o;
        return canSkip == other.canSkip && schedule.equals(other.schedule)
                && itemsSummary.equals(other.itemsSummary)
                && Objects.equals(nextDelivery, other.nextDelivery)
                && Objects.equals(skippingDate, other.skippingDate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(schedule, itemsSummary, nextDelivery, skippingDate, canSkip);
    }

    @NonNull
    @Override
    public String toString() {
        return "ScheduleCardModel{" + schedule.getId() + ", next=" + nextDelivery + ", skipping="
                + skippingDate + '}';
    }
}
