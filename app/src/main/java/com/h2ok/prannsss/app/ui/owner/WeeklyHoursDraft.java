package com.h2ok.prannsss.app.ui.owner;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.DayHours;
import com.h2ok.prannsss.app.domain.model.WeeklyHours;

import java.time.DayOfWeek;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** An editable copy of the whole week, one {@link DayHoursDraft} per weekday. Immutable. */
public final class WeeklyHoursDraft {

    private final Map<DayOfWeek, DayHoursDraft> days;

    private WeeklyHoursDraft(Map<DayOfWeek, DayHoursDraft> days) {
        this.days = Collections.unmodifiableMap(new EnumMap<>(days));
    }

    /**
     * Creates a draft from saved hours.
     *
     * @param saved the saved week
     * @return the draft
     */
    @NonNull
    public static WeeklyHoursDraft from(@NonNull WeeklyHours saved) {
        Objects.requireNonNull(saved, "saved");
        EnumMap<DayOfWeek, DayHoursDraft> map = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            map.put(day, DayHoursDraft.from(day, saved.get(day)));
        }
        return new WeeklyHoursDraft(map);
    }

    /**
     * Returns the draft of one day.
     *
     * @param day the weekday
     * @return its draft
     */
    @NonNull
    public DayHoursDraft get(@NonNull DayOfWeek day) {
        return days.get(Objects.requireNonNull(day, "day"));
    }

    /**
     * Returns a copy with one day replaced.
     *
     * @param draft the new draft; its day says which one is replaced
     * @return the new week
     */
    @NonNull
    public WeeklyHoursDraft with(@NonNull DayHoursDraft draft) {
        Objects.requireNonNull(draft, "draft");
        EnumMap<DayOfWeek, DayHoursDraft> copy = new EnumMap<>(days);
        copy.put(draft.getDay(), draft);
        return new WeeklyHoursDraft(copy);
    }

    /** Returns true when any day has a problem. */
    public boolean hasErrors() {
        for (DayHoursDraft draft : days.values()) {
            if (draft.validate() != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Converts to saved hours.
     *
     * @return the week
     * @throws IllegalStateException when any day is invalid
     */
    @NonNull
    public WeeklyHours toWeeklyHours() {
        EnumMap<DayOfWeek, com.h2ok.prannsss.app.domain.model.DayHours> map =
                new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek day : DayOfWeek.values()) {
            map.put(day, days.get(day).toDayHours());
        }
        return WeeklyHours.of(map);
    }

    /**
     * Tells whether this draft would save exactly the given week.
     *
     * @param saved the saved week
     * @return true when nothing would change
     */
    public boolean matches(@NonNull WeeklyHours saved) {
        Objects.requireNonNull(saved, "saved");
        for (DayOfWeek day : DayOfWeek.values()) {
            if (!days.get(day).matches(saved.get(day))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof WeeklyHoursDraft)) {
            return false;
        }
        return days.equals(((WeeklyHoursDraft) o).days);
    }

    @Override
    public int hashCode() {
        return days.hashCode();
    }

    @NonNull
    @Override
    public String toString() {
        return "WeeklyHoursDraft" + days.values();
    }
}
