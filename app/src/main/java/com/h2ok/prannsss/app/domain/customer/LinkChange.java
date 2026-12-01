package com.h2ok.prannsss.app.domain.customer;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * The result of linking a walk-in record into an app buyer: what to write on each of the two
 * customers. The repository saves both in one commit.
 */
public final class LinkChange {

    private final CustomerChange walkIn;
    private final CustomerChange buyer;

    LinkChange(CustomerChange walkIn, CustomerChange buyer) {
        this.walkIn = Objects.requireNonNull(walkIn, "walkIn");
        this.buyer = Objects.requireNonNull(buyer, "buyer");
    }

    /**
     * Returns the change to the walk-in record: its balance, deposit and gallons go to 0 with
     * matching entries, and {@code linkedInto} is set to the buyer's id.
     *
     * @return the walk-in side
     */
    @NonNull
    public CustomerChange getWalkIn() {
        return walkIn;
    }

    /**
     * Returns the change to the app buyer: the moved balance, deposit and gallons are added with
     * matching entries.
     *
     * @return the buyer side
     */
    @NonNull
    public CustomerChange getBuyer() {
        return buyer;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof LinkChange)) {
            return false;
        }
        LinkChange other = (LinkChange) o;
        return walkIn.equals(other.walkIn) && buyer.equals(other.buyer);
    }

    @Override
    public int hashCode() {
        return Objects.hash(walkIn, buyer);
    }

    @Override
    public String toString() {
        return "LinkChange{" + walkIn.getCustomerId() + " -> " + buyer.getCustomerId() + '}';
    }
}
