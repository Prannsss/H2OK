package com.h2ok.prannsss.app.ui.owner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.StationSettings;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;

public class StationSlotsEditorTest {

    private static final Instant WEDNESDAY = Instant.parse("2026-12-02T10:00:20Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeStationRepository repository;
    private FakeNetworkStatus network;
    private StationMessage lastMessage;

    @Before
    public void setUp() {
        repository = new FakeStationRepository();
        repository.setSettings(StationSettings.defaults());
        network = new FakeNetworkStatus();
        lastMessage = null;
    }

    private StationDetailsViewModel open() {
        StationDetailsViewModel viewModel = new StationDetailsViewModel(repository,
                Clock.fixed(WEDNESDAY, ZoneOffset.UTC), network);
        viewModel.getSettingsState().observeForever(state -> { });
        viewModel.getSlotsEditor().observeForever(state -> { });
        viewModel.getMessages().observeForever(event -> {
            StationMessage message = event.consume();
            if (message != null) {
                lastMessage = message;
            }
        });
        return viewModel;
    }

    private static SlotsEditorState editor(StationDetailsViewModel viewModel) {
        return viewModel.getSlotsEditor().getValue();
    }

    private List<DeliverySlot> saved() {
        return repository.observeSettings().getValue().getValue().getSlots();
    }

    private static LocalTime at(int hour, int minute) {
        return LocalTime.of(hour, minute);
    }

    @Test
    public void listsTheSavedSlotsAndNothingToSave() {
        SlotsEditorState state = editor(open());

        assertEquals(DeliverySlot.defaults(), state.getSlots());
        assertFalse(state.isDirty());
        assertFalse(state.canSave());
    }

    @Test
    public void addingASlotAppendsTwoHoursAfterTheLastOne() {
        StationDetailsViewModel viewModel = open();

        viewModel.addSlot();

        SlotsEditorState state = editor(viewModel);
        assertEquals(5, state.getSlots().size());
        assertEquals(DeliverySlot.of(at(17, 0), at(19, 0)), state.getSlots().get(4));
        assertTrue(state.isDirty());
        assertTrue(state.canSave());
    }

    @Test
    public void addingToAnEmptyListStartsAtEightAm() {
        repository.setSettings(StationSettings.defaults().toBuilder().slots(List.of()).build());
        StationDetailsViewModel viewModel = open();

        viewModel.addSlot();

        assertEquals(List.of(DeliverySlot.of(at(8, 0), at(10, 0))), editor(viewModel).getSlots());
    }

    @Test
    public void addingIsRefusedWhenThereIsNoRoomLeftInTheDay() {
        repository.setSettings(StationSettings.defaults().toBuilder()
                .slots(List.of(DeliverySlot.of(at(20, 0), at(22, 30)))).build());
        StationDetailsViewModel viewModel = open();

        viewModel.addSlot();

        assertEquals(1, editor(viewModel).getSlots().size());
        assertEquals(StationMessage.SLOT_NO_ROOM, lastMessage);
    }

    @Test
    public void editingTheEndOfASlotChangesOnlyThatSlot() {
        StationDetailsViewModel viewModel = open();

        viewModel.setSlotTime(0, SlotField.END, at(9, 30));

        SlotsEditorState state = editor(viewModel);
        assertEquals(DeliverySlot.of(at(8, 0), at(9, 30)), state.getSlots().get(0));
        assertEquals(DeliverySlot.defaults().get(1), state.getSlots().get(1));
        assertTrue(state.isDirty());
    }

    @Test
    public void pickedTimeReachesTheRequestedSlotField() {
        StationDetailsViewModel viewModel = open();

        viewModel.requestSlotTimeEdit(1, SlotField.START);
        viewModel.applyPickedTime(at(10, 30));

        assertEquals(DeliverySlot.of(at(10, 30), at(12, 0)), editor(viewModel).getSlots().get(1));
    }

    @Test
    public void aStalePickerAnswerChangesNothing() {
        StationDetailsViewModel viewModel = open();

        viewModel.applyPickedTime(at(10, 30));

        assertFalse(editor(viewModel).isDirty());
    }

    @Test
    public void overlappingEditIsRefusedAndLeavesTheSlotsAsTheyWere() {
        StationDetailsViewModel viewModel = open();

        viewModel.setSlotTime(0, SlotField.END, at(10, 30));

        assertEquals(DeliverySlot.defaults(), editor(viewModel).getSlots());
        assertFalse(editor(viewModel).isDirty());
        assertEquals(StationMessage.SLOT_OVERLAP, lastMessage);
    }

    @Test
    public void endNotAfterStartIsRefused() {
        StationDetailsViewModel viewModel = open();

        viewModel.setSlotTime(0, SlotField.END, at(7, 0));
        assertEquals(StationMessage.SLOT_END_BEFORE_START, lastMessage);

        lastMessage = null;
        viewModel.setSlotTime(0, SlotField.START, at(10, 0));
        assertEquals(StationMessage.SLOT_END_BEFORE_START, lastMessage);
        assertEquals(DeliverySlot.defaults(), editor(viewModel).getSlots());
    }

    @Test
    public void deletingASlotRemovesItFromTheDraftButNotFromTheSavedSettings() {
        StationDetailsViewModel viewModel = open();

        viewModel.deleteSlot(1);

        assertEquals(3, editor(viewModel).getSlots().size());
        assertFalse(editor(viewModel).getSlots().contains(DeliverySlot.defaults().get(1)));
        assertTrue(editor(viewModel).isDirty());
        assertEquals(DeliverySlot.defaults(), saved());
    }

    @Test
    public void savingWritesTheSlotsAndClearsTheDirtyFlag() {
        StationDetailsViewModel viewModel = open();
        viewModel.deleteSlot(1);
        viewModel.addSlot();

        viewModel.saveSlots();

        assertEquals(StationMessage.SLOTS_SAVED, lastMessage);
        assertEquals(editor(viewModel).getSlots(), saved());
        assertEquals(4, saved().size());
        assertFalse(editor(viewModel).isDirty());
        assertFalse(editor(viewModel).isSaving());
    }

    @Test
    public void savingOfflineIsRefusedAndKeepsTheEdits() {
        StationDetailsViewModel viewModel = open();
        viewModel.deleteSlot(0);
        network.setOnline(false);

        viewModel.saveSlots();

        assertEquals(StationMessage.ERROR_NEEDS_INTERNET, lastMessage);
        assertEquals(DeliverySlot.defaults(), saved());
        assertTrue(editor(viewModel).isDirty());
        assertFalse(editor(viewModel).isSaving());
    }

    @Test
    public void aFailedSaveKeepsTheEditsSoTheOwnerCanTryAgain() {
        StationDetailsViewModel viewModel = open();
        viewModel.deleteSlot(0);
        repository.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));

        viewModel.saveSlots();

        assertEquals(StationMessage.ERROR_GENERIC, lastMessage);
        assertTrue(editor(viewModel).isDirty());
        assertTrue(editor(viewModel).canSave());
    }

    @Test
    public void savingWithNothingChangedDoesNothing() {
        StationDetailsViewModel viewModel = open();

        viewModel.saveSlots();

        assertNull(lastMessage);
    }

    @Test
    public void aSlotOutsideOpeningHoursGetsAWarningButCanStillBeSaved() {
        StationDetailsViewModel viewModel = open();
        viewModel.addSlot();

        SlotsEditorState state = editor(viewModel);
        DeliverySlot late = state.getSlots().get(4);

        assertTrue(state.isOutsideHours(late));
        assertFalse(state.isOutsideHours(state.getSlots().get(0)));
        assertTrue(state.canSave());
    }

    @Test
    public void settingsChangedElsewhereUpdateAnUntouchedEditor() {
        StationDetailsViewModel viewModel = open();

        repository.setSettings(StationSettings.defaults().toBuilder()
                .slots(List.of(DeliverySlot.of(at(9, 0), at(11, 0)))).build());

        assertEquals(List.of(DeliverySlot.of(at(9, 0), at(11, 0))), editor(viewModel).getSlots());
    }

    @Test
    public void settingsChangedElsewhereKeepTheOwnersUnsavedEdits() {
        StationDetailsViewModel viewModel = open();
        viewModel.deleteSlot(0);
        List<DeliverySlot> edited = editor(viewModel).getSlots();

        repository.setSettings(StationSettings.defaults().toBuilder().name("Other name").build());

        assertEquals(edited, editor(viewModel).getSlots());
        assertTrue(editor(viewModel).isDirty());
    }
}
