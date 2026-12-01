package com.h2ok.prannsss.app.ui.owner.customers;

import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.CLOCK;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.NOW;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.walkIn;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.StationSettings;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CustomerFormViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeCustomerRepository customers;
    private FakeStationRepository station;
    private FakeNetworkStatus network;

    @Before
    public void setUp() {
        customers = new FakeCustomerRepository(CLOCK);
        station = new FakeStationRepository();
        station.setSettings(StationSettings.defaults().toBuilder()
                .defaultCreditLimitCentavos(75_000L).build());
        network = new FakeNetworkStatus();
    }

    private CustomerFormViewModel adding() {
        return new CustomerFormViewModel(new SavedStateHandle(), customers, station, network, CLOCK);
    }

    private CustomerFormViewModel editing(String id) {
        return new CustomerFormViewModel(
                new SavedStateHandle(Map.of(CustomerFormViewModel.ARG_CUSTOMER_ID, id)),
                customers, station, network, CLOCK);
    }

    private Customer onlyCustomer() {
        List<Customer> all = customers.observeCustomers().getValue().getValue();
        assertEquals(1, all.size());
        return all.get(0);
    }

    @Test
    public void newCustomerStartsWithTheStationDefaultLimit() {
        assertEquals(Long.valueOf(75_000L), adding().getDefaultLimitCentavos().getValue());
        assertFalse(adding().isEditing());
    }

    @Test
    public void savesNameInTitleCaseWithCleanSpacing() {
        CustomerFormViewModel vm = adding();

        Set<CustomerFormError> errors = vm.save("  maria   dela  cruz ", "", "", "", true, 50_000L);

        assertTrue(errors.isEmpty());
        assertEquals("Maria Dela Cruz", onlyCustomer().getName());
        assertEquals(CustomerMessage.CUSTOMER_ADDED, vm.getSaved().getValue().consume());
    }

    @Test
    public void cleansAddressAndLandmarkSpacingAndLineBreaks() {
        adding().save("Ana", "", "  12   Rizal\nSt,  Brgy 5 ", "  near   the\nchapel ", true, 50_000L);

        assertEquals("12 Rizal St, Brgy 5", onlyCustomer().getAddress());
        assertEquals("near the chapel", onlyCustomer().getLandmark());
    }

    @Test
    public void savesTheMobileAs639FromAnyWayItWasTyped() {
        adding().save("Ana", "912 345 6789", "", "", true, 50_000L);

        assertEquals("+639123456789", onlyCustomer().getMobile().e164());
    }

    @Test
    public void acceptsPastedZeroAndCountryCodeForms() {
        adding().save("Ana", "0912 345 6789", "", "", false, null);
        assertEquals("+639123456789", customers.observeCustomers().getValue().getValue().get(0)
                .getMobile().e164());
        CustomerFormViewModel second = adding();
        second.save("Ben", "+63 912-345-6780", "", "", false, null);
        assertEquals(2, customers.observeCustomers().getValue().getValue().size());
        assertEquals("+639123456780", customers.observeCustomers().getValue().getValue().get(1)
                .getMobile().e164());
    }

    @Test
    public void mobileIsOptionalButMustBeCompleteWhenTyped() {
        assertTrue(adding().save("Ana", "", "", "", false, null).isEmpty());
        assertEquals(EnumSet.of(CustomerFormError.MOBILE_INVALID),
                adding().save("Ben", "912 345", "", "", false, null));
        assertEquals(1, customers.observeCustomers().getValue().getValue().size());
    }

    @Test
    public void nameIsRequiredAndAtMostFortyCharacters() {
        assertEquals(EnumSet.of(CustomerFormError.NAME_REQUIRED),
                adding().save("   ", "", "", "", false, null));
        assertEquals(EnumSet.of(CustomerFormError.NAME_TOO_LONG),
                adding().save("a".repeat(41), "", "", "", false, null));
        assertTrue(customers.observeCustomers().getValue().getValue().isEmpty());
    }

    @Test
    public void utangOnNeedsALimitAboveZeroButOffDoesNot() {
        assertEquals(EnumSet.of(CustomerFormError.LIMIT_REQUIRED),
                adding().save("Ana", "", "", "", true, null));
        assertEquals(EnumSet.of(CustomerFormError.LIMIT_REQUIRED),
                adding().save("Ana", "", "", "", true, 0L));
        assertTrue(adding().save("Ana", "", "", "", false, null).isEmpty());
        Customer saved = onlyCustomer();
        assertFalse(saved.isCreditEnabled());
        assertEquals(75_000L, saved.getCreditLimitCentavos());
    }

    @Test
    public void tooLongAddressAndLandmarkAreReported() {
        Set<CustomerFormError> errors = adding().save("Ana", "", "x".repeat(121), "y".repeat(121),
                false, null);

        assertEquals(EnumSet.of(CustomerFormError.ADDRESS_TOO_LONG, CustomerFormError.LANDMARK_TOO_LONG),
                errors);
    }

    @Test
    public void addingOfflineIsBlockedAndSavesNothing() {
        network.setOnline(false);
        CustomerFormViewModel vm = adding();

        Set<CustomerFormError> errors = vm.save("Ana", "", "", "", true, 50_000L);

        assertTrue(errors.isEmpty());
        assertEquals(CustomerMessage.NEEDS_INTERNET, vm.getFailures().getValue().consume());
        assertTrue(customers.observeCustomers().getValue().getValue().isEmpty());
        assertNull(vm.getSaved().getValue());
    }

    @Test
    public void failedSaveReportsAndStopsSaving() {
        customers.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));
        CustomerFormViewModel vm = adding();

        vm.save("Ana", "", "", "", true, 50_000L);

        assertEquals(CustomerMessage.SAVE_FAILED, vm.getFailures().getValue().consume());
        assertFalse(vm.getSaving().getValue());
    }

    @Test
    public void editingChangesDetailsOnlyAndNormalisesThem() {
        customers.putCustomer(walkIn("c1", "Maria Dela Cruz", 12_000L).toBuilder().createdAt(NOW).build());
        CustomerFormViewModel vm = editing("c1");

        assertTrue(vm.isEditing());
        assertEquals("c1", vm.getCustomer().getValue().getId());
        vm.save(" maria   santos ", "0917 111 2222", " 5   Pine St ", "", true, 80_000L);

        Customer saved = customers.getCustomer("c1");
        assertEquals("Maria Santos", saved.getName());
        assertEquals("+639171112222", saved.getMobile().e164());
        assertEquals("5 Pine St", saved.getAddress());
        assertEquals(80_000L, saved.getCreditLimitCentavos());
        assertEquals(12_000L, saved.getBalanceCentavos());
        assertEquals(CustomerMessage.DETAILS_SAVED, vm.getSaved().getValue().consume());
    }

    @Test
    public void editingCanTurnUtangOffWhileTheBalanceStays() {
        customers.putCustomer(walkIn("c1", "Maria Dela Cruz", 12_000L));
        CustomerFormViewModel vm = editing("c1");

        vm.save("Maria Dela Cruz", "0912 345 6789", "", "", false, null);

        assertFalse(customers.getCustomer("c1").isCreditEnabled());
        assertEquals(12_000L, customers.getCustomer("c1").getBalanceCentavos());
    }

    @Test
    public void editingAMissingCustomerReportsNotFound() {
        CustomerFormViewModel vm = editing("nope");

        vm.save("Ana", "", "", "", false, null);

        assertEquals(CustomerMessage.NOT_FOUND, vm.getFailures().getValue().consume());
    }
}
