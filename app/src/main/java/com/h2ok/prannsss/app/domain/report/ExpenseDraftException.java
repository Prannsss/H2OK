package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Objects;

/** Thrown by {@link ExpenseDraftValidator#build} when a typed expense breaks rules. */
public final class ExpenseDraftException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    private final transient List<ExpenseDraftValidator.Problem> problems;

    /**
     * Creates the exception.
     *
     * @param problems the broken rules, required and not empty
     */
    public ExpenseDraftException(@NonNull List<ExpenseDraftValidator.Problem> problems) {
        super("The expense is not valid: " + problems);
        this.problems = List.copyOf(Objects.requireNonNull(problems, "problems"));
    }

    /**
     * Returns every broken rule, in the order of {@link ExpenseDraftValidator.Problem}.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<ExpenseDraftValidator.Problem> getProblems() {
        return problems;
    }
}
