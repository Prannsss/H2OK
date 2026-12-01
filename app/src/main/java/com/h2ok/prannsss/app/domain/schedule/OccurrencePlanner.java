package com.h2ok.prannsss.app.domain.schedule;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.NotOfferedException;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.OrderDraftPricer;
import com.h2ok.prannsss.app.domain.order.SlotOption;
import com.h2ok.prannsss.app.domain.order.SlotRules;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Decides which scheduled orders to create now (spec section 9.4), without touching any data. Run
 * by the buyer's phone and by the owner's phone; correctness never depends on this class being run
 * once, because each order has a fixed id and the repository creates it only if absent.
 *
 * <p>The window (station zone {@link SlotRules#STATION_ZONE}):
 * <ul>
 *   <li><b>tomorrow</b>: every active schedule that delivers tomorrow gets its order (or a skip, see
 *       below);</li>
 *   <li><b>today</b> (decision D5, catching up a missed run): only when the order does not exist yet
 *       and the schedule's window starts at least {@link SlotRules#LEAD_TIME} from now; otherwise a
 *       {@link SkipReason#WINDOW_MISSED} skip, except for a schedule created today (the buyer just
 *       made it, a note would be noise);</li>
 *   <li>never the past, never beyond tomorrow; paused schedules, non-delivery days and the skip date
 *       produce nothing; dates whose order id is already in {@code existingOrderIds} produce
 *       nothing (also when that order was cancelled).</li>
 * </ul>
 * A date that would be created becomes a {@link OccurrenceSkip} instead when: the buyer's customer
 * record is missing, the window is not one of the station's slots any more, the station is closed
 * that day, the window is outside that day's hours or break, or an item is no longer offered.
 * Stateless apart from the injected pricer.
 */
public final class OccurrencePlanner {

    private final OrderDraftPricer pricer;

    /**
     * Creates a planner.
     *
     * @param pricer used to find out whether every item is still offered, required
     */
    public OccurrencePlanner(@NonNull OrderDraftPricer pricer) {
        this.pricer = Objects.requireNonNull(pricer, "pricer");
    }

    /**
     * Plans the orders to create and the deliveries to skip.
     *
     * @param schedules the schedules to look at (all active ones for the owner's phone, the buyer's
     *        own for the buyer's phone), required
     * @param now the current moment, required
     * @param settings the station settings, required
     * @param catalog today's catalog, required
     * @param customersById customer records by id, required
     * @param existingOrderIds ids of orders that already exist (see {@link ScheduledOrderIds#of});
     *        only an optimisation and a way to avoid repeated skip notes, required
     * @return the plan, ordered by date then schedule id
     */
    @NonNull
    public OccurrencePlan plan(@NonNull List<Schedule> schedules, @NonNull Instant now,
            @NonNull StationSettings settings, @NonNull Catalog catalog,
            @NonNull Map<String, Customer> customersById, @NonNull Set<String> existingOrderIds) {
        Objects.requireNonNull(schedules, "schedules");
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(settings, "settings");
        Objects.requireNonNull(catalog, "catalog");
        Objects.requireNonNull(customersById, "customersById");
        Objects.requireNonNull(existingOrderIds, "existingOrderIds");
        LocalDate today = SlotRules.today(now);
        List<OccurrenceToCreate> toCreate = new ArrayList<>();
        List<OccurrenceSkip> skips = new ArrayList<>();
        for (LocalDate date : List.of(today, today.plusDays(1))) {
            List<Schedule> sorted = new ArrayList<>(schedules);
            sorted.sort(Comparator.comparing(Schedule::getId));
            for (Schedule schedule : sorted) {
                if (!schedule.isActive() || !Recurrence.deliversOn(schedule, date)
                        || existingOrderIds.contains(ScheduledOrderIds.idFor(schedule.getId(), date))) {
                    continue;
                }
                SkipReason reason = problem(schedule, date, today, now, settings, catalog, customersById);
                if (reason == null) {
                    toCreate.add(new OccurrenceToCreate(schedule, date));
                } else if (reason != SkipReason.WINDOW_MISSED || createdBefore(schedule, date)) {
                    skips.add(new OccurrenceSkip(schedule, date, reason));
                }
            }
        }
        return new OccurrencePlan(toCreate, skips);
    }

    private SkipReason problem(Schedule schedule, LocalDate date, LocalDate today, Instant now,
            StationSettings settings, Catalog catalog, Map<String, Customer> customers) {
        if (date.equals(today) && !Recurrence.windowStillAhead(schedule, date, now)) {
            return SkipReason.WINDOW_MISSED;
        }
        if (!customers.containsKey(schedule.getCustomerId())) {
            return SkipReason.CUSTOMER_MISSING;
        }
        switch (SlotRules.dayAvailability(settings, SlotOption.of(date, schedule.getSlot()))) {
            case NOT_A_STATION_SLOT:
                return SkipReason.SLOT_REMOVED;
            case STATION_CLOSED_THAT_DAY:
                return SkipReason.STATION_CLOSED;
            case OUTSIDE_HOURS:
                return SkipReason.OUTSIDE_HOURS;
            default:
                break;
        }
        try {
            pricer.price(schedule.toOrderDraft(date), catalog, Fees.from(settings));
        } catch (NotOfferedException e) {
            return SkipReason.NOT_OFFERED;
        }
        return null;
    }

    private static boolean createdBefore(Schedule schedule, LocalDate date) {
        return SlotRules.today(schedule.getCreatedAt()).isBefore(date);
    }
}
