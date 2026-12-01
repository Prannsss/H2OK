package com.h2ok.prannsss.app.ui.owner.counter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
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

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

public class CustomerPickerViewModelTest {

    private static final Instant NOW = Instant.parse("2026-11-30T09:30:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeCustomerRepository customers;
    private CustomerPickerViewModel viewModel;

    @Before
    public void setUp() {
        customers = new FakeCustomerRepository();
        customers.putCustomer(Customer.of("c1", "Maria Santos", PhoneNumber.parse("0917 123 4567"),
                true, 50_000L, 12_000L, 0L, 0, NOW));
        customers.putCustomer(Customer.of("c2", "Ana Reyes", null, false, 0L, 0L, 0L, 0, NOW));
        viewModel = new CustomerPickerViewModel(customers, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private List<Customer> shown() {
        UiState<List<Customer>> state = viewModel.getCustomers().getValue();
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        return state.getData();
    }

    @Test
    public void listsEveryoneByNameAtFirst() {
        assertEquals(List.of("Ana Reyes", "Maria Santos"),
                shown().stream().map(Customer::getName).collect(java.util.stream.Collectors.toList()));
    }

    @Test
    public void searchFindsByNameAnyCase() {
        viewModel.setQuery("mari");

        assertEquals(1, shown().size());
        assertEquals("c1", shown().get(0).getId());
    }

    @Test
    public void searchFindsByMobileNumber() {
        viewModel.setQuery("0917");

        assertEquals("c1", shown().get(0).getId());
        viewModel.setQuery("63917");
        assertEquals(1, shown().size());
    }

    @Test
    public void searchWithNoMatchShowsAnEmptyList() {
        viewModel.setQuery("zzz");

        assertTrue(shown().isEmpty());
        viewModel.setQuery("");
        assertEquals(2, shown().size());
    }

    @Test
    public void newCustomerIsCreatedWithCreditOnAndTheTypedLimit() {
        Set<CustomerInputError> errors = viewModel.createCustomer("  Pedro Cruz ", "09181234567", true, "500");

        assertTrue(errors.isEmpty());
        Customer created = viewModel.getCreated().getValue().peek();
        assertEquals("Pedro Cruz", created.getName());
        assertEquals("+639181234567", created.getMobile().e164());
        assertTrue(created.isCreditEnabled());
        assertEquals(50_000L, created.getCreditLimitCentavos());
        assertEquals(NOW, created.getCreatedAt());
        assertEquals(3, shown().size());
        assertFalse(viewModel.getSaving().getValue());
    }

    @Test
    public void mobileNumberIsOptional() {
        Set<CustomerInputError> errors = viewModel.createCustomer("Pedro", "  ", true, "500");

        assertTrue(errors.isEmpty());
        assertNull(viewModel.getCreated().getValue().peek().getMobile());
    }

    @Test
    public void mobileTypedWithPlus63SpacingIsSavedAsE164() {
        Set<CustomerInputError> errors = viewModel.createCustomer("Pedro", "+63 918 123 4567",
                true, "500");

        assertTrue(errors.isEmpty());
        assertEquals("+639181234567", viewModel.getCreated().getValue().peek().getMobile().e164());
    }

    @Test
    public void nameIsRequired() {
        Set<CustomerInputError> errors = viewModel.createCustomer("   ", "", true, "500");

        assertEquals(Set.of(CustomerInputError.NAME_REQUIRED), errors);
        assertNull(viewModel.getCreated().getValue());
    }

    @Test
    public void tooLongNameIsRefused() {
        Set<CustomerInputError> errors = viewModel.createCustomer("x".repeat(41), "", true, "500");

        assertEquals(Set.of(CustomerInputError.NAME_TOO_LONG), errors);
    }

    @Test
    public void badMobileAndLimitAreReportedTogether() {
        Set<CustomerInputError> errors = viewModel.createCustomer("Pedro", "12345", true, "five hundred");

        assertEquals(Set.of(CustomerInputError.MOBILE_INVALID, CustomerInputError.LIMIT_INVALID), errors);
        assertEquals(2, shown().size());
    }

    @Test
    public void limitIsIgnoredWhenCreditIsOff() {
        Set<CustomerInputError> errors = viewModel.createCustomer("Pedro", "", false, "nonsense");

        assertTrue(errors.isEmpty());
        assertFalse(viewModel.getCreated().getValue().peek().isCreditEnabled());
    }

    @Test
    public void aFailedSaveIsReportedAndKeepsTheForm() {
        customers.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));
        viewModel.setCreating(true);

        viewModel.createCustomer("Pedro", "", true, "500");

        assertTrue(viewModel.getCreateFailures().getValue().peek());
        assertNull(viewModel.getCreated().getValue());
        assertTrue(viewModel.getCreating().getValue());
        assertFalse(viewModel.getSaving().getValue());
    }

    @Test
    public void creatingHidesTheFormAgain() {
        viewModel.setCreating(true);
        assertTrue(viewModel.getCreating().getValue());

        viewModel.createCustomer("Pedro", "", true, "500");

        assertFalse(viewModel.getCreating().getValue());
    }
}
