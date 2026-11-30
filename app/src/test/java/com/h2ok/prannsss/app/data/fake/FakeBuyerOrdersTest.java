package com.h2ok.prannsss.app.data.fake;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public class FakeBuyerOrdersTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeOrderRepository orders;

    @Before
    public void setUp() {
        orders = new FakeOrderRepository(Clock.fixed(AppOrderFixtures.NOW, ZoneOffset.UTC));
    }

    private Result<Order> place(Order order) {
        AtomicReference<Result<Order>> out = new AtomicReference<>();
        orders.placeOrder(order, out::set);
        return out.get();
    }

    private Result<Void> cancel(Order order) {
        AtomicReference<Result<Void>> out = new AtomicReference<>();
        orders.cancelOrder(order, out::set);
        return out.get();
    }

    @Test
    public void placeOrderAssignsTheNextWrNumberAtOnce() {
        Result<Order> first = place(AppOrderFixtures.placedDelivery());
        Result<Order> second = place(AppOrderFixtures.placedDelivery());
        assertTrue(first.isSuccess());
        assertEquals("WR-0001", first.getValue().getNumber().getValue());
        assertEquals("WR-0002", second.getValue().getNumber().getValue());
        assertFalse(first.getValue().getId().equals(Order.NEW_ID));
        assertEquals(OrderStatus.PENDING, first.getValue().getStatus());
    }

    @Test
    public void placeOrderNeedsAConnection() {
        orders.setOffline(true);
        Result<Order> result = place(AppOrderFixtures.placedDelivery());
        assertFalse(result.isSuccess());
        assertEquals(AppError.Kind.NETWORK, result.getError().getKind());
    }

    @Test
    public void placeOrderRefusesAnOrderThatIsNotANewPendingAppOrder() {
        Order saved = place(AppOrderFixtures.placedDelivery()).getValue();
        assertEquals(AppError.Kind.INVALID_INPUT, place(saved).getError().getKind());
    }

    @Test
    public void cancelWorksWhilePendingOnly() {
        Order saved = place(AppOrderFixtures.placedDelivery()).getValue();
        assertTrue(cancel(saved).isSuccess());
        assertEquals(OrderStatus.CANCELLED, orders.getOrder(saved.getId()).getStatus());
        assertEquals(AppOrderFixtures.NOW, orders.getOrder(saved.getId()).getCancelledAt());
        // cancelling twice is refused
        assertEquals(AppError.Kind.INVALID_INPUT, cancel(saved).getError().getKind());
    }

    @Test
    public void cancelIsRefusedAfterTheOwnerAccepts() {
        Order saved = place(AppOrderFixtures.placedDelivery()).getValue();
        orders.advance(saved.getId(), OrderStatus.ACCEPTED, null);
        Result<Void> result = cancel(saved);
        assertFalse(result.isSuccess());
        assertEquals(AppError.Kind.INVALID_INPUT, result.getError().getKind());
        assertEquals(OrderStatus.ACCEPTED, orders.getOrder(saved.getId()).getStatus());
    }

    @Test
    public void cancelOfAnUnknownOrderIsNotFound() {
        assertEquals(AppError.Kind.NOT_FOUND, cancel(AppOrderFixtures.placedDelivery()).getError().getKind());
    }

    @Test
    public void observeMyOrdersListsOnlyThisBuyersOrdersNewestFirst() {
        androidx.lifecycle.LiveData<Result<List<Order>>> mine = orders.observeMyOrders("buyer1");
        androidx.lifecycle.LiveData<Result<List<Order>>> other = orders.observeMyOrders("someoneElse");
        assertTrue(mine.getValue().getValue().isEmpty());

        Order first = place(AppOrderFixtures.placedDelivery()).getValue();
        orders.putOrder(first.toBuilder().id("older").number(first.getNumber())
                .createdAt(AppOrderFixtures.NOW.minusSeconds(3_600)).build());
        orders.putOrder(AppOrderFixtures.placedDelivery().toBuilder().id("walkInLookalike").buyerUid("someoneElse")
                .build());

        List<Order> list = mine.getValue().getValue();
        assertEquals(2, list.size());
        assertEquals(first.getId(), list.get(0).getId());
        assertEquals("older", list.get(1).getId());
        assertEquals(1, other.getValue().getValue().size());
    }

    @Test
    public void observeMyOrdersSeesStatusChangesLive() {
        androidx.lifecycle.LiveData<Result<List<Order>>> mine = orders.observeMyOrders("buyer1");
        Order saved = place(AppOrderFixtures.placedDelivery()).getValue();
        orders.advance(saved.getId(), OrderStatus.PREPARING, null);
        assertEquals(OrderStatus.PREPARING, mine.getValue().getValue().get(0).getStatus());
    }

    @Test
    public void saveSlotsSortsAndStoresThem() {
        FakeStationRepository station = new FakeStationRepository();
        DeliverySlot late = DeliverySlot.of(LocalTime.of(15, 0), LocalTime.of(17, 0));
        DeliverySlot early = DeliverySlot.of(LocalTime.of(8, 0), LocalTime.of(10, 0));
        AtomicReference<Result<Void>> out = new AtomicReference<>();
        station.saveSlots(List.of(late, early), out::set);
        assertTrue(out.get().isSuccess());
        StationSettings stored = station.observeSettings().getValue().getValue();
        assertEquals(List.of(early, late), stored.getSlots());
    }

    @Test
    public void saveSlotsKeepsOtherSettingsAndRefusesOverlaps() {
        FakeStationRepository station = new FakeStationRepository();
        station.setSettings(StationSettings.defaults().toBuilder().deliveryFeeCentavos(2_500L).build());
        AtomicReference<Result<Void>> out = new AtomicReference<>();
        station.saveSlots(List.of(DeliverySlot.of(LocalTime.of(9, 0), LocalTime.of(11, 0)),
                DeliverySlot.of(LocalTime.of(10, 0), LocalTime.of(12, 0))), out::set);
        assertEquals(AppError.Kind.INVALID_INPUT, out.get().getError().getKind());

        station.saveSlots(List.of(DeliverySlot.of(LocalTime.of(9, 0), LocalTime.of(11, 0))), out::set);
        assertTrue(out.get().isSuccess());
        StationSettings stored = station.observeSettings().getValue().getValue();
        assertEquals(1, stored.getSlots().size());
        assertEquals(2_500L, stored.getDeliveryFeeCentavos());
    }
}
