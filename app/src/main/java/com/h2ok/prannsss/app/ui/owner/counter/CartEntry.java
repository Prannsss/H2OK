package com.h2ok.prannsss.app.ui.owner.counter;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.CartLine;

import java.util.Objects;

/** One line of the cart as shown on screen: what, how many and what it costs. */
public final class CartEntry {

    private final CartLine line;
    private final String name;
    private final long unitPriceCentavos;
    private final long lineTotalCentavos;

    /**
     * Creates an entry.
     *
     * @param line the cart line with its count
     * @param name the display name
     * @param unitPriceCentavos the price of one
     */
    public CartEntry(@NonNull CartLine line, @NonNull String name, long unitPriceCentavos) {
        this.line = Objects.requireNonNull(line, "line");
        this.name = Objects.requireNonNull(name, "name");
        this.unitPriceCentavos = unitPriceCentavos;
        this.lineTotalCentavos = Math.multiplyExact(unitPriceCentavos, (long) line.getCount());
    }

    /** Returns the cart line with its count. */
    @NonNull
    public CartLine getLine() {
        return line;
    }

    /** Returns the display name. */
    @NonNull
    public String getName() {
        return name;
    }

    /** Returns the number of units. */
    public int getCount() {
        return line.getCount();
    }

    /** Returns the price of one unit in centavos. */
    public long getUnitPriceCentavos() {
        return unitPriceCentavos;
    }

    /** Returns count times unit price in centavos. */
    public long getLineTotalCentavos() {
        return lineTotalCentavos;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CartEntry)) {
            return false;
        }
        CartEntry other = (CartEntry) o;
        return unitPriceCentavos == other.unitPriceCentavos && line.equals(other.line)
                && name.equals(other.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(line, name, unitPriceCentavos);
    }

    @NonNull
    @Override
    public String toString() {
        return "CartEntry{" + name + " x" + line.getCount() + '}';
    }
}
