package com.h2ok.prannsss.app.ui.owner.sales;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.OrderLine;

import java.util.List;
import java.util.Objects;

/** Builds the one-line item summary shown in the sales list. */
public final class SaleItemSummary {

    private static final String TIMES = "× ";
    private static final String SEPARATOR = ", ";

    private SaleItemSummary() {
    }

    /**
     * Joins the lines as {@code 2× Round 5-gal · Purified, 1× Cap}.
     *
     * @param lines the order lines
     * @return the summary, empty when there are no lines
     */
    @NonNull
    public static String of(@NonNull List<OrderLine> lines) {
        Objects.requireNonNull(lines, "lines");
        StringBuilder text = new StringBuilder();
        for (OrderLine line : lines) {
            if (text.length() > 0) {
                text.append(SEPARATOR);
            }
            text.append(line.getQty()).append(TIMES).append(line.getName());
        }
        return text.toString();
    }
}
