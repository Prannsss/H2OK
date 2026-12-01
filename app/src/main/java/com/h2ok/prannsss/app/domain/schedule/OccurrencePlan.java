package com.h2ok.prannsss.app.domain.schedule;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Objects;

/** What {@link OccurrencePlanner} decided: orders to create and deliveries to skip. Immutable. */
public final class OccurrencePlan {

    private final List<OccurrenceToCreate> toCreate;
    private final List<OccurrenceSkip> skips;

    /**
     * Creates a plan.
     *
     * @param toCreate the orders to create, required
     * @param skips the skipped deliveries, required
     */
    public OccurrencePlan(@NonNull List<OccurrenceToCreate> toCreate, @NonNull List<OccurrenceSkip> skips) {
        this.toCreate = List.copyOf(Objects.requireNonNull(toCreate, "toCreate"));
        this.skips = List.copyOf(Objects.requireNonNull(skips, "skips"));
    }

    /**
     * Returns the orders to create.
     *
     * @return the occurrences, ordered by date then schedule id
     */
    @NonNull
    public List<OccurrenceToCreate> getToCreate() {
        return toCreate;
    }

    /**
     * Returns the deliveries left out.
     *
     * @return the skips, ordered by date then schedule id
     */
    @NonNull
    public List<OccurrenceSkip> getSkips() {
        return skips;
    }

    /**
     * Tells whether there is nothing to do.
     *
     * @return true when both lists are empty
     */
    public boolean isEmpty() {
        return toCreate.isEmpty() && skips.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OccurrencePlan)) {
            return false;
        }
        OccurrencePlan other = (OccurrencePlan) o;
        return toCreate.equals(other.toCreate) && skips.equals(other.skips);
    }

    @Override
    public int hashCode() {
        return Objects.hash(toCreate, skips);
    }

    @Override
    public String toString() {
        return "OccurrencePlan{create=" + toCreate + ", skips=" + skips + '}';
    }
}
