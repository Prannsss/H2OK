package com.h2ok.prannsss.app.ui.buyer.order;

import androidx.annotation.NonNull;

import java.util.Objects;

/** One water type in step 1's single-select group. */
public final class OrderTypeOption {

    private final String id;
    private final String name;
    private final boolean selected;
    private final boolean enabled;

    OrderTypeOption(@NonNull String id, @NonNull String name, boolean selected, boolean enabled) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.selected = selected;
        this.enabled = enabled;
    }

    /** Returns the water type id. */
    @NonNull
    public String getId() {
        return id;
    }

    /** Returns the water type name. */
    @NonNull
    public String getName() {
        return name;
    }

    /** Returns true when this is the chosen water type. */
    public boolean isSelected() {
        return selected;
    }

    /** Returns false when a chosen size is not offered in this water type. */
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrderTypeOption)) {
            return false;
        }
        OrderTypeOption other = (OrderTypeOption) o;
        return selected == other.selected && enabled == other.enabled && id.equals(other.id)
                && name.equals(other.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, selected, enabled);
    }

    @NonNull
    @Override
    public String toString() {
        return "OrderTypeOption{" + id + (selected ? " selected" : "") + (enabled ? "" : " disabled") + '}';
    }
}
