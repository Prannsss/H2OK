package com.h2ok.prannsss.app.ui.buyer.inbox;

import static org.junit.Assert.assertEquals;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeNotificationRepository;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Instant;

public class UnreadCountViewModelTest {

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

    private UnreadCountViewModel open() {
        UnreadCountViewModel viewModel = new UnreadCountViewModel(auth, notifications);
        viewModel.getUnreadCount().observeForever(count -> { });
        return viewModel;
    }

    @Test
    public void startsAtZero() {
        assertEquals(Integer.valueOf(0), open().getUnreadCount().getValue());
    }

    @Test
    public void countsUnreadAndFollowsMarkRead() {
        BuyerNotification first = notifications.add(UID, BuyerNotification.forOrder("a", "", "o1", NOW));
        notifications.add(UID, BuyerNotification.forOrder("b", "", "o2", NOW));
        UnreadCountViewModel viewModel = open();
        assertEquals(Integer.valueOf(2), viewModel.getUnreadCount().getValue());

        notifications.markRead(UID, first.getId(), result -> { });

        assertEquals(Integer.valueOf(1), viewModel.getUnreadCount().getValue());
    }

    @Test
    public void signedOutStaysAtZero() {
        auth.signOut();
        notifications.add(UID, BuyerNotification.forOrder("a", "", "o1", NOW));

        assertEquals(Integer.valueOf(0), open().getUnreadCount().getValue());
    }
}
