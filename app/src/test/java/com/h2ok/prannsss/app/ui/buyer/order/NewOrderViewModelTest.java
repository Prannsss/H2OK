package com.h2ok.prannsss.app.ui.buyer.order;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeAddressRepository;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.domain.PriceBreakdown;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.Recipe;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.OrderDraft;
import com.h2ok.prannsss.app.domain.order.OrderDraftPricer;
import com.h2ok.prannsss.app.domain.order.OrderPlacementBuilder;
import com.h2ok.prannsss.app.domain.order.ReorderBuilder;
import com.h2ok.prannsss.app.domain.order.ReorderResult;
import com.h2ok.prannsss.app.domain.order.SlotOption;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;

public class NewOrderViewModelTest {

    private static final String UID = AppOrderFixtures.BUYER_UID;
    private static final String ROUND = CatalogSeedData.ROUND5;
    private static final String JUG4 = CatalogSeedData.JUG4;
    private static final String PURIFIED = CatalogSeedData.PURIFIED;
    private static final String MINERAL = CatalogSeedData.MINERAL;

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeCatalogRepository catalog;
    private FakeStationRepository station;
    private FakeAuthRepository auth;
    private FakeUserRepository users;
    private FakeAddressRepository addresses;
    private FakeCustomerRepository customers;
    private FakeOrderRepository orders;
    private FakeNetworkStatus network;
    private Clock clock;
    private NewOrderViewModel viewModel;

    @Before
    public void setUp() {
        clock = Clock.fixed(AppOrderFixtures.NOW, ZoneOffset.UTC);
        catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        station = new FakeStationRepository();
        station.setSettings(StationSettings.defaults());
        auth = new FakeAuthRepository();
        auth.setSignedIn(UID, "maria@example.com");
        users = new FakeUserRepository();
        users.setProfile(AppOrderFixtures.buyer());
        addresses = new FakeAddressRepository();
        addresses.save(UID, AppOrderFixtures.address(), result -> { });
        customers = new FakeCustomerRepository();
        customers.putCustomer(AppOrderFixtures.customer(false, 0L, 0L));
        orders = new FakeOrderRepository(clock);
        network = new FakeNetworkStatus();
    }

    private NewOrderViewModel create(Clock withClock, String reorderOrderId) {
        OrderDraftPricer pricer = new OrderDraftPricer(new PriceCalculator());
        viewModel = new NewOrderViewModel(catalog, station, auth, users, addresses, customers, orders, network,
                pricer, new OrderPlacementBuilder(pricer, withClock, new Random(7)), new ReorderBuilder(),
                withClock);
        viewModel.start(reorderOrderId);
        return viewModel;
    }

    private NewOrderViewModel create() {
        return create(clock, null);
    }

    private NewOrderState state() {
        NewOrderState state = viewModel.getState().getValue();
        assertNotNull(state);
        return state;
    }

    private static <T> T consume(androidx.lifecycle.LiveData<ConsumableEvent<T>> live) {
        ConsumableEvent<T> event = live.getValue();
        return event == null ? null : event.consume();
    }

    /** Fills step 1 with 3 round 5-gal purified and moves to step 2. */
    private void threeRoundToHow() {
        viewModel.setSizeQuantity(ROUND, 3);
        viewModel.next();
    }

    private SlotOption firstSlotToday() {
        List<SlotOption> slots = state().getSlots();
        assertFalse(slots.isEmpty());
        return slots.get(0);
    }

    /** Delivery of 3 round purified to the default address in the first slot, moved to step 3. */
    private void deliveryToPay() {
        threeRoundToHow();
        viewModel.selectFulfilment(Fulfilment.DELIVERY);
        viewModel.selectSlot(firstSlotToday());
        viewModel.next();
        assertEquals(OrderStep.PAY, state().getStep());
    }

    // ---- loading ----

    @Test
    public void stationSettingsMissingShowsErrorThenRecovers() {
        station = new FakeStationRepository();
        create();
        assertEquals(NewOrderState.Status.ERROR, state().getStatus());

        station.setSettings(StationSettings.defaults());

        assertEquals(NewOrderState.Status.READY, state().getStatus());
    }

    @Test
    public void notSignedInIsAnError() {
        auth.setSignedIn(null, null);
        create();
        assertEquals(NewOrderState.Status.ERROR, state().getStatus());
        assertEquals(AppError.Kind.NOT_SIGNED_IN, state().getError().getKind());
    }

    // ---- step 1: what ----

    @Test
    public void nextIsDisabledWhenTheOrderIsEmpty() {
        create();
        assertEquals(OrderStep.WHAT, state().getStep());
        assertFalse(state().canNext());
        assertNull(state().getQuote());

        viewModel.next();

        assertEquals(OrderStep.WHAT, state().getStep());
        assertFalse(viewModel.back());
    }

    @Test
    public void firstSizePicksAWaterTypeAndEnablesNext() {
        create();

        viewModel.setSizeQuantity(ROUND, 1);

        assertEquals(PURIFIED, state().getDraft().getWaterTypeId());
        assertTrue(state().canNext());
        assertEquals(3_000L, state().getQuote().getTotalCentavos());
    }

    @Test
    public void twoRoundAndOneFourLiterPickupIsSeventyPesos() {
        create();

        viewModel.setSizeQuantity(ROUND, 2);
        viewModel.setSizeQuantity(JUG4, 1);

        assertEquals(7_000L, state().getQuote().getTotalCentavos());
        assertEquals(0L, state().getQuote().getDeliveryFeeCentavos());
    }

    @Test
    public void threeRoundDeliveryIsOneHundredTwentyPesos() {
        create();
        threeRoundToHow();

        viewModel.selectFulfilment(Fulfilment.DELIVERY);

        PriceBreakdown quote = state().getQuote();
        assertEquals(9_000L, quote.getSubtotalCentavos());
        assertEquals(3_000L, quote.getDeliveryFeeCentavos());
        assertEquals(12_000L, quote.getTotalCentavos());
    }

    @Test
    public void sizesNotOfferedInTheChosenWaterTypeAreDisabled() {
        create();
        viewModel.setSizeQuantity(ROUND, 1);
        viewModel.selectWaterType(MINERAL);

        OrderSizeRow jug = sizeRow(JUG4);
        assertFalse(jug.isEnabled());
        assertEquals("Mineral", jug.getNotOfferedTypeName());

        viewModel.setSizeQuantity(JUG4, 1);

        assertEquals(0, state().getDraft().getSizeQuantity(JUG4));
    }

    @Test
    public void waterTypesNotOfferedInAChosenSizeAreDisabledAndIgnored() {
        create();
        viewModel.setSizeQuantity(JUG4, 1);

        OrderTypeOption mineral = typeOption(MINERAL);
        assertFalse(mineral.isEnabled());
        assertTrue(typeOption(PURIFIED).isSelected());

        viewModel.selectWaterType(MINERAL);

        assertEquals(PURIFIED, state().getDraft().getWaterTypeId());
    }

    @Test
    public void tooManyDifferentProductsShowAnInlineIssueAndBlockNext() {
        for (int i = 0; i < 5; i++) {
            catalog.saveAddon(AddonProduct.of("new", "Extra " + i, 100L, true, 10 + i, Recipe.empty()),
                    result -> { });
        }
        create();
        viewModel.setSizeQuantity(ROUND, 1);
        viewModel.setSizeQuantity(JUG4, 1);
        viewModel.setAddonQuantity(CatalogSeedData.ADDON_CAP, 1);
        viewModel.setAddonQuantity(CatalogSeedData.ADDON_NEW_CONTAINER, 1);
        for (OrderAddonRow row : state().getAddons()) {
            if (row.getName().startsWith("Extra")) {
                viewModel.setAddonQuantity(row.getId(), 1);
            }
        }

        assertEquals(DraftIssue.TOO_MANY_LINES, state().getIssue());
        assertFalse(state().canNext());
        assertNull(state().getQuote());
    }

    @Test
    public void addOnsCanBeOrderedWithoutWater() {
        create();

        viewModel.setAddonQuantity(CatalogSeedData.ADDON_CAP, 2);

        assertTrue(state().canNext());
        assertNull(state().getDraft().getWaterTypeId());
        assertEquals(1_000L, state().getQuote().getTotalCentavos());
    }

    // ---- step 2: how ----

    @Test
    public void pickupNeedsNoAddressOrSlot() {
        create();
        threeRoundToHow();

        assertEquals(OrderStep.HOW, state().getStep());
        assertTrue(state().canNext());

        viewModel.next();

        assertEquals(OrderStep.PAY, state().getStep());
    }

    @Test
    public void deliveryPreselectsTheDefaultAddressButNeedsASlot() {
        create();
        threeRoundToHow();

        viewModel.selectFulfilment(Fulfilment.DELIVERY);

        assertEquals("12 Rizal St", state().getAddress().getLine());
        assertFalse(state().canNext());

        viewModel.selectSlot(firstSlotToday());

        assertTrue(state().canNext());
        viewModel.next();
        assertEquals(OrderStep.PAY, state().getStep());
    }

    @Test
    public void todaysSlotsStartAtLeastThirtyMinutesAheadAndStayInsideOpeningHours() {
        create();
        threeRoundToHow();
        viewModel.selectFulfilment(Fulfilment.DELIVERY);

        List<SlotOption> slots = state().getSlots();

        // Monday 09:00 in Manila: 08-10 is gone, the 12-13 break hides nothing, 10-12, 13-15, 15-17 remain.
        assertEquals(3, slots.size());
        assertEquals(LocalTime.of(10, 0), slots.get(0).getSlot().getRange().getStart());
        assertEquals(AppOrderFixtures.TODAY, state().getSelectedDate());
        assertTrue(state().getDates().contains(AppOrderFixtures.TODAY));
        assertTrue(state().getDates().contains(AppOrderFixtures.TODAY.plusDays(1)));
    }

    @Test
    public void pickingAnotherDateClearsTheChosenSlot() {
        create();
        threeRoundToHow();
        viewModel.selectFulfilment(Fulfilment.DELIVERY);
        viewModel.selectSlot(firstSlotToday());
        assertNotNull(state().getSlot());

        LocalDate tomorrow = AppOrderFixtures.TODAY.plusDays(1);
        viewModel.selectDate(tomorrow);

        assertNull(state().getSlot());
        assertEquals(tomorrow, state().getSelectedDate());
        assertEquals(4, state().getSlots().size());
        assertFalse(state().canNext());
    }

    @Test
    public void aSlotThatIsNotOfferedIsIgnored() {
        create();
        threeRoundToHow();
        viewModel.selectFulfilment(Fulfilment.DELIVERY);

        viewModel.selectSlot(SlotOption.of(AppOrderFixtures.TODAY,
                DeliverySlot.of(LocalTime.of(8, 0), LocalTime.of(10, 0))));

        assertNull(state().getSlot());
    }

    @Test
    public void lateInTheDayTodayHasNoSlotsLeft() {
        Instant lateToday = Instant.parse("2026-11-30T08:45:00Z");
        create(Clock.fixed(lateToday, ZoneOffset.UTC), null);
        threeRoundToHow();
        viewModel.selectFulfilment(Fulfilment.DELIVERY);

        assertTrue(state().isTodayWithoutSlots());
        assertEquals(AppOrderFixtures.TODAY.plusDays(1), state().getSelectedDate());
        assertFalse(state().getDates().contains(AppOrderFixtures.TODAY));
        assertEquals(4, state().getSlots().size());
    }

    @Test
    public void fetchAndRefillAddsTheFetchFeePerContainer() {
        create();
        threeRoundToHow();

        viewModel.selectFulfilment(Fulfilment.FETCH_REFILL);

        assertEquals(3_000L, state().getQuote().getFetchFeeCentavos());
        assertEquals(0L, state().getQuote().getDeliveryFeeCentavos());
        assertEquals(12_000L, state().getQuote().getTotalCentavos());
        assertFalse(state().canNext());
        viewModel.selectSlot(firstSlotToday());
        assertTrue(state().canNext());
    }

    @Test
    public void borrowedGallonsAreLimitedToTheGallonContainersAndAddTheDeposit() {
        create();
        viewModel.setSizeQuantity(ROUND, 2);
        viewModel.setSizeQuantity(JUG4, 1);

        assertEquals(2, state().getMaxBorrow());

        viewModel.setBorrowedGallons(5);

        assertEquals(2, state().getDraft().getBorrowedGallons());
        assertEquals(30_000L, state().getQuote().getDepositCentavos());
        assertEquals(7_000L + 30_000L, state().getQuote().getTotalCentavos());

        viewModel.setSizeQuantity(ROUND, 1);

        assertEquals(1, state().getMaxBorrow());
        assertEquals(1, state().getDraft().getBorrowedGallons());

        viewModel.setSizeQuantity(ROUND, 0);

        assertEquals(0, state().getMaxBorrow());
        assertEquals(0, state().getDraft().getBorrowedGallons());
    }

    // ---- step 3: pay ----

    @Test
    public void utangIsHiddenWhenCreditIsOff() {
        create();
        deliveryToPay();

        assertEquals(3, state().getPayOptions().size());
        for (OrderPayOption option : state().getPayOptions()) {
            assertTrue(option.getMethod() != PaymentMethod.UTANG);
        }

        viewModel.selectPaymentMethod(PaymentMethod.UTANG);

        assertEquals(PaymentMethod.CASH, state().getPaymentMethod());
    }

    @Test
    public void utangIsOfferedWithinTheLimit() {
        customers.putCustomer(AppOrderFixtures.customer(true, 50_000L, 10_000L));
        create();
        deliveryToPay();

        OrderPayOption utang = payOption(PaymentMethod.UTANG);

        assertTrue(utang.isEnabled());
        assertEquals(40_000L, utang.getAvailableCentavos());

        viewModel.selectPaymentMethod(PaymentMethod.UTANG);

        assertEquals(PaymentMethod.UTANG, state().getPaymentMethod());
    }

    @Test
    public void utangIsDisabledWithTheReasonWhenTheTotalDoesNotFit() {
        customers.putCustomer(AppOrderFixtures.customer(true, 50_000L, 45_000L));
        create();
        deliveryToPay();

        OrderPayOption utang = payOption(PaymentMethod.UTANG);

        assertFalse(utang.isEnabled());
        assertEquals(7_000L, utang.getOverLimitByCentavos());
        assertEquals(5_000L, utang.getAvailableCentavos());

        viewModel.selectPaymentMethod(PaymentMethod.UTANG);

        assertEquals(PaymentMethod.CASH, state().getPaymentMethod());
    }

    @Test
    public void utangFallsBackToCashWhenTheOrderGrowsPastTheLimit() {
        customers.putCustomer(AppOrderFixtures.customer(true, 50_000L, 20_000L));
        create();
        deliveryToPay();
        viewModel.selectPaymentMethod(PaymentMethod.UTANG);
        assertEquals(PaymentMethod.UTANG, state().getPaymentMethod());

        viewModel.back();
        viewModel.back();
        viewModel.setSizeQuantity(ROUND, 9);

        assertEquals(PaymentMethod.CASH, state().getPaymentMethod());
    }

    // ---- placing ----

    @Test
    public void cashOrderIsPlacedAndGetsAWrNumber() {
        create();
        deliveryToPay();
        assertTrue(state().canPlace());
        assertTrue(viewModel.isDirty());

        viewModel.confirmPlace();

        Order placed = consume(viewModel.getPlaced());
        assertNotNull(placed);
        assertEquals("WR-0001", placed.getNumber().getValue());
        assertEquals(OrderStatus.PENDING, placed.getStatus());
        assertEquals(PaymentStatus.UNPAID, placed.getPaymentStatus());
        assertEquals(12_000L, placed.getTotalCentavos());
        assertEquals(UID, placed.getBuyerUid());
        assertEquals(Fulfilment.DELIVERY, placed.getFulfilment());
        assertNotNull(placed.getSlotStart());
        assertNotNull(orders.getOrder(placed.getId()));
        assertFalse(viewModel.isDirty());
        assertFalse(state().canPlace());
        assertFalse(state().isPlacing());
    }

    @Test
    public void pickupOrderIsPlacedWithoutSlotOrAddress() {
        create();
        threeRoundToHow();
        viewModel.next();

        viewModel.confirmPlace();

        Order placed = consume(viewModel.getPlaced());
        assertNotNull(placed);
        assertNull(placed.getSlotStart());
        assertNull(placed.getDeliveryAddress());
        assertEquals(9_000L, placed.getTotalCentavos());
    }

    @Test
    public void gcashAsksForTheDemoPaymentFirstAndPlacesAPaidOrderAfterwards() {
        create();
        deliveryToPay();
        viewModel.selectPaymentMethod(PaymentMethod.GCASH);

        viewModel.confirmPlace();

        DemoPayRequest request = consume(viewModel.getDemoPayRequests());
        assertNotNull(request);
        assertEquals(PaymentMethod.GCASH, request.getMethod());
        assertEquals(12_000L, request.getAmountCentavos());
        assertNull(consume(viewModel.getPlaced()));

        viewModel.onDemoPaid();

        Order placed = consume(viewModel.getPlaced());
        assertNotNull(placed);
        assertEquals(PaymentStatus.PROCESSING, placed.getPaymentStatus());
        assertTrue(placed.getPaymentRef().startsWith("GC-DEMO-"));
    }

    @Test
    public void utangOrderIsPlacedUnpaid() {
        customers.putCustomer(AppOrderFixtures.customer(true, 50_000L, 0L));
        create();
        deliveryToPay();
        viewModel.selectPaymentMethod(PaymentMethod.UTANG);

        viewModel.confirmPlace();

        Order placed = consume(viewModel.getPlaced());
        assertNotNull(placed);
        assertEquals(PaymentMethod.UTANG, placed.getPaymentMethod());
        assertEquals(PaymentStatus.UNPAID, placed.getPaymentStatus());
    }

    @Test
    public void placingFailsWithTheNeedsInternetNoteOnANetworkError() {
        create();
        deliveryToPay();
        orders.setOffline(true);

        viewModel.confirmPlace();

        assertNull(consume(viewModel.getPlaced()));
        assertEquals(NewOrderMessage.NEEDS_INTERNET, consume(viewModel.getMessages()));
        assertFalse(state().isPlacing());
        assertTrue(state().canPlace());
        assertTrue(viewModel.isDirty());

        orders.setOffline(false);
        viewModel.confirmPlace();

        assertNotNull(consume(viewModel.getPlaced()));
    }

    @Test
    public void otherFailuresShowTheGenericNote() {
        create();
        deliveryToPay();
        orders.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));

        viewModel.confirmPlace();

        assertEquals(NewOrderMessage.PLACE_FAILED, consume(viewModel.getMessages()));
        assertTrue(state().canPlace());
    }

    @Test
    public void offlineBlocksPlacingAndShowsTheBanner() {
        create();
        deliveryToPay();

        network.setOnline(false);

        assertFalse(state().isOnline());
        assertFalse(state().canPlace());
        viewModel.confirmPlace();
        assertNull(consume(viewModel.getPlaced()));
        assertNull(consume(viewModel.getDemoPayRequests()));

        network.setOnline(true);

        assertTrue(state().canPlace());
    }

    @Test
    public void aSlotRemovedByTheStationSendsTheBuyerBackToStepTwo() {
        create();
        deliveryToPay();

        station.setSettings(StationSettings.builder()
                .slots(List.of(DeliverySlot.of(LocalTime.of(13, 0), LocalTime.of(15, 0)))).build());

        assertEquals(OrderStep.HOW, state().getStep());
        assertNull(state().getSlot());
        assertFalse(state().canNext());
    }

    @Test
    public void stepsGoBackOneAtATimeAndKeepTheDraft() {
        create();
        deliveryToPay();

        assertTrue(viewModel.back());
        assertEquals(OrderStep.HOW, state().getStep());
        assertTrue(viewModel.back());
        assertEquals(OrderStep.WHAT, state().getStep());
        assertFalse(viewModel.back());
        assertEquals(3, state().getDraft().getSizeQuantity(ROUND));
        assertEquals(Fulfilment.DELIVERY, state().getDraft().getFulfilment());
    }

    @Test
    public void theOrderIsLockedWhileItIsBeingSentAndAfterwards() {
        create();
        deliveryToPay();
        viewModel.confirmPlace();

        viewModel.setSizeQuantity(ROUND, 1);

        assertEquals(3, state().getDraft().getSizeQuantity(ROUND));
    }

    // ---- dirty ----

    @Test
    public void anEmptyOrderIsNotDirtyAndAnOrderWithItemsIs() {
        create();
        assertFalse(viewModel.isDirty());

        viewModel.setAddonQuantity(CatalogSeedData.ADDON_CAP, 1);
        assertTrue(viewModel.isDirty());

        viewModel.setAddonQuantity(CatalogSeedData.ADDON_CAP, 0);
        assertFalse(viewModel.isDirty());
    }

    // ---- reorder ----

    @Test
    public void reorderOpensStepTwoWithTheOldItemsWhenASlotIsNeeded() {
        orders.putOrder(AppOrderFixtures.placedDelivery().withId("past1"));

        create(clock, "past1");

        NewOrderState state = state();
        assertEquals(OrderStep.HOW, state.getStep());
        assertEquals(3, state.getDraft().getSizeQuantity(ROUND));
        assertEquals(PURIFIED, state.getDraft().getWaterTypeId());
        assertEquals(Fulfilment.DELIVERY, state.getDraft().getFulfilment());
        assertTrue(state.getDropped().isEmpty());
        assertNull(state.getSlot());
        assertEquals(12_000L, state.getQuote().getTotalCentavos());
    }

    @Test
    public void reorderOfAPickupOrderOpensTheReviewStep() {
        OrderDraft pickup = OrderDraft.empty().withSizeQuantity(ROUND, 2).withWaterType(PURIFIED);
        Order past = AppOrderFixtures.placementBuilder().build(pickup, com.h2ok.prannsss.app.domain.SeedCatalog.catalog(),
                AppOrderFixtures.settings(), AppOrderFixtures.customer(false, 0L, 0L), AppOrderFixtures.buyer())
                .withId("past2");
        orders.putOrder(past);

        create(clock, "past2");

        assertEquals(OrderStep.PAY, state().getStep());
        assertTrue(state().canPlace());
    }

    @Test
    public void reorderDropsItemsThatAreNoLongerOfferedAndListsThem() {
        orders.putOrder(AppOrderFixtures.placedDelivery().withId("past3"));
        RefillPrice roundPurified = catalogPrice(ROUND, PURIFIED);
        catalog.savePrice(roundPurified.withActive(false), result -> { });

        create(clock, "past3");

        NewOrderState state = state();
        assertTrue(state.getDraft().isEmpty());
        assertEquals(OrderStep.WHAT, state.getStep());
        assertEquals(1, state.getDropped().size());
        assertEquals(3, state.getDropped().get(0).getQuantity());
        assertEquals(ReorderResult.Reason.NOT_OFFERED, state.getDropped().get(0).getReason());

        viewModel.dismissReorderNote();

        assertTrue(state().getDropped().isEmpty());
    }

    @Test
    public void reorderOfAnUnknownOrderStartsEmptyWithANote() {
        create(clock, "missing");

        assertEquals(NewOrderState.Status.READY, state().getStatus());
        assertTrue(state().getDraft().isEmpty());
        assertEquals(NewOrderMessage.REORDER_UNAVAILABLE, consume(viewModel.getMessages()));
    }

    // ---- helpers ----

    private RefillPrice catalogPrice(String sizeId, String typeId) {
        return com.h2ok.prannsss.app.domain.SeedCatalog.price(sizeId, typeId);
    }

    private OrderSizeRow sizeRow(String id) {
        for (OrderSizeRow row : state().getSizes()) {
            if (row.getId().equals(id)) {
                return row;
            }
        }
        throw new AssertionError("No size row " + id);
    }

    private OrderTypeOption typeOption(String id) {
        for (OrderTypeOption option : state().getWaterTypes()) {
            if (option.getId().equals(id)) {
                return option;
            }
        }
        throw new AssertionError("No water type " + id);
    }

    private OrderPayOption payOption(PaymentMethod method) {
        for (OrderPayOption option : state().getPayOptions()) {
            if (option.getMethod() == method) {
                return option;
            }
        }
        throw new AssertionError("No pay option " + method);
    }
}
