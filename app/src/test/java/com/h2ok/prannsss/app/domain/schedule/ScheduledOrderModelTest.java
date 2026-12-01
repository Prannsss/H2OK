package com.h2ok.prannsss.app.domain.schedule;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.data.fake.PlainNoticeTexts;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.Settlement;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.BuyerOrders;
import com.h2ok.prannsss.app.domain.order.CompletionBuilder;
import com.h2ok.prannsss.app.domain.order.CompletionResult;
import com.h2ok.prannsss.app.domain.order.NoticeKind;
import com.h2ok.prannsss.app.domain.order.OrderAction;
import com.h2ok.prannsss.app.domain.order.OrderQueue;
import com.h2ok.prannsss.app.domain.order.OrderTransitions;
import com.h2ok.prannsss.app.domain.order.StatusNotice;

import org.junit.Test;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

/** SCHEDULE orders behave like app orders, plus the PROCESSING and REFUNDED demo payment states. */
public class ScheduledOrderModelTest {

    private static final Instant LATER = Instant.parse("2026-11-30T03:00:00Z");

    private Order scheduled(PaymentMethod method) {
        Schedule s = ScheduleFixtures.builder("abc", Set.of(DayOfWeek.TUESDAY)).paymentMethod(method).build();
        return ScheduleFixtures.orderBuilder().build(new OccurrenceToCreate(s, ScheduleFixtures.TOMORROW),
                SeedCatalog.catalog(), AppOrderFixtures.settings(), ScheduleFixtures.customer()).getOrder();
    }

    private Order oneOffGcash() {
        return AppOrderFixtures.placementBuilder().build(
                AppOrderFixtures.deliveryDraft().withPaymentMethod(PaymentMethod.GCASH), SeedCatalog.catalog(),
                AppOrderFixtures.settings(), ScheduleFixtures.customer(), AppOrderFixtures.buyer()).withId("o1");
    }

    private Order through(Order order, OrderStatus... steps) {
        Order current = order;
        for (OrderStatus step : steps) {
            current = current.advanced(step, LATER);
        }
        return current;
    }

    private Order outForDelivery(Order order) {
        return through(order, OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.OUT_FOR_DELIVERY);
    }

    // ------------------------------------------------------------ Order invariants for SCHEDULE

    @Test
    public void aScheduleOrderNeedsAScheduleIdAndOnlyThoseOrdersHaveOne() {
        Order order = scheduled(PaymentMethod.CASH);
        assertTrue(order.isScheduled());
        assertEquals("abc", order.getScheduleId());
        assertThrows(IllegalArgumentException.class, () -> order.toBuilder().scheduleId(null).build());
        Order app = AppOrderFixtures.placedDelivery();
        assertNull(app.getScheduleId());
        assertThrows(IllegalArgumentException.class, () -> app.toBuilder().scheduleId("abc").build());
    }

    @Test
    public void aScheduleOrderIdMustFollowTheFixedPattern() {
        Order order = scheduled(PaymentMethod.CASH);
        assertThrows(IllegalArgumentException.class, () -> order.withId("order1"));
        assertThrows(IllegalArgumentException.class, () -> order.withId("sched_other_20261201"));
    }

    @Test
    public void aScheduleOrderHasNoPickupDepositOrBorrowedGallons() {
        Order order = scheduled(PaymentMethod.CASH);
        assertThrows(IllegalArgumentException.class,
                () -> order.toBuilder().fulfilment(Fulfilment.PICKUP).deliveryAddress(null).build());
        assertThrows(IllegalArgumentException.class, () -> order.toBuilder().borrowedGallons(1)
                .depositCentavos(15_000L).totalCentavos(order.getTotalCentavos() + 15_000L).build());
    }

    @Test
    public void aScheduleOrderNeedsABuyerAddressAndSlotLikeAnAppOrder() {
        Order order = scheduled(PaymentMethod.CASH);
        assertThrows(IllegalArgumentException.class, () -> order.toBuilder().buyerUid(null).build());
        assertThrows(IllegalArgumentException.class, () -> order.toBuilder().deliveryAddress(null).build());
        assertThrows(IllegalArgumentException.class, () -> order.toBuilder().slot(null, null).build());
        assertEquals(Channel.SCHEDULE, order.toBuilder().build().getChannel());
        assertEquals(order, order.toBuilder().build());
    }

    @Test
    public void everyChannelKnowsWhetherABuyerOwnsIt() {
        assertTrue(Channel.APP.isBuyerOrder());
        assertTrue(Channel.SCHEDULE.isBuyerOrder());
        assertFalse(Channel.WALK_IN.isBuyerOrder());
    }

    // ------------------------------------------------------------ queue, transitions, buyer orders

    @Test
    public void theOwnerQueueListsScheduleOrdersLikeAppOrders() {
        Order sched = scheduled(PaymentMethod.CASH);
        OrderQueue queue = OrderQueue.of(List.of(sched), ScheduleFixtures.NOW);
        assertEquals(1, queue.getNewOrders().size());
        Order accepted = sched.advanced(OrderStatus.ACCEPTED, LATER);
        assertEquals(1, OrderQueue.of(List.of(accepted), ScheduleFixtures.NOW).getActiveOrders().size());
        assertEquals(OrderQueue.Segment.NEW, OrderQueue.segmentOf(sched));
    }

    @Test
    public void transitionsTreatScheduleOrdersLikeAppOrders() {
        Order sched = scheduled(PaymentMethod.CASH);
        Order app = AppOrderFixtures.placedDelivery();
        assertEquals(OrderTransitions.allowedNext(app, Role.OWNER), OrderTransitions.allowedNext(sched, Role.OWNER));
        assertEquals(OrderTransitions.allowedNext(app, Role.BUYER), OrderTransitions.allowedNext(sched, Role.BUYER));
        assertEquals(List.of(OrderStatus.CANCELLED), OrderTransitions.allowedNext(sched, Role.BUYER));
        assertEquals(OrderAction.ACCEPT, OrderTransitions.primaryAction(sched));
        assertTrue(OrderTransitions.canMove(sched, Role.OWNER, OrderStatus.DECLINED));
        Order preparing = through(sched, OrderStatus.ACCEPTED, OrderStatus.PREPARING);
        assertEquals(OrderAction.OUT_FOR_DELIVERY, OrderTransitions.primaryAction(preparing));
        assertTrue(OrderTransitions.canEditRiderNote(through(sched, OrderStatus.ACCEPTED)));
        assertEquals("Kuya Jun", through(sched, OrderStatus.ACCEPTED).withRiderNote("Kuya Jun").getRiderNote());
    }

    @Test
    public void buyerOrdersListScheduleOrdersAsInProgressAndPast() {
        Order sched = scheduled(PaymentMethod.CASH);
        assertTrue(BuyerOrders.isInProgress(sched));
        assertEquals(List.of(sched), BuyerOrders.inProgress(List.of(sched)));
        Order cancelled = sched.cancelled(LATER);
        assertEquals(List.of(cancelled), BuyerOrders.past(List.of(cancelled)));
        assertNotNull(BuyerOrders.activeOrder(List.of(sched)));
    }

    // ------------------------------------------------------------ PROCESSING / REFUNDED

    @Test
    public void aHeldDemoPaymentGoesThroughWhenTheOwnerCompletesTheOrder() {
        Order out = outForDelivery(scheduled(PaymentMethod.GCASH));
        assertEquals(PaymentStatus.PROCESSING, out.getPaymentStatus());
        Order done = out.completed(Settlement.alreadyPaid(), LATER);
        assertEquals(PaymentStatus.PAID, done.getPaymentStatus());
        assertEquals(OrderStatus.COMPLETED, done.getStatus());
        assertEquals(out.getPaymentRef(), done.getPaymentRef());
        assertFalse(done.isRefundedDemo());
    }

    @Test
    public void legacyPaidDemoOrdersStillCompleteAsPaid() {
        Order legacy = outForDelivery(oneOffGcash().toBuilder().paymentStatus(PaymentStatus.PAID).build());
        assertEquals(PaymentStatus.PAID, legacy.completed(Settlement.alreadyPaid(), LATER).getPaymentStatus());
    }

    @Test
    public void completionBuilderAcceptsAProcessingOrder() {
        CompletionBuilder builder = new CompletionBuilder(new StockCalculator(),
                Clock.fixed(LATER, ZoneOffset.UTC));
        Order out = outForDelivery(scheduled(PaymentMethod.MAYA));
        CompletionResult result = builder.build(out, SeedCatalog.catalog(), ScheduleFixtures.customer(),
                Settlement.alreadyPaid());
        assertEquals(PaymentStatus.PAID, result.getOrder().getPaymentStatus());
        assertEquals(OrderStatus.COMPLETED, result.getOrder().getStatus());
    }

    @Test
    public void cashAndUtangCannotSettleAHeldDemoPayment() {
        Order out = outForDelivery(scheduled(PaymentMethod.GCASH));
        assertThrows(IllegalArgumentException.class, () -> out.completed(Settlement.cash(null), LATER));
        assertThrows(IllegalArgumentException.class, () -> out.completed(Settlement.utang(), LATER));
        assertThrows(IllegalArgumentException.class,
                () -> outForDelivery(scheduled(PaymentMethod.CASH)).completed(Settlement.alreadyPaid(), LATER));
    }

    @Test
    public void cancellingReleasesAHeldPayment() {
        Order cancelled = scheduled(PaymentMethod.GCASH).cancelled(LATER);
        assertEquals(PaymentStatus.REFUNDED, cancelled.getPaymentStatus());
        assertTrue(cancelled.isRefundedDemo());
        assertNotNull(cancelled.getPaymentRef());
        assertEquals(PaymentStatus.UNPAID, scheduled(PaymentMethod.CASH).cancelled(LATER).getPaymentStatus());
    }

    @Test
    public void decliningReleasesAHeldPayment() {
        Order declined = scheduled(PaymentMethod.MAYA).declined(DeclineReason.OUT_OF_STOCK, null, LATER);
        assertEquals(PaymentStatus.REFUNDED, declined.getPaymentStatus());
        assertTrue(declined.isRefundedDemo());
        Order oneOff = oneOffGcash().declined(DeclineReason.NO_RIDER, null, LATER);
        assertEquals(PaymentStatus.REFUNDED, oneOff.getPaymentStatus());
    }

    @Test
    public void processingInvariants() {
        Order sched = scheduled(PaymentMethod.GCASH);
        assertThrows(IllegalArgumentException.class,
                () -> scheduled(PaymentMethod.CASH).toBuilder().paymentStatus(PaymentStatus.PROCESSING).build());
        assertThrows(IllegalArgumentException.class, () -> sched.toBuilder().paymentRef(null).build());
        assertThrows(IllegalArgumentException.class, () -> sched.toBuilder().status(OrderStatus.CANCELLED)
                .cancelledAt(LATER).build());
        assertThrows(IllegalArgumentException.class, () -> outForDelivery(sched).toBuilder()
                .status(OrderStatus.COMPLETED).build());
        // Every non-final status may hold it.
        for (OrderStatus status : List.of(OrderStatus.ACCEPTED, OrderStatus.PREPARING,
                OrderStatus.OUT_FOR_DELIVERY)) {
            assertEquals(PaymentStatus.PROCESSING, sched.toBuilder().status(status).build().getPaymentStatus());
        }
    }

    @Test
    public void refundedInvariants() {
        Order sched = scheduled(PaymentMethod.GCASH);
        assertThrows(IllegalArgumentException.class,
                () -> sched.toBuilder().paymentStatus(PaymentStatus.REFUNDED).build());
        assertThrows(IllegalArgumentException.class, () -> scheduled(PaymentMethod.CASH).cancelled(LATER)
                .toBuilder().paymentStatus(PaymentStatus.REFUNDED).build());
        assertEquals(PaymentStatus.REFUNDED, sched.cancelled(LATER).toBuilder().build().getPaymentStatus());
    }

    @Test
    public void aCompletedOrderIsNeverProcessing() {
        Order out = outForDelivery(scheduled(PaymentMethod.GCASH));
        assertThrows(IllegalArgumentException.class, () -> out.toBuilder().status(OrderStatus.COMPLETED).build());
    }

    @Test
    public void queueAndBuyerOrdersHandleProcessingAndRefunded() {
        Order held = scheduled(PaymentMethod.GCASH);
        assertEquals(1, OrderQueue.of(List.of(held), ScheduleFixtures.NOW).getNewOrders().size());
        Order refunded = held.declined(DeclineReason.OUT_OF_STOCK, null, LATER);
        assertEquals(1, OrderQueue.of(List.of(refunded), ScheduleFixtures.NOW).getDoneOrders().size());
        assertTrue(BuyerOrders.isInProgress(held));
        assertFalse(BuyerOrders.isInProgress(refunded));
        assertEquals(List.of(refunded), BuyerOrders.past(List.of(refunded)));
    }

    @Test
    public void oneOffDemoOrdersAreProcessingToo() {
        Order oneOff = oneOffGcash();
        assertEquals(PaymentStatus.PROCESSING, oneOff.getPaymentStatus());
        assertEquals(PaymentStatus.REFUNDED, oneOff.cancelled(LATER).getPaymentStatus());
        assertEquals(PaymentStatus.PAID, outForDelivery(oneOff).completed(Settlement.alreadyPaid(), LATER)
                .getPaymentStatus());
    }

    // ------------------------------------------------------------ notices

    @Test
    public void statusNoticeStillGivesNothingForAPendingScheduleOrder() {
        assertNull(StatusNotice.of(scheduled(PaymentMethod.CASH)));
    }

    @Test
    public void bookedNoticeBuildsAnInboxNoteWithTheOrderNumber() {
        Order order = scheduled(PaymentMethod.CASH);
        StatusNotice notice = StatusNotice.booked(order, false).withOrderNumber("WR-0007");
        assertEquals(NoticeKind.BOOKED, notice.getKind());
        BuyerNotification note = notice.toNotification(new PlainNoticeTexts(), LATER);
        assertEquals("Your TUESDAY DELIVERY is booked", note.getTitle());
        assertTrue(note.getBody().contains("WR-0007"));
        assertEquals(order.getId(), note.getOrderId());
        assertFalse(note.isRead());
    }

    @Test
    public void cashFallbackNoticeIsADifferentKind() {
        assertEquals(NoticeKind.BOOKED_CASH_FALLBACK,
                StatusNotice.booked(scheduled(PaymentMethod.CASH), true).getKind());
        assertThrows(IllegalArgumentException.class, () -> StatusNotice.booked(AppOrderFixtures.placedDelivery(), false));
    }

    @Test
    public void skippedNoticeHasNoOrderAndCarriesTheReason() {
        Schedule s = ScheduleFixtures.weekly("abc", DayOfWeek.SATURDAY);
        OccurrenceSkip skip = new OccurrenceSkip(s, LocalDate.of(2026, 12, 5), SkipReason.STATION_CLOSED);
        StatusNotice notice = StatusNotice.skipped(skip);
        assertEquals(NoticeKind.SKIPPED, notice.getKind());
        assertNull(notice.getOrderId());
        assertNull(notice.getOrderNumber());
        assertEquals(SkipReason.STATION_CLOSED, notice.getSkipReason());
        BuyerNotification note = notice.toNotification(new PlainNoticeTexts(), LATER);
        assertNull(note.getOrderId());
        assertEquals("Your SATURDAY DELIVERY was skipped", note.getTitle());
        assertEquals("skip_abc_20261205", note.withId(skip.getNotificationId()).getId());
    }

    @Test
    public void completedAndDeclinedNoticesDescribeTheDemoPayment() {
        Order done = outForDelivery(scheduled(PaymentMethod.GCASH)).completed(Settlement.alreadyPaid(), LATER);
        StatusNotice completed = StatusNotice.of(done);
        assertEquals(NoticeKind.COMPLETED_DELIVERED, completed.getKind());
        assertTrue(completed.isDemoPaid());
        assertFalse(StatusNotice.of(outForDelivery(scheduled(PaymentMethod.CASH))
                .completed(Settlement.cash(null), LATER)).isDemoPaid());
        StatusNotice declined = StatusNotice.of(scheduled(PaymentMethod.GCASH)
                .declined(DeclineReason.OUT_OF_STOCK, null, LATER));
        assertEquals(NoticeKind.DECLINED, declined.getKind());
        assertTrue(declined.isRefundedDemo());
        assertNull(StatusNotice.of(scheduled(PaymentMethod.GCASH).cancelled(LATER)));
    }
}
