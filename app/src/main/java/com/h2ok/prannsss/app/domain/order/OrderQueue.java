package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.StatusChange;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * The owner's Orders tab: app orders grouped into New, Active and Done, each sorted for work.
 * Immutable; build it with {@link #of} from the live list of {@code OrderRepository#observeQueue()}.
 *
 * <ul>
 *   <li><b>New</b>: PENDING, oldest first so nothing waits.</li>
 *   <li><b>Active</b>: ACCEPTED, PREPARING, OUT_FOR_DELIVERY, READY_FOR_PICKUP, by slot start
 *       (orders without a slot last), then by creation time.</li>
 *   <li><b>Done</b>: COMPLETED, CANCELLED, DECLINED, VOIDED that ended today or in the last 7 days
 *       (station time zone), newest first. Older ones live in customer history and reports.</li>
 * </ul>
 *
 * Counter (walk-in) sales are ignored.
 */
public final class OrderQueue {

    /** The three tabs. */
    public enum Segment {
        /** Waiting for the owner to accept or decline. */
        NEW,
        /** Accepted and not finished. */
        ACTIVE,
        /** Finished: completed, cancelled, declined or voided. */
        DONE
    }

    /** The station's time zone, which decides what "today" is. */
    public static final ZoneId STATION_ZONE = ZoneId.of("Asia/Manila");

    /** How many days before today the Done segment still shows. */
    public static final int DONE_WINDOW_DAYS = 7;

    private final List<Order> newOrders;
    private final List<Order> activeOrders;
    private final List<Order> doneOrders;

    private OrderQueue(List<Order> newOrders, List<Order> activeOrders, List<Order> doneOrders) {
        this.newOrders = List.copyOf(newOrders);
        this.activeOrders = List.copyOf(activeOrders);
        this.doneOrders = List.copyOf(doneOrders);
    }

    /**
     * Groups and sorts orders using the Philippine time zone ({@link #STATION_ZONE}).
     *
     * @param orders any orders; walk-in sales are ignored, required
     * @param now the current moment, required
     * @return the queue
     */
    @NonNull
    public static OrderQueue of(@NonNull List<Order> orders, @NonNull Instant now) {
        return of(orders, now, STATION_ZONE);
    }

    /**
     * Groups and sorts orders.
     *
     * @param orders any orders; walk-in sales are ignored, required
     * @param now the current moment, required
     * @param zone the time zone that decides what "today" is, required
     * @return the queue
     */
    @NonNull
    public static OrderQueue of(@NonNull List<Order> orders, @NonNull Instant now, @NonNull ZoneId zone) {
        Objects.requireNonNull(orders, "orders");
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(zone, "zone");
        LocalDate oldestDay = now.atZone(zone).toLocalDate().minusDays(DONE_WINDOW_DAYS);
        List<Order> news = new ArrayList<>();
        List<Order> active = new ArrayList<>();
        List<Order> done = new ArrayList<>();
        for (Order order : orders) {
            if (order.getChannel() != Channel.APP) {
                continue;
            }
            switch (segmentOf(order)) {
                case NEW:
                    news.add(order);
                    break;
                case ACTIVE:
                    active.add(order);
                    break;
                default:
                    if (!finishedAt(order).atZone(zone).toLocalDate().isBefore(oldestDay)) {
                        done.add(order);
                    }
                    break;
            }
        }
        news.sort(Comparator.comparing(Order::getCreatedAt).thenComparing(Order::getId));
        active.sort(Comparator.comparing(OrderQueue::slotStartOrMax).thenComparing(Order::getCreatedAt)
                .thenComparing(Order::getId));
        done.sort(Comparator.comparing(OrderQueue::finishedAt).reversed().thenComparing(Order::getId));
        return new OrderQueue(news, active, done);
    }

    /**
     * Returns the segment an app order belongs to, whatever its age.
     *
     * @param order the order, required
     * @return NEW for PENDING, ACTIVE for the in-progress statuses, otherwise DONE
     */
    @NonNull
    public static Segment segmentOf(@NonNull Order order) {
        switch (Objects.requireNonNull(order, "order").getStatus()) {
            case PENDING:
                return Segment.NEW;
            case ACCEPTED:
            case PREPARING:
            case OUT_FOR_DELIVERY:
            case READY_FOR_PICKUP:
                return Segment.ACTIVE;
            default:
                return Segment.DONE;
        }
    }

    /**
     * Returns the New orders, oldest first.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<Order> getNewOrders() {
        return newOrders;
    }

    /**
     * Returns the Active orders, by slot start then creation time.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<Order> getActiveOrders() {
        return activeOrders;
    }

    /**
     * Returns the Done orders inside the window, newest first.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<Order> getDoneOrders() {
        return doneOrders;
    }

    /**
     * Returns the orders of one segment.
     *
     * @param segment the segment, required
     * @return an unmodifiable list
     */
    @NonNull
    public List<Order> get(@NonNull Segment segment) {
        switch (Objects.requireNonNull(segment, "segment")) {
            case NEW:
                return newOrders;
            case ACTIVE:
                return activeOrders;
            default:
                return doneOrders;
        }
    }

    /**
     * Returns the number of orders in a segment (the number on the tab).
     *
     * @param segment the segment, required
     * @return the count
     */
    public int count(@NonNull Segment segment) {
        return get(segment).size();
    }

    /**
     * Returns when the order reached its latest status: the last history entry, or the creation time
     * when the history is empty.
     *
     * @param order the order, required
     * @return the instant
     */
    @NonNull
    public static Instant finishedAt(@NonNull Order order) {
        List<StatusChange> history = Objects.requireNonNull(order, "order").getStatusHistory();
        return history.isEmpty() ? order.getCreatedAt() : history.get(history.size() - 1).getAt();
    }

    private static Instant slotStartOrMax(Order order) {
        Instant start = order.getSlotStart();
        return start == null ? Instant.MAX : start;
    }
}
