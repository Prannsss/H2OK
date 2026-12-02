package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Money the station spent, entered by the owner: a date (Manila), a category, an amount in centavos
 * and an optional note. Stock-in costs are not stored as expenses; the report adds them
 * automatically. Immutable.
 */
public final class Expense {

    /** Id to give a new expense so the repository generates a real id. */
    public static final String NEW_ID = "new";

    /** Longest allowed note. */
    public static final int MAX_NOTE_LENGTH = ModelValidation.MAX_NOTE_LENGTH;

    private final String id;
    private final LocalDate date;
    private final ExpenseCategory category;
    private final long amountCentavos;
    private final String note;
    private final Instant createdAt;
    private final Instant updatedAt;

    private Expense(Builder b) {
        this.id = ModelValidation.id(b.id, "id");
        this.date = Objects.requireNonNull(b.date, "date");
        this.category = Objects.requireNonNull(b.category, "category");
        if (b.amountCentavos <= 0) {
            throw new IllegalArgumentException("amountCentavos must be above zero: " + b.amountCentavos);
        }
        this.amountCentavos = b.amountCentavos;
        String trimmed = b.note == null ? "" : b.note.trim();
        if (trimmed.length() > MAX_NOTE_LENGTH) {
            throw new IllegalArgumentException("note must be at most " + MAX_NOTE_LENGTH + " characters");
        }
        this.note = trimmed.isEmpty() ? null : trimmed;
        this.createdAt = Objects.requireNonNull(b.createdAt, "createdAt");
        this.updatedAt = Objects.requireNonNull(b.updatedAt, "updatedAt");
    }

    /**
     * Returns a builder pre-filled with this expense.
     *
     * @return a new builder
     */
    @NonNull
    public Builder toBuilder() {
        return new Builder().id(id).date(date).category(category).amountCentavos(amountCentavos).note(note)
                .createdAt(createdAt).updatedAt(updatedAt);
    }

    /**
     * Returns the document id.
     *
     * @return the id, or {@link #NEW_ID} before saving
     */
    @NonNull
    public String getId() {
        return id;
    }

    /**
     * Returns the day the money was spent, in Manila.
     *
     * @return the date
     */
    @NonNull
    public LocalDate getDate() {
        return date;
    }

    /**
     * Returns what it was for.
     *
     * @return the category
     */
    @NonNull
    public ExpenseCategory getCategory() {
        return category;
    }

    /**
     * Returns the amount.
     *
     * @return centavos, above zero
     */
    public long getAmountCentavos() {
        return amountCentavos;
    }

    /**
     * Returns the note.
     *
     * @return the trimmed note, or null when empty
     */
    @Nullable
    public String getNote() {
        return note;
    }

    /**
     * Returns when the expense was first saved.
     *
     * @return the instant
     */
    @NonNull
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the expense was last changed.
     *
     * @return the instant
     */
    @NonNull
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Expense)) {
            return false;
        }
        Expense other = (Expense) o;
        return id.equals(other.id) && date.equals(other.date) && category == other.category
                && amountCentavos == other.amountCentavos && Objects.equals(note, other.note)
                && createdAt.equals(other.createdAt) && updatedAt.equals(other.updatedAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, date, category, amountCentavos, note, createdAt, updatedAt);
    }

    @NonNull
    @Override
    public String toString() {
        return "Expense{" + id + " " + date + " " + category + " " + amountCentavos + '}';
    }

    /** Collects the values of an {@link Expense}; {@link #build()} checks the rules. */
    public static final class Builder {

        private String id = NEW_ID;
        private LocalDate date;
        private ExpenseCategory category;
        private long amountCentavos;
        private String note;
        private Instant createdAt;
        private Instant updatedAt;

        /** Creates an empty builder; the id starts as {@link Expense#NEW_ID}. */
        public Builder() {
            // fields are set through the methods
        }

        /**
         * Sets the id.
         *
         * @param value the id, required
         * @return this builder
         */
        @NonNull
        public Builder id(@NonNull String value) {
            this.id = value;
            return this;
        }

        /**
         * Sets the date.
         *
         * @param value the day in Manila, required
         * @return this builder
         */
        @NonNull
        public Builder date(@NonNull LocalDate value) {
            this.date = value;
            return this;
        }

        /**
         * Sets the category.
         *
         * @param value the category, required
         * @return this builder
         */
        @NonNull
        public Builder category(@NonNull ExpenseCategory value) {
            this.category = value;
            return this;
        }

        /**
         * Sets the amount.
         *
         * @param value centavos, above zero
         * @return this builder
         */
        @NonNull
        public Builder amountCentavos(long value) {
            this.amountCentavos = value;
            return this;
        }

        /**
         * Sets the note.
         *
         * @param value the note, or null; at most {@value Expense#MAX_NOTE_LENGTH} characters after
         *        trimming
         * @return this builder
         */
        @NonNull
        public Builder note(@Nullable String value) {
            this.note = value;
            return this;
        }

        /**
         * Sets the creation time.
         *
         * @param value the instant, required
         * @return this builder
         */
        @NonNull
        public Builder createdAt(@NonNull Instant value) {
            this.createdAt = value;
            return this;
        }

        /**
         * Sets the last-change time.
         *
         * @param value the instant, required
         * @return this builder
         */
        @NonNull
        public Builder updatedAt(@NonNull Instant value) {
            this.updatedAt = value;
            return this;
        }

        /**
         * Builds the expense.
         *
         * @return the expense
         * @throws IllegalArgumentException if a rule is broken
         * @throws NullPointerException if a required value is missing
         */
        @NonNull
        public Expense build() {
            return new Expense(this);
        }
    }
}
