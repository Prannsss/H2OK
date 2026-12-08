package com.h2ok.prannsss.app.ui.owner;

import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.CLOCK;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.walkIn;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.ui.owner.customers.CustomersViewModel;
import com.h2ok.prannsss.app.ui.owner.customers.UtangLedgerViewModel;
import com.h2ok.prannsss.app.ui.owner.inventory.InventoryListViewModel;

import org.junit.Rule;
import org.junit.Test;

/**
 * A list screen that waits in a saved tab back stack keeps its view model, but it must not keep a
 * live data listener running (and recompute on the main thread) for a screen nobody sees. Each
 * view model that follows a source without a lifecycle must let go of it when its screen is
 * hidden, take it up again when shown, and drop it for good when cleared.
 */
public class ScreenVisibilityViewModelsTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    @Test
    public void customersListStopsListeningWhileHidden() {
        FakeCustomerRepository customers = new FakeCustomerRepository(CLOCK);
        customers.putCustomer(walkIn("a", "Ana", 0L));
        CustomersViewModel viewModel = new CustomersViewModel(customers);
        assertTrue(customers.observeCustomers().hasActiveObservers());
        assertEquals(1, viewModel.getContent().getValue().getData().getRows().size());

        viewModel.onScreenHidden();
        assertFalse(customers.observeCustomers().hasActiveObservers());
        customers.putCustomer(walkIn("b", "Ben", 0L));
        assertEquals("a hidden screen is not recomputed", 1,
                viewModel.getContent().getValue().getData().getRows().size());

        viewModel.onScreenShown();
        assertTrue(customers.observeCustomers().hasActiveObservers());
        assertEquals("it catches up when shown again", 2,
                viewModel.getContent().getValue().getData().getRows().size());
    }

    @Test
    public void utangLedgerStopsListeningWhileHidden() {
        FakeCustomerRepository customers = new FakeCustomerRepository(CLOCK);
        UtangLedgerViewModel viewModel = new UtangLedgerViewModel(customers, CLOCK);
        assertTrue(customers.observeCustomers().hasActiveObservers());

        viewModel.onScreenHidden();
        assertFalse(customers.observeCustomers().hasActiveObservers());
        viewModel.onScreenShown();
        assertTrue(customers.observeCustomers().hasActiveObservers());
    }

    @Test
    public void inventoryListStopsListeningWhileHidden() {
        FakeInventoryRepository inventory = new FakeInventoryRepository();
        InventoryListViewModel viewModel = new InventoryListViewModel(inventory,
                new FakeCatalogRepository(), CLOCK, new FakeNetworkStatus());
        assertTrue(inventory.observeItems().hasActiveObservers());

        viewModel.onScreenHidden();
        assertFalse(inventory.observeItems().hasActiveObservers());
        viewModel.onScreenShown();
        assertTrue(inventory.observeItems().hasActiveObservers());
    }

    @Test
    public void aClearedCustomersListLeavesNoListener() throws Exception {
        FakeCustomerRepository customers = new FakeCustomerRepository(CLOCK);
        CustomersViewModel viewModel = new CustomersViewModel(customers);
        java.lang.reflect.Method cleared = CustomersViewModel.class.getDeclaredMethod("onCleared");
        cleared.setAccessible(true);
        cleared.invoke(viewModel);
        assertFalse(customers.observeCustomers().hasActiveObservers());
        viewModel.onScreenShown();
        assertFalse("a cleared view model does not follow again",
                customers.observeCustomers().hasActiveObservers());
    }
}
