package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The totals of one day of sales: how much was sold in all and by payment method. Only completed
 * sales count; voided ones are left out.
 */
public final class DaySalesSummary {

    private final long totalCentavos;
    private final int count;
    private final Map<PaymentMethod, Long> totals;
    private final Map<PaymentMethod, Integer> counts;

    private DaySalesSummary(long totalCentavos, int count, Map<PaymentMethod, Long> totals,
            Map<PaymentMethod, Integer> counts) {
        this.totalCentavos = totalCentavos;
        this.count = count;
        this.totals = totals;
        this.counts = counts;
    }

    /**
     * Adds up the completed sales of a list of orders.
     *
     * @param orders the day's orders, voided ones included
     * @return the summary
     */
    @NonNull
    public static DaySalesSummary of(@NonNull List<Order> orders) {
        Objects.requireNonNull(orders, "orders");
        Map<PaymentMethod, Long> totals = new EnumMap<>(PaymentMethod.class);
        Map<PaymentMethod, Integer> counts = new EnumMap<>(PaymentMethod.class);
        for (PaymentMethod method : PaymentMethod.values()) {
            totals.put(method, 0L);
            counts.put(method, 0);
        }
        long total = 0L;
        int count = 0;
        for (Order order : orders) {
            if (order.getStatus() != OrderStatus.COMPLETED) {
                continue;
            }
            PaymentMethod method = order.getPaymentMethod();
            total += order.getTotalCentavos();
            count++;
            totals.merge(method, order.getTotalCentavos(), Long::sum);
            counts.merge(method, 1, Integer::sum);
        }
        return new DaySalesSummary(total, count, totals, counts);
    }

    /**
     * Returns the total of the completed sales.
     *
     * @return centavos
     */
    public long getTotalCentavos() {
        return totalCentavos;
    }

    /**
     * Returns how many sales were completed.
     *
     * @return the count
     */
    public int getCount() {
        return count;
    }

    /**
     * Returns the completed total paid with one method.
     *
     * @param method the payment method
     * @return centavos, zero when none
     */
    public long getTotalCentavos(@NonNull PaymentMethod method) {
        return totals.get(Objects.requireNonNull(method, "method"));
    }

    /**
     * Returns how many completed sales were paid with one method.
     *
     * @param method the payment method
     * @return the count
     */
    public int getCount(@NonNull PaymentMethod method) {
        return counts.get(Objects.requireNonNull(method, "method"));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DaySalesSummary)) {
            return false;
        }
        DaySalesSummary other = (DaySalesSummary) o;
        return totalCentavos == other.totalCentavos && count == other.count
                && totals.equals(other.totals) && counts.equals(other.counts);
    }

    @Override
    public int hashCode() {
        return Objects.hash(totalCentavos, count, totals, counts);
    }

    @NonNull
    @Override
    public String toString() {
        return "DaySalesSummary{total=" + totalCentavos + ", count=" + count + ", totals="
                + totals + '}';
    }
}
