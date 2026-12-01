package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.DeliverySlot;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * One bookable time window: a date plus one of the station's daily {@link DeliverySlot}s, read in
 * the station's time zone ({@link SlotRules#STATION_ZONE}). Immutable.
 */
public final class SlotOption {

    private final LocalDate date;
    private final DeliverySlot slot;

    private SlotOption(LocalDate date, DeliverySlot slot) {
        this.date = date;
        this.slot = slot;
    }

    /**
     * Creates an option.
     *
     * @param date the day, required
     * @param slot the daily window, required
     * @return the option
     */
    @NonNull
    public static SlotOption of(@NonNull LocalDate date, @NonNull DeliverySlot slot) {
        return new SlotOption(Objects.requireNonNull(date, "date"), Objects.requireNonNull(slot, "slot"));
    }

    /**
     * Returns the day.
     *
     * @return the date in the station's time zone
     */
    @NonNull
    public LocalDate getDate() {
        return date;
    }

    /**
     * Returns the daily window.
     *
     * @return the slot
     */
    @NonNull
    public DeliverySlot getSlot() {
        return slot;
    }

    /**
     * Returns the moment the window starts.
     *
     * @return the instant
     */
    @NonNull
    public Instant getStart() {
        return date.atTime(slot.getRange().getStart()).atZone(SlotRules.STATION_ZONE).toInstant();
    }

    /**
     * Returns the moment the window ends.
     *
     * @return the instant
     */
    @NonNull
    public Instant getEnd() {
        return date.atTime(slot.getRange().getEnd()).atZone(SlotRules.STATION_ZONE).toInstant();
    }

    /**
     * Returns the window as text, for example {@code 08:00–10:00}.
     *
     * @return the time range text
     */
    @NonNull
    public String display() {
        return slot.display();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SlotOption)) {
            return false;
        }
        SlotOption other = (SlotOption) o;
        return date.equals(other.date) && slot.equals(other.slot);
    }

    @Override
    public int hashCode() {
        return Objects.hash(date, slot);
    }

    @Override
    public String toString() {
        return "SlotOption{" + date + " " + display() + '}';
    }
}
