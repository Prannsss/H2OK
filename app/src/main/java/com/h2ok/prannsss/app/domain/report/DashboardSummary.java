package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * What the owner's Dashboard shows (spec 6.1), worked out from orders, inventory and the clock.
 * "Today" is the Manila day of the clock. Immutable.
 *
 * <ul>
 *   <li><b>Today's sales</b>: the {@link SalesReport} of today's DAY range (total without deposits,
 *       refills, deliveries, 24 hourly buckets).</li>
 *   <li><b>New</b>: app and scheduled orders that are PENDING, the same orders as the New tab of
 *       {@code OrderQueue}.</li>
 *   <li><b>Out now</b>: app and scheduled orders that are OUT_FOR_DELIVERY.</li>
 *   <li><b>Unpaid</b>: money still to collect from orders: the total of accepted orders that are not
 *       finished yet (ACCEPTED, PREPARING, OUT_FOR_DELIVERY, READY_FOR_PICKUP) and still UNPAID (cash
 *       is due on handover), plus the total of today's completed sales put on utang (ON_CREDIT). A
 *       PENDING order is not counted (not accepted yet) and neither is a held demo e-wallet payment.</li>
 *   <li><b>Low stock</b>: items under their reorder level.</li>
 *   <li><b>Next deliveries</b>: delivery and fetch orders that are accepted and not yet delivered
 *       (ACCEPTED, PREPARING, OUT_FOR_DELIVERY) and have a slot, earliest slot first.</li>
 * </ul>
 */
public final class DashboardSummary {

    /** One upcoming delivery. */
    public static final class NextDelivery {

        private final String orderId;
        private final String orderNumber;
        private final Instant slotStart;
        private final Instant slotEnd;
        private final String customerName;
        private final String itemSummary;
        private final String landmark;

        NextDelivery(Order order) {
            this.orderId = order.getId();
            this.orderNumber = order.getNumber().getValue();
            this.slotStart = Objects.requireNonNull(order.getSlotStart());
            this.slotEnd = order.getSlotEnd();
            this.customerName = order.getCustomerName();
            this.itemSummary = summarize(order.getLines());
            this.landmark = order.getDeliveryAddress() == null ? null : order.getDeliveryAddress().getLandmark();
        }

        private static String summarize(List<OrderLine> lines) {
            StringBuilder sb = new StringBuilder();
            for (OrderLine line : lines) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                sb.append(line.getQty()).append(" x ").append(line.getName());
            }
            return sb.toString();
        }

        /**
         * Returns the order id.
         *
         * @return the id
         */
        @NonNull
        public String getOrderId() {
            return orderId;
        }

        /**
         * Returns the order number, such as WR-0012.
         *
         * @return the number text
         */
        @NonNull
        public String getOrderNumber() {
            return orderNumber;
        }

        /**
         * Returns the start of the delivery window.
         *
         * @return the instant
         */
        @NonNull
        public Instant getSlotStart() {
            return slotStart;
        }

        /**
         * Returns the end of the delivery window.
         *
         * @return the instant, or null when none was saved
         */
        @Nullable
        public Instant getSlotEnd() {
            return slotEnd;
        }

        /**
         * Returns the customer's name.
         *
         * @return the name, or null
         */
        @Nullable
        public String getCustomerName() {
            return customerName;
        }

        /**
         * Returns the items, such as {@code 2 x Round 5 gal Purified, 1 x Cap}.
         *
         * @return the summary
         */
        @NonNull
        public String getItemSummary() {
            return itemSummary;
        }

        /**
         * Returns the landmark of the address.
         *
         * @return the landmark, or null
         */
        @Nullable
        public String getLandmark() {
            return landmark;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof NextDelivery)) {
                return false;
            }
            NextDelivery other = (NextDelivery) o;
            return orderId.equals(other.orderId) && orderNumber.equals(other.orderNumber)
                    && slotStart.equals(other.slotStart) && Objects.equals(slotEnd, other.slotEnd)
                    && Objects.equals(customerName, other.customerName) && itemSummary.equals(other.itemSummary)
                    && Objects.equals(landmark, other.landmark);
        }

        @Override
        public int hashCode() {
            return Objects.hash(orderId, orderNumber, slotStart, slotEnd, customerName, itemSummary, landmark);
        }

        @NonNull
        @Override
        public String toString() {
            return "NextDelivery{" + orderNumber + " " + slotStart + " " + customerName + '}';
        }
    }

    private static final Set<OrderStatus> ACCEPTED_OPEN = Set.of(OrderStatus.ACCEPTED, OrderStatus.PREPARING,
            OrderStatus.OUT_FOR_DELIVERY, OrderStatus.READY_FOR_PICKUP);
    private static final Set<OrderStatus> DELIVERY_OPEN = Set.of(OrderStatus.ACCEPTED, OrderStatus.PREPARING,
            OrderStatus.OUT_FOR_DELIVERY);

    private final LocalDate today;
    private final SalesReport sales;
    private final int newCount;
    private final int outNowCount;
    private final long unpaidCentavos;
    private final List<InventoryItem> lowStockItems;
    private final List<NextDelivery> nextDeliveries;

    private DashboardSummary(LocalDate today, SalesReport sales, int newCount, int outNowCount, long unpaid,
            List<InventoryItem> lowStock, List<NextDelivery> next) {
        this.today = today;
        this.sales = sales;
        this.newCount = newCount;
        this.outNowCount = outNowCount;
        this.unpaidCentavos = unpaid;
        this.lowStockItems = List.copyOf(lowStock);
        this.nextDeliveries = List.copyOf(next);
    }

    /**
     * Works out the dashboard.
     *
     * @param orders today's sales and the live queue: any orders, those not relevant to today are
     *        ignored, required
     * @param items the inventory items, required
     * @param clock decides what today is (Manila), required
     * @param nextDeliveriesLimit the most next deliveries to keep, zero or more
     * @return the summary
     */
    @NonNull
    public static DashboardSummary of(@NonNull List<Order> orders, @NonNull List<InventoryItem> items,
            @NonNull Clock clock, int nextDeliveriesLimit) {
        Objects.requireNonNull(orders, "orders");
        Objects.requireNonNull(items, "items");
        Objects.requireNonNull(clock, "clock");
        if (nextDeliveriesLimit < 0) {
            throw new IllegalArgumentException("nextDeliveriesLimit must not be negative: " + nextDeliveriesLimit);
        }
        LocalDate today = clock.instant().atZone(ReportRange.ZONE).toLocalDate();
        SalesReport sales = SalesReport.of(orders, ReportRange.day(today));
        int newCount = 0;
        int outNow = 0;
        long unpaid = 0L;
        List<Order> deliveries = new ArrayList<>();
        for (Order order : orders) {
            if (!order.getChannel().isBuyerOrder()) {
                continue;
            }
            OrderStatus status = order.getStatus();
            if (status == OrderStatus.PENDING) {
                newCount++;
            }
            if (status == OrderStatus.OUT_FOR_DELIVERY) {
                outNow++;
            }
            if (ACCEPTED_OPEN.contains(status) && order.getPaymentStatus() == PaymentStatus.UNPAID) {
                unpaid = Math.addExact(unpaid, order.getTotalCentavos());
            }
            if (DELIVERY_OPEN.contains(status) && order.getFulfilment() != Fulfilment.PICKUP
                    && order.getSlotStart() != null) {
                deliveries.add(order);
            }
        }
        for (Order order : sales.getSales()) {
            if (order.getPaymentStatus() == PaymentStatus.ON_CREDIT) {
                unpaid = Math.addExact(unpaid, order.getTotalCentavos());
            }
        }
        deliveries.sort(Comparator.comparing(Order::getSlotStart).thenComparing(Order::getCreatedAt)
                .thenComparing(Order::getId));
        List<NextDelivery> next = new ArrayList<>();
        for (Order order : deliveries) {
            if (next.size() >= nextDeliveriesLimit) {
                break;
            }
            next.add(new NextDelivery(order));
        }
        List<InventoryItem> low = new ArrayList<>();
        for (InventoryItem item : items) {
            if (item.isLow()) {
                low.add(item);
            }
        }
        return new DashboardSummary(today, sales, newCount, outNow, unpaid, low, next);
    }

    /**
     * Returns today's date in Manila.
     *
     * @return the date
     */
    @NonNull
    public LocalDate getToday() {
        return today;
    }

    /**
     * Returns today's sales report (total, refills, deliveries, hourly totals, by product and method).
     *
     * @return the report
     */
    @NonNull
    public SalesReport getSales() {
        return sales;
    }

    /**
     * Returns today's sales total, deposits not included.
     *
     * @return centavos
     */
    public long getTodayTotalCentavos() {
        return sales.getTotalCentavos();
    }

    /**
     * Returns how many refills were sold today.
     *
     * @return the number of refills
     */
    public long getTodayRefillCount() {
        return sales.getRefillCount();
    }

    /**
     * Returns how many of today's sales were delivered or fetched.
     *
     * @return the count
     */
    public int getTodayDeliveryCount() {
        return sales.getDeliveryCount();
    }

    /**
     * Returns today's sales per hour of the day, for the bar chart.
     *
     * @return 24 amounts in centavos
     */
    @NonNull
    public List<Long> getHourlyTotals() {
        return sales.getHourlyTotals();
    }

    /**
     * Returns the number of new (PENDING) app orders.
     *
     * @return the count
     */
    public int getNewCount() {
        return newCount;
    }

    /**
     * Returns the number of orders out for delivery.
     *
     * @return the count
     */
    public int getOutNowCount() {
        return outNowCount;
    }

    /**
     * Returns the money still to collect (see the class description).
     *
     * @return centavos
     */
    public long getUnpaidCentavos() {
        return unpaidCentavos;
    }

    /**
     * Returns the items under their reorder level, in the order given.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<InventoryItem> getLowStockItems() {
        return lowStockItems;
    }

    /**
     * Returns the next deliveries, earliest slot first, at most the limit given.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<NextDelivery> getNextDeliveries() {
        return nextDeliveries;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DashboardSummary)) {
            return false;
        }
        DashboardSummary other = (DashboardSummary) o;
        return today.equals(other.today) && sales.equals(other.sales) && newCount == other.newCount
                && outNowCount == other.outNowCount && unpaidCentavos == other.unpaidCentavos
                && lowStockItems.equals(other.lowStockItems) && nextDeliveries.equals(other.nextDeliveries);
    }

    @Override
    public int hashCode() {
        return Objects.hash(today, sales, newCount, outNowCount, unpaidCentavos, lowStockItems, nextDeliveries);
    }

    @NonNull
    @Override
    public String toString() {
        return "DashboardSummary{" + today + " sales=" + sales.getTotalCentavos() + " new=" + newCount + " out="
                + outNowCount + " unpaid=" + unpaidCentavos + " low=" + lowStockItems.size() + '}';
    }
}
