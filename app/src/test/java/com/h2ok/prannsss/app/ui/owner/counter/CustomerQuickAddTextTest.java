package com.h2ok.prannsss.app.ui.owner.counter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.domain.model.Customer;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;

/** The Counter's quick "New customer" form cleans the name and keeps the +63 number. */
public class CustomerQuickAddTextTest {

    private static final Instant NOW = Instant.parse("2026-11-30T09:30:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeCustomerRepository customers;
    private CustomerPickerViewModel viewModel;

    @Before
    public void setUp() {
        customers = new FakeCustomerRepository();
        viewModel = new CustomerPickerViewModel(customers, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private Customer created() {
        return viewModel.getCreated().getValue().peek();
    }

    @Test
    public void nameIsSavedInTitleCaseWithSingleSpaces() {
        Set<CustomerInputError> errors =
                viewModel.createCustomer("  maria   dela  cruz ", "", false, "");

        assertTrue(errors.isEmpty());
        assertEquals("Maria Dela Cruz", created().getName());
    }

    @Test
    public void hyphenatedAndShoutedNamesAreFixed() {
        viewModel.createCustomer("DELA CRUZ-santos", "", false, "");

        assertEquals("Dela Cruz-Santos", created().getName());
    }

    @Test
    public void lineBreaksInTheNameBecomeASpace() {
        viewModel.createCustomer("pedro\ncruz", "", false, "");

        assertEquals("Pedro Cruz", created().getName());
    }

    @Test
    public void mobileFromTheFieldIsSavedAsE164() {
        viewModel.createCustomer("Pedro", "+639181234567", false, "");

        assertEquals("+639181234567", created().getMobile().e164());
        assertEquals("+63 918 123 4567", created().getMobile().display());
    }

    @Test
    public void lengthIsCheckedAfterTheSpacingIsCleaned() {
        // 38 letters plus runs of spaces is longer than 40 typed but fits once cleaned.
        String typed = "a".repeat(18) + "      " + "b".repeat(18);

        Set<CustomerInputError> errors = viewModel.createCustomer(typed, "", false, "");

        assertTrue(errors.isEmpty());
        assertEquals(37, created().getName().length());
    }

    @Test
    public void limitFromTheAmountFieldIsSaved() {
        viewModel.createCustomer("Pedro", "", true, "1250.00");

        assertEquals(125_000L, created().getCreditLimitCentavos());
    }
}
