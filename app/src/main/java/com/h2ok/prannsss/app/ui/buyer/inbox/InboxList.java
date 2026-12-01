package com.h2ok.prannsss.app.ui.buyer.inbox;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.BuyerNotification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** What the Inbox screen shows: the notifications, newest first, and the moment ages are measured from. */
public final class InboxList {

    private final List<BuyerNotification> items;
    private final int unreadCount;
    private final Instant now;

    private InboxList(List<BuyerNotification> items, int unreadCount, Instant now) {
        this.items = items;
        this.unreadCount = unreadCount;
        this.now = now;
    }

    /**
     * Builds the list from the stored inbox.
     *
     * @param inbox the notifications as stored, required
     * @param now the current moment, required
     * @return the list, sorted newest first, with the unread count worked out
     */
    @NonNull
    public static InboxList of(@NonNull List<BuyerNotification> inbox, @NonNull Instant now) {
        Objects.requireNonNull(inbox, "inbox");
        Objects.requireNonNull(now, "now");
        List<BuyerNotification> newestFirst = new ArrayList<>(inbox);
        newestFirst.sort((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()));
        List<BuyerNotification> sorted = List.copyOf(newestFirst);
        int unread = (int) sorted.stream().filter(n -> !n.isRead()).count();
        return new InboxList(sorted, unread, now);
    }

    /**
     * Returns the notifications.
     *
     * @return an unmodifiable list, newest first
     */
    @NonNull
    public List<BuyerNotification> getItems() {
        return items;
    }

    /**
     * Returns how many are unread.
     *
     * @return the unread count
     */
    public int getUnreadCount() {
        return unreadCount;
    }

    /**
     * Returns the moment ages are measured from.
     *
     * @return the instant
     */
    @NonNull
    public Instant getNow() {
        return now;
    }

    /**
     * Tells whether there is nothing to show.
     *
     * @return true when the inbox is empty
     */
    public boolean isEmpty() {
        return items.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof InboxList)) {
            return false;
        }
        InboxList other = (InboxList) o;
        return unreadCount == other.unreadCount && items.equals(other.items) && now.equals(other.now);
    }

    @Override
    public int hashCode() {
        return Objects.hash(items, unreadCount, now);
    }

    @NonNull
    @Override
    public String toString() {
        return "InboxList{" + items.size() + " items, " + unreadCount + " unread}";
    }
}
