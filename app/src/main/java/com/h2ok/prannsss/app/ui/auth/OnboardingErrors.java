package com.h2ok.prannsss.app.ui.auth;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Immutable set of inline validation problems for the onboarding form. */
public final class OnboardingErrors {

    /** A form field that can show an error. */
    public enum Field { NAME, MOBILE, LINE, BARANGAY, CITY, CONSENT }

    /** What is wrong with a field. */
    public enum Problem { REQUIRED, INVALID, TOO_LONG }

    private static final OnboardingErrors NONE = new OnboardingErrors(new EnumMap<>(Field.class));

    private final Map<Field, Problem> problems;

    private OnboardingErrors(Map<Field, Problem> problems) {
        this.problems = Collections.unmodifiableMap(new EnumMap<>(problems));
    }

    /**
     * Returns the empty set.
     *
     * @return no errors
     */
    @NonNull
    public static OnboardingErrors none() {
        return NONE;
    }

    /**
     * Returns a copy with one more problem.
     *
     * @param field the field, not null
     * @param problem the problem, not null
     * @return a new instance
     */
    @NonNull
    public OnboardingErrors with(@NonNull Field field, @NonNull Problem problem) {
        Map<Field, Problem> copy = new EnumMap<>(Field.class);
        copy.putAll(problems);
        copy.put(Objects.requireNonNull(field, "field"), Objects.requireNonNull(problem, "problem"));
        return new OnboardingErrors(copy);
    }

    /**
     * Looks up the problem for a field.
     *
     * @param field the field
     * @return the problem, or null when the field is fine
     */
    @Nullable
    public Problem get(@NonNull Field field) {
        return problems.get(field);
    }

    /**
     * Tells whether there are no problems.
     *
     * @return true when the form is valid
     */
    public boolean isEmpty() {
        return problems.isEmpty();
    }

    /**
     * Tells whether any of the given fields has a problem.
     *
     * @param fields the fields to check
     * @return true if at least one has a problem
     */
    public boolean hasAny(@NonNull Field... fields) {
        for (Field field : fields) {
            if (problems.containsKey(field)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof OnboardingErrors
                && problems.equals(((OnboardingErrors) o).problems));
    }

    @Override
    public int hashCode() {
        return problems.hashCode();
    }

    @NonNull
    @Override
    public String toString() {
        return "OnboardingErrors" + problems;
    }
}
