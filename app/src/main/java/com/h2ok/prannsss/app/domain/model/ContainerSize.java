package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * A container size the station sells, such as Round 5-gal. Disabled items stay stored because past
 * orders refer to them. Immutable; create with {@link #of}.
 */
public final class ContainerSize {

    private final String id;
    private final String name;
    private final String shortName;
    private final Quantity liters;
    private final String icon;
    private final int sortOrder;
    private final boolean active;

    private ContainerSize(String id, String name, String shortName, Quantity liters, String icon,
            int sortOrder, boolean active) {
        this.id = id;
        this.name = name;
        this.shortName = shortName;
        this.liters = liters;
        this.icon = icon;
        this.sortOrder = sortOrder;
        this.active = active;
    }

    /**
     * Creates a container size.
     *
     * @param id the document id, required, not blank
     * @param name the display name, required, 1 to 40 characters
     * @param shortName the short name, required, 1 to 40 characters
     * @param liters the capacity, required, above zero
     * @param icon the icon key such as {@code round5}, required, may be empty
     * @param sortOrder the position in lists, lower first
     * @param active false to hide the size from new carts
     * @return the container size
     * @throws IllegalArgumentException if a text is blank or too long, or liters is not above zero
     */
    public static ContainerSize of(String id, String name, String shortName, @NonNull Quantity liters,
            String icon, int sortOrder, boolean active) {
        Objects.requireNonNull(liters, "liters");
        if (!liters.isPositive()) {
            throw new IllegalArgumentException("liters must be above zero: " + liters);
        }
        return new ContainerSize(ModelValidation.id(id, "id"),
                ModelValidation.name(name, "name"),
                ModelValidation.name(shortName, "shortName"),
                liters,
                Objects.requireNonNull(icon, "icon").trim(),
                sortOrder,
                active);
    }

    /**
     * Returns a copy with the active flag changed.
     *
     * @param value true to offer the size again
     * @return a new container size
     */
    public ContainerSize withActive(boolean value) {
        return new ContainerSize(id, name, shortName, liters, icon, sortOrder, value);
    }

    /**
     * Returns a copy with a new position.
     *
     * @param value the sort order, lower first
     * @return a new container size
     */
    public ContainerSize withSortOrder(int value) {
        return new ContainerSize(id, name, shortName, liters, icon, value, active);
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
     * @return for example {@code Round 5-gal}
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the short name.
     *
     * @return for example {@code R5}
     */
    public String getShortName() {
        return shortName;
    }

    /**
     * Returns the capacity.
     *
     * @return the liters
     */
    public Quantity getLiters() {
        return liters;
    }

    /**
     * Returns the icon key.
     *
     * @return the key, may be empty
     */
    public String getIcon() {
        return icon;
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
     * Tells whether the size is offered to buyers and the counter.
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
        if (!(o instanceof ContainerSize)) {
            return false;
        }
        ContainerSize other = (ContainerSize) o;
        return sortOrder == other.sortOrder
                && active == other.active
                && id.equals(other.id)
                && name.equals(other.name)
                && shortName.equals(other.shortName)
                && liters.equals(other.liters)
                && icon.equals(other.icon);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, shortName, liters, icon, sortOrder, active);
    }

    @Override
    public String toString() {
        return "ContainerSize{" + id + ", " + name + ", " + liters + "L, active=" + active + "}";
    }
}
