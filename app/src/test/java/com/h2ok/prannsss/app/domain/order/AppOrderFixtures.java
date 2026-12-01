package com.h2ok.prannsss.app.domain.order;

import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Random;

/** Test helper: a buyer, a station and a clock for app-order tests. */
public final class AppOrderFixtures {

    /** Monday 2026-11-30, 09:00 in Manila. The station is open (08:00-17:00, break 12:00-13:00). */
    public static final Instant NOW = Instant.parse("2026-11-30T01:00:00Z");
    public static final LocalDate TODAY = LocalDate.of(2026, 11, 30);
    public static final String BUYER_UID = "buyer1";

    public static final DeliverySlot MORNING = DeliverySlot.of(LocalTime.of(10, 0), LocalTime.of(12, 0));
    public static final DeliverySlot AFTERNOON = DeliverySlot.of(LocalTime.of(15, 0), LocalTime.of(17, 0));

    private AppOrderFixtures() {
    }

    public static StationSettings settings() {
        return StationSettings.defaults();
    }

    public static UserProfile buyer() {
        return UserProfile.builder().uid(BUYER_UID).role(Role.BUYER).fullName("Maria Santos")
                .email("maria@example.com").onboardingComplete(true).build();
    }

    public static Customer customer(boolean credit, long limit, long balance) {
        return Customer.of(BUYER_UID, "Maria Santos", null, credit, limit, balance, 0L, 0, NOW);
    }

    public static Address address() {
        return Address.builder().id("a1").line("12 Rizal St").barangay("San Jose").city("Antipolo")
                .landmark("Blue gate").isDefault(true).build();
    }

    public static SlotOption todayMorning() {
        return SlotOption.of(TODAY, MORNING);
    }

    public static OrderPlacementBuilder placementBuilder() {
        return new OrderPlacementBuilder(new OrderDraftPricer(new PriceCalculator()),
                Clock.fixed(NOW, ZoneOffset.UTC), new Random(7));
    }

    /** 3 round 5-gal purified, delivery today 10-12, to the default address, paid in cash. */
    public static OrderDraft deliveryDraft() {
        return OrderDraft.empty().withSizeQuantity(SeedCatalog.ROUND5, 3).withWaterType(SeedCatalog.PURIFIED)
                .withFulfilment(Fulfilment.DELIVERY).withAddress(address()).withSlot(todayMorning());
    }

    public static Order placedDelivery() {
        return placementBuilder().build(deliveryDraft(), SeedCatalog.catalog(), settings(),
                customer(false, 0L, 0L), buyer());
    }
}
