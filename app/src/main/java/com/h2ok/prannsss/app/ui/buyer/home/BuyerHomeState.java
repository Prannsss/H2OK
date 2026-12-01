package com.h2ok.prannsss.app.ui.buyer.home;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.order.Greeting;
import com.h2ok.prannsss.app.ui.owner.StationStatusUi;

import java.util.Objects;

/** Everything the buyer Home screen shows. Immutable. */
public final class BuyerHomeState {

    private final Greeting greeting;
    private final StationStatusUi station;
    private final Order activeOrder;
    private final Order reorderOrder;
    private final PriceBoard prices;

    /**
     * Creates the state.
     *
     * @param greeting the time-of-day greeting, required
     * @param station the live station status, or null when the settings are unavailable
     * @param activeOrder the latest order that is not final, or null
     * @param reorderOrder the last completed or cancelled order, or null
     * @param prices today's prices, required
     */
    public BuyerHomeState(@NonNull Greeting greeting, @Nullable StationStatusUi station,
            @Nullable Order activeOrder, @Nullable Order reorderOrder, @NonNull PriceBoard prices) {
        this.greeting = Objects.requireNonNull(greeting, "greeting");
        this.station = station;
        this.activeOrder = activeOrder;
        this.reorderOrder = reorderOrder;
        this.prices = Objects.requireNonNull(prices, "prices");
    }

    /**
     * Returns the greeting.
     *
     * @return the greeting
     */
    @NonNull
    public Greeting getGreeting() {
        return greeting;
    }

    /**
     * Returns the station status.
     *
     * @return the status, or null when it is unknown
     */
    @Nullable
    public StationStatusUi getStation() {
        return station;
    }

    /**
     * Returns the order shown in the hero card.
     *
     * @return the order, or null when nothing is on the way
     */
    @Nullable
    public Order getActiveOrder() {
        return activeOrder;
    }

    /**
     * Returns the order that "Reorder last" repeats.
     *
     * @return the order, or null when there is none yet
     */
    @Nullable
    public Order getReorderOrder() {
        return reorderOrder;
    }

    /**
     * Returns today's prices.
     *
     * @return the board
     */
    @NonNull
    public PriceBoard getPrices() {
        return prices;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof BuyerHomeState)) {
            return false;
        }
        BuyerHomeState other = (BuyerHomeState) o;
        return greeting.equals(other.greeting) && Objects.equals(station, other.station)
                && Objects.equals(activeOrder, other.activeOrder)
                && Objects.equals(reorderOrder, other.reorderOrder) && prices.equals(other.prices);
    }

    @Override
    public int hashCode() {
        return Objects.hash(greeting, station, activeOrder, reorderOrder, prices);
    }

    @NonNull
    @Override
    public String toString() {
        return "BuyerHomeState{" + greeting + ", " + station + ", active=" + activeOrder
                + ", reorder=" + reorderOrder + '}';
    }
}
