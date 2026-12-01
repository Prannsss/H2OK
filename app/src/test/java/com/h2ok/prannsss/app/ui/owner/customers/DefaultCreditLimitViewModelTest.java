package com.h2ok.prannsss.app.ui.owner.customers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.domain.model.StationSettings;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

public class DefaultCreditLimitViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeStationRepository station;
    private FakeNetworkStatus network;
    private DefaultCreditLimitViewModel viewModel;

    @Before
    public void setUp() {
        station = new FakeStationRepository();
        station.setSettings(StationSettings.defaults());
        network = new FakeNetworkStatus();
        viewModel = new DefaultCreditLimitViewModel(station, network);
    }

    private StationSettings saved() {
        return station.observeSettings().getValue().getValue();
    }

    @Test
    public void showsTheCurrentDefaultLimit() {
        assertEquals(Long.valueOf(50_000L), viewModel.getLimitCentavos().getValue());
    }

    @Test
    public void savesTheNewLimitAndKeepsEverythingElse() {
        StationSettings before = saved();

        assertTrue(viewModel.save(120_000L));

        assertEquals(120_000L, saved().getDefaultCreditLimitCentavos());
        assertEquals(before.getDepositCentavos(), saved().getDepositCentavos());
        assertEquals(before.getName(), saved().getName());
        assertEquals(CustomerMessage.DEFAULT_LIMIT_SAVED, viewModel.getSaved().getValue().consume());
        assertEquals(Long.valueOf(120_000L), viewModel.getLimitCentavos().getValue());
        assertFalse(viewModel.getSaving().getValue());
    }

    @Test
    public void emptyOrZeroLimitIsRefused() {
        assertFalse(viewModel.save(null));
        assertFalse(viewModel.save(0L));

        assertEquals(50_000L, saved().getDefaultCreditLimitCentavos());
        assertNull(viewModel.getSaved().getValue());
    }

    @Test
    public void offlineSaveIsBlocked() {
        network.setOnline(false);

        assertTrue(viewModel.save(120_000L));

        assertEquals(CustomerMessage.NEEDS_INTERNET, viewModel.getFailures().getValue().consume());
        assertEquals(50_000L, saved().getDefaultCreditLimitCentavos());
    }

    @Test
    public void failedSaveReportsTheProblem() {
        station.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));

        viewModel.save(120_000L);

        assertEquals(CustomerMessage.SAVE_FAILED, viewModel.getFailures().getValue().consume());
        assertNull(viewModel.getSaved().getValue());
    }

    @Test
    public void saveWithoutLoadedSettingsSaysSo() {
        DefaultCreditLimitViewModel empty = new DefaultCreditLimitViewModel(new FakeStationRepository(), network);

        assertTrue(empty.save(120_000L));

        assertEquals(CustomerMessage.STATION_UNAVAILABLE, empty.getFailures().getValue().consume());
    }
}
