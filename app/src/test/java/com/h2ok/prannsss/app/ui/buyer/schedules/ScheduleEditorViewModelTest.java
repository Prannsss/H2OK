package com.h2ok.prannsss.app.ui.buyer.schedules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeAddressRepository;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeScheduleRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.OrderDraftPricer;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.domain.schedule.ScheduleDraftError;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;
import com.h2ok.prannsss.app.domain.schedule.ScheduleItems;
import com.h2ok.prannsss.app.ui.buyer.order.DraftIssue;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ScheduleEditorViewModelTest {

    private static final String UID = AppOrderFixtures.BUYER_UID;
    private static final String ROUND = CatalogSeedData.ROUND5;
    private static final String JUG4 = CatalogSeedData.JUG4;
    private static final String PURIFIED = CatalogSeedData.PURIFIED;
    private static final String MINERAL = CatalogSeedData.MINERAL;
    private static final LocalDate TODAY = ScheduleFixtures.TODAY;
    private static final DeliverySlot MORNING = AppOrderFixtures.MORNING;
    private static final DeliverySlot AFTERNOON = AppOrderFixtures.AFTERNOON;

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private Clock clock;
    private FakeScheduleRepository schedules;
    private FakeCatalogRepository catalog;
    private FakeStationRepository station;
    private FakeAuthRepository auth;
    private FakeUserRepository users;
    private FakeAddressRepository addresses;
    private FakeCustomerRepository customers;
    private FakeNetworkStatus network;
    private ScheduleEditorViewModel viewModel;

    @Before
    public void setUp() {
        clock = Clock.fixed(ScheduleFixtures.NOW, ZoneOffset.UTC);
        schedules = new FakeScheduleRepository(clock);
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
        network = new FakeNetworkStatus();
    }

    private ScheduleEditorViewModel open(String scheduleId) {
        viewModel = new ScheduleEditorViewModel(schedules, catalog, station, auth, users, addresses, customers,
                network, new OrderDraftPricer(new PriceCalculator()), clock);
        viewModel.start(scheduleId);
        return viewModel;
    }

    private ScheduleEditorViewModel open() {
        return open(null);
    }

    private ScheduleEditorState state() {
        ScheduleEditorState state = viewModel.getState().getValue();
        assertNotNull(state);
        return state;
    }

    private static <T> T consume(LiveData<ConsumableEvent<T>> live) {
        ConsumableEvent<T> event = live.getValue();
        return event == null ? null : event.consume();
    }

    /** Three round purified, delivery, morning window, Mondays: everything a valid schedule needs. */
    private void fillValidSchedule() {
        viewModel.setSizeQuantity(ROUND, 3);
        viewModel.selectSlot(MORNING);
        viewModel.setDay(DayOfWeek.MONDAY, true);
    }

    private Schedule existing() {
        return ScheduleFixtures.weekly("s1", DayOfWeek.MONDAY, DayOfWeek.THURSDAY);
    }

    // ---- Loading and defaults ----

    @Test
    public void newScheduleStartsReadyWithDefaults() {
        open();

        ScheduleEditorState state = state();
        assertEquals(ScheduleEditorState.Status.READY, state.getStatus());
        assertFalse(state.isEditing());
        assertEquals(Fulfilment.DELIVERY, state.getDraft().getFulfilment());
        assertEquals("12 Rizal St", state.getDraft().getAddress().getLine());
        assertEquals(TODAY, state.getDraft().getStartDate());
        assertEquals(1, state.getDraft().getIntervalWeeks());
        assertEquals(PaymentMethod.CASH, state.getDraft().getPaymentMethod());
        assertEquals(StationSettings.defaults().getSlots(), state.getSlots());
        assertFalse(viewModel.isDirty());
    }

    @Test
    public void theDefaultAddressIsPreselectedWhenThereAreSeveral() {
        addresses.save(UID, Address.builder().line("99 Other St").barangay("B").city("C").isDefault(false).build(),
                result -> { });

        open();

        assertEquals(2, state().getAddresses().size());
        assertEquals("12 Rizal St", state().getDraft().getAddress().getLine());
    }

    @Test
    public void withoutAnAddressTheListIsEmptyAndTheDraftHasNone() {
        addresses = new FakeAddressRepository();

        open();

        assertTrue(state().getAddresses().isEmpty());
        assertNull(state().getDraft().getAddress());
        assertTrue(state().getErrors().contains(ScheduleDraftError.MISSING_ADDRESS));
    }

    @Test
    public void notSignedInIsAnError() {
        auth.setSignedIn(null, null);

        open();

        assertEquals(ScheduleEditorState.Status.ERROR, state().getStatus());
    }

    // ---- Items ----

    @Test
    public void theFirstSizePicksAWaterTypeAndSizesNotOfferedInItAreIgnored() {
        open();

        viewModel.setSizeQuantity(ROUND, 2);
        assertEquals(PURIFIED, state().getDraft().getWaterTypeId());
        viewModel.selectWaterType(MINERAL);
        viewModel.setSizeQuantity(JUG4, 1);

        assertEquals(MINERAL, state().getDraft().getWaterTypeId());
        assertEquals(Map.of(ROUND, 2), state().getDraft().getSizeQuantities());
    }

    @Test
    public void addOnsAreCounted() {
        open();

        viewModel.setAddonQuantity(CatalogSeedData.ADDON_CAP, 2);

        assertEquals(Map.of(CatalogSeedData.ADDON_CAP, 2), state().getDraft().getAddonQuantities());
        assertFalse(state().getErrors().contains(ScheduleDraftError.NO_ITEMS));
    }

    @Test
    public void quantitiesAreClamped() {
        open();

        viewModel.setSizeQuantity(ROUND, 500);
        assertEquals(99, (int) state().getDraft().getSizeQuantities().get(ROUND));

        viewModel.setSizeQuantity(ROUND, -4);
        assertTrue(state().getDraft().getSizeQuantities().isEmpty());
    }

    // ---- How, where, when ----

    @Test
    public void fulfilmentIsDeliveryOrFetchAndPickupIsRefused() {
        open();

        viewModel.selectFulfilment(Fulfilment.FETCH_REFILL);
        assertEquals(Fulfilment.FETCH_REFILL, state().getDraft().getFulfilment());

        viewModel.selectFulfilment(Fulfilment.PICKUP);
        assertEquals(Fulfilment.FETCH_REFILL, state().getDraft().getFulfilment());
    }

    @Test
    public void daysIntervalAndStartDateChange() {
        open();

        viewModel.setDay(DayOfWeek.MONDAY, true);
        viewModel.setDay(DayOfWeek.THURSDAY, true);
        viewModel.setDay(DayOfWeek.MONDAY, false);
        viewModel.setIntervalWeeks(2);
        viewModel.setStartDate(TODAY.plusDays(9));

        assertEquals(Set.of(DayOfWeek.THURSDAY), state().getDraft().getDaysOfWeek());
        assertEquals(2, state().getDraft().getIntervalWeeks());
        assertEquals(TODAY.plusDays(9), state().getDraft().getStartDate());
    }

    @Test
    public void selectingASlotKeepsItAndOffersTheStationsWindows() {
        open();

        viewModel.selectSlot(AFTERNOON);

        assertEquals(AFTERNOON, state().getDraft().getSlot());
        assertTrue(state().getSlots().contains(AFTERNOON));
    }

    // ---- Payment ----

    @Test
    public void utangIsHiddenWhenCreditIsOffAndIgnoredIfChosen() {
        open();

        assertEquals(List.of(PaymentMethod.CASH, PaymentMethod.GCASH, PaymentMethod.MAYA), payMethods());

        viewModel.selectPaymentMethod(PaymentMethod.UTANG);

        assertEquals(PaymentMethod.CASH, state().getDraft().getPaymentMethod());
    }

    @Test
    public void utangIsOfferedWhenCreditIsOn() {
        customers.putCustomer(AppOrderFixtures.customer(true, 50_000L, 0L));
        open();

        assertTrue(payMethods().contains(PaymentMethod.UTANG));

        viewModel.selectPaymentMethod(PaymentMethod.UTANG);

        assertEquals(PaymentMethod.UTANG, state().getDraft().getPaymentMethod());
    }

    @Test
    public void ewalletsCanBeChosen() {
        open();

        viewModel.selectPaymentMethod(PaymentMethod.GCASH);
        assertEquals(PaymentMethod.GCASH, state().getDraft().getPaymentMethod());

        viewModel.selectPaymentMethod(PaymentMethod.MAYA);
        assertEquals(PaymentMethod.MAYA, state().getDraft().getPaymentMethod());
    }

    @Test
    public void anEditedUtangScheduleFallsBackToCashWhenCreditIsGone() {
        schedules.seed(ScheduleFixtures.builder("s1", Set.of(DayOfWeek.MONDAY))
                .paymentMethod(PaymentMethod.UTANG).build());

        open("s1");

        assertEquals(PaymentMethod.CASH, state().getDraft().getPaymentMethod());
        assertFalse(viewModel.isDirty());
    }

    private List<PaymentMethod> payMethods() {
        List<PaymentMethod> methods = new ArrayList<>();
        for (SchedulePayOption option : state().getPayOptions()) {
            methods.add(option.getMethod());
        }
        return methods;
    }

    // ---- Price preview ----

    @Test
    public void thePreviewIsThePriceOfOneDeliveryAtTodaysPrices() {
        open();
        assertNull(state().getPreviewCentavos());

        viewModel.setSizeQuantity(ROUND, 3);

        // 3 x 30.00 water + 3 x 10.00 delivery fee
        assertEquals(Long.valueOf(12_000L), state().getPreviewCentavos());

        viewModel.setSizeQuantity(ROUND, 1);
        assertEquals(Long.valueOf(4_000L), state().getPreviewCentavos());
    }

    @Test
    public void thePreviewFollowsTheFulfilmentFee() {
        station.setSettings(StationSettings.defaults().toBuilder().fetchFeeCentavos(500L).build());
        open();

        viewModel.setSizeQuantity(ROUND, 2);
        assertEquals(Long.valueOf(2 * 3_000L + 2 * 1_000L), state().getPreviewCentavos());
        viewModel.selectFulfilment(Fulfilment.FETCH_REFILL);

        assertEquals(Long.valueOf(2 * 3_000L + 2 * 500L), state().getPreviewCentavos());
    }

    // ---- Validation ----

    @Test
    public void aFreshScheduleListsWhatIsMissing() {
        open();

        assertEquals(List.of(ScheduleDraftError.NO_ITEMS, ScheduleDraftError.MISSING_SLOT,
                ScheduleDraftError.NO_DAYS), state().getErrors());
        assertFalse(state().isShowErrors());
        assertFalse(state().shows(ScheduleDraftError.NO_DAYS));
    }

    @Test
    public void everyProblemOfTheFormCanBeReported() {
        addresses = new FakeAddressRepository();
        open();
        viewModel.setStartDate(null);
        assertTrue(state().getErrors().contains(ScheduleDraftError.MISSING_START_DATE));
        assertTrue(state().getErrors().contains(ScheduleDraftError.MISSING_ADDRESS));

        viewModel.setStartDate(TODAY.minusDays(1));
        assertTrue(state().getErrors().contains(ScheduleDraftError.START_IN_PAST));
        assertFalse(state().getErrors().contains(ScheduleDraftError.MISSING_START_DATE));
    }

    @Test
    public void aWindowTheStationNoLongerOffersIsReported() {
        schedules.seed(ScheduleFixtures.withSlot("s1", DayOfWeek.MONDAY,
                DeliverySlot.of(LocalTime.of(5, 0), LocalTime.of(6, 0))));

        open("s1");

        assertTrue(state().getErrors().contains(ScheduleDraftError.SLOT_NOT_OFFERED));
    }

    @Test
    public void anItemThatIsNoLongerOfferedIsReportedAsAnIssue() {
        schedules.seed(ScheduleFixtures.builder("s1", Set.of(DayOfWeek.MONDAY))
                .items(ScheduleItems.of(Map.of("gone", 1), PURIFIED, Map.of())).build());

        open("s1");

        assertTrue(state().getErrors().contains(ScheduleDraftError.ITEM_NOT_OFFERED));
        assertEquals(DraftIssue.NOT_OFFERED, state().getIssue());
        assertTrue(state().shows(ScheduleDraftError.ITEM_NOT_OFFERED));
    }

    @Test
    public void savingAnIncompleteFormShowsTheProblemsAndSendsNothing() {
        open();

        viewModel.save();

        assertTrue(state().isShowErrors());
        assertTrue(state().shows(ScheduleDraftError.NO_ITEMS));
        assertTrue(state().shows(ScheduleDraftError.MISSING_SLOT));
        assertTrue(state().shows(ScheduleDraftError.NO_DAYS));
        assertEquals(ScheduleEditorMessage.CHECK_FIELDS, consume(viewModel.getMessages()));
        assertTrue(schedules.getAll().isEmpty());
    }

    // ---- Saving ----

    @Test
    public void savesANewScheduleForTheBuyer() {
        open();
        fillValidSchedule();
        viewModel.setDay(DayOfWeek.THURSDAY, true);
        viewModel.setIntervalWeeks(2);
        viewModel.selectPaymentMethod(PaymentMethod.GCASH);

        viewModel.save();

        assertEquals(1, schedules.getAll().size());
        Schedule saved = schedules.getAll().get(0);
        assertEquals(UID, saved.getBuyerUid());
        assertEquals(UID, saved.getCustomerId());
        assertEquals("Maria Santos", saved.getCustomerName());
        assertEquals(Map.of(ROUND, 3), saved.getItems().getSizeQuantities());
        assertEquals(PURIFIED, saved.getItems().getWaterTypeId());
        assertEquals(Fulfilment.DELIVERY, saved.getFulfilment());
        assertEquals(MORNING, saved.getSlot());
        assertEquals(Set.of(DayOfWeek.MONDAY, DayOfWeek.THURSDAY), saved.getDaysOfWeek());
        assertEquals(2, saved.getIntervalWeeks());
        assertEquals(TODAY, saved.getStartDate());
        assertEquals(PaymentMethod.GCASH, saved.getPaymentMethod());
        assertTrue(saved.isActive());
        assertEquals(saved, consume(viewModel.getSaved()));
    }

    @Test
    public void editingChangesTheSameScheduleAndKeepsItsState() {
        schedules.seed(existing().withSkipDate(TODAY, ScheduleFixtures.NOW));
        open("s1");
        assertTrue(state().isEditing());
        assertEquals(Map.of(ROUND, 3), state().getDraft().getSizeQuantities());

        viewModel.setSizeQuantity(ROUND, 5);
        viewModel.setDay(DayOfWeek.FRIDAY, true);
        viewModel.save();

        assertEquals(1, schedules.getAll().size());
        Schedule saved = schedules.getAll().get(0);
        assertEquals("s1", saved.getId());
        assertEquals(Map.of(ROUND, 5), saved.getItems().getSizeQuantities());
        assertTrue(saved.getDaysOfWeek().contains(DayOfWeek.FRIDAY));
        assertEquals(TODAY, saved.getSkipDate());
        assertEquals(existing().getCreatedAt(), saved.getCreatedAt());
        assertNotNull(consume(viewModel.getSaved()));
    }

    @Test
    public void anOldStartDateIsFineWhenEditing() {
        schedules.seed(existing());

        open("s1");

        assertFalse(state().getErrors().contains(ScheduleDraftError.START_IN_PAST));
        assertTrue(state().getErrors().isEmpty());
    }

    @Test
    public void editingAScheduleThatIsGoneIsAnError() {
        open("missing");

        assertEquals(ScheduleEditorState.Status.ERROR, state().getStatus());
    }

    @Test
    public void savingOfflineSendsNothing() {
        open();
        fillValidSchedule();
        network.setOnline(false);

        viewModel.save();

        assertTrue(schedules.getAll().isEmpty());
        assertEquals(ScheduleEditorMessage.NEEDS_INTERNET, consume(viewModel.getMessages()));
        assertTrue(viewModel.isDirty());
    }

    @Test
    public void aFailedSaveIsReportedAndTheDraftIsKept() {
        open();
        fillValidSchedule();
        schedules.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));

        viewModel.save();

        assertEquals(ScheduleEditorMessage.SAVE_FAILED, consume(viewModel.getMessages()));
        assertNull(consume(viewModel.getSaved()));
        assertTrue(viewModel.isDirty());
        assertFalse(state().isSaving());
    }

    // ---- Discard guard ----

    @Test
    public void dirtyOnlyWhileThereAreUnsavedChanges() {
        open();
        assertFalse(viewModel.isDirty());

        viewModel.setDay(DayOfWeek.MONDAY, true);
        assertTrue(viewModel.isDirty());

        viewModel.setDay(DayOfWeek.MONDAY, false);
        assertFalse(viewModel.isDirty());
    }

    @Test
    public void editingIsDirtyAfterAChangeAndCleanAfterSaving() {
        schedules.seed(existing());
        open("s1");
        assertFalse(viewModel.isDirty());

        viewModel.setIntervalWeeks(2);
        assertTrue(viewModel.isDirty());

        viewModel.save();
        assertFalse(viewModel.isDirty());
    }

    @Test
    public void theDraftSurvivesStartingAgain() {
        open();
        viewModel.setSizeQuantity(ROUND, 2);

        viewModel.start(null);

        assertEquals(Map.of(ROUND, 2), state().getDraft().getSizeQuantities());
    }
}
