package com.h2ok.prannsss.app.ui.owner.customers;

import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.CLOCK;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.holding;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.walkIn;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.domain.customer.AdjustmentBuilder;
import com.h2ok.prannsss.app.domain.customer.ContainerBuilder;
import com.h2ok.prannsss.app.domain.customer.PaymentBuilder;
import com.h2ok.prannsss.app.domain.customer.RefundMode;
import com.h2ok.prannsss.app.domain.model.CreditAdjustReason;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.Map;
import java.util.Random;

public class CustomerLedgerViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeCustomerRepository customers;

    @Before
    public void setUp() {
        customers = new FakeCustomerRepository(CLOCK);
        customers.putCustomer(holding(walkIn("c1", "Maria Dela Cruz", 30_000L), 2, 30_000L));
    }

    private CustomerLedgerViewModel viewModel(boolean gallons) {
        return new CustomerLedgerViewModel(new SavedStateHandle(Map.of(
                CustomerLedgerViewModel.ARG_CUSTOMER_ID, "c1",
                CustomerLedgerViewModel.ARG_SHOW_GALLONS, gallons)), customers);
    }

    @Test
    public void showsPaymentAdjustmentAndGallonEntries() {
        customers.recordPayment(new PaymentBuilder(CLOCK, new Random(1))
                .build(customers.getCustomer("c1"), 10_000L, PaymentMethod.GCASH), r -> { });
        customers.adjust(new AdjustmentBuilder(CLOCK)
                .build(customers.getCustomer("c1"), CreditAdjustReason.FORGIVEN, -5_000L, "Kind soul"),
                r -> { });
        customers.returnGallons(new ContainerBuilder(CLOCK)
                .returnGallons(customers.getCustomer("c1"), 1, RefundMode.OFF_UTANG), r -> { });

        UiState<CustomerLedgerViewModel.LedgerContent> state = viewModel(false).getContent().getValue();
        CustomerLedgerViewModel.LedgerContent content = state.getData();

        assertEquals("Maria Dela Cruz", content.getCustomer().getName());
        assertEquals(3, content.getCreditEntries().size());
        assertEquals(1, content.getContainerEntries().size());
    }

    @Test
    public void opensOnGallonsWhenAsked() {
        assertTrue(viewModel(true).startsOnGallons());
        assertFalse(viewModel(false).startsOnGallons());
    }

    @Test
    public void missingCustomerIsAnError() {
        CustomerLedgerViewModel vm = new CustomerLedgerViewModel(new SavedStateHandle(Map.of(
                CustomerLedgerViewModel.ARG_CUSTOMER_ID, "nope")), customers);

        assertEquals(UiState.Status.ERROR, vm.getContent().getValue().getStatus());
    }
}
