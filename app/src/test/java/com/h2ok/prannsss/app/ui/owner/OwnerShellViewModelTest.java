package com.h2ok.prannsss.app.ui.owner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderNumber;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.ui.owner.inventory.LowStockCounter;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Instant;
import java.util.List;

public class OwnerShellViewModelTest {

    private static final Instant NOW = Instant.parse("2026-11-30T03:00:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeNetworkStatus network;
    private CountingOrderRepository orders;

    /** Counts how often numbers were assigned. */
    private static final class CountingOrderRepository extends FakeOrderRepository {

        private int assignCalls;
        private int backfillCalls;
        private boolean failBackfill;

        @Override
        public void assignPendingNumbers(@NonNull Callback<Integer> callback) {
            assignCalls++;
            super.assignPendingNumbers(callback);
        }

        @Override
        public void backfillCompletedAt(@NonNull Callback<Integer> callback) {
            backfillCalls++;
            if (failBackfill) {
                callback.onResult(Result.failure(AppError.of(AppError.Kind.NETWORK, "offline")));
                return;
            }
            super.backfillCompletedAt(callback);
        }
    }

    private static Order pendingSale(String id) {
        return new Order.Builder().id(id).number(OrderNumber.pending("ABC123")).channel(Channel.WALK_IN)
                .fulfilment(Fulfilment.PICKUP).status(OrderStatus.COMPLETED)
                .paymentStatus(PaymentStatus.PAID).paymentMethod(PaymentMethod.CASH)
                .lines(List.of(OrderLine.of(LineKind.ADDON, "cap", "Cap", 1, 1500)))
                .subtotalCentavos(1500).totalCentavos(1500).createdAt(NOW)
                .statusHistory(List.of(new StatusChange(OrderStatus.COMPLETED, NOW))).build();
    }

    @Before
    public void setUp() {
        network = new FakeNetworkStatus();
        orders = new CountingOrderRepository();
    }

    private OwnerShellViewModel viewModel() {
        return new OwnerShellViewModel(new LowStockCounter(new FakeInventoryRepository()), orders, network);
    }

    @Test
    public void startingOnlineAssignsPendingNumbers() {
        orders.putOrder(pendingSale("o1"));
        OwnerShellViewModel vm = viewModel();

        vm.syncPendingNumbers();

        assertEquals(1, orders.assignCalls);
        assertFalse(orders.getOrder("o1").isNumberPending());
    }

    @Test
    public void startingOfflineDoesNothing() {
        network.setOnline(false);
        orders.putOrder(pendingSale("o1"));
        OwnerShellViewModel vm = viewModel();

        vm.syncPendingNumbers();

        assertEquals(0, orders.assignCalls);
        assertTrue(orders.getOrder("o1").isNumberPending());
    }

    @Test
    public void goingFromOfflineToOnlineAssignsNumbers() {
        network.setOnline(false);
        orders.putOrder(pendingSale("o1"));
        viewModel();

        network.setOnline(true);

        assertEquals(1, orders.assignCalls);
        assertFalse(orders.getOrder("o1").isNumberPending());
    }

    @Test
    public void goingOfflineDoesNotAssign() {
        viewModel();
        network.setOnline(false);
        assertEquals(0, orders.assignCalls);
    }

    @Test
    public void everyReconnectRunsAgain() {
        viewModel();
        network.setOnline(false);
        network.setOnline(true);
        network.setOnline(false);
        network.setOnline(true);
        assertEquals(2, orders.assignCalls);
    }

    @Test
    public void clearedViewModelStopsListening() {
        OwnerShellViewModel vm = viewModel();
        assertEquals(1, network.listenerCount());
        // onCleared is protected; the test shares the package, so it can call it like the lifecycle does.
        vm.onCleared();
        assertEquals(0, network.listenerCount());
        network.setOnline(false);
        network.setOnline(true);
        assertEquals(0, orders.assignCalls);
    }

    @Test
    public void completedAtBackfillRunsOncePerAppStartEvenAfterReconnects() {
        OwnerShellViewModel vm = viewModel();

        vm.syncPendingNumbers();
        network.setOnline(false);
        network.setOnline(true);
        vm.syncPendingNumbers();

        assertEquals(1, orders.backfillCalls);
    }

    @Test
    public void completedAtBackfillFillsInOlderCompletedOrders() {
        orders.putOrder(pendingSale("o1"));
        OwnerShellViewModel vm = viewModel();

        vm.syncPendingNumbers();

        assertEquals(NOW, orders.getOrder("o1").getCompletedAt());
    }

    @Test
    public void aFailedCompletedAtBackfillIsTriedAgainNextTime() {
        orders.failBackfill = true;
        OwnerShellViewModel vm = viewModel();

        vm.syncPendingNumbers();
        assertEquals(1, orders.backfillCalls);

        orders.failBackfill = false;
        vm.syncPendingNumbers();
        assertEquals(2, orders.backfillCalls);
        vm.syncPendingNumbers();
        assertEquals(2, orders.backfillCalls);
    }

    @Test
    public void completedAtBackfillDoesNotRunWhileOffline() {
        network.setOnline(false);
        OwnerShellViewModel vm = viewModel();

        vm.syncPendingNumbers();

        assertEquals(0, orders.backfillCalls);
    }
}
