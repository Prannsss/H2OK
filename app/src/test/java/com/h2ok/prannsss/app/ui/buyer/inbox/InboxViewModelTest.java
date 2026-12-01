package com.h2ok.prannsss.app.ui.buyer.inbox;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeNotificationRepository;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Collectors;

public class InboxViewModelTest {

    private static final String UID = "buyer1";
    private static final Instant NOW = Instant.parse("2026-12-01T04:00:00Z");

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeNotificationRepository notifications;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        auth.setSignedIn(UID, "maria@example.com");
        notifications = new FakeNotificationRepository();
    }

    private BuyerNotification add(String title, String orderId, boolean read, int minutesAgo) {
        BuyerNotification n = BuyerNotification.restore("x", title, "body", orderId, read,
                NOW.minusSeconds(minutesAgo * 60L));
        return notifications.add(UID, n.withId(BuyerNotification.NEW_ID));
    }

    private InboxViewModel open() {
        InboxViewModel viewModel = new InboxViewModel(auth, notifications, Clock.fixed(NOW, ZoneOffset.UTC));
        viewModel.getState().observeForever(state -> { });
        return viewModel;
    }

    private static InboxList list(InboxViewModel viewModel) {
        UiState<InboxList> state = viewModel.getState().getValue();
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        return state.getData();
    }

    private static List<String> titles(InboxList list) {
        return list.getItems().stream().map(BuyerNotification::getTitle).collect(Collectors.toList());
    }

    @Test
    public void listsNewestFirstWithTheUnreadCount() {
        add("older", "o1", true, 30);
        add("newest", "o2", false, 1);
        add("middle", "o3", false, 10);

        InboxList list = list(open());

        assertEquals(List.of("newest", "middle", "older"), titles(list));
        assertEquals(2, list.getUnreadCount());
        assertEquals(NOW, list.getNow());
    }

    @Test
    public void emptyInboxIsASuccessWithNothingToShow() {
        InboxList list = list(open());

        assertTrue(list.isEmpty());
        assertEquals(0, list.getUnreadCount());
    }

    @Test
    public void followsNewNotificationsLive() {
        InboxViewModel viewModel = open();

        add("arrived", "o1", false, 0);

        assertEquals(1, list(viewModel).getUnreadCount());
    }

    @Test
    public void signedOutShowsAnError() {
        auth.signOut();

        UiState<InboxList> state = open().getState().getValue();

        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(AppError.Kind.NOT_SIGNED_IN, state.getError().getKind());
    }

    @Test
    public void tappingAnUnreadItemMarksItReadAndOpensItsOrder() {
        BuyerNotification unread = add("t", "order-9", false, 1);
        InboxViewModel viewModel = open();

        viewModel.onNotificationTapped(unread);

        assertEquals(0, list(viewModel).getUnreadCount());
        assertEquals("order-9", viewModel.getOpenOrder().getValue().consume());
    }

    @Test
    public void tappingAReadItemOnlyOpensItsOrder() {
        BuyerNotification read = add("t", "order-9", true, 1);
        InboxViewModel viewModel = open();

        viewModel.onNotificationTapped(read);

        assertEquals("order-9", viewModel.getOpenOrder().getValue().consume());
        assertNull(viewModel.getErrors().getValue());
    }

    @Test
    public void tappingAnItemWithoutAnOrderOnlyMarksItRead() {
        BuyerNotification noOrder = add("t", null, false, 1);
        InboxViewModel viewModel = open();

        viewModel.onNotificationTapped(noOrder);

        assertEquals(0, list(viewModel).getUnreadCount());
        assertNull(viewModel.getOpenOrder().getValue());
    }

    @Test
    public void markAllReadClearsTheUnreadCount() {
        add("a", "o1", false, 3);
        add("b", "o2", false, 2);
        InboxViewModel viewModel = open();

        viewModel.markAllRead();

        InboxList list = list(viewModel);
        assertEquals(0, list.getUnreadCount());
        assertEquals(2, list.getItems().size());
        assertTrue(list.getItems().stream().allMatch(BuyerNotification::isRead));
    }

    @Test
    public void aFailedWriteIsReportedOnce() {
        add("t", "o1", false, 1);
        InboxViewModel viewModel = open();
        notifications.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));

        viewModel.markAllRead();

        assertNotNull(viewModel.getErrors().getValue());
        assertEquals(AppError.Kind.NETWORK, viewModel.getErrors().getValue().consume().getKind());
        assertNull(viewModel.getErrors().getValue().consume());
    }
}
