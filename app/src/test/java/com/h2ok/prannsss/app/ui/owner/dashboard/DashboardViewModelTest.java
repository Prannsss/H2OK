package com.h2ok.prannsss.app.ui.owner.dashboard;

import static com.h2ok.prannsss.app.ui.owner.dashboard.DashboardFixtures.manila;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.order.Greeting;
import com.h2ok.prannsss.app.domain.report.DashboardSummary;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public class DashboardViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private MutableClock clock;
    private FakeOrderRepository orders;
    private FakeInventoryRepository inventory;
    private FakeAuthRepository auth;
    private FakeUserRepository users;
    private UiState<DashboardContent> latest;
    private final Observer<UiState<DashboardContent>> observer = state -> latest = state;

    @Before
    public void setUp() {
        clock = new MutableClock(DashboardFixtures.NOW);
        orders = new FakeOrderRepository(clock);
        inventory = new FakeInventoryRepository();
        auth = new FakeAuthRepository();
        users = new FakeUserRepository();
    }

    private DashboardViewModel open() {
        return open(orders);
    }

    private DashboardViewModel open(FakeOrderRepository repository) {
        DashboardViewModel viewModel = new DashboardViewModel(auth, users, repository, inventory, clock);
        viewModel.getState().observeForever(observer);
        return viewModel;
    }

    private DashboardContent data() {
        assertNotNull(latest);
        assertEquals(UiState.Status.SUCCESS, latest.getStatus());
        return latest.getData();
    }

    private void putAll(List<Order> list) {
        for (Order order : list) {
            orders.putOrder(order);
        }
    }

    @Test
    public void busyDayShowsTodaysSalesFromWalkInsAndDeliveredAppOrders() {
        putAll(DashboardFixtures.busyDay());
        inventory.putItem(DashboardFixtures.item("caps", "Caps", 60, 20));

        open();

        DashboardSummary summary = data().getSummary();
        // 16 walk-in refills (40,000) and a delivered app order (5,000 + 2,000 fee); the order is in the
        // queue and in today's completed sales but counts once.
        assertEquals(47_000L, summary.getTodayTotalCentavos());
        assertEquals(18L, summary.getTodayRefillCount());
        assertEquals(1, summary.getTodayDeliveryCount());
        assertEquals(24, summary.getHourlyTotals().size());
        assertEquals(29_500L, (long) summary.getHourlyTotals().get(9));
        assertTrue(data().getFailed().isEmpty());
    }

    @Test
    public void tilesCountNewOutNowAndUnpaid() {
        putAll(DashboardFixtures.busyDay());

        open();

        DashboardSummary summary = data().getSummary();
        assertEquals(2, summary.getNewCount());
        assertEquals(1, summary.getOutNowCount());
        // out1 3 x 25 + 20 fee, acc1 25 + 20 fee; new orders are not accepted yet.
        assertEquals(9_500L + 4_500L, summary.getUnpaidCentavos());
    }

    @Test
    public void nextDeliveriesAreEarliestFirstAndSkipNewOrders() {
        putAll(DashboardFixtures.busyDay());

        open();

        List<DashboardSummary.NextDelivery> next = data().getSummary().getNextDeliveries();
        assertEquals(2, next.size());
        assertEquals("out1", next.get(0).getOrderId());
        assertEquals("Ana Reyes", next.get(0).getCustomerName());
        assertEquals("Blue gate", next.get(0).getLandmark());
        assertEquals("acc1", next.get(1).getOrderId());
    }

    @Test
    public void lowStockItemsComeFromTheInventory() {
        for (InventoryItem item : DashboardFixtures.lowItems()) {
            inventory.putItem(item);
        }

        open();

        assertEquals(2, data().getSummary().getLowStockItems().size());
    }

    @Test
    public void quietDayIsAllZeroWithNothingComingUp() {
        for (InventoryItem item : DashboardFixtures.fineItems()) {
            inventory.putItem(item);
        }

        open();

        DashboardSummary summary = data().getSummary();
        assertEquals(0L, summary.getTodayTotalCentavos());
        assertEquals(0L, summary.getTodayRefillCount());
        assertEquals(0, summary.getNewCount());
        assertEquals(0, summary.getOutNowCount());
        assertEquals(0L, summary.getUnpaidCentavos());
        assertTrue(summary.getLowStockItems().isEmpty());
        assertTrue(summary.getNextDeliveries().isEmpty());
        assertTrue(data().getFailed().isEmpty());
    }

    @Test
    public void yesterdaysSalesAreNotInToday() {
        orders.putOrder(DashboardFixtures.walkIn("old", "2026-11-30T20:00", 4));
        orders.putOrder(DashboardFixtures.walkIn("now", "2026-12-01T08:00", 1));

        open();

        assertEquals(2_500L, data().getSummary().getTodayTotalCentavos());
    }

    @Test
    public void chartShowsSixAmToNinePmAndGrowsForOddHours() {
        orders.putOrder(DashboardFixtures.walkIn("a", "2026-12-01T08:00", 1));
        open();
        assertEquals(6, data().getChartFirstHour());
        assertEquals(21, data().getChartLastHour());
        assertEquals(10, data().getCurrentHour());

        orders.putOrder(DashboardFixtures.walkIn("early", "2026-12-01T04:30", 1));
        orders.putOrder(DashboardFixtures.walkIn("late", "2026-12-01T22:15", 1));
        // The new sales are in the future of the fake clock but are still stored for today.
        assertEquals(4, data().getChartFirstHour());
        assertEquals(22, data().getChartLastHour());
    }

    @Test
    public void failedSalesSourceKeepsTheRestOnScreen() {
        putAll(DashboardFixtures.busyDay());
        FakeOrderRepository failing = new FakeOrderRepository(clock) {
            @NonNull
            @Override
            public LiveData<Result<List<Order>>> observeCompletedBetween(@NonNull Instant start,
                    @NonNull Instant end) {
                return new MutableLiveData<>(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "not implemented")));
            }
        };
        for (Order order : DashboardFixtures.busyDay()) {
            failing.putOrder(order);
        }

        open(failing);

        DashboardContent content = data();
        assertEquals(List.of(DashboardSource.SALES), List.copyOf(content.getFailed()));
        assertFalse(content.isAvailable(DashboardSource.SALES));
        assertTrue(content.isAvailable(DashboardSource.ORDERS));
        assertEquals(2, content.getSummary().getNewCount());
        assertEquals(1, content.getSummary().getOutNowCount());
        assertEquals(2, content.getSummary().getNextDeliveries().size());
    }

    @Test
    public void failedStockSourceStillShowsSalesAndOrders() {
        putAll(DashboardFixtures.busyDay());
        FakeInventoryRepository failing = new FakeInventoryRepository() {
            @NonNull
            @Override
            public LiveData<Result<List<InventoryItem>>> observeItems() {
                return new MutableLiveData<>(Result.failure(AppError.of(AppError.Kind.NETWORK, "offline")));
            }
        };
        inventory = failing;

        open();

        assertEquals(List.of(DashboardSource.STOCK), List.copyOf(data().getFailed()));
        assertEquals(47_000L, data().getSummary().getTodayTotalCentavos());
    }

    @Test
    public void everySourceFailingIsAnErrorThatRetryRecoversFrom() {
        boolean[] broken = {true};
        FakeOrderRepository flaky = new FakeOrderRepository(clock) {
            @NonNull
            @Override
            public LiveData<Result<List<Order>>> observeQueue() {
                return broken[0] ? failure() : super.observeQueue();
            }

            @NonNull
            @Override
            public LiveData<Result<List<Order>>> observeCompletedBetween(@NonNull Instant start,
                    @NonNull Instant end) {
                return broken[0] ? failure() : super.observeCompletedBetween(start, end);
            }

            private LiveData<Result<List<Order>>> failure() {
                return new MutableLiveData<>(Result.failure(AppError.of(AppError.Kind.NETWORK, "offline")));
            }
        };
        FakeInventoryRepository flakyStock = new FakeInventoryRepository() {
            @NonNull
            @Override
            public LiveData<Result<List<InventoryItem>>> observeItems() {
                return broken[0] ? new MutableLiveData<>(Result.failure(AppError.of(AppError.Kind.NETWORK, "offline")))
                        : super.observeItems();
            }
        };
        inventory = flakyStock;

        DashboardViewModel viewModel = open(flaky);

        assertEquals(UiState.Status.ERROR, latest.getStatus());
        assertEquals(AppError.Kind.NETWORK, latest.getError().getKind());
        assertEquals(null, latest.getData());

        broken[0] = false;
        viewModel.retry();

        assertEquals(UiState.Status.SUCCESS, latest.getStatus());
        assertTrue(data().getFailed().isEmpty());
    }

    @Test
    public void midnightStartsAFreshDayOnRefresh() {
        orders.putOrder(DashboardFixtures.walkIn("evening", "2026-12-01T09:00", 2));
        DashboardViewModel viewModel = open();
        assertEquals(LocalDate.of(2026, 12, 1), data().getSummary().getToday());
        assertEquals(5_000L, data().getSummary().getTodayTotalCentavos());

        clock.set(manila("2026-12-02T00:05"));
        viewModel.refresh();

        assertEquals(LocalDate.of(2026, 12, 2), data().getSummary().getToday());
        assertEquals(0L, data().getSummary().getTodayTotalCentavos());
        assertEquals(0, data().getCurrentHour());
    }

    @Test
    public void refreshOnTheSameDayKeepsTheNumbersAndMovesTheHour() {
        orders.putOrder(DashboardFixtures.walkIn("a", "2026-12-01T09:00", 2));
        DashboardViewModel viewModel = open();
        assertEquals(10, data().getCurrentHour());

        clock.set(manila("2026-12-01T13:10"));
        viewModel.refresh();

        assertEquals(5_000L, data().getSummary().getTodayTotalCentavos());
        assertEquals(13, data().getCurrentHour());
        assertEquals(Greeting.Period.AFTERNOON, data().getPeriod());
    }

    @Test
    public void greetingUsesTheOwnersFirstNameWhenTheProfileLoads() {
        auth.setSignedIn("owner1", "owner@example.com");
        users.setProfile(UserProfile.builder().uid("owner1").role(Role.OWNER).fullName("Rosa Dela Cruz")
                .email("owner@example.com").onboardingComplete(true).build());

        open();

        assertEquals("Rosa", data().getFirstName());
        assertEquals(Greeting.Period.MORNING, data().getPeriod());
    }

    @Test
    public void greetingHasNoNameWhenThereIsNoProfile() {
        open();

        assertEquals("", data().getFirstName());
    }
}
