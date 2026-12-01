package com.h2ok.prannsss.app.ui.owner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.domain.model.StationSettings;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;

/** The owner's "Reminder time" row on the station details screen. */
public class StationReminderTimeTest {

    private static final Instant WEDNESDAY = Instant.parse("2026-12-02T10:00:20Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeStationRepository repository;
    private FakeNetworkStatus network;
    private StationDetailsViewModel viewModel;

    @Before
    public void setUp() {
        repository = new FakeStationRepository();
        repository.setSettings(StationSettings.defaults());
        network = new FakeNetworkStatus();
        viewModel = new StationDetailsViewModel(repository, Clock.fixed(WEDNESDAY, ZoneOffset.UTC), network);
    }

    private StationSettings saved() {
        return repository.observeSettings().getValue().getValue();
    }

    private StationMessage lastMessage() {
        return viewModel.getMessages().getValue().peek();
    }

    @Test
    public void theDefaultReminderIsSevenInTheEvening() {
        assertEquals(LocalTime.of(19, 0), viewModel.getSettingsState().getValue().getData().getReminderTime());
    }

    @Test
    public void aPickedTimeIsSavedAsTheReminderTime() {
        viewModel.requestReminderTimeEdit();
        viewModel.applyPickedTime(LocalTime.of(18, 30));

        assertEquals(LocalTime.of(18, 30), saved().getReminderTime());
        assertEquals(LocalTime.of(18, 30), viewModel.getSettingsState().getValue().getData().getReminderTime());
        assertEquals(StationMessage.REMINDER_SAVED, lastMessage());
    }

    @Test
    public void savingTheReminderKeepsEverythingElse() {
        StationSettings before = saved();

        viewModel.setReminderTime(LocalTime.of(20, 15));

        StationSettings after = saved();
        assertEquals(before.toBuilder().reminderTime(LocalTime.of(20, 15)).build(), after);
    }

    @Test
    public void theSameTimeSendsNothing() {
        viewModel.setReminderTime(LocalTime.of(19, 0));

        assertTrue(viewModel.getMessages().getValue() == null);
    }

    @Test
    public void offlineTheReminderIsNotChanged() {
        network.setOnline(false);

        viewModel.setReminderTime(LocalTime.of(17, 0));

        assertEquals(LocalTime.of(19, 0), saved().getReminderTime());
        assertEquals(StationMessage.ERROR_NEEDS_INTERNET, lastMessage());
    }

    @Test
    public void aPickedTimeWithoutARequestChangesNothing() {
        viewModel.applyPickedTime(LocalTime.of(6, 0));

        assertEquals(LocalTime.of(19, 0), saved().getReminderTime());
    }

    @Test
    public void thePendingReminderRequestIsUsedOnce() {
        viewModel.requestReminderTimeEdit();
        viewModel.applyPickedTime(LocalTime.of(18, 0));
        viewModel.applyPickedTime(LocalTime.of(9, 0));

        assertEquals(LocalTime.of(18, 0), saved().getReminderTime());
    }
}
