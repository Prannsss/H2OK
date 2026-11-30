package com.h2ok.prannsss.app.ui.owner.catalog;

import androidx.annotation.NonNull;

import java.util.Objects;
import java.util.Set;

/** Immutable state of the recipe form: which lines are invalid, and whether it can be saved. */
public final class RecipeFormState {

    private final Set<String> invalidItemIds;
    private final boolean dirty;
    private final boolean saving;

    /**
     * Creates the state.
     *
     * @param invalidItemIds the ids of items whose typed quantity cannot be read
     * @param dirty true when the form differs from the saved recipe
     * @param saving true while a save runs
     */
    public RecipeFormState(@NonNull Set<String> invalidItemIds, boolean dirty, boolean saving) {
        this.invalidItemIds = Set.copyOf(Objects.requireNonNull(invalidItemIds, "invalidItemIds"));
        this.dirty = dirty;
        this.saving = saving;
    }

    /** Returns true when the item's typed quantity cannot be read. */
    public boolean isInvalid(@NonNull String itemId) {
        return invalidItemIds.contains(itemId);
    }

    /** Returns true when the form differs from the saved recipe. */
    public boolean isDirty() {
        return dirty;
    }

    /** Returns true while a save runs. */
    public boolean isSaving() {
        return saving;
    }

    /** Returns true when Save should be enabled. */
    public boolean canSave() {
        return dirty && invalidItemIds.isEmpty() && !saving;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RecipeFormState)) {
            return false;
        }
        RecipeFormState other = (RecipeFormState) o;
        return dirty == other.dirty && saving == other.saving
                && invalidItemIds.equals(other.invalidItemIds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(invalidItemIds, dirty, saving);
    }

    @NonNull
    @Override
    public String toString() {
        return "RecipeFormState{invalid=" + invalidItemIds + ", dirty=" + dirty
                + ", saving=" + saving + '}';
    }
}
