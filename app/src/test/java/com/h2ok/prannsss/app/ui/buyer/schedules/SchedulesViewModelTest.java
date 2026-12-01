package com.h2ok.prannsss.app.ui.buyer.schedules;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeScheduleRepository;
import com.h2ok.prannsss.app.domain.SeedCatalog;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.schedule.OccurrenceToCreate;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Set;

public class SchedulesViewModelTest {

    /** Today is Monday 2026-11-30. */
    private static final LocalDate TODAY = ScheduleFixtures.TODAY;
    private static final LocalDate THURSDAY = LocalDate.of(2026, 12, 3);

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private Clock clock;
    private FakeAuthRepository auth;
    private FakeScheduleRepository schedules;
    private FakeOrderRepository orders;
    private FakeCatalogRepository catalog;
    private FakeNetworkStatus network;

    @Before
    public void setUp() {
        clock = Clock.fixed(ScheduleFixtures.NOW, ZoneOffset.UTC);
        auth = new FakeAuthRepository();
        auth.setSignedIn(AppOrderFixtures.BUYER_UID, "maria@example.com");
        schedules = new FakeScheduleRepository(clock);
        orders = new FakeOrderRepository(clock);
        catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        network = new FakeNetworkStatus();
    }

    private SchedulesViewModel open() {
        SchedulesViewModel viewModel = new SchedulesViewModel(auth, schedules, orders, catalog, network, clock);
        viewModel.getState().observeForever(state -> { });
        return viewModel;
    }

    private static SchedulesContent content(SchedulesViewModel viewModel) {
        UiState<SchedulesContent> state = viewModel.getState().getValue();
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        return state.getData();
    }

    private static ScheduleCardModel card(SchedulesViewModel viewModel, String id) {
        for (ScheduleCardModel card : content(viewModel).getCards()) {
            if (card.getSchedule().getId().equals(id)) {
                return card;
            }
        }
        throw new AssertionError("no card " + id);
    }

    private static <T> T consume(LiveData<ConsumableEvent<T>> live) {
        ConsumableEvent<T> event = live.getValue();
        return event == null ? null : event.consume();
    }

    private Schedule monThu(String id) {
        return ScheduleFixtures.weekly(id, DayOfWeek.MONDAY, DayOfWeek.THURSDAY);
    }

    @Test
    public void noSchedulesGivesAnEmptyList() {
        SchedulesContent content = content(open());

        assertTrue(content.isEmpty());
        assertEquals(0, content.getActiveCount());
        assertEquals(0, content.getPausedCount());
    }

    @Test
    public void countsActiveAndPausedSchedules() {
        schedules.seed(monThu("a"));
        schedules.seed(monThu("b").withActive(false, ScheduleFixtures.NOW));
        schedules.seed(monThu("c"));

        SchedulesContent content = content(open());

        assertEquals(3, content.getCards().size());
        assertEquals(2, content.getActiveCount());
        assertEquals(1, content.getPausedCount());
    }

    @Test
    public void cardShowsTheNextDeliveryFromRecurrenceAndNamedItems() {
        schedules.seed(ScheduleFixtures.weekly("a", DayOfWeek.THURSDAY));
        schedules.seed(monThu("b"));
        SchedulesViewModel viewModel = open();

        assertEquals(THURSDAY, card(viewModel, "a").getNextDelivery());
        assertEquals(TODAY, card(viewModel, "b").getNextDelivery());
        assertEquals("3 × Round 5-gallon · Purified", card(viewModel, "a").getItemsSummary());
    }

    @Test
    public void pausedScheduleHasNoNextDelivery() {
        schedules.seed(monThu("a").withActive(false, ScheduleFixtures.NOW));

        ScheduleCardModel card = card(open(), "a");

        assertNull(card.getNextDelivery());
        assertFalse(card.canSkip());
    }

    @Test
    public void skippedDeliveryIsShownAndTheNextOneMovesOn() {
        schedules.seed(monThu("a").withSkipDate(TODAY, ScheduleFixtures.NOW));

        ScheduleCardModel card = card(open(), "a");

        assertEquals(TODAY, card.getSkippingDate());
        assertEquals(THURSDAY, card.getNextDelivery());
    }

    @Test
    public void turningOffAsksFirstAndChangesNothingYet() {
        schedules.seed(monThu("a"));
        SchedulesViewModel viewModel = open();

        viewModel.requestSetActive("a", false);

        ScheduleConfirmation question = consume(viewModel.getConfirmations());
        assertEquals(ScheduleConfirmation.Kind.PAUSE, question.getKind());
        assertEquals("a", question.getScheduleId());
        assertTrue(card(viewModel, "a").getSchedule().isActive());
    }

    @Test
    public void confirmedPauseTurnsTheScheduleOff() {
        schedules.seed(monThu("a"));
        SchedulesViewModel viewModel = open();

        viewModel.confirmPause("a");

        assertFalse(card(viewModel, "a").getSchedule().isActive());
        assertEquals(1, content(viewModel).getPausedCount());
        assertEquals(SchedulesMessage.PAUSED, consume(viewModel.getMessages()));
    }

    @Test
    public void turningOnResumesAtOnceWithoutAsking() {
        schedules.seed(monThu("a").withActive(false, ScheduleFixtures.NOW));
        SchedulesViewModel viewModel = open();

        viewModel.requestSetActive("a", true);

        assertNull(consume(viewModel.getConfirmations()));
        assertTrue(card(viewModel, "a").getSchedule().isActive());
        assertEquals(SchedulesMessage.RESUMED, consume(viewModel.getMessages()));
    }

    @Test
    public void skipNextAsksWithTheDateThenSkipsExactlyThatDelivery() {
        schedules.seed(monThu("a"));
        SchedulesViewModel viewModel = open();

        viewModel.requestSkip("a");
        ScheduleConfirmation question = consume(viewModel.getConfirmations());

        assertEquals(ScheduleConfirmation.Kind.SKIP, question.getKind());
        assertEquals(TODAY, question.getDate());
        assertNull(card(viewModel, "a").getSkippingDate());

        viewModel.confirmSkip("a");

        ScheduleCardModel card = card(viewModel, "a");
        assertEquals(TODAY, card.getSchedule().getSkipDate());
        assertEquals(TODAY, card.getSkippingDate());
        assertEquals(THURSDAY, card.getNextDelivery());
        assertEquals(SchedulesMessage.SKIPPED, consume(viewModel.getMessages()));
    }

    @Test
    public void skipNextPassesOverDatesThatAlreadyHaveAnOrder() {
        Schedule schedule = monThu("a");
        schedules.seed(schedule);
        Order existing = ScheduleFixtures.orderBuilder().build(new OccurrenceToCreate(schedule, TODAY),
                SeedCatalog.catalog(), AppOrderFixtures.settings(),
                ScheduleFixtures.customer()).getOrder();
        orders.putOrder(existing);
        SchedulesViewModel viewModel = open();

        viewModel.requestSkip("a");

        assertEquals(THURSDAY, consume(viewModel.getConfirmations()).getDate());
    }

    @Test
    public void undoSkipPutsTheDeliveryBack() {
        schedules.seed(monThu("a").withSkipDate(TODAY, ScheduleFixtures.NOW));
        SchedulesViewModel viewModel = open();

        viewModel.undoSkip("a");

        ScheduleCardModel card = card(viewModel, "a");
        assertNull(card.getSchedule().getSkipDate());
        assertNull(card.getSkippingDate());
        assertEquals(TODAY, card.getNextDelivery());
        assertEquals(SchedulesMessage.SKIP_UNDONE, consume(viewModel.getMessages()));
    }

    @Test
    public void skipWithNothingLeftToSkipSaysSo() {
        schedules.seed(ScheduleFixtures.builder("far", Set.of(DayOfWeek.MONDAY))
                .startDate(LocalDate.of(2030, 1, 7)).build());
        SchedulesViewModel viewModel = open();

        viewModel.requestSkip("far");

        assertNull(consume(viewModel.getConfirmations()));
        assertEquals(SchedulesMessage.NOTHING_TO_SKIP, consume(viewModel.getMessages()));
    }

    @Test
    public void deleteAsksThenRemovesTheSchedule() {
        schedules.seed(monThu("a"));
        schedules.seed(monThu("b"));
        SchedulesViewModel viewModel = open();

        viewModel.requestDelete("a");
        ScheduleConfirmation question = consume(viewModel.getConfirmations());

        assertEquals(ScheduleConfirmation.Kind.DELETE, question.getKind());
        assertEquals(2, content(viewModel).getCards().size());

        viewModel.confirmDelete("a");

        assertEquals(1, content(viewModel).getCards().size());
        assertEquals("b", content(viewModel).getCards().get(0).getSchedule().getId());
        assertEquals(SchedulesMessage.DELETED, consume(viewModel.getMessages()));
    }

    @Test
    public void changesNeedAConnection() {
        schedules.seed(monThu("a"));
        SchedulesViewModel viewModel = open();
        network.setOnline(false);

        viewModel.confirmPause("a");
        viewModel.confirmDelete("a");

        assertTrue(card(viewModel, "a").getSchedule().isActive());
        assertEquals(SchedulesMessage.NEEDS_INTERNET, consume(viewModel.getMessages()));
    }

    @Test
    public void aFailedSaveIsReportedAndNothingChanges() {
        schedules.seed(monThu("a"));
        SchedulesViewModel viewModel = open();
        schedules.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));

        viewModel.confirmPause("a");

        assertTrue(card(viewModel, "a").getSchedule().isActive());
        assertEquals(SchedulesMessage.FAILED, consume(viewModel.getMessages()));
    }

    @Test
    public void notSignedInIsAnError() {
        auth.setSignedIn(null, null);

        SchedulesViewModel viewModel = new SchedulesViewModel(auth, schedules, orders, catalog, network, clock);

        assertNotNull(viewModel.getState().getValue());
        assertEquals(UiState.Status.ERROR, viewModel.getState().getValue().getStatus());
    }

    @Test
    public void otherBuyersSchedulesAreNotShown() {
        schedules.seed(monThu("mine"));
        schedules.seed(ScheduleFixtures.builder("theirs", Set.of(DayOfWeek.MONDAY))
                .buyerUid("someoneElse").build());

        SchedulesContent content = content(open());

        assertEquals(1, content.getCards().size());
        assertEquals("mine", content.getCards().get(0).getSchedule().getId());
    }
}
