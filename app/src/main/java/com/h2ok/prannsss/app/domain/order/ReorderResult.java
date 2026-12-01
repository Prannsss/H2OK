package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.Objects;

/**
 * The outcome of {@link ReorderBuilder}: a draft rebuilt at today's catalog, and the items of the old
 * order that could not be carried over. Immutable.
 */
public final class ReorderResult {

    /** Why an item of the old order was left out. */
    public enum Reason {
        /** The size and water type, or the add-on, is not sold any more. */
        NOT_OFFERED,
        /** The old order mixed water types; the draft keeps one type, so this line was dropped. */
        DIFFERENT_WATER_TYPE
    }

    /** One item that was left out. Immutable. */
    public static final class DroppedItem {

        private final String name;
        private final int quantity;
        private final Reason reason;

        DroppedItem(String name, int quantity, Reason reason) {
            this.name = Objects.requireNonNull(name, "name");
            this.quantity = quantity;
            this.reason = Objects.requireNonNull(reason, "reason");
        }

        /**
         * Returns the item's name as it was on the old order.
         *
         * @return the line name
         */
        @NonNull
        public String getName() {
            return name;
        }

        /**
         * Returns how many were on the old order.
         *
         * @return the quantity
         */
        public int getQuantity() {
            return quantity;
        }

        /**
         * Returns why it was left out.
         *
         * @return the reason
         */
        @NonNull
        public Reason getReason() {
            return reason;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof DroppedItem)) {
                return false;
            }
            DroppedItem other = (DroppedItem) o;
            return quantity == other.quantity && name.equals(other.name) && reason == other.reason;
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, quantity, reason);
        }

        @Override
        public String toString() {
            return "DroppedItem{" + quantity + " x " + name + ", " + reason + '}';
        }
    }

    private final OrderDraft draft;
    private final List<DroppedItem> dropped;

    ReorderResult(OrderDraft draft, List<DroppedItem> dropped) {
        this.draft = Objects.requireNonNull(draft, "draft");
        this.dropped = List.copyOf(dropped);
    }

    /**
     * Returns the rebuilt draft. It has no time slot (the old date is gone); delivery and fetch and
     * refill drafts keep the old address, and the buyer picks a new slot.
     *
     * @return the draft, possibly empty
     */
    @NonNull
    public OrderDraft getDraft() {
        return draft;
    }

    /**
     * Returns the items that could not be carried over.
     *
     * @return an unmodifiable list, empty when everything was kept
     */
    @NonNull
    public List<DroppedItem> getDropped() {
        return dropped;
    }

    /**
     * Tells whether the draft has anything to order.
     *
     * @return false when every item was dropped
     */
    public boolean hasItems() {
        return !draft.isEmpty();
    }

    @Override
    public String toString() {
        return "ReorderResult{" + draft + ", dropped=" + dropped + '}';
    }
}
