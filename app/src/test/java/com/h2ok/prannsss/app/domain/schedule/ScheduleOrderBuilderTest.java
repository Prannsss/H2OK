package com.h2ok.prannsss.app.domain.schedule;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.NotOfferedException;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.NoticeKind;

import org.junit.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.util.Map;
import java.util.Set;

public class ScheduleOrderBuilderTest {

    private final ScheduleOrderBuilder builder = ScheduleFixtures.orderBuilder();
    private final StationSettings settings = AppOrderFixtures.settings();

    private Schedule schedule(PaymentMethod method) {
        return ScheduleFixtures.builder("abc", Set.of(DayOfWeek.TUESDAY)).paymentMethod(method).build();
    }

    private ScheduledOrderResult build(Schedule schedule, Catalog catalog, Customer customer) {
        return builder.build(new OccurrenceToCreate(schedule, ScheduleFixtures.TOMORROW), catalog, settings,
                customer);
    }

    @Test
    public void buildsAPendingScheduleOrderWithTheFixedId() {
        Order order = build(schedule(PaymentMethod.CASH), SeedCatalog.catalog(), ScheduleFixtures.customer())
                .getOrder();
        assertEquals("sched_abc_20261201", order.getId());
        assertEquals(Channel.SCHEDULE, order.getChannel());
        assertEquals("abc", order.getScheduleId());
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertTrue(order.isNumberPending());
        assertEquals(Fulfilment.DELIVERY, order.getFulfilment());
        assertEquals(AppOrderFixtures.BUYER_UID, order.getBuyerUid());
        assertEquals(0L, order.getDepositCentavos());
        assertEquals(0, order.getBorrowedGallons());
        assertEquals(1_000L * 3, order.getDeliveryFeeCentavos());
        assertEquals(3 * 3_000L + 3_000L, order.getTotalCentavos());
        assertEquals(Instant.parse("2026-12-01T02:00:00Z"), order.getSlotStart());
        assertEquals(Instant.parse("2026-12-01T04:00:00Z"), order.getSlotEnd());
        assertEquals("12 Rizal St", order.getDeliveryAddress().getLine());
        assertEquals(ScheduleFixtures.NOW, order.getCreatedAt());
    }

    @Test
    public void usesTodaysPricesNotTheOnesFromWhenTheScheduleWasMade() {
        Schedule s = schedule(PaymentMethod.CASH);
        long before = build(s, SeedCatalog.catalog(), ScheduleFixtures.customer()).getOrder().getSubtotalCentavos();
        RefillPrice dearer = RefillPrice.of(SeedCatalog.ROUND5, SeedCatalog.PURIFIED, 3_500L, true,
                SeedCatalog.price(SeedCatalog.ROUND5, SeedCatalog.PURIFIED).getRecipe());
        Catalog changed = Catalog.of(SeedCatalog.sizes(), SeedCatalog.types(),
                SeedCatalog.replace(SeedCatalog.prices(), p -> p.getId().equals(dearer.getId()), dearer),
                SeedCatalog.addons());
        long after = build(s, changed, ScheduleFixtures.customer()).getOrder().getSubtotalCentavos();
        assertEquals(9_000L, before);
        assertEquals(10_500L, after);
    }

    @Test
    public void cashIsUnpaidAndBooked() {
        ScheduledOrderResult result = build(schedule(PaymentMethod.CASH), SeedCatalog.catalog(),
                ScheduleFixtures.customer());
        assertEquals(PaymentMethod.CASH, result.getOrder().getPaymentMethod());
        assertEquals(PaymentStatus.UNPAID, result.getOrder().getPaymentStatus());
        assertFalse(result.isPaymentFellBack());
        assertEquals(NoticeKind.BOOKED, result.getNotice().getKind());
        assertEquals(ScheduleFixtures.TOMORROW, result.getNotice().getDate());
        assertEquals(DayOfWeek.TUESDAY, result.getNotice().getWeekday());
        assertEquals("10:00–12:00", result.getNotice().getWindow());
    }

    @Test
    public void utangWithinTheLimitStaysUtangAndUnpaid() {
        ScheduledOrderResult result = build(schedule(PaymentMethod.UTANG), SeedCatalog.catalog(),
                ScheduleFixtures.customer());
        assertEquals(PaymentMethod.UTANG, result.getOrder().getPaymentMethod());
        assertEquals(PaymentStatus.UNPAID, result.getOrder().getPaymentStatus());
        assertFalse(result.isPaymentFellBack());
    }

    @Test
    public void utangOverTheLimitFallsBackToCash() {
        Customer used = AppOrderFixtures.customer(true, 50_000L, 49_000L);
        ScheduledOrderResult result = build(schedule(PaymentMethod.UTANG), SeedCatalog.catalog(), used);
        assertEquals(PaymentMethod.CASH, result.getOrder().getPaymentMethod());
        assertEquals(PaymentStatus.UNPAID, result.getOrder().getPaymentStatus());
        assertTrue(result.isPaymentFellBack());
        assertEquals(NoticeKind.BOOKED_CASH_FALLBACK, result.getNotice().getKind());
    }

    @Test
    public void utangWithCreditOffFallsBackToCash() {
        Customer off = AppOrderFixtures.customer(false, 0L, 0L);
        assertTrue(build(schedule(PaymentMethod.UTANG), SeedCatalog.catalog(), off).isPaymentFellBack());
    }

    @Test
    public void gcashAndMayaAreHeldAsProcessingWithADemoReference() {
        Order gcash = build(schedule(PaymentMethod.GCASH), SeedCatalog.catalog(), ScheduleFixtures.customer())
                .getOrder();
        Order maya = build(schedule(PaymentMethod.MAYA), SeedCatalog.catalog(), ScheduleFixtures.customer())
                .getOrder();
        assertEquals(PaymentStatus.PROCESSING, gcash.getPaymentStatus());
        assertTrue(gcash.getPaymentRef().startsWith("GC-DEMO-"));
        assertEquals(PaymentStatus.PROCESSING, maya.getPaymentStatus());
        assertTrue(maya.getPaymentRef().startsWith("MY-DEMO-"));
    }

    @Test
    public void fetchAndRefillGetsTheFetchFee() {
        Schedule s = ScheduleFixtures.builder("abc", Set.of(DayOfWeek.TUESDAY))
                .fulfilment(Fulfilment.FETCH_REFILL).build();
        Order order = build(s, SeedCatalog.catalog(), ScheduleFixtures.customer()).getOrder();
        assertEquals(Fulfilment.FETCH_REFILL, order.getFulfilment());
        assertEquals(0L, order.getDeliveryFeeCentavos());
        assertEquals(3_000L, order.getFetchFeeCentavos());
    }

    @Test
    public void anItemThatIsNotOfferedFails() {
        Schedule s = ScheduleFixtures.builder("abc", Set.of(DayOfWeek.TUESDAY))
                .items(ScheduleItems.of(Map.of(SeedCatalog.JUG4, 1), SeedCatalog.MINERAL, Map.of())).build();
        assertThrows(NotOfferedException.class, () -> build(s, SeedCatalog.catalog(), ScheduleFixtures.customer()));
    }

    @Test
    public void aForeignCustomerIsRejected() {
        Customer other = Customer.of("someoneElse", "Other", null, false, 0L, 0L, 0L, 0, ScheduleFixtures.NOW);
        assertThrows(IllegalArgumentException.class,
                () -> build(schedule(PaymentMethod.CASH), SeedCatalog.catalog(), other));
    }

    @Test
    public void bookedNoticeTakesTheRealNumberLater() {
        ScheduledOrderResult result = build(schedule(PaymentMethod.CASH), SeedCatalog.catalog(),
                ScheduleFixtures.customer());
        assertEquals("WR-0042", result.getNotice().withOrderNumber("WR-0042").getOrderNumber());
        assertNull(result.getNotice().getSkipReason());
    }
}
