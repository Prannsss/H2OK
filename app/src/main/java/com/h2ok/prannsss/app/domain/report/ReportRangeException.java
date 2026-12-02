package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;

import java.util.Objects;

/** Thrown when a custom report range breaks a rule. {@link #getProblem()} says which. */
public final class ReportRangeException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    /** The rule that was broken. */
    public enum Problem {
        /** The start date is after the end date. */
        FROM_AFTER_TO,
        /** The range is longer than {@link ReportRange#MAX_CUSTOM_DAYS} days. */
        TOO_LONG
    }

    private final Problem problem;

    /**
     * Creates the exception.
     *
     * @param problem the broken rule, required
     * @param message a short English description for logs
     */
    public ReportRangeException(@NonNull Problem problem, @NonNull String message) {
        super(message);
        this.problem = Objects.requireNonNull(problem, "problem");
    }

    /**
     * Returns the broken rule.
     *
     * @return the problem
     */
    @NonNull
    public Problem getProblem() {
        return problem;
    }
}
