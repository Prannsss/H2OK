package com.h2ok.prannsss.app.ui.owner.alerts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeMaintenanceRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.report.OwnerAlerts;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.owner.dashboard.DashboardFixtures;
import com.h2ok.prannsss.app.ui.owner.dashboard.MutableClock;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.LocalDate;
import java.util.List;

import androidx.annotation.NonNull;

public class OwnerAlertsViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    private final MutableClock clock = new MutableClock(DashboardFixtures.NOW);
    private FakeOrderRepository orders;
    private FakeInventoryRepository inventory;
    private FakeMaintenanceRepository maintenance;

    /** The fakes publish live data, so they are made once the arch executor rule is in place. */
    @Before
    public void createFakes() {
        orders = new FakeOrderRepository(clock);
        inventory = new FakeInventoryRepository();
        maintenance = new FakeMaintenanceRepository(clock);
    }

    private static Order pending(String id) {
        return DashboardFixtures.appOrder(id, OrderStatus.PENDING, PaymentStatus.UNPAID, Fulfilment.PICKUP, null,
                1, "Maria", null);
    }

    private static MaintenanceTask task(String id, LocalDate nextDue) {
        return new MaintenanceTask.Builder().id(id).name("Filter").intervalDays(30).nextDue(nextDue)
                .createdAt(DashboardFixtures.NOW).updatedAt(DashboardFixtures.NOW).build();
    }

    private OwnerAlertsViewModel viewModel() {
        return new OwnerAlertsViewModel(orders, inventory, maintenance, clock);
    }

    private static OwnerAlerts alertsOf(OwnerAlertsViewModel viewModel) {
        UiState<OwnerAlerts> state = viewModel.getState().getValue();
        assertNotNull(state);
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        return state.getData();
    }

    @Test
    public void showsTheAlertsOfAllThreeSources() {
        orders.putOrder(pending("p1"));
        for (InventoryItem item : DashboardFixtures.lowItems()) {
            inventory.putItem(item);
        }
        maintenance.putTask(task("t1", TODAY.minusDays(1)));

        OwnerAlerts alerts = alertsOf(viewModel());

        assertEquals(1, alerts.getNewOrders().size());
        assertEquals(2, alerts.getLowStock().size());
        assertEquals(1, alerts.getMaintenance().size());
        assertEquals(4, alerts.getBadgeCount());
    }

    @Test
    public void allCaughtUpWhenNothingNeedsAttention() {
        assertTrue(alertsOf(viewModel()).isEmpty());
    }

    @Test
    public void followsLiveChanges() {
        OwnerAlertsViewModel viewModel = viewModel();
        assertEquals(0, alertsOf(viewModel).getBadgeCount());
        orders.putOrder(pending("p1"));
        assertEquals(1, alertsOf(viewModel).getBadgeCount());
        maintenance.putTask(task("t1", TODAY));
        assertEquals(2, alertsOf(viewModel).getBadgeCount());
    }

    @Test
    public void aSourceThatFailsCountsAsEmptyWhileTheRestStays() {
        inventory.putItem(DashboardFixtures.item("caps", "Caps", 1, 20));
        FakeMaintenanceRepository broken = new FakeMaintenanceRepository(clock) {
            @NonNull
            @Override
            public LiveData<Result<List<MaintenanceTask>>> observeTasks() {
                return new MutableLiveData<>(Result.failure(AppError.of(AppError.Kind.NETWORK, "offline")));
            }
        };
        OwnerAlerts alerts = alertsOf(new OwnerAlertsViewModel(orders, inventory, broken, clock));
        assertEquals(1, alerts.getLowStock().size());
        assertTrue(alerts.getMaintenance().isEmpty());
    }

    @Test
    public void whenEverySourceFailsTheStateIsAnErrorAndRetryRecovers() {
        boolean[] broken = {true};
        FakeOrderRepository badOrders = new FakeOrderRepository(clock) {
            @NonNull
            @Override
            public LiveData<Result<List<Order>>> observeQueue() {
                return broken[0] ? failing() : super.observeQueue();
            }
        };
        FakeInventoryRepository badInventory = new FakeInventoryRepository() {
            @NonNull
            @Override
            public LiveData<Result<List<InventoryItem>>> observeItems() {
                return broken[0] ? failing() : super.observeItems();
            }
        };
        FakeMaintenanceRepository badTasks = new FakeMaintenanceRepository(clock) {
            @NonNull
            @Override
            public LiveData<Result<List<MaintenanceTask>>> observeTasks() {
                return broken[0] ? failing() : super.observeTasks();
            }
        };
        OwnerAlertsViewModel viewModel = new OwnerAlertsViewModel(badOrders, badInventory, badTasks, clock);
        assertEquals(UiState.Status.ERROR, viewModel.getState().getValue().getStatus());

        broken[0] = false;
        viewModel.retry();
        assertEquals(UiState.Status.SUCCESS, viewModel.getState().getValue().getStatus());
    }

    private static <T> LiveData<Result<List<T>>> failing() {
        return new MutableLiveData<>(Result.failure(AppError.of(AppError.Kind.NETWORK, "offline")));
    }

    @Test
    public void stopsListeningWhileHiddenAndCatchesUpWhenShown() {
        OwnerAlertsViewModel viewModel = viewModel();
        assertTrue(orders.observeQueue().hasActiveObservers());
        assertTrue(inventory.observeItems().hasActiveObservers());
        assertTrue(maintenance.observeTasks().hasActiveObservers());

        viewModel.onScreenHidden();
        assertFalse(orders.observeQueue().hasActiveObservers());
        assertFalse(inventory.observeItems().hasActiveObservers());
        assertFalse(maintenance.observeTasks().hasActiveObservers());
        orders.putOrder(pending("p1"));
        assertEquals("a hidden screen is not recomputed", 0, alertsOf(viewModel).getBadgeCount());

        viewModel.onScreenShown();
        assertTrue(orders.observeQueue().hasActiveObservers());
        assertEquals(1, alertsOf(viewModel).getBadgeCount());
    }

    @Test
    public void aClearedViewModelLeavesNoListener() throws Exception {
        OwnerAlertsViewModel viewModel = viewModel();
        java.lang.reflect.Method onCleared = androidx.lifecycle.ViewModel.class.getDeclaredMethod("onCleared");
        onCleared.setAccessible(true);
        onCleared.invoke(viewModel);
        assertFalse(orders.observeQueue().hasActiveObservers());
        assertFalse(inventory.observeItems().hasActiveObservers());
        assertFalse(maintenance.observeTasks().hasActiveObservers());
    }

    @Test
    public void theBellCountFollowsTheBadgeCountAndPausesWhenHidden() {
        AlertCountViewModel count = new AlertCountViewModel(orders, inventory, maintenance, clock);
        assertEquals(Integer.valueOf(0), count.getCount().getValue());
        orders.putOrder(pending("p1"));
        inventory.putItem(DashboardFixtures.item("caps", "Caps", 1, 20));
        assertEquals(Integer.valueOf(2), count.getCount().getValue());

        count.onScreenHidden();
        assertFalse(orders.observeQueue().hasActiveObservers());
        orders.putOrder(pending("p2"));
        assertEquals(Integer.valueOf(2), count.getCount().getValue());
        count.onScreenShown();
        assertEquals(Integer.valueOf(3), count.getCount().getValue());
    }

    @Test
    public void theBellCountStaysAtZeroWhenEverySourceFails() {
        FakeOrderRepository bad = new FakeOrderRepository(clock) {
            @NonNull
            @Override
            public LiveData<Result<List<Order>>> observeQueue() {
                return failing();
            }
        };
        FakeInventoryRepository badInventory = new FakeInventoryRepository() {
            @NonNull
            @Override
            public LiveData<Result<List<InventoryItem>>> observeItems() {
                return failing();
            }
        };
        FakeMaintenanceRepository badTasks = new FakeMaintenanceRepository(clock) {
            @NonNull
            @Override
            public LiveData<Result<List<MaintenanceTask>>> observeTasks() {
                return failing();
            }
        };
        AlertCountViewModel count = new AlertCountViewModel(bad, badInventory, badTasks, clock);
        assertEquals(Integer.valueOf(0), count.getCount().getValue());
    }
}
