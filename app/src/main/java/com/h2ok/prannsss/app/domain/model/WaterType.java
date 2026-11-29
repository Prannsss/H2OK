package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;

import java.util.Objects;

/** A kind of water the station sells, such as Purified. Immutable; create with {@link #of}. */
public final class WaterType {

    private final String id;
    private final String name;
    private final int sortOrder;
    private final boolean active;

    private WaterType(String id, String name, int sortOrder, boolean active) {
        this.id = id;
        this.name = name;
        this.sortOrder = sortOrder;
        this.active = active;
    }

    /**
     * Creates a water type.
     *
     * @param id the document id, required, not blank
     * @param name the display name, required, 1 to 40 characters
     * @param sortOrder the position in lists, lower first
     * @param active false to hide the type from new carts
     * @return the water type
     * @throws IllegalArgumentException if the id or name is blank or the name is too long
     */
    @NonNull
    public static WaterType of(String id, String name, int sortOrder, boolean active) {
        return new WaterType(ModelValidation.id(id, "id"), ModelValidation.name(name, "name"),
                sortOrder, active);
    }

    /**
     * Returns a copy with the active flag changed.
     *
     * @param value true to offer the type again
     * @return a new water type
     */
    public WaterType withActive(boolean value) {
        return new WaterType(id, name, sortOrder, value);
    }

    /**
     * Returns a copy with a new position.
     *
     * @param value the sort order, lower first
     * @return a new water type
     */
    public WaterType withSortOrder(int value) {
        return new WaterType(id, name, value, active);
    }

    /**
     * Returns the document id.
     *
     * @return the id
     */
    public String getId() {
        return id;
    }

    /**
     * Returns the display name.
     *
     * @return for example {@code Purified}
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the position in lists.
     *
     * @return the sort order
     */
    public int getSortOrder() {
        return sortOrder;
    }

    /**
     * Tells whether the type is offered to buyers and the counter.
     *
     * @return true when active
     */
    public boolean isActive() {
        return active;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof WaterType)) {
            return false;
        }
        WaterType other = (WaterType) o;
        return sortOrder == other.sortOrder
                && active == other.active
                && id.equals(other.id)
                && name.equals(other.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, sortOrder, active);
    }

    @Override
    public String toString() {
        return "WaterType{" + id + ", " + name + ", active=" + active + "}";
    }
}
