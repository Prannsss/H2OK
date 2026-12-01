package com.h2ok.prannsss.app.domain.schedule;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Objects;

/** Thrown when a {@link ScheduleDraft} that is not valid is turned into a schedule. */
public final class ScheduleDraftException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient List<ScheduleDraftError> errors;

    /**
     * Creates the exception.
     *
     * @param errors what is wrong, required and not empty
     */
    public ScheduleDraftException(@NonNull List<ScheduleDraftError> errors) {
        super("The schedule is not valid: " + Objects.requireNonNull(errors, "errors"));
        this.errors = List.copyOf(errors);
    }

    /**
     * Returns every problem found.
     *
     * @return the errors, in screen order
     */
    @NonNull
    public List<ScheduleDraftError> getErrors() {
        return errors;
    }
}
