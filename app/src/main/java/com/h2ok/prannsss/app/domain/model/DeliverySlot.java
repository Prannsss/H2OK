package com.h2ok.prannsss.app.domain.model;

import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

/** A delivery time window the owner offers to buyers. Immutable. */
public final class DeliverySlot {

    private final TimeRange range;

    private DeliverySlot(TimeRange range) {
        this.range = range;
    }

    /**
     * Creates a slot.
     *
     * @param start the slot start, required
     * @param end the slot end, required, after {@code start}
     * @return the slot
     * @throws IllegalArgumentException if {@code end} is not after {@code start}
     */
    public static DeliverySlot of(LocalTime start, LocalTime end) {
        return new DeliverySlot(new TimeRange(start, end));
    }

    /**
     * Returns the seed slots: 08–10, 10–12, 13–15, 15–17.
     *
     * @return an unmodifiable list of the default slots
     */
    public static List<DeliverySlot> defaults() {
        return List.of(
                of(LocalTime.of(8, 0), LocalTime.of(10, 0)),
                of(LocalTime.of(10, 0), LocalTime.of(12, 0)),
                of(LocalTime.of(13, 0), LocalTime.of(15, 0)),
                of(LocalTime.of(15, 0), LocalTime.of(17, 0)));
    }

    /**
     * Returns the time window of this slot.
     *
     * @return the range
     */
    public TimeRange getRange() {
        return range;
    }

    /**
     * Returns the slot for display.
     *
     * @return for example {@code 08:00–10:00}
     */
    public String display() {
        return range.display();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DeliverySlot)) {
            return false;
        }
        return range.equals(((DeliverySlot) o).range);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(range);
    }

    @Override
    public String toString() {
        return "DeliverySlot{" + display() + "}";
    }
}
