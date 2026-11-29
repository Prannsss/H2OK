package com.h2ok.prannsss.app.domain.model;

import java.util.Objects;

/** Shared checks for the catalog and inventory models. Not for use outside this package. */
final class ModelValidation {

    /** Longest allowed display name. */
    static final int MAX_NAME_LENGTH = 40;
    /** Longest allowed free-text note. */
    static final int MAX_NOTE_LENGTH = 200;

    private ModelValidation() {
    }

    /**
     * Trims a display name and checks it is not blank and not too long.
     *
     * @param value the name, required
     * @param field the field name for error messages
     * @return the trimmed name
     * @throws IllegalArgumentException if blank or longer than 40 characters
     */
    static String name(String value, String field) {
        String trimmed = Objects.requireNonNull(value, field).trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(field + " must be at most " + MAX_NAME_LENGTH + " characters");
        }
        return trimmed;
    }

    /**
     * Checks an identifier is not blank.
     *
     * @param value the id, required
     * @param field the field name for error messages
     * @return the trimmed id
     * @throws IllegalArgumentException if blank
     */
    static String id(String value, String field) {
        String trimmed = Objects.requireNonNull(value, field).trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return trimmed;
    }

    /**
     * Trims a free-text note and checks its length.
     *
     * @param value the note, required, may be empty
     * @return the trimmed note
     * @throws IllegalArgumentException if longer than 200 characters
     */
    static String note(String value) {
        String trimmed = Objects.requireNonNull(value, "note").trim();
        if (trimmed.length() > MAX_NOTE_LENGTH) {
            throw new IllegalArgumentException("note must be at most " + MAX_NOTE_LENGTH + " characters");
        }
        return trimmed;
    }
}
