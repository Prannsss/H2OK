package com.h2ok.prannsss.app.ui.owner;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.DayOfWeek;
import java.util.Objects;

/** What the weekly hours editor shows: the draft, whether it differs from saved, and saving. */
public final class HoursEditorState {

    private final WeeklyHoursDraft draft;
    private final boolean dirty;
    private final boolean saving;

    /**
     * Creates a state.
     *
     * @param draft the edited week
     * @param dirty true when the draft differs from the saved week
     * @param saving true while a save is running
     */
    public HoursEditorState(@NonNull WeeklyHoursDraft draft, boolean dirty, boolean saving) {
        this.draft = Objects.requireNonNull(draft, "draft");
        this.dirty = dirty;
        this.saving = saving;
    }

    /** Returns the edited week. */
    @NonNull
    public WeeklyHoursDraft getDraft() {
        return draft;
    }

    /** Returns true when the draft differs from the saved week. */
    public boolean isDirty() {
        return dirty;
    }

    /** Returns true while a save is running. */
    public boolean isSaving() {
        return saving;
    }

    /** Returns true when the Save button should be enabled. */
    public boolean canSave() {
        return dirty && !saving && !draft.hasErrors();
    }

    /**
     * Returns the problem of one day.
     *
     * @param day the weekday
     * @return the problem, or null
     */
    @Nullable
    public DayError errorFor(@NonNull DayOfWeek day) {
        return draft.get(day).validate();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof HoursEditorState)) {
            return false;
        }
        HoursEditorState other = (HoursEditorState) o;
        return dirty == other.dirty && saving == other.saving && draft.equals(other.draft);
    }

    @Override
    public int hashCode() {
        return Objects.hash(draft, dirty, saving);
    }

    @NonNull
    @Override
    public String toString() {
        return "HoursEditorState{dirty=" + dirty + ", saving=" + saving + ", " + draft + "}";
    }
}
