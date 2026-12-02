package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The sales of one {@link ReportRange}, worked out from orders (plan decision D1).
 *
 * <ul>
 *   <li><b>A sale</b> is a COMPLETED order, walk-in, app or scheduled, whose completion time
 *       ({@code Order#getCompletedAt()}, else {@link CompletedAtBackfill}) is inside the range.
 *       Utang sales count as sales.</li>
 *   <li><b>Sales revenue</b> of an order is {@code total - deposit}: product lines plus delivery and
 *       fetch fees. The container deposit is money held for the customer, not income, so it is
 *       reported on its own ({@link #getDepositsCentavos()}) and left out of every sales total, by
 *       product and by payment method alike.</li>
 *   <li><b>Voided</b> orders are never in the totals. They are listed separately when their
 *       {@code voidedAt} is inside the range (so a sale from last month voided today shows today as
 *       a void, and last month keeps its original figure).</li>
 * </ul>
 *
 * Immutable. Money is centavos.
 */
public final class SalesReport {

    /** Number of buckets in {@link #getHourlyTotals()}. */
    public static final int HOURS_PER_DAY = 24;

    /** Sales of one product (a refill price or an add-on), grouped by kind and id. */
    public static final class ProductSales {

        private final LineKind kind;
        private final String refId;
        private final String name;
        private final long quantity;
        private final long totalCentavos;

        ProductSales(LineKind kind, String refId, String name, long quantity, long totalCentavos) {
            this.kind = kind;
            this.refId = refId;
            this.name = name;
            this.quantity = quantity;
            this.totalCentavos = totalCentavos;
        }

        /**
         * Returns whether this is a refill or an add-on.
         *
         * @return the kind
         */
        @NonNull
        public LineKind getKind() {
            return kind;
        }

        /**
         * Returns the price id or add-on id.
         *
         * @return the id
         */
        @NonNull
        public String getRefId() {
            return refId;
        }

        /**
         * Returns the name on the most recent sale of this product.
         *
         * @return the name
         */
        @NonNull
        public String getName() {
            return name;
        }

        /**
         * Returns the units sold.
         *
         * @return the quantity
         */
        public long getQuantity() {
            return quantity;
        }

        /**
         * Returns the money taken for the product (line totals).
         *
         * @return centavos
         */
        public long getTotalCentavos() {
            return totalCentavos;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof ProductSales)) {
                return false;
            }
            ProductSales other = (ProductSales) o;
            return kind == other.kind && refId.equals(other.refId) && name.equals(other.name)
                    && quantity == other.quantity && totalCentavos == other.totalCentavos;
        }

        @Override
        public int hashCode() {
            return Objects.hash(kind, refId, name, quantity, totalCentavos);
        }

        @NonNull
        @Override
        public String toString() {
            return "ProductSales{" + kind + " " + refId + " " + name + " x" + quantity + " = " + totalCentavos + '}';
        }
    }

    /** Sales paid with one payment method. */
    public static final class MethodSales {

        private final PaymentMethod method;
        private final int count;
        private final long totalCentavos;

        MethodSales(PaymentMethod method, int count, long totalCentavos) {
            this.method = method;
            this.count = count;
            this.totalCentavos = totalCentavos;
        }

        /**
         * Returns the payment method.
         *
         * @return the method
         */
        @NonNull
        public PaymentMethod getMethod() {
            return method;
        }

        /**
         * Tells whether this is a demo e-wallet (GCash or Maya), so reports can flag it.
         *
         * @return true for GCash and Maya
         */
        public boolean isDemo() {
            return method.isDemo();
        }

        /**
         * Returns how many sales used the method.
         *
         * @return the count
         */
        public int getCount() {
            return count;
        }

        /**
         * Returns the sales revenue of those sales.
         *
         * @return centavos
         */
        public long getTotalCentavos() {
            return totalCentavos;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof MethodSales)) {
                return false;
            }
            MethodSales other = (MethodSales) o;
            return method == other.method && count == other.count && totalCentavos == other.totalCentavos;
        }

        @Override
        public int hashCode() {
            return Objects.hash(method, count, totalCentavos);
        }

        @NonNull
        @Override
        public String toString() {
            return "MethodSales{" + method + " " + count + " = " + totalCentavos + '}';
        }
    }

    private final ReportRange range;
    private final long totalCentavos;
    private final int orderCount;
    private final long refillCount;
    private final int deliveryCount;
    private final List<ProductSales> products;
    private final List<MethodSales> methods;
    private final long deliveryFeesCentavos;
    private final long fetchFeesCentavos;
    private final long depositsCentavos;
    private final List<Long> hourlyTotals;
    private final List<Order> sales;
    private final List<Order> voidedOrders;
    private final long voidedTotalCentavos;

    private SalesReport(Builder b) {
        this.range = b.range;
        this.totalCentavos = b.total;
        this.orderCount = b.sales.size();
        this.refillCount = b.refills;
        this.deliveryCount = b.deliveries;
        this.products = List.copyOf(b.products);
        this.methods = List.copyOf(b.methods);
        this.deliveryFeesCentavos = b.deliveryFees;
        this.fetchFeesCentavos = b.fetchFees;
        this.depositsCentavos = b.deposits;
        this.hourlyTotals = List.copyOf(b.hourly);
        this.sales = List.copyOf(b.sales);
        this.voidedOrders = List.copyOf(b.voided);
        this.voidedTotalCentavos = b.voidedTotal;
    }

    private static final class Builder {
        ReportRange range;
        long total;
        long refills;
        int deliveries;
        List<ProductSales> products = new ArrayList<>();
        List<MethodSales> methods = new ArrayList<>();
        long deliveryFees;
        long fetchFees;
        long deposits;
        List<Long> hourly = new ArrayList<>();
        List<Order> sales = new ArrayList<>();
        List<Order> voided = new ArrayList<>();
        long voidedTotal;
    }

    /**
     * Works out the sales of a range.
     *
     * @param orders any orders (other statuses and orders outside the range are ignored), required
     * @param range the period, required
     * @return the report
     */
    @NonNull
    public static SalesReport of(@NonNull List<Order> orders, @NonNull ReportRange range) {
        Objects.requireNonNull(orders, "orders");
        Objects.requireNonNull(range, "range");
        List<Order> counted = new ArrayList<>();
        List<Order> voided = new ArrayList<>();
        for (Order order : orders) {
            if (order.getStatus() == OrderStatus.COMPLETED) {
                Instant at = CompletedAtBackfill.effectiveCompletedAt(order);
                if (at != null && range.contains(at)) {
                    counted.add(order);
                }
            } else if (order.getStatus() == OrderStatus.VOIDED) {
                Instant at = order.getVoidedAt();
                if (at != null && range.contains(at)) {
                    voided.add(order);
                }
            }
        }
        counted.sort(Comparator.comparing(SalesReport::completionTime).thenComparing(Order::getId));
        voided.sort(Comparator.comparing(Order::getVoidedAt).thenComparing(Order::getId));

        Builder b = new Builder();
        b.range = range;
        long[] hourly = new long[HOURS_PER_DAY];
        Map<String, long[]> byProduct = new LinkedHashMap<>();
        Map<String, String> names = new LinkedHashMap<>();
        Map<String, LineKind> kinds = new LinkedHashMap<>();
        Map<String, String> refIds = new LinkedHashMap<>();
        Map<PaymentMethod, long[]> byMethod = new EnumMap<>(PaymentMethod.class);
        for (PaymentMethod m : PaymentMethod.values()) {
            byMethod.put(m, new long[2]);
        }
        for (Order order : counted) {
            long revenue = revenueOf(order);
            b.total = Math.addExact(b.total, revenue);
            b.deliveryFees = Math.addExact(b.deliveryFees, order.getDeliveryFeeCentavos());
            b.fetchFees = Math.addExact(b.fetchFees, order.getFetchFeeCentavos());
            b.deposits = Math.addExact(b.deposits, order.getDepositCentavos());
            if (order.getFulfilment() != Fulfilment.PICKUP) {
                b.deliveries++;
            }
            int hour = completionTime(order).atZone(ReportRange.ZONE).getHour();
            hourly[hour] = Math.addExact(hourly[hour], revenue);
            long[] method = byMethod.get(order.getPaymentMethod());
            method[0]++;
            method[1] = Math.addExact(method[1], revenue);
            for (OrderLine line : order.getLines()) {
                if (line.getKind() == LineKind.REFILL) {
                    b.refills += line.getQty();
                }
                String key = line.getKind() + "|" + line.getRefId();
                long[] sum = byProduct.computeIfAbsent(key, k -> new long[2]);
                sum[0] += line.getQty();
                sum[1] = Math.addExact(sum[1], line.getLineTotalCentavos());
                names.put(key, line.getName());
                kinds.put(key, line.getKind());
                refIds.put(key, line.getRefId());
            }
        }
        for (Map.Entry<String, long[]> e : byProduct.entrySet()) {
            b.products.add(new ProductSales(kinds.get(e.getKey()), refIds.get(e.getKey()),
                    names.get(e.getKey()), e.getValue()[0], e.getValue()[1]));
        }
        b.products.sort(Comparator.comparingLong(ProductSales::getTotalCentavos).reversed()
                .thenComparing(ProductSales::getName).thenComparing(ProductSales::getRefId));
        for (PaymentMethod m : PaymentMethod.values()) {
            long[] v = byMethod.get(m);
            b.methods.add(new MethodSales(m, (int) v[0], v[1]));
        }
        for (long h : hourly) {
            b.hourly.add(h);
        }
        for (Order order : voided) {
            b.voidedTotal = Math.addExact(b.voidedTotal, revenueOf(order));
        }
        b.sales = counted;
        b.voided = voided;
        return new SalesReport(b);
    }

    /**
     * Returns the sales revenue of one order: its total without the container deposit.
     *
     * @param order the order, required
     * @return centavos
     */
    public static long revenueOf(@NonNull Order order) {
        return order.getTotalCentavos() - order.getDepositCentavos();
    }

    private static Instant completionTime(Order order) {
        return Objects.requireNonNull(CompletedAtBackfill.effectiveCompletedAt(order));
    }

    /**
     * Returns the period.
     *
     * @return the range
     */
    @NonNull
    public ReportRange getRange() {
        return range;
    }

    /**
     * Returns the total sales revenue (deposits not included).
     *
     * @return centavos
     */
    public long getTotalCentavos() {
        return totalCentavos;
    }

    /**
     * Returns how many sales were completed in the period.
     *
     * @return the count
     */
    public int getOrderCount() {
        return orderCount;
    }

    /**
     * Returns how many refills were sold: the units on REFILL lines.
     *
     * @return the number of refills
     */
    public long getRefillCount() {
        return refillCount;
    }

    /**
     * Returns how many sales were delivered or fetched (fulfilment DELIVERY or FETCH_REFILL).
     *
     * @return the count of orders
     */
    public int getDeliveryCount() {
        return deliveryCount;
    }

    /**
     * Returns the sales by product, largest total first.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<ProductSales> getProducts() {
        return products;
    }

    /**
     * Returns the sales by payment method: always four entries in the order CASH, GCASH, MAYA, UTANG.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<MethodSales> getMethods() {
        return methods;
    }

    /**
     * Returns the sales of one payment method.
     *
     * @param method the method, required
     * @return its count and total (zeros when unused)
     */
    @NonNull
    public MethodSales getMethod(@NonNull PaymentMethod method) {
        return methods.get(Objects.requireNonNull(method, "method").ordinal());
    }

    /**
     * Returns the delivery fees included in the total.
     *
     * @return centavos
     */
    public long getDeliveryFeesCentavos() {
        return deliveryFeesCentavos;
    }

    /**
     * Returns the fetch fees included in the total.
     *
     * @return centavos
     */
    public long getFetchFeesCentavos() {
        return fetchFeesCentavos;
    }

    /**
     * Returns the container deposits collected with the sales. They are not part of the total.
     *
     * @return centavos
     */
    public long getDepositsCentavos() {
        return depositsCentavos;
    }

    /**
     * Returns the sales revenue by hour of the day in Manila: 24 values, index 0 is midnight to
     * 1 AM. For a range of several days the same hours of every day are added together.
     *
     * @return an unmodifiable list of {@value #HOURS_PER_DAY} amounts in centavos
     */
    @NonNull
    public List<Long> getHourlyTotals() {
        return hourlyTotals;
    }

    /**
     * Returns the orders counted as sales, oldest completion first.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<Order> getSales() {
        return sales;
    }

    /**
     * Returns the orders voided in the period, oldest void first. They are not in any total.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<Order> getVoidedOrders() {
        return voidedOrders;
    }

    /**
     * Returns how many orders were voided in the period.
     *
     * @return the count
     */
    public int getVoidedCount() {
        return voidedOrders.size();
    }

    /**
     * Returns the sales revenue (deposits not included) of the orders voided in the period.
     *
     * @return centavos
     */
    public long getVoidedTotalCentavos() {
        return voidedTotalCentavos;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SalesReport)) {
            return false;
        }
        SalesReport other = (SalesReport) o;
        return range.equals(other.range) && totalCentavos == other.totalCentavos
                && orderCount == other.orderCount && refillCount == other.refillCount
                && deliveryCount == other.deliveryCount && products.equals(other.products)
                && methods.equals(other.methods) && deliveryFeesCentavos == other.deliveryFeesCentavos
                && fetchFeesCentavos == other.fetchFeesCentavos && depositsCentavos == other.depositsCentavos
                && hourlyTotals.equals(other.hourlyTotals) && sales.equals(other.sales)
                && voidedOrders.equals(other.voidedOrders) && voidedTotalCentavos == other.voidedTotalCentavos;
    }

    @Override
    public int hashCode() {
        return Objects.hash(range, totalCentavos, orderCount, refillCount, deliveryCount, products, methods,
                deliveryFeesCentavos, fetchFeesCentavos, depositsCentavos, hourlyTotals, sales, voidedOrders,
                voidedTotalCentavos);
    }

    @NonNull
    @Override
    public String toString() {
        return "SalesReport{" + range + " total=" + totalCentavos + " orders=" + orderCount + " voided="
                + voidedOrders.size() + '}';
    }
}
