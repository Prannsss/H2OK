package com.h2ok.prannsss.app.data.fake;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Settlement;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.CompletionBuilder;
import com.h2ok.prannsss.app.domain.order.HandlingFixtures;
import com.h2ok.prannsss.app.domain.order.OrderQueue;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public class FakeOrderHandlingTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private static final Instant NOW = HandlingFixtures.LATER;
    private static final String BUYER = AppOrderFixtures.BUYER_UID;

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private FakeOrderRepository orders;
    private FakeNotificationRepository notifications;
    private FakeInventoryRepository inventory;
    private FakeCustomerRepository customers;
    private CompletionBuilder completion;

    @Before
    public void setUp() {
        orders = new FakeOrderRepository(clock);
        notifications = new FakeNotificationRepository();
        inventory = new FakeInventoryRepository();
        customers = new FakeCustomerRepository();
        orders.linkNotifications(notifications);
        orders.link(inventory, customers);
        inventory.seedItems();
        customers.putCustomer(HandlingFixtures.creditCustomer(0L));
        completion = new CompletionBuilder(new StockCalculator(), clock);
    }

    private <T> T value(AtomicReference<Result<T>> ref) {
        assertNotNull(ref.get());
        assertTrue(String.valueOf(ref.get()), ref.get().isSuccess());
        return ref.get().getValue();
    }

    private Order place(Order order) {
        Order saved = order.withId("order1");
        orders.putOrder(saved);
        return saved;
    }

    private Order advanceTo(Order order, OrderStatus target) {
        Order current = order;
        while (current.getStatus() != target) {
            OrderStatus next = nextOf(current);
            AtomicReference<Result<Order>> out = new AtomicReference<>();
            orders.advance(current, next, null, out::set);
            current = value(out);
        }
        return current;
    }

    private static OrderStatus nextOf(Order order) {
        switch (order.getStatus()) {
            case PENDING:
                return OrderStatus.ACCEPTED;
            case ACCEPTED:
                return OrderStatus.PREPARING;
            default:
                return order.getFulfilment() == Fulfilment.PICKUP
                        ? OrderStatus.READY_FOR_PICKUP : OrderStatus.OUT_FOR_DELIVERY;
        }
    }

    @Test
    public void advanceMovesTheOrderAndNotifiesTheBuyer() {
        Order pending = place(HandlingFixtures.pending(Fulfilment.DELIVERY));
        AtomicReference<Result<Order>> out = new AtomicReference<>();
        orders.advance(pending, OrderStatus.ACCEPTED, null, out::set);
        assertEquals(OrderStatus.ACCEPTED, value(out).getStatus());
        assertEquals(OrderStatus.ACCEPTED, orders.getOrder("order1").getStatus());
        List<BuyerNotification> inbox = notifications.getAll(BUYER);
        assertEquals(1, inbox.size());
        assertEquals("Station said yes", inbox.get(0).getTitle());
        assertEquals("order1", inbox.get(0).getOrderId());
        assertFalse(inbox.get(0).isRead());
    }

    @Test
    public void advanceRefusesAStaleOrderAndASkippedStep() {
        Order pending = place(HandlingFixtures.pending(Fulfilment.DELIVERY));
        AtomicReference<Result<Order>> skip = new AtomicReference<>();
        orders.advance(pending, OrderStatus.PREPARING, null, skip::set);
        assertEquals(AppError.Kind.INVALID_INPUT, skip.get().getError().getKind());
        Order accepted = advanceTo(pending, OrderStatus.ACCEPTED);
        AtomicReference<Result<Order>> stale = new AtomicReference<>();
        orders.advance(pending, OrderStatus.ACCEPTED, null, stale::set);
        assertEquals(AppError.Kind.INVALID_INPUT, stale.get().getError().getKind());
        assertEquals(OrderStatus.ACCEPTED, accepted.getStatus());
        assertEquals(1, notifications.getAll(BUYER).size());
    }

    @Test
    public void outForDeliveryCarriesTheRiderNoteIntoTheNotification() {
        Order preparing = advanceTo(place(HandlingFixtures.pending(Fulfilment.DELIVERY)), OrderStatus.PREPARING);
        AtomicReference<Result<Order>> out = new AtomicReference<>();
        orders.advance(preparing, OrderStatus.OUT_FOR_DELIVERY, "Kuya Jun, blue motorbike", out::set);
        assertEquals("Kuya Jun, blue motorbike", value(out).getRiderNote());
        BuyerNotification last = notifications.getAll(BUYER).get(0);
        assertEquals("On the way", last.getTitle());
        assertTrue(last.getBody().contains("Kuya Jun, blue motorbike"));
    }

    @Test
    public void setRiderNoteUpdatesTheOrderWithoutANotification() {
        Order accepted = advanceTo(place(HandlingFixtures.pending(Fulfilment.DELIVERY)), OrderStatus.ACCEPTED);
        int before = notifications.getAll(BUYER).size();
        AtomicReference<Result<Void>> r = new AtomicReference<>();
        orders.setRiderNote(accepted, "Kuya Jun", r::set);
        assertTrue(r.get().isSuccess());
        assertEquals("Kuya Jun", orders.getOrder("order1").getRiderNote());
        assertEquals(before, notifications.getAll(BUYER).size());
        AtomicReference<Result<Void>> pickup = new AtomicReference<>();
        Order pickupOrder = HandlingFixtures.pending(Fulfilment.PICKUP).withId("pk");
        orders.putOrder(pickupOrder);
        orders.setRiderNote(pickupOrder, "x", pickup::set);
        assertEquals(AppError.Kind.INVALID_INPUT, pickup.get().getError().getKind());
    }

    @Test
    public void declineStoresTheReasonAndNotifiesWithIt() {
        Order pending = place(HandlingFixtures.pending(Fulfilment.DELIVERY));
        AtomicReference<Result<Order>> out = new AtomicReference<>();
        orders.decline(pending, DeclineReason.OUT_OF_STOCK, null, out::set);
        assertEquals(DeclineReason.OUT_OF_STOCK, value(out).getDeclineReason());
        assertEquals("Station couldn't take it", notifications.getAll(BUYER).get(0).getTitle());
        assertTrue(notifications.getAll(BUYER).get(0).getBody().contains("OUT_OF_STOCK"));
        assertTrue(orders.getSavedMovements().isEmpty());
    }

    @Test
    public void declineOfACancelledOrderIsRefused() {
        Order pending = place(HandlingFixtures.pending(Fulfilment.DELIVERY));
        AtomicReference<Result<Void>> cancel = new AtomicReference<>();
        orders.cancelOrder(pending, cancel::set);
        AtomicReference<Result<Order>> out = new AtomicReference<>();
        orders.decline(pending, DeclineReason.NO_RIDER, null, out::set);
        assertEquals(AppError.Kind.INVALID_INPUT, out.get().getError().getKind());
    }

    @Test
    public void completeAppliesStockUtangGallonsAndNotifies() {
        Order order = place(HandlingFixtures.pending(Fulfilment.DELIVERY, PaymentMethod.UTANG, 2));
        Order out = advanceTo(order, OrderStatus.OUT_FOR_DELIVERY);
        Customer customer = customers.getCustomer(BUYER);
        AtomicReference<Result<Order>> done = new AtomicReference<>();
        orders.complete(completion.build(out, SeedCatalog.catalog(), customer, Settlement.utang()), done::set);
        Order saved = value(done);
        assertEquals(OrderStatus.COMPLETED, saved.getStatus());
        assertEquals(PaymentStatus.ON_CREDIT, saved.getPaymentStatus());
        assertEquals(saved, orders.getOrder("order1"));
        assertEquals(3, orders.getSavedMovements().size());
        assertEquals(1, orders.getSavedCreditEntries().size());
        assertEquals(1, orders.getSavedContainerEntries().size());
        assertEquals(saved.getTotalCentavos(), customers.getCustomer(BUYER).getBalanceCentavos());
        assertEquals(saved.getTotalCentavos(), customers.getCustomer(BUYER).getTotalSpentCentavos());
        assertEquals(1, customers.getCustomer(BUYER).getOrderCount());
        assertEquals("Delivered and paid", notifications.getAll(BUYER).get(0).getTitle());
    }

    @Test
    public void completeRefusesAnOrderThatMovedOn() {
        Order order = place(HandlingFixtures.pending(Fulfilment.DELIVERY));
        Order out = advanceTo(order, OrderStatus.OUT_FOR_DELIVERY);
        var result = completion.build(out, SeedCatalog.catalog(), customers.getCustomer(BUYER), Settlement.cash(null));
        AtomicReference<Result<Order>> first = new AtomicReference<>();
        orders.complete(result, first::set);
        assertTrue(first.get().isSuccess());
        AtomicReference<Result<Order>> second = new AtomicReference<>();
        orders.complete(result, second::set);
        assertEquals(AppError.Kind.INVALID_INPUT, second.get().getError().getKind());
        assertEquals(1, customers.getCustomer(BUYER).getOrderCount());
    }

    @Test
    public void voidingACompletedAppOrderReversesEverythingAndNotifies() {
        Order order = place(HandlingFixtures.pending(Fulfilment.DELIVERY, PaymentMethod.UTANG, 2));
        Order out = advanceTo(order, OrderStatus.OUT_FOR_DELIVERY);
        AtomicReference<Result<Order>> done = new AtomicReference<>();
        orders.complete(completion.build(out, SeedCatalog.catalog(), customers.getCustomer(BUYER),
                Settlement.utang()), done::set);
        Order saved = value(done);
        AtomicReference<Result<Void>> voided = new AtomicReference<>();
        orders.voidSale(saved, VoidReason.WRONG_ITEM, null, voided::set);
        assertTrue(String.valueOf(voided.get()), voided.get().isSuccess());
        assertEquals(OrderStatus.VOIDED, orders.getOrder("order1").getStatus());
        assertEquals(0L, customers.getCustomer(BUYER).getBalanceCentavos());
        assertEquals(0L, customers.getCustomer(BUYER).getTotalSpentCentavos());
        assertEquals(0, customers.getCustomer(BUYER).getOrderCount());
        assertEquals(2, orders.getSavedContainerEntries().size());
        assertEquals(-2, orders.getSavedContainerEntries().get(1).getGallonsDelta());
        assertEquals(6, orders.getSavedMovements().size());
        assertEquals("Voided by the station", notifications.getAll(BUYER).get(0).getTitle());
    }

    @Test
    public void queueHoldsAppOrdersFromTheLastEightDaysOnly() {
        Order fresh = HandlingFixtures.pending(Fulfilment.DELIVERY).withId("fresh");
        Order old = HandlingFixtures.pending(Fulfilment.DELIVERY).toBuilder().id("old")
                .createdAt(NOW.minusSeconds(9L * 86_400)).statusHistory(List.of(
                        new com.h2ok.prannsss.app.domain.model.StatusChange(OrderStatus.PENDING,
                                NOW.minusSeconds(9L * 86_400)))).build();
        orders.putOrder(fresh);
        orders.putOrder(old);
        AtomicReference<Result<List<Order>>> seen = new AtomicReference<>();
        orders.observeQueue().observeForever(seen::set);
        assertEquals(List.of("fresh"), ids(seen.get().getValue()));
        OrderQueue queue = OrderQueue.of(seen.get().getValue(), NOW);
        assertEquals(1, queue.count(OrderQueue.Segment.NEW));
        assertEquals(OrderRepository.QUEUE_WINDOW_DAYS, 8);
    }

    private static List<String> ids(List<Order> list) {
        return list.stream().map(Order::getId).collect(java.util.stream.Collectors.toList());
    }

    @Test
    public void inventoryIsDecrementedAtCompletionNotBefore() {
        Order order = place(HandlingFixtures.pending(Fulfilment.DELIVERY));
        Order out = advanceTo(order, OrderStatus.OUT_FOR_DELIVERY);
        AtomicReference<Result<List<InventoryItem>>> items = new AtomicReference<>();
        inventory.observeItems().observeForever(items::set);
        assertEquals(0, orders.getSavedMovements().size());
        orders.complete(completion.build(out, SeedCatalog.catalog(), customers.getCustomer(BUYER),
                Settlement.cash(null)), r -> { });
        assertEquals(3, orders.getSavedMovements().size());
    }
}
