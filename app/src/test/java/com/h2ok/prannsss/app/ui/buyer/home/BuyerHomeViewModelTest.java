package com.h2ok.prannsss.app.ui.buyer.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.Recipe;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.Greeting;
import com.h2ok.prannsss.app.ui.buyer.BuyerFixtures;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.owner.StationStatusUi;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

public class BuyerHomeViewModelTest {

    /** Monday 2026-11-30, 09:00 in Manila: morning, and the station is open. */
    private static final Instant MORNING = AppOrderFixtures.NOW;

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeUserRepository users;
    private FakeOrderRepository orders;
    private FakeStationRepository station;
    private FakeCatalogRepository catalog;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        auth.setSignedIn(AppOrderFixtures.BUYER_UID, "maria@example.com");
        users = new FakeUserRepository();
        users.setProfile(AppOrderFixtures.buyer());
        orders = new FakeOrderRepository(Clock.fixed(MORNING, ZoneOffset.UTC));
        station = new FakeStationRepository();
        station.setSettings(StationSettings.defaults());
        catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
    }

    private BuyerHomeViewModel open(Instant now) {
        BuyerHomeViewModel viewModel = new BuyerHomeViewModel(auth, users, orders, station, catalog,
                Clock.fixed(now, ZoneOffset.UTC));
        viewModel.getState().observeForever(state -> { });
        return viewModel;
    }

    private static BuyerHomeState home(BuyerHomeViewModel viewModel) {
        UiState<BuyerHomeState> state = viewModel.getState().getValue();
        assertNotNull(state);
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        return state.getData();
    }

    @Test
    public void greetsByTimeOfDayAndFirstName() {
        BuyerHomeState morning = home(open(MORNING));
        assertEquals(Greeting.Period.MORNING, morning.getGreeting().getPeriod());
        assertEquals("Maria", morning.getGreeting().getFirstName());

        // 15:00 Manila.
        BuyerHomeState afternoon = home(open(Instant.parse("2026-11-30T07:00:00Z")));
        assertEquals(Greeting.Period.AFTERNOON, afternoon.getGreeting().getPeriod());

        // 20:00 Manila.
        BuyerHomeState evening = home(open(Instant.parse("2026-11-30T12:00:00Z")));
        assertEquals(Greeting.Period.EVENING, evening.getGreeting().getPeriod());
    }

    @Test
    public void greetingWithoutAProfileHasNoName() {
        users.emitError(AppOrderFixtures.BUYER_UID, AppError.of(AppError.Kind.NOT_FOUND, "none"));

        assertEquals("", home(open(MORNING)).getGreeting().getFirstName());
    }

    @Test
    public void stationIsOpenDuringHoursAndClosedAfter() {
        assertEquals(StationStatusUi.State.OPEN, home(open(MORNING)).getStation().getState());

        // 20:00 Manila, after closing.
        BuyerHomeState night = home(open(Instant.parse("2026-11-30T12:00:00Z")));
        assertEquals(StationStatusUi.State.CLOSED, night.getStation().getState());
    }

    @Test
    public void stationClosedTodayOverrideShowsClosed() {
        station.setSettings(StationSettings.defaults().toBuilder()
                .openOverride(StationSettings.OpenOverride.CLOSED_TODAY)
                .overrideDate(AppOrderFixtures.TODAY).build());

        assertEquals(StationStatusUi.State.CLOSED_TODAY, home(open(MORNING)).getStation().getState());
    }

    @Test
    public void missingStationSettingsHideTheChipButKeepTheScreen() {
        station = new FakeStationRepository();

        BuyerHomeState state = home(open(MORNING));

        assertNull(state.getStation());
    }

    @Test
    public void activeOrderIsTheLatestOrderThatIsNotFinal() {
        orders.putOrder(BuyerFixtures.cashOrder("old", 1, OrderStatus.COMPLETED, MORNING.minusSeconds(86_400)));
        orders.putOrder(BuyerFixtures.cashOrder("mid", 2, OrderStatus.ACCEPTED, MORNING.minusSeconds(3_600)));
        orders.putOrder(BuyerFixtures.cashOrder("new", 3, OrderStatus.PENDING, MORNING.minusSeconds(60)));

        BuyerHomeViewModel viewModel = open(MORNING);

        assertEquals("new", home(viewModel).getActiveOrder().getId());
    }

    @Test
    public void activeOrderFollowsTheOwnerLive() {
        orders.putOrder(BuyerFixtures.cashOrder("o1", 43, OrderStatus.PENDING, MORNING));
        BuyerHomeViewModel viewModel = open(MORNING);
        assertEquals(OrderStatus.PENDING, home(viewModel).getActiveOrder().getStatus());

        orders.advance("o1", OrderStatus.OUT_FOR_DELIVERY, null);

        assertEquals(OrderStatus.OUT_FOR_DELIVERY, home(viewModel).getActiveOrder().getStatus());

        orders.advance("o1", OrderStatus.COMPLETED, PaymentStatus.PAID);

        assertNull(home(viewModel).getActiveOrder());
        assertEquals("o1", home(viewModel).getReorderOrder().getId());
    }

    @Test
    public void noActiveOrderWhenNothingIsOnTheWay() {
        orders.putOrder(BuyerFixtures.cashOrder("done", 1, OrderStatus.COMPLETED, MORNING.minusSeconds(600)));

        assertNull(home(open(MORNING)).getActiveOrder());
    }

    @Test
    public void reorderLastIsTheNewestCompletedOrCancelledOrder() {
        orders.putOrder(BuyerFixtures.cashOrder("completed", 1, OrderStatus.COMPLETED, MORNING.minusSeconds(9_000)));
        orders.putOrder(BuyerFixtures.cashOrder("cancelled", 2, OrderStatus.CANCELLED, MORNING.minusSeconds(5_000)));
        orders.putOrder(BuyerFixtures.cashOrder("declined", 3, OrderStatus.DECLINED, MORNING.minusSeconds(2_000)));
        orders.putOrder(BuyerFixtures.cashOrder("active", 4, OrderStatus.PENDING, MORNING.minusSeconds(100)));

        BuyerHomeState state = home(open(MORNING));

        assertEquals("cancelled", state.getReorderOrder().getId());
        assertEquals("active", state.getActiveOrder().getId());
    }

    @Test
    public void firstTimeBuyerHasNeitherCard() {
        BuyerHomeState state = home(open(MORNING));

        assertNull(state.getActiveOrder());
        assertNull(state.getReorderOrder());
    }

    @Test
    public void ordersOfOtherBuyersAreNotShown() {
        orders.putOrder(BuyerFixtures.cashOrder("mine", 1, OrderStatus.PENDING, MORNING).toBuilder()
                .buyerUid("someoneElse").build());

        assertNull(home(open(MORNING)).getActiveOrder());
    }

    @Test
    public void pricesCardListsOfferedSizesWaterTypesAndAddons() {
        PriceBoard board = home(open(MORNING)).getPrices();

        assertFalse(board.isEmpty());
        assertEquals(4, board.getSizes().size());
        assertEquals(3, board.getSizes().get(0).getPrices().size());
        assertTrue(board.getSizes().get(0).getPrices().get(0).getPriceCentavos() > 0);
        assertEquals(2, board.getAddons().size());
    }

    @Test
    public void pricesFollowTheLiveCatalog() {
        BuyerHomeViewModel viewModel = open(MORNING);
        int before = home(viewModel).getPrices().getAddons().size();

        catalog.saveAddon(AddonProduct.of("seal", "Seal", 300L, true, 5, Recipe.empty()),
                result -> { });

        assertEquals(before + 1, home(viewModel).getPrices().getAddons().size());
    }

    @Test
    public void failingOrdersShowAnErrorThatRetryRecoversFrom() {
        auth.setSignedIn(null, null);

        BuyerHomeViewModel viewModel = open(MORNING);
        UiState<BuyerHomeState> state = viewModel.getState().getValue();

        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(AppError.Kind.NOT_SIGNED_IN, state.getError().getKind());

        auth.setSignedIn(AppOrderFixtures.BUYER_UID, "maria@example.com");
        viewModel.retry();

        assertEquals(UiState.Status.SUCCESS, viewModel.getState().getValue().getStatus());
    }
}
