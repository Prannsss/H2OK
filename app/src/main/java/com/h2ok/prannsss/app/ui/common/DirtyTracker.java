package com.h2ok.prannsss.app.ui.common;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Tells whether a form differs from the values it started with. The start values are fixed when
 * the tracker is created; text is compared without surrounding spaces, so typing and then
 * removing a trailing space does not count as a change.
 */
public final class DirtyTracker {

    private final List<String> baseline;

    private DirtyTracker(@NonNull List<String> baseline) {
        this.baseline = baseline;
    }

    /**
     * Creates a tracker for a form whose fields start with the given values.
     *
     * @param baseline the starting value of each field, in a fixed order; null counts as empty
     * @return the tracker
     */
    @NonNull
    public static DirtyTracker startingWith(@NonNull String... baseline) {
        Objects.requireNonNull(baseline, "baseline");
        return new DirtyTracker(normalize(baseline));
    }

    /**
     * Tells whether the fields now differ from their starting values.
     *
     * @param current the current value of each field, in the same order as the baseline
     * @return true when at least one field changed
     * @throws IllegalArgumentException when the number of fields differs from the baseline
     */
    public boolean isDirty(@NonNull String... current) {
        Objects.requireNonNull(current, "current");
        if (current.length != baseline.size()) {
            throw new IllegalArgumentException("Expected " + baseline.size()
                    + " fields but got " + current.length);
        }
        return !baseline.equals(normalize(current));
    }

    private static List<String> normalize(String[] values) {
        List<String> result = new ArrayList<>(values.length);
        for (String value : values) {
            result.add(value == null ? "" : value.trim());
        }
        return Collections.unmodifiableList(result);
    }

    @NonNull
    @Override
    public String toString() {
        return "DirtyTracker{" + baseline + '}';
    }
}
