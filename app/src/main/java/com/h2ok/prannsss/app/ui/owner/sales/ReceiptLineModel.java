package com.h2ok.prannsss.app.ui.owner.sales;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.OrderLine;

import java.util.Objects;

/** One line of a receipt: how many, what, the unit price and the line total. */
public final class ReceiptLineModel {

    private final int qty;
    private final String name;
    private final long unitPriceCentavos;
    private final long lineTotalCentavos;

    /**
     * Creates a receipt line.
     *
     * @param qty how many
     * @param name the product name at the time of the sale
     * @param unitPriceCentavos the price of one, in centavos
     * @param lineTotalCentavos the price of all, in centavos
     */
    public ReceiptLineModel(int qty, @NonNull String name, long unitPriceCentavos,
            long lineTotalCentavos) {
        this.qty = qty;
        this.name = Objects.requireNonNull(name, "name");
        this.unitPriceCentavos = unitPriceCentavos;
        this.lineTotalCentavos = lineTotalCentavos;
    }

    /**
     * Creates the receipt line of an order line.
     *
     * @param line the order line
     * @return the receipt line
     */
    @NonNull
    public static ReceiptLineModel from(@NonNull OrderLine line) {
        Objects.requireNonNull(line, "line");
        return new ReceiptLineModel(line.getQty(), line.getName(), line.getUnitPriceCentavos(),
                line.getLineTotalCentavos());
    }

    /**
     * Returns how many.
     *
     * @return the quantity
     */
    public int getQty() {
        return qty;
    }

    /**
     * Returns the product name.
     *
     * @return the name
     */
    @NonNull
    public String getName() {
        return name;
    }

    /**
     * Returns the price of one.
     *
     * @return centavos
     */
    public long getUnitPriceCentavos() {
        return unitPriceCentavos;
    }

    /**
     * Returns the price of all.
     *
     * @return centavos
     */
    public long getLineTotalCentavos() {
        return lineTotalCentavos;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ReceiptLineModel)) {
            return false;
        }
        ReceiptLineModel other = (ReceiptLineModel) o;
        return qty == other.qty && unitPriceCentavos == other.unitPriceCentavos
                && lineTotalCentavos == other.lineTotalCentavos && name.equals(other.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(qty, name, unitPriceCentavos, lineTotalCentavos);
    }

    @NonNull
    @Override
    public String toString() {
        return "ReceiptLineModel{" + qty + " x " + name + " @" + unitPriceCentavos + '}';
    }
}
