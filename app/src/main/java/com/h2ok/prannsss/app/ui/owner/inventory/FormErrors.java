package com.h2ok.prannsss.app.ui.owner.inventory;

import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/** The problems found in one submitted form. Empty means the form was accepted. Immutable. */
public final class FormErrors {

    private static final FormErrors NONE = new FormErrors(EnumSet.noneOf(InventoryInputError.class));

    private final Set<InventoryInputError> errors;

    private FormErrors(@NonNull EnumSet<InventoryInputError> errors) {
        this.errors = Collections.unmodifiableSet(errors);
    }

    /**
     * Returns the result of an accepted form.
     *
     * @return the empty errors
     */
    @NonNull
    public static FormErrors none() {
        return NONE;
    }

    /**
     * Creates errors from a set.
     *
     * @param errors the problems found, required
     * @return the errors, {@link #none()} when the set is empty
     */
    @NonNull
    public static FormErrors of(@NonNull Set<InventoryInputError> errors) {
        Objects.requireNonNull(errors, "errors");
        if (errors.isEmpty()) {
            return NONE;
        }
        return new FormErrors(EnumSet.copyOf(errors));
    }

    /**
     * Tells whether the form was accepted.
     *
     * @return true when there are no problems
     */
    public boolean isEmpty() {
        return errors.isEmpty();
    }

    /**
     * Tells whether one problem was found.
     *
     * @param error the problem to look for
     * @return true when present
     */
    public boolean has(@NonNull InventoryInputError error) {
        return errors.contains(Objects.requireNonNull(error, "error"));
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof FormErrors && errors.equals(((FormErrors) o).errors);
    }

    @Override
    public int hashCode() {
        return errors.hashCode();
    }

    @NonNull
    @Override
    public String toString() {
        return "FormErrors" + errors;
    }
}
