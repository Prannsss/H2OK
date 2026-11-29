package com.h2ok.prannsss.app.ui.owner;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Objects;

/** The live status of the station and what happens next. Immutable. */
public final class StationStatusUi {

    /** What the station is doing right now. */
    public enum State {
        /** Serving customers. */
        OPEN,
        /** Open day, but inside the break. */
        ON_BREAK,
        /** Outside opening hours. */
        CLOSED,
        /** Closed for today by the owner's override. */
        CLOSED_TODAY
    }

    /** The next change of status. */
    public enum Change {
        /** The station closes for the day. */
        CLOSES,
        /** The break starts. */
        BREAK_STARTS,
        /** The break ends and the station reopens. */
        REOPENS,
        /** The station opens. */
        OPENS,
        /** No further change within the next week. */
        NONE
    }

    private final State state;
    private final Change change;
    private final LocalTime changeTime;
    private final DayOfWeek changeDay;
    private final int daysAhead;

    /**
     * Creates a status.
     *
     * @param state the current state
     * @param change the next change
     * @param changeTime the time of the change, null when {@code change} is NONE
     * @param changeDay the weekday of the change, null when {@code change} is NONE
     * @param daysAhead how many days from today the change happens (0 for today)
     */
    public StationStatusUi(@NonNull State state, @NonNull Change change,
            @Nullable LocalTime changeTime, @Nullable DayOfWeek changeDay, int daysAhead) {
        this.state = Objects.requireNonNull(state, "state");
        this.change = Objects.requireNonNull(change, "change");
        if (change != Change.NONE && (changeTime == null || changeDay == null)) {
            throw new IllegalArgumentException("A change needs a time and a day");
        }
        this.changeTime = changeTime;
        this.changeDay = changeDay;
        this.daysAhead = daysAhead;
    }

    /** Returns the current state. */
    @NonNull
    public State getState() {
        return state;
    }

    /** Returns the next change. */
    @NonNull
    public Change getChange() {
        return change;
    }

    /** Returns the time of the next change, or null when there is none. */
    @Nullable
    public LocalTime getChangeTime() {
        return changeTime;
    }

    /** Returns the weekday of the next change, or null when there is none. */
    @Nullable
    public DayOfWeek getChangeDay() {
        return changeDay;
    }

    /** Returns how many days from today the next change happens. */
    public int getDaysAhead() {
        return daysAhead;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof StationStatusUi)) {
            return false;
        }
        StationStatusUi other = (StationStatusUi) o;
        return state == other.state && change == other.change && daysAhead == other.daysAhead
                && Objects.equals(changeTime, other.changeTime) && changeDay == other.changeDay;
    }

    @Override
    public int hashCode() {
        return Objects.hash(state, change, changeTime, changeDay, daysAhead);
    }

    @NonNull
    @Override
    public String toString() {
        return "StationStatusUi{" + state + ", " + change + " " + changeDay + " " + changeTime
                + " (+" + daysAhead + ")}";
    }
}
