package com.h2ok.prannsss.app.ui.buyer.schedules;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Objects;

/** The loaded Schedules tab: the cards and how many schedules are on or paused. Immutable. */
public final class SchedulesContent {

    private final List<ScheduleCardModel> cards;
    private final int activeCount;
    private final int pausedCount;

    /**
     * Creates the content; the counts are worked out from the cards.
     *
     * @param cards the schedule cards, newest first
     */
    public SchedulesContent(@NonNull List<ScheduleCardModel> cards) {
        this.cards = List.copyOf(Objects.requireNonNull(cards, "cards"));
        int active = 0;
        for (ScheduleCardModel card : this.cards) {
            if (card.getSchedule().isActive()) {
                active++;
            }
        }
        this.activeCount = active;
        this.pausedCount = this.cards.size() - active;
    }

    /** Returns the cards. */
    @NonNull
    public List<ScheduleCardModel> getCards() {
        return cards;
    }

    /** Returns how many schedules are on. */
    public int getActiveCount() {
        return activeCount;
    }

    /** Returns how many schedules are paused. */
    public int getPausedCount() {
        return pausedCount;
    }

    /** Returns true when the buyer has no schedule. */
    public boolean isEmpty() {
        return cards.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof SchedulesContent && cards.equals(((SchedulesContent) o).cards));
    }

    @Override
    public int hashCode() {
        return cards.hashCode();
    }

    @NonNull
    @Override
    public String toString() {
        return "SchedulesContent{" + activeCount + " active, " + pausedCount + " paused}";
    }
}
