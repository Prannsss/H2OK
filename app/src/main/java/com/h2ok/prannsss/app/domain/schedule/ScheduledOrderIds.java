package com.h2ok.prannsss.app.domain.schedule;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Order;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The fixed Firestore document id of a schedule's order for one date: {@code
 * sched_{scheduleId}_{yyyyMMdd}}. Because the id is deterministic, creating the same occurrence
 * twice (from the buyer's phone and the owner's phone) is detected by the repository's
 * create-if-absent. Stateless helpers.
 */
public final class ScheduledOrderIds {

    private static final String PREFIX = "sched_";
    private static final DateTimeFormatter DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final int DATE_LENGTH = 8;

    private ScheduledOrderIds() {
    }

    /**
     * Returns the order id for a schedule on a date.
     *
     * @param scheduleId the schedule id, required
     * @param date the delivery date, required
     * @return for example {@code sched_abc123_20261203}
     */
    @NonNull
    public static String idFor(@NonNull String scheduleId, @NonNull LocalDate date) {
        return idPrefix(scheduleId) + DATE.format(Objects.requireNonNull(date, "date"));
    }

    /**
     * Returns the part of the id shared by all of a schedule's orders.
     *
     * @param scheduleId the schedule id, required
     * @return {@code sched_{scheduleId}_}
     */
    @NonNull
    public static String idPrefix(@NonNull String scheduleId) {
        return PREFIX + Objects.requireNonNull(scheduleId, "scheduleId") + "_";
    }

    /**
     * Reads the delivery date out of a scheduled order id.
     *
     * @param orderId any order id, required
     * @return the date, or empty when the id is not a scheduled order id
     */
    @NonNull
    public static Optional<LocalDate> dateOf(@NonNull String orderId) {
        Objects.requireNonNull(orderId, "orderId");
        if (!orderId.startsWith(PREFIX) || orderId.length() < PREFIX.length() + 2 + DATE_LENGTH) {
            return Optional.empty();
        }
        if (orderId.charAt(orderId.length() - DATE_LENGTH - 1) != '_') {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(orderId.substring(orderId.length() - DATE_LENGTH), DATE));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    /**
     * Collects the ids of the schedule orders in a list of orders (any status, including cancelled
     * ones: a cancelled occurrence must not be created again). Feed the result to {@code
     * OccurrencePlanner}.
     *
     * @param orders the observed orders, required
     * @return the ids of the SCHEDULE orders
     */
    @NonNull
    public static Set<String> of(@NonNull Collection<Order> orders) {
        Set<String> ids = new HashSet<>();
        for (Order order : Objects.requireNonNull(orders, "orders")) {
            if (order.getChannel() == Channel.SCHEDULE) {
                ids.add(order.getId());
            }
        }
        return Set.copyOf(ids);
    }

    /**
     * Returns the dates for which a schedule already has an order.
     *
     * @param scheduleId the schedule id, required
     * @param orderIds existing order ids, required
     * @return the dates
     */
    @NonNull
    public static Set<LocalDate> datesOf(@NonNull String scheduleId, @NonNull Collection<String> orderIds) {
        String prefix = idPrefix(scheduleId);
        Set<LocalDate> dates = new HashSet<>();
        for (String id : Objects.requireNonNull(orderIds, "orderIds")) {
            if (id.startsWith(prefix) && id.length() == prefix.length() + DATE_LENGTH) {
                dateOf(id).ifPresent(dates::add);
            }
        }
        return Set.copyOf(dates);
    }
}
