package com.h2ok.prannsss.app.domain.maintenance;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.text.TextNormalizer;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * A repeating maintenance job of the station, such as a filter change: how often it is done, when it
 * was last done and when it is next due (dates in Manila). Immutable.
 */
public final class MaintenanceTask {

    /** Id to give a new task so the repository generates a real id. */
    public static final String NEW_ID = "new";

    /** Shortest interval, in days. */
    public static final int MIN_INTERVAL_DAYS = 1;

    /** Longest interval, in days. */
    public static final int MAX_INTERVAL_DAYS = 365;

    /** Longest name. */
    public static final int MAX_NAME_LENGTH = 60;

    /** Longest note. */
    public static final int MAX_NOTE_LENGTH = 200;

    private final String id;
    private final String name;
    private final int intervalDays;
    private final LocalDate lastDone;
    private final LocalDate nextDue;
    private final String note;
    private final Instant createdAt;
    private final Instant updatedAt;

    private MaintenanceTask(Builder b) {
        String cleanId = Objects.requireNonNull(b.id, "id").trim();
        if (cleanId.isEmpty()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        this.id = cleanId;
        String cleanName = TextNormalizer.singleLine(Objects.requireNonNull(b.name, "name"));
        if (cleanName.isEmpty()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (cleanName.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("name must be at most " + MAX_NAME_LENGTH + " characters");
        }
        this.name = cleanName;
        if (b.intervalDays < MIN_INTERVAL_DAYS || b.intervalDays > MAX_INTERVAL_DAYS) {
            throw new IllegalArgumentException("intervalDays must be " + MIN_INTERVAL_DAYS + ".."
                    + MAX_INTERVAL_DAYS + ": " + b.intervalDays);
        }
        this.intervalDays = b.intervalDays;
        this.lastDone = b.lastDone;
        this.nextDue = Objects.requireNonNull(b.nextDue, "nextDue");
        String cleanNote = b.note == null ? "" : TextNormalizer.multiLine(b.note);
        if (cleanNote.length() > MAX_NOTE_LENGTH) {
            throw new IllegalArgumentException("note must be at most " + MAX_NOTE_LENGTH + " characters");
        }
        this.note = cleanNote.isEmpty() ? null : cleanNote;
        this.createdAt = Objects.requireNonNull(b.createdAt, "createdAt");
        this.updatedAt = Objects.requireNonNull(b.updatedAt, "updatedAt");
    }

    /**
     * Returns a builder pre-filled with this task.
     *
     * @return a new builder
     */
    @NonNull
    public Builder toBuilder() {
        return new Builder().id(id).name(name).intervalDays(intervalDays).lastDone(lastDone).nextDue(nextDue)
                .note(note).createdAt(createdAt).updatedAt(updatedAt);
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
     * Returns the task name, such as "Filter change".
     *
     * @return the cleaned name
     */
    @NonNull
    public String getName() {
        return name;
    }

    /**
     * Returns how often the task is done.
     *
     * @return days, 1 to 365
     */
    public int getIntervalDays() {
        return intervalDays;
    }

    /**
     * Returns when the task was last done.
     *
     * @return the date, or null when never
     */
    @Nullable
    public LocalDate getLastDone() {
        return lastDone;
    }

    /**
     * Returns when the task is next due.
     *
     * @return the date
     */
    @NonNull
    public LocalDate getNextDue() {
        return nextDue;
    }

    /**
     * Returns the note.
     *
     * @return the cleaned note, or null
     */
    @Nullable
    public String getNote() {
        return note;
    }

    /**
     * Returns when the task was created.
     *
     * @return the instant
     */
    @NonNull
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the task was last changed.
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
        if (!(o instanceof MaintenanceTask)) {
            return false;
        }
        MaintenanceTask other = (MaintenanceTask) o;
        return id.equals(other.id) && name.equals(other.name) && intervalDays == other.intervalDays
                && Objects.equals(lastDone, other.lastDone) && nextDue.equals(other.nextDue)
                && Objects.equals(note, other.note) && createdAt.equals(other.createdAt)
                && updatedAt.equals(other.updatedAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, intervalDays, lastDone, nextDue, note, createdAt, updatedAt);
    }

    @NonNull
    @Override
    public String toString() {
        return "MaintenanceTask{" + id + " " + name + " every " + intervalDays + "d, due " + nextDue + '}';
    }

    /** Collects the values of a {@link MaintenanceTask}; {@link #build()} checks the rules. */
    public static final class Builder {

        private String id = NEW_ID;
        private String name;
        private int intervalDays;
        private LocalDate lastDone;
        private LocalDate nextDue;
        private String note;
        private Instant createdAt;
        private Instant updatedAt;

        /** Creates an empty builder; the id starts as {@link MaintenanceTask#NEW_ID}. */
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
         * Sets the name; it is cleaned with {@code TextNormalizer.singleLine}.
         *
         * @param value the name, required, not blank, at most {@value MaintenanceTask#MAX_NAME_LENGTH}
         *        characters
         * @return this builder
         */
        @NonNull
        public Builder name(@NonNull String value) {
            this.name = value;
            return this;
        }

        /**
         * Sets the interval.
         *
         * @param value days, 1 to 365
         * @return this builder
         */
        @NonNull
        public Builder intervalDays(int value) {
            this.intervalDays = value;
            return this;
        }

        /**
         * Sets when the task was last done.
         *
         * @param value the date, or null when never
         * @return this builder
         */
        @NonNull
        public Builder lastDone(@Nullable LocalDate value) {
            this.lastDone = value;
            return this;
        }

        /**
         * Sets when the task is next due.
         *
         * @param value the date, required
         * @return this builder
         */
        @NonNull
        public Builder nextDue(@NonNull LocalDate value) {
            this.nextDue = value;
            return this;
        }

        /**
         * Sets the note; it is cleaned with {@code TextNormalizer.multiLine}.
         *
         * @param value the note, or null; at most {@value MaintenanceTask#MAX_NOTE_LENGTH} characters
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
         * Builds the task.
         *
         * @return the task
         * @throws IllegalArgumentException if a rule is broken
         * @throws NullPointerException if a required value is missing
         */
        @NonNull
        public MaintenanceTask build() {
            return new MaintenanceTask(this);
        }
    }
}
