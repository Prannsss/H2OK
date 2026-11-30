package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.LineKind;

import java.util.Objects;

/**
 * One line of an order, stored as a snapshot: the name and unit price at the time of sale, so
 * later catalog or price changes never alter it. Immutable.
 */
public final class OrderLine {

    private final LineKind kind;
    private final String refId;
    private final String name;
    private final int qty;
    private final long unitPriceCentavos;

    private OrderLine(LineKind kind, String refId, String name, int qty, long unitPriceCentavos) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.refId = ModelValidation.id(refId, "refId");
        this.name = Objects.requireNonNull(name, "name");
        if (qty < 1) {
            throw new IllegalArgumentException("qty must be >= 1: " + qty);
        }
        if (unitPriceCentavos < 0) {
            throw new IllegalArgumentException("unitPriceCentavos must be >= 0: " + unitPriceCentavos);
        }
        this.qty = qty;
        this.unitPriceCentavos = unitPriceCentavos;
    }

    /**
     * Creates a line.
     *
     * @param kind refill or add-on, required
     * @param refId price id ({@code sizeId_typeId}) or add-on id, required
     * @param name the display name at the time of sale, required
     * @param qty the number of units, at least 1
     * @param unitPriceCentavos the unit price at the time of sale, zero or more
     * @return the line
     * @throws IllegalArgumentException if a rule is broken
     */
    @NonNull
    public static OrderLine of(@NonNull LineKind kind, @NonNull String refId, @NonNull String name, int qty,
            long unitPriceCentavos) {
        return new OrderLine(kind, refId, name, qty, unitPriceCentavos);
    }

    /**
     * Returns the kind of line.
     *
     * @return refill or add-on
     */
    @NonNull
    public LineKind getKind() {
        return kind;
    }

    /**
     * Returns the id of what was sold.
     *
     * @return the price id or add-on id
     */
    @NonNull
    public String getRefId() {
        return refId;
    }

    /**
     * Returns the display name taken at the time of sale.
     *
     * @return the name snapshot
     */
    @NonNull
    public String getName() {
        return name;
    }

    /**
     * Returns the number of units.
     *
     * @return at least 1
     */
    public int getQty() {
        return qty;
    }

    /**
     * Returns the unit price taken at the time of sale.
     *
     * @return centavos
     */
    public long getUnitPriceCentavos() {
        return unitPriceCentavos;
    }

    /**
     * Returns unit price times quantity.
     *
     * @return centavos
     * @throws ArithmeticException on overflow
     */
    public long getLineTotalCentavos() {
        return Math.multiplyExact(unitPriceCentavos, (long) qty);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrderLine)) {
            return false;
        }
        OrderLine other = (OrderLine) o;
        return kind == other.kind && refId.equals(other.refId) && name.equals(other.name)
                && qty == other.qty && unitPriceCentavos == other.unitPriceCentavos;
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, refId, name, qty, unitPriceCentavos);
    }

    @Override
    public String toString() {
        return "OrderLine{" + refId + " " + name + " " + unitPriceCentavos + " x" + qty + '}';
    }
}
