package com.h2ok.prannsss.app.domain.schedule;

import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.OrderDraftPricer;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Test helper: schedules for the buyer and station of {@link AppOrderFixtures} (Monday 2026-11-30, 09:00 Manila). */
public final class ScheduleFixtures {

    public static final Instant NOW = AppOrderFixtures.NOW;
    public static final LocalDate TODAY = AppOrderFixtures.TODAY;
    public static final LocalDate TOMORROW = TODAY.plusDays(1);
    public static final Instant CREATED = Instant.parse("2026-11-20T01:00:00Z");

    private ScheduleFixtures() {
    }

    /** A builder: 3 round 5-gal purified, delivery, 10-12, cash, weekly, started long ago. */
    public static Schedule.Builder builder(String id, Set<DayOfWeek> days) {
        return Schedule.builder().id(id).buyerUid(AppOrderFixtures.BUYER_UID)
                .customer(AppOrderFixtures.BUYER_UID, "Maria Santos")
                .items(ScheduleItems.of(Map.of(SeedCatalog.ROUND5, 3), SeedCatalog.PURIFIED, Map.of()))
                .fulfilment(Fulfilment.DELIVERY).address(AppOrderFixtures.address())
                .slot(AppOrderFixtures.MORNING).daysOfWeek(days).intervalWeeks(1)
                .startDate(LocalDate.of(2026, 11, 1)).paymentMethod(PaymentMethod.CASH)
                .createdAt(CREATED).updatedAt(CREATED);
    }

    public static Schedule weekly(String id, DayOfWeek... days) {
        return builder(id, Set.of(days)).build();
    }

    public static Schedule withSlot(String id, DayOfWeek day, DeliverySlot slot) {
        return builder(id, Set.of(day)).slot(slot).build();
    }

    public static Customer customer() {
        return AppOrderFixtures.customer(true, 50_000L, 0L);
    }

    public static OrderDraftPricer pricer() {
        return new OrderDraftPricer(new PriceCalculator());
    }

    public static ScheduleOrderBuilder orderBuilder() {
        return new ScheduleOrderBuilder(pricer(), Clock.fixed(NOW, ZoneOffset.UTC), new Random(3));
    }

    public static Map<String, Customer> customers() {
        return Map.of(AppOrderFixtures.BUYER_UID, customer());
    }
}
