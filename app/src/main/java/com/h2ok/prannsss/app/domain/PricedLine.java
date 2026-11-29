package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

import java.util.Objects;

/** An immutable snapshot of one priced line: the name and unit price at the time of pricing. */
public final class PricedLine {

    private final LineKind kind;
    private final String refId;
    private final String name;
    private final long unitPriceCentavos;
    private final int count;
    private final long lineTotalCentavos;
    private final int containerCount;

    PricedLine(LineKind kind, String refId, String name, long unitPriceCentavos, int count,
            long lineTotalCentavos, int containerCount) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.refId = Objects.requireNonNull(refId, "refId");
        this.name = Objects.requireNonNull(name, "name");
        this.unitPriceCentavos = unitPriceCentavos;
        this.count = count;
        this.lineTotalCentavos = lineTotalCentavos;
        this.containerCount = containerCount;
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
     * Returns the price id ({@code sizeId_typeId}) or add-on id.
     *
     * @return the reference id
     */
    @NonNull
    public String getRefId() {
        return refId;
    }

    /**
     * Returns the display name taken when the line was priced.
     *
     * @return for example {@code Round 5-gal · Purified}
     */
    @NonNull
    public String getName() {
        return name;
    }

    /**
     * Returns the unit price taken when the line was priced.
     *
     * @return centavos
     */
    public long getUnitPriceCentavos() {
        return unitPriceCentavos;
    }

    /**
     * Returns the number of units.
     *
     * @return at least 1
     */
    public int getCount() {
        return count;
    }

    /**
     * Returns unit price times count.
     *
     * @return centavos
     */
    public long getLineTotalCentavos() {
        return lineTotalCentavos;
    }

    /**
     * Returns how many containers this line brings (the count for refills, 0 for add-ons).
     *
     * @return the container count
     */
    public int getContainerCount() {
        return containerCount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof PricedLine)) {
            return false;
        }
        PricedLine other = (PricedLine) o;
        return kind == other.kind && refId.equals(other.refId) && name.equals(other.name)
                && unitPriceCentavos == other.unitPriceCentavos && count == other.count
                && lineTotalCentavos == other.lineTotalCentavos && containerCount == other.containerCount;
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, refId, name, unitPriceCentavos, count, lineTotalCentavos, containerCount);
    }

    @Override
    public String toString() {
        return "PricedLine{" + refId + " " + name + " " + unitPriceCentavos + " x" + count + " = "
                + lineTotalCentavos + '}';
    }
}
