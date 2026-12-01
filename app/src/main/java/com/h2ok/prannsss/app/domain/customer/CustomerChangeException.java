package com.h2ok.prannsss.app.domain.customer;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Thrown when a customer action breaks a rule (payment above the balance, return of more gallons than
 * held, and so on). {@link #getProblem()} says which rule, so a screen can show the right message
 * without parsing text.
 */
public final class CustomerChangeException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** The rule that was broken. */
    public enum Problem {
        /** The amount is zero or negative where it must be above zero. */
        AMOUNT_NOT_POSITIVE,
        /** The adjustment amount is zero. */
        AMOUNT_ZERO,
        /** A payment was asked on a customer who owes nothing. */
        NOTHING_OWED,
        /** A payment is larger than the balance (plan decision D1). */
        OVER_BALANCE,
        /** The adjustment would take the balance below zero. */
        BELOW_ZERO,
        /** The reason OTHER needs a note. */
        NOTE_REQUIRED,
        /** The note is longer than 200 characters. */
        NOTE_TOO_LONG,
        /** The number of gallons is below 1. */
        QTY_NOT_POSITIVE,
        /** More gallons returned than the customer holds. */
        MORE_THAN_HELD,
        /** Utang can only be closed at zero. */
        BALANCE_NOT_ZERO,
        /** The utang is already closed. */
        ALREADY_CLOSED,
        /** The walk-in and the buyer are not the same person by mobile and name. */
        NOT_A_MATCH,
        /** A record taking part in a link is already linked. */
        ALREADY_LINKED,
        /** The action needs a customer. */
        CUSTOMER_REQUIRED
    }

    private final Problem problem;

    /**
     * Creates the exception.
     *
     * @param problem the broken rule, required
     * @param message a short English description for logs
     */
    public CustomerChangeException(@NonNull Problem problem, @NonNull String message) {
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
