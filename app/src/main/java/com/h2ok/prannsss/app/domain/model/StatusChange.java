package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;

import java.time.Instant;
import java.util.Objects;

/** One entry of an order's status history: the status reached and when. Immutable. */
public final class StatusChange {

    private final OrderStatus status;
    private final Instant at;

    /**
     * Creates an entry.
     *
     * @param status the status reached, required
     * @param at when it was reached, required
     */
    public StatusChange(@NonNull OrderStatus status, @NonNull Instant at) {
        this.status = Objects.requireNonNull(status, "status");
        this.at = Objects.requireNonNull(at, "at");
    }

    /**
     * Returns the status reached.
     *
     * @return the status
     */
    @NonNull
    public OrderStatus getStatus() {
        return status;
    }

    /**
     * Returns when the status was reached.
     *
     * @return the instant
     */
    @NonNull
    public Instant getAt() {
        return at;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof StatusChange)) {
            return false;
        }
        StatusChange other = (StatusChange) o;
        return status == other.status && at.equals(other.at);
    }

    @Override
    public int hashCode() {
        return Objects.hash(status, at);
    }

    @Override
    public String toString() {
        return "StatusChange{" + status + " at " + at + '}';
    }
}
