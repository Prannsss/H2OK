package com.h2ok.prannsss.app.domain.schedule;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.TimeRange;
import com.h2ok.prannsss.app.domain.model.WaterType;
import com.h2ok.prannsss.app.domain.order.SlotRules;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Works out the buyer's delivery reminders (spec section 4.5): one local notification the evening
 * before each delivery, at the station's {@link StationSettings#getReminderTime() reminder time}
 * (7 PM by default) in the station's zone. Pure; the worker schedules the next one and runs again
 * after each reminder and after any schedule or order change.
 *
 * <p>A delivery date comes from two sources, looked at {@value #HORIZON_DAYS} days ahead:
 * <ul>
 *   <li>the buyer's <b>orders</b> already created by a schedule, not yet finished (PENDING, ACCEPTED,
 *       PREPARING, OUT_FOR_DELIVERY): their lines and slot are the content;</li>
 *   <li>the buyer's <b>schedules</b> for dates that have no order yet (so the reminder works before
 *       the order is created the day before): content comes from the schedule and today's catalog
 *       names.</li>
 * </ul>
 * Nothing is reminded for a paused (or deleted) schedule, for the schedule's skip date, or for a date
 * whose order was cancelled or declined. A reminder whose time is not after {@code now} is dropped
 * (if tomorrow's reminder time has passed, the next one is the day after's).
 */
public final class ReminderPlanner {

    /** How many days ahead deliveries are looked at; covers an every-other-week schedule. */
    public static final int HORIZON_DAYS = 15;

    private static final Set<OrderStatus> LIVE = Set.of(OrderStatus.PENDING, OrderStatus.ACCEPTED,
            OrderStatus.PREPARING, OrderStatus.OUT_FOR_DELIVERY);

    /** Creates a planner. */
    public ReminderPlanner() {
        // stateless
    }

    /**
     * Lists every reminder still to come within the horizon, earliest first.
     *
     * @param schedules the buyer's schedules, required
     * @param orders the buyer's orders (any; only SCHEDULE orders matter), required
     * @param catalog today's catalog, for product names of schedule-based content, required
     * @param settings the station settings (reminder time), required
     * @param now the current moment, required
     * @return the reminders sorted by time, then delivery date, then schedule id
     */
    @NonNull
    public List<Reminder> upcoming(@NonNull List<Schedule> schedules, @NonNull List<Order> orders,
            @NonNull Catalog catalog, @NonNull StationSettings settings, @NonNull Instant now) {
        Objects.requireNonNull(schedules, "schedules");
        Objects.requireNonNull(orders, "orders");
        Objects.requireNonNull(catalog, "catalog");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(now, "now");
        LocalTime time = settings.getReminderTime();
        Map<String, Schedule> byId = new HashMap<>();
        for (Schedule schedule : schedules) {
            byId.put(schedule.getId(), schedule);
        }
        Set<String> existingIds = new HashSet<>();
        List<Reminder> reminders = new ArrayList<>();
        LocalDate today = SlotRules.today(now);
        LocalDate last = today.plusDays(HORIZON_DAYS);
        for (Order order : orders) {
            if (!order.isScheduled()) {
                continue;
            }
            existingIds.add(order.getId());
            Schedule schedule = byId.get(order.getScheduleId());
            if (schedule == null || !schedule.isActive() || !LIVE.contains(order.getStatus())
                    || order.getSlotStart() == null) {
                continue;
            }
            LocalDate date = order.getSlotStart().atZone(SlotRules.STATION_ZONE).toLocalDate();
            addIfFuture(reminders, now, today, last, date, time, schedule.getId(), order.getId(),
                    order.getFulfilment(), windowOf(order), itemsOf(order));
        }
        for (Schedule schedule : schedules) {
            if (!schedule.isActive()) {
                continue;
            }
            for (LocalDate date : Recurrence.nextDeliveryDates(schedule, today, HORIZON_DAYS + 1)) {
                if (!date.isAfter(last) && !existingIds.contains(ScheduledOrderIds.idFor(schedule.getId(), date))) {
                    addIfFuture(reminders, now, today, last, date, time, schedule.getId(), null,
                            schedule.getFulfilment(), schedule.getSlot().display(), itemsOf(schedule, catalog));
                }
            }
        }
        reminders.sort(Comparator.comparing(Reminder::getRemindAt).thenComparing(Reminder::getDeliveryDate)
                .thenComparing(Reminder::getScheduleId));
        return List.copyOf(reminders);
    }

    /**
     * Returns the reminders that share the earliest reminder time (several schedules can deliver on
     * the same day), which is what the worker schedules next.
     *
     * @param schedules the buyer's schedules, required
     * @param orders the buyer's orders, required
     * @param catalog today's catalog, required
     * @param settings the station settings, required
     * @param now the current moment, required
     * @return the reminders for the next reminder moment; empty when none (paused, skipped, nothing
     *         upcoming)
     */
    @NonNull
    public List<Reminder> nextBatch(@NonNull List<Schedule> schedules, @NonNull List<Order> orders,
            @NonNull Catalog catalog, @NonNull StationSettings settings, @NonNull Instant now) {
        List<Reminder> all = upcoming(schedules, orders, catalog, settings, now);
        if (all.isEmpty()) {
            return List.of();
        }
        Instant first = all.get(0).getRemindAt();
        List<Reminder> batch = new ArrayList<>();
        for (Reminder reminder : all) {
            if (reminder.getRemindAt().equals(first)) {
                batch.add(reminder);
            }
        }
        return List.copyOf(batch);
    }

    private static void addIfFuture(List<Reminder> out, Instant now, LocalDate today, LocalDate last,
            LocalDate date, LocalTime time, String scheduleId, String orderId,
            Fulfilment fulfilment, String window, List<Reminder.Item> items) {
        if (date.isBefore(today) || date.isAfter(last)) {
            return;
        }
        Instant remindAt = date.minusDays(1).atTime(time).atZone(SlotRules.STATION_ZONE).toInstant();
        if (remindAt.isAfter(now)) {
            out.add(new Reminder(remindAt, date, scheduleId, orderId, fulfilment, window, items));
        }
    }

    private static String windowOf(Order order) {
        LocalTime start = order.getSlotStart().atZone(SlotRules.STATION_ZONE).toLocalTime();
        LocalTime end = order.getSlotEnd().atZone(SlotRules.STATION_ZONE).toLocalTime();
        return new TimeRange(start, end).display();
    }

    private static List<Reminder.Item> itemsOf(Order order) {
        List<Reminder.Item> items = new ArrayList<>();
        for (OrderLine line : order.getLines()) {
            items.add(new Reminder.Item(line.getName(), line.getQty()));
        }
        return items;
    }

    private static List<Reminder.Item> itemsOf(Schedule schedule, Catalog catalog) {
        ScheduleItems source = schedule.getItems();
        List<Reminder.Item> items = new ArrayList<>();
        String typeId = source.getWaterTypeId();
        String typeName = typeId == null ? "" : catalog.findWaterType(typeId).map(WaterType::getName).orElse(typeId);
        for (Map.Entry<String, Integer> e : source.getSizeQuantities().entrySet()) {
            String size = catalog.findSize(e.getKey()).map(ContainerSize::getName).orElse(e.getKey());
            items.add(new Reminder.Item(size + " " + typeName, e.getValue()));
        }
        for (Map.Entry<String, Integer> e : source.getAddonQuantities().entrySet()) {
            items.add(new Reminder.Item(catalog.findAddon(e.getKey()).map(AddonProduct::getName)
                    .orElse(e.getKey()), e.getValue()));
        }
        return items;
    }
}
