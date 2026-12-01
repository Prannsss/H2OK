package com.h2ok.prannsss.app.ui.owner.customers;

import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.CLOCK;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.buyer;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.holding;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.walkIn;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class CustomersViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeCustomerRepository customers;
    private CustomersViewModel viewModel;

    @Before
    public void setUp() {
        customers = new FakeCustomerRepository(CLOCK);
        customers.putCustomer(walkIn("a", "Ana Reyes", 0L).toBuilder()
                .mobile(PhoneNumber.parse("0917 111 2222")).build());
        customers.putCustomer(walkIn("b", "Ben Cruz", 30_000L).toBuilder()
                .mobile(PhoneNumber.parse("0918 333 4444")).build());
        customers.putCustomer(holding(walkIn("c", "Cora Dela Cruz", 0L).toBuilder()
                .mobile(PhoneNumber.parse("0919 555 6666")).build(), 2, 30_000L));
        customers.putCustomer(buyer("d", "Dino Lim", 12_000L).toBuilder()
                .mobile(PhoneNumber.parse("0920 777 8888")).build());
        viewModel = new CustomersViewModel(customers);
    }

    private List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (CustomerRow row : viewModel.getContent().getValue().getData().getRows()) {
            ids.add(row.getId());
        }
        return ids;
    }

    @Test
    public void startsWithEveryCustomerAndTheTotals() {
        CustomersContent content = viewModel.getContent().getValue().getData();

        assertEquals(List.of("a", "b", "c", "d"), ids());
        assertEquals(42_000L, content.getTotalUtangCentavos());
        assertEquals(2, content.getOwingCount());
        assertEquals(CustomerFilter.ALL, viewModel.getFilter().getValue());
    }

    @Test
    public void searchNarrowsTheListAndKeepsTheTotals() {
        viewModel.setQuery("  cruz ");

        assertEquals(List.of("b", "c"), ids());
        assertEquals(42_000L, viewModel.getContent().getValue().getData().getTotalUtangCentavos());
        viewModel.setQuery("");
        assertEquals(4, ids().size());
    }

    @Test
    public void everyFilterChipNarrowsTheList() {
        viewModel.setFilter(CustomerFilter.OWES_UTANG);
        assertEquals(List.of("b", "d"), ids());
        viewModel.setFilter(CustomerFilter.HOLDS_GALLONS);
        assertEquals(List.of("c"), ids());
        viewModel.setFilter(CustomerFilter.APP_BUYERS);
        assertEquals(List.of("d"), ids());
        viewModel.setFilter(CustomerFilter.ALL);
        assertEquals(4, ids().size());
        assertEquals(CustomerFilter.ALL, viewModel.getFilter().getValue());
    }

    @Test
    public void newCustomersAppearAndLinkedWalkInsDisappear() {
        customers.putCustomer(walkIn("e", "Eva Tan", 1_000L));
        assertTrue(ids().contains("e"));

        Customer linked = walkIn("e", "Eva Tan", 0L).toBuilder().linkedInto("d").build();
        customers.putCustomer(linked);

        assertTrue(!ids().contains("e"));
    }

    @Test
    public void failureShowsAnErrorAndRetryListensAgain() {
        CustomersViewModel failing = new CustomersViewModel(new FakeCustomerRepository(CLOCK) {
            @Override
            public androidx.lifecycle.LiveData<com.h2ok.prannsss.app.core.Result<List<Customer>>> observeCustomers() {
                return new androidx.lifecycle.MutableLiveData<>(com.h2ok.prannsss.app.core.Result.failure(
                        AppError.of(AppError.Kind.NETWORK, "down")));
            }
        });

        UiState<CustomersContent> state = failing.getContent().getValue();

        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(AppError.Kind.NETWORK, state.getError().getKind());
        failing.retry();
        assertEquals(UiState.Status.ERROR, failing.getContent().getValue().getStatus());
    }
}
