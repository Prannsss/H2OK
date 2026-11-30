package com.h2ok.prannsss.app.ui.owner;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.DeliverySlot;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * What the delivery slots editor shows: the edited windows in time order, which of them can never
 * be offered because they are outside the opening hours, whether they differ from what is saved,
 * and whether a save is running. Immutable.
 */
public final class SlotsEditorState {

    private final List<DeliverySlot> slots;
    private final Set<DeliverySlot> outsideHours;
    private final boolean dirty;
    private final boolean saving;

    /**
     * Creates a state.
     *
     * @param slots the edited windows, sorted and without overlaps
     * @param outsideHours the windows that fit no open day (a warning, not an error)
     * @param dirty true when the windows differ from the saved ones
     * @param saving true while a save is running
     */
    public SlotsEditorState(@NonNull List<DeliverySlot> slots,
            @NonNull Set<DeliverySlot> outsideHours, boolean dirty, boolean saving) {
        this.slots = List.copyOf(Objects.requireNonNull(slots, "slots"));
        this.outsideHours = Set.copyOf(Objects.requireNonNull(outsideHours, "outsideHours"));
        this.dirty = dirty;
        this.saving = saving;
    }

    /**
     * Returns the edited windows.
     *
     * @return an unmodifiable list in time order
     */
    @NonNull
    public List<DeliverySlot> getSlots() {
        return slots;
    }

    /**
     * Tells whether a window fits no open day.
     *
     * @param slot the window
     * @return true when a warning should show for it
     */
    public boolean isOutsideHours(@NonNull DeliverySlot slot) {
        return outsideHours.contains(slot);
    }

    /**
     * Returns true when the windows differ from the saved ones.
     *
     * @return the dirty flag
     */
    public boolean isDirty() {
        return dirty;
    }

    /**
     * Returns true while a save is running.
     *
     * @return the saving flag
     */
    public boolean isSaving() {
        return saving;
    }

    /**
     * Returns true when the Save button should be enabled.
     *
     * @return true when there is something to save and no save is running
     */
    public boolean canSave() {
        return dirty && !saving;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SlotsEditorState)) {
            return false;
        }
        SlotsEditorState other = (SlotsEditorState) o;
        return dirty == other.dirty && saving == other.saving && slots.equals(other.slots)
                && outsideHours.equals(other.outsideHours);
    }

    @Override
    public int hashCode() {
        return Objects.hash(slots, outsideHours, dirty, saving);
    }

    @NonNull
    @Override
    public String toString() {
        return "SlotsEditorState{" + slots + ", dirty=" + dirty + ", saving=" + saving + '}';
    }
}
