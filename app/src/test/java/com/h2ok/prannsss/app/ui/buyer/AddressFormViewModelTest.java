package com.h2ok.prannsss.app.ui.buyer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeAddressRepository;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.List;

public class AddressFormViewModelTest {

    private static final String UID = "uid1";

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeAddressRepository addresses;
    private FakeNetworkStatus network;
    private AddressFormViewModel viewModel;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        auth.setSignedIn(UID, "maria@example.com");
        addresses = new FakeAddressRepository();
        network = new FakeNetworkStatus();
        viewModel = new AddressFormViewModel(auth, addresses, network);
    }

    private List<Address> stored() {
        return addresses.observeAddresses(UID).getValue().getValue();
    }

    @Test
    public void blankRequiredFieldsAreFlaggedAndNothingIsSaved() {
        viewModel.save(null, " ", "", "  ", "", false);
        AddressFormErrors errors = viewModel.getErrors().getValue();
        assertTrue(errors.isLineMissing());
        assertTrue(errors.isBarangayMissing());
        assertTrue(errors.isCityMissing());
        assertNull(viewModel.getSaveState().getValue());
        assertTrue(stored().isEmpty());
    }

    @Test
    public void landmarkIsOptional() {
        viewModel.save(null, "1 Rizal St", "Brgy 1", "Manila", "", false);
        assertFalse(viewModel.getErrors().getValue().hasErrors());
        assertEquals(UiState.Status.SUCCESS, viewModel.getSaveState().getValue().getStatus());
    }

    @Test
    public void firstAddressBecomesDefaultEvenWithoutTheSwitch() {
        viewModel.save(null, "1 Rizal St", "Brgy 1", "Manila", "blue gate", false);
        assertEquals(1, stored().size());
        assertTrue(stored().get(0).isDefault());
        assertEquals("blue gate", stored().get(0).getLandmark());
    }

    @Test
    public void addingASecondDefaultKeepsExactlyOneDefault() {
        viewModel.save(null, "1 Rizal St", "Brgy 1", "Manila", "", false);
        new AddressFormViewModel(auth, addresses, network)
                .save(null, "2 Mabini St", "Brgy 2", "Manila", "", true);
        assertEquals(2, stored().size());
        assertEquals(1, stored().stream().filter(Address::isDefault).count());
        assertEquals("2 Mabini St", stored().get(0).getLine());
    }

    @Test
    public void editingUpdatesTheSameAddress() {
        viewModel.save(null, "1 Rizal St", "Brgy 1", "Manila", "", false);
        String id = stored().get(0).getId();
        new AddressFormViewModel(auth, addresses, network)
                .save(id, "9 Luna St", "Brgy 1", "Manila", "near church", true);
        assertEquals(1, stored().size());
        assertEquals("9 Luna St", stored().get(0).getLine());
        assertEquals(id, stored().get(0).getId());
    }

    @Test
    public void offlineSaveShowsNetworkError() {
        addresses.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));
        viewModel.save(null, "1 Rizal St", "Brgy 1", "Manila", "", false);
        UiState<Address> state = viewModel.getSaveState().getValue();
        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(AppError.Kind.NETWORK, state.getError().getKind());
    }

    @Test
    public void offlineSaveFailsImmediatelyWithoutWriting() {
        network.setOnline(false);
        viewModel.save(null, "1 Rizal St", "Brgy 1", "Manila", "", false);
        UiState<Address> state = viewModel.getSaveState().getValue();
        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(AppError.Kind.NETWORK, state.getError().getKind());
        assertTrue(stored().isEmpty());

        network.setOnline(true);
        viewModel.save(null, "1 Rizal St", "Brgy 1", "Manila", "", false);
        assertEquals(UiState.Status.SUCCESS, viewModel.getSaveState().getValue().getStatus());
    }

    @Test
    public void signedOutSaveFails() {
        auth.setSignedIn(null, null);
        viewModel.save(null, "1 Rizal St", "Brgy 1", "Manila", "", false);
        assertEquals(AppError.Kind.NOT_SIGNED_IN,
                viewModel.getSaveState().getValue().getError().getKind());
    }
}
