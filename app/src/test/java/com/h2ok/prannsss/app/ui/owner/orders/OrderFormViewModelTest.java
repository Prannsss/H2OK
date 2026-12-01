package com.h2ok.prannsss.app.ui.owner.orders;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeNotificationRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.CompletionBuilder;
import com.h2ok.prannsss.app.domain.order.HandlingFixtures;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class OrderFormViewModelTest {

    private static final String ID = "o1";

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeOrderRepository orders;
    private FakeNotificationRepository notifications;
    private FakeNetworkStatus network;
    private OrderFormViewModel viewModel;
    private final List<OrderNotice> outcomes = new ArrayList<>();

    @Before
    public void setUp() {
        Clock clock = Clock.fixed(OrderScreenFixtures.NOW, ZoneOffset.UTC);
        orders = new FakeOrderRepository(clock);
        notifications = new FakeNotificationRepository();
        orders.linkNotifications(notifications);
        network = new FakeNetworkStatus();
    }

    private void open(Order order) {
        orders.putOrder(order);
        OwnerOrderActions actions = new OwnerOrderActions(orders, network, new CompletionBuilder(
                new StockCalculator(), Clock.fixed(OrderScreenFixtures.NOW, ZoneOffset.UTC)));
        viewModel = new OrderFormViewModel(new SavedStateHandle(Map.of(
                OrderFormViewModel.ARG_ORDER_ID, ID)), orders, actions);
        viewModel.getOrder().observeForever(state -> { });
        viewModel.getOutcomes().observeForever(event -> {
            OrderNotice notice = event.consume();
            if (notice != null) {
                outcomes.add(notice);
            }
        });
    }

    private static Order pending() {
        return OrderScreenFixtures.pending(ID, 43, Fulfilment.DELIVERY);
    }

    private static Order in(Fulfilment fulfilment, OrderStatus status) {
        return OrderScreenFixtures.in(OrderScreenFixtures.pending(ID, 43, fulfilment), status);
    }

    private static Order completed() {
        return HandlingFixtures.completedPaid(Fulfilment.DELIVERY).toBuilder().id(ID).build();
    }

    // Decline

    @Test
    public void declineNeedsAReason() {
        open(pending());

        Set<FormError> errors = viewModel.decline(null, "");

        assertEquals(EnumSet.of(FormError.REASON_REQUIRED), errors);
        assertEquals(OrderStatus.PENDING, orders.getOrder(ID).getStatus());
    }

    @Test
    public void declineWithOtherNeedsANote() {
        open(pending());

        assertEquals(EnumSet.of(FormError.NOTE_REQUIRED), viewModel.decline(DeclineReason.OTHER, "  "));
        assertEquals(EnumSet.of(FormError.NOTE_REQUIRED), viewModel.decline(DeclineReason.OTHER, null));
        assertEquals(OrderStatus.PENDING, orders.getOrder(ID).getStatus());
    }

    @Test
    public void declineNoteCannotBeTooLong() {
        open(pending());

        Set<FormError> errors = viewModel.decline(DeclineReason.OTHER,
                "x".repeat(OrderFormViewModel.MAX_NOTE_LENGTH + 1));

        assertTrue(errors.contains(FormError.NOTE_TOO_LONG));
    }

    @Test
    public void declineSavesTheReasonAndTellsTheBuyer() {
        open(pending());

        Set<FormError> errors = viewModel.decline(DeclineReason.OUT_OF_STOCK, "");

        assertTrue(errors.isEmpty());
        Order stored = orders.getOrder(ID);
        assertEquals(OrderStatus.DECLINED, stored.getStatus());
        assertEquals(DeclineReason.OUT_OF_STOCK, stored.getDeclineReason());
        assertTrue(stored.getDeclineNote() == null || stored.getDeclineNote().isEmpty());
        assertEquals(OrderNotice.of(OrderNotice.Kind.DECLINED, "WR-0043"), outcomes.get(0));
        assertEquals(1, notifications.getAll(AppOrderFixtures.BUYER_UID).size());
    }

    @Test
    public void declineWithOtherKeepsTheTrimmedNote() {
        open(pending());

        viewModel.decline(DeclineReason.OTHER, "  Pump is broken  ");

        assertEquals("Pump is broken", orders.getOrder(ID).getDeclineNote());
    }

    @Test
    public void onlyAPendingOrderCanBeDeclined() {
        open(in(Fulfilment.DELIVERY, OrderStatus.ACCEPTED));

        Set<FormError> errors = viewModel.decline(DeclineReason.NO_RIDER, null);

        assertTrue(errors.contains(FormError.NOT_ALLOWED));
        assertEquals(OrderStatus.ACCEPTED, orders.getOrder(ID).getStatus());
    }

    @Test
    public void declineOfflineIsBlocked() {
        open(pending());
        network.setOnline(false);

        viewModel.decline(DeclineReason.STATION_CLOSED, null);

        assertEquals(OrderStatus.PENDING, orders.getOrder(ID).getStatus());
        assertEquals(OrderNotice.Kind.NEEDS_INTERNET, outcomes.get(0).getKind());
    }

    @Test
    public void staleDeclineSaysTheOrderChanged() {
        open(pending());
        orders.setFailure(AppError.of(AppError.Kind.INVALID_INPUT, "The order is now CANCELLED"));

        viewModel.decline(DeclineReason.NO_RIDER, null);

        assertEquals(OrderNotice.Kind.STALE, outcomes.get(0).getKind());
    }

    // Void

    @Test
    public void voidNeedsAReasonAndOtherNeedsANote() {
        open(completed());

        assertEquals(EnumSet.of(FormError.REASON_REQUIRED), viewModel.voidOrder(null, null));
        assertEquals(EnumSet.of(FormError.NOTE_REQUIRED), viewModel.voidOrder(VoidReason.OTHER, ""));
        assertEquals(OrderStatus.COMPLETED, orders.getOrder(ID).getStatus());
    }

    @Test
    public void completedAppOrderCanBeVoidedAndTheBuyerIsTold() {
        open(completed());

        Set<FormError> errors = viewModel.voidOrder(VoidReason.CUSTOMER_RETURNED, "");

        assertTrue(errors.isEmpty());
        Order stored = orders.getOrder(ID);
        assertEquals(OrderStatus.VOIDED, stored.getStatus());
        assertEquals(VoidReason.CUSTOMER_RETURNED, stored.getVoidReason());
        assertEquals(OrderNotice.of(OrderNotice.Kind.VOIDED, stored.getNumber().getValue()), outcomes.get(0));
        assertFalse(notifications.getAll(AppOrderFixtures.BUYER_UID).isEmpty());
    }

    @Test
    public void onlyACompletedOrderCanBeVoided() {
        open(pending());

        assertTrue(viewModel.voidOrder(VoidReason.WRONG_ITEM, null).contains(FormError.NOT_ALLOWED));
        assertEquals(OrderStatus.PENDING, orders.getOrder(ID).getStatus());
    }

    @Test
    public void voidOfflineIsBlocked() {
        open(completed());
        network.setOnline(false);

        viewModel.voidOrder(VoidReason.WRONG_AMOUNT, null);

        assertEquals(OrderStatus.COMPLETED, orders.getOrder(ID).getStatus());
        assertEquals(OrderNotice.Kind.NEEDS_INTERNET, outcomes.get(0).getKind());
    }

    // Rider note

    @Test
    public void riderNoteCanBeSavedWhileAccepted() {
        open(in(Fulfilment.DELIVERY, OrderStatus.ACCEPTED));

        Set<FormError> errors = viewModel.saveRiderNote("  Kuya Jun, blue motorbike ");

        assertTrue(errors.isEmpty());
        assertEquals("Kuya Jun, blue motorbike", orders.getOrder(ID).getRiderNote());
        assertEquals(OrderNotice.Kind.RIDER_NOTE_SAVED, outcomes.get(0).getKind());
    }

    @Test
    public void blankRiderNoteClearsIt() {
        open(in(Fulfilment.DELIVERY, OrderStatus.PREPARING).toBuilder().riderNote("Kuya Jun").build());

        assertTrue(viewModel.saveRiderNote("   ").isEmpty());

        assertTrue(orders.getOrder(ID).getRiderNote() == null
                || orders.getOrder(ID).getRiderNote().isBlank());
    }

    @Test
    public void riderNoteIsRefusedForPickupAndFinishedOrders() {
        open(in(Fulfilment.PICKUP, OrderStatus.ACCEPTED));
        assertTrue(viewModel.saveRiderNote("Hi").contains(FormError.NOT_ALLOWED));

        orders.putOrder(completed());
        assertTrue(viewModel.saveRiderNote("Hi").contains(FormError.NOT_ALLOWED));
    }

    @Test
    public void riderNoteCannotBeLongerThanTheLimit() {
        open(in(Fulfilment.DELIVERY, OrderStatus.ACCEPTED));

        Set<FormError> errors = viewModel.saveRiderNote("x".repeat(Order.MAX_RIDER_NOTE_LENGTH + 1));

        assertEquals(EnumSet.of(FormError.NOTE_TOO_LONG), errors);
        assertTrue(outcomes.isEmpty());
    }

    // Out for delivery

    @Test
    public void sendOutWithANoteShowsItToTheBuyer() {
        open(in(Fulfilment.DELIVERY, OrderStatus.PREPARING));

        assertTrue(viewModel.sendOut("Kuya Jun, blue motorbike").isEmpty());

        Order stored = orders.getOrder(ID);
        assertEquals(OrderStatus.OUT_FOR_DELIVERY, stored.getStatus());
        assertEquals("Kuya Jun, blue motorbike", stored.getRiderNote());
        assertEquals(OrderNotice.Kind.OUT_FOR_DELIVERY, outcomes.get(0).getKind());
    }

    @Test
    public void skippingTheNoteSendsTheOrderOutWithoutOne() {
        open(in(Fulfilment.DELIVERY, OrderStatus.PREPARING));

        assertTrue(viewModel.sendOut(null).isEmpty());

        assertEquals(OrderStatus.OUT_FOR_DELIVERY, orders.getOrder(ID).getStatus());
        assertNull(orders.getOrder(ID).getRiderNote());
    }

    @Test
    public void sendOutOnlyWorksForAPreparingDeliveryOrder() {
        open(in(Fulfilment.PICKUP, OrderStatus.PREPARING));
        assertTrue(viewModel.sendOut(null).contains(FormError.NOT_ALLOWED));

        orders.putOrder(in(Fulfilment.DELIVERY, OrderStatus.ACCEPTED));
        assertTrue(viewModel.sendOut(null).contains(FormError.NOT_ALLOWED));
        assertNotNull(orders.getOrder(ID));
    }

    @Test
    public void needsAnOrderId() {
        OwnerOrderActions actions = new OwnerOrderActions(orders, network, new CompletionBuilder(
                new StockCalculator(), Clock.fixed(OrderScreenFixtures.NOW, ZoneOffset.UTC)));
        assertThrows(IllegalArgumentException.class,
                () -> new OrderFormViewModel(new SavedStateHandle(), orders, actions));
    }

    @Test
    public void declineNoteSpacingIsCleaned() {
        open(pending());

        viewModel.decline(DeclineReason.OTHER, "  Pump   is \n  broken  ");

        assertEquals("Pump is broken", orders.getOrder(ID).getDeclineNote());
    }

    @Test
    public void riderNoteSpacingIsCleaned() {
        open(in(Fulfilment.DELIVERY, OrderStatus.ACCEPTED));

        assertTrue(viewModel.saveRiderNote("  Kuya   Jun,  blue   motorbike ").isEmpty());

        assertEquals("Kuya Jun, blue motorbike", orders.getOrder(ID).getRiderNote());
    }
}
