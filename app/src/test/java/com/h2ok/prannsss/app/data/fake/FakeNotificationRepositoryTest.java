package com.h2ok.prannsss.app.data.fake;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;

import org.junit.Rule;
import org.junit.Test;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

public class FakeNotificationRepositoryTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private static final Instant T = Instant.parse("2026-12-01T01:00:00Z");

    private final FakeNotificationRepository repo = new FakeNotificationRepository();

    private BuyerNotification add(String uid, String title, long seconds) {
        return repo.add(uid, BuyerNotification.forOrder(title, "body", "o1", T.plusSeconds(seconds)));
    }

    @Test
    public void inboxIsNewestFirstAndPerBuyer() {
        add("u1", "first", 0);
        add("u1", "second", 10);
        add("u2", "other", 5);
        AtomicReference<Result<List<BuyerNotification>>> seen = new AtomicReference<>();
        repo.observeInbox("u1").observeForever(seen::set);
        assertEquals("second", seen.get().getValue().get(0).getTitle());
        assertEquals(2, seen.get().getValue().size());
    }

    @Test
    public void unreadCountFallsAsNotificationsAreRead() {
        BuyerNotification a = add("u1", "a", 0);
        add("u1", "b", 1);
        AtomicReference<Result<Integer>> count = new AtomicReference<>();
        repo.observeUnreadCount("u1").observeForever(count::set);
        assertEquals(Integer.valueOf(2), count.get().getValue());
        AtomicReference<Result<Void>> r = new AtomicReference<>();
        repo.markRead("u1", a.getId(), r::set);
        assertTrue(r.get().isSuccess());
        assertEquals(Integer.valueOf(1), count.get().getValue());
        repo.markAllRead("u1", r::set);
        assertEquals(Integer.valueOf(0), count.get().getValue());
        assertFalse(repo.getAll("u1").stream().anyMatch(n -> !n.isRead()));
    }

    @Test
    public void markReadOfUnknownIdIsNotFound() {
        AtomicReference<Result<Void>> r = new AtomicReference<>();
        repo.markRead("u1", "nope", r::set);
        assertEquals(AppError.Kind.NOT_FOUND, r.get().getError().getKind());
    }

    @Test
    public void newEntriesGetUniqueIds() {
        assertFalse(add("u1", "a", 0).getId().equals(add("u1", "b", 1).getId()));
    }
}
