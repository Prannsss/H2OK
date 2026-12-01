package com.h2ok.prannsss.app.ui.owner.orders;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.order.OrderQueue;

import java.util.List;
import java.util.Objects;

/**
 * What the Orders tab shows: the segment counts, the chosen segment and its cards. Immutable.
 */
public final class OrdersContent {

    private final OrderQueue.Segment segment;
    private final int newCount;
    private final int activeCount;
    private final int doneCount;
    private final List<OrderCardModel> cards;

    /**
     * Creates the content.
     *
     * @param segment the chosen segment, required
     * @param newCount how many orders wait for the owner
     * @param activeCount how many orders are in progress
     * @param doneCount how many orders finished in the Done window
     * @param cards the cards of the chosen segment, in display order, required
     */
    public OrdersContent(@NonNull OrderQueue.Segment segment, int newCount, int activeCount,
            int doneCount, @NonNull List<OrderCardModel> cards) {
        this.segment = Objects.requireNonNull(segment, "segment");
        this.newCount = newCount;
        this.activeCount = activeCount;
        this.doneCount = doneCount;
        this.cards = List.copyOf(Objects.requireNonNull(cards, "cards"));
    }

    /**
     * Returns the chosen segment.
     *
     * @return the segment
     */
    @NonNull
    public OrderQueue.Segment getSegment() {
        return segment;
    }

    /**
     * Returns the number on the New tab.
     *
     * @return the count
     */
    public int getNewCount() {
        return newCount;
    }

    /**
     * Returns the number on the Active tab.
     *
     * @return the count
     */
    public int getActiveCount() {
        return activeCount;
    }

    /**
     * Returns how many orders are in the Done segment.
     *
     * @return the count
     */
    public int getDoneCount() {
        return doneCount;
    }

    /**
     * Returns the cards of the chosen segment.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<OrderCardModel> getCards() {
        return cards;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrdersContent)) {
            return false;
        }
        OrdersContent other = (OrdersContent) o;
        return segment == other.segment && newCount == other.newCount
                && activeCount == other.activeCount && doneCount == other.doneCount
                && cards.equals(other.cards);
    }

    @Override
    public int hashCode() {
        return Objects.hash(segment, newCount, activeCount, doneCount, cards);
    }

    @NonNull
    @Override
    public String toString() {
        return "OrdersContent{" + segment + " new=" + newCount + " active=" + activeCount + '}';
    }
}
