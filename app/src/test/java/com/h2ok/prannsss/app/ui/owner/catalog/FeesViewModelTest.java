package com.h2ok.prannsss.app.ui.owner.catalog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class FeesViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeStationRepository repository;
    private FakeNetworkStatus network;

    @Before
    public void setUp() {
        repository = new FakeStationRepository();
        repository.setSettings(StationSettings.defaults());
        network = new FakeNetworkStatus();
    }

    private StationSettings saved() {
        return repository.observeSettings().getValue().getValue();
    }

    @Test
    public void loadsTheFees() {
        FeesViewModel vm = new FeesViewModel(repository, network);

        UiState<StationSettings> state = vm.getState().getValue();
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        assertEquals(1_000L, state.getData().getDeliveryFeeCentavos());
        assertEquals(15_000L, state.getData().getDepositCentavos());
    }

    @Test
    public void savesEachFee() {
        FeesViewModel vm = new FeesViewModel(repository, network);

        assertNull(vm.submit(FeeKind.DELIVERY, "12"));
        assertNull(vm.submit(FeeKind.FETCH, "8.50"));
        assertNull(vm.submit(FeeKind.DEPOSIT, "₱200"));

        assertEquals(1_200L, saved().getDeliveryFeeCentavos());
        assertEquals(850L, saved().getFetchFeeCentavos());
        assertEquals(20_000L, saved().getDepositCentavos());
        assertEquals(CatalogMessage.SAVED, vm.getMessages().getValue().peek());
    }

    @Test
    public void rejectsInvalidAmounts() {
        FeesViewModel vm = new FeesViewModel(repository, network);

        assertEquals(FieldError.EMPTY, vm.submit(FeeKind.DELIVERY, " "));
        assertEquals(FieldError.INVALID_NUMBER, vm.submit(FeeKind.DELIVERY, "abc"));
        assertEquals(FieldError.INVALID_NUMBER, vm.submit(FeeKind.FETCH, "-3"));

        assertEquals(StationSettings.defaults(), saved());
    }

    @Test
    public void anUnchangedFeeWritesNothing() {
        FeesViewModel vm = new FeesViewModel(repository, network);

        assertNull(vm.submit(FeeKind.DELIVERY, "10"));

        assertNull(vm.getMessages().getValue());
    }

    @Test
    public void offlineBlocksTheSaveAndRestoresTheValue() {
        FeesViewModel vm = new FeesViewModel(repository, network);
        network.setOnline(false);

        assertNull(vm.submit(FeeKind.DELIVERY, "12"));

        assertEquals(1_000L, saved().getDeliveryFeeCentavos());
        assertEquals(CatalogMessage.ERROR_NEEDS_INTERNET, vm.getMessages().getValue().peek());
        assertEquals(1_000L, vm.getState().getValue().getData().getDeliveryFeeCentavos());
    }

    @Test
    public void aFailedSaveShowsAnError() {
        FeesViewModel vm = new FeesViewModel(repository, network);
        repository.setFailure(AppError.of(AppError.Kind.PERMISSION_DENIED, "no"));

        vm.submit(FeeKind.DEPOSIT, "200");

        assertEquals(CatalogMessage.ERROR_GENERIC, vm.getMessages().getValue().peek());
        assertEquals(15_000L, vm.getState().getValue().getData().getDepositCentavos());
    }

    @Test
    public void feesTypedWithCommasAreParsed() {
        FeesViewModel vm = new FeesViewModel(repository, network);

        assertNull(vm.submit(FeeKind.DELIVERY, "1,250.50"));
        assertNull(vm.submit(FeeKind.DEPOSIT, "\u20b12,000.00"));

        assertEquals(125_050L, saved().getDeliveryFeeCentavos());
        assertEquals(200_000L, saved().getDepositCentavos());
    }
}
