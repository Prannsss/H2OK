package com.h2ok.prannsss.app.domain.model;

/** How an order reaches the customer. */
public enum Fulfilment {

    /** The customer collects the order at the station. */
    PICKUP,
    /** The station delivers full containers. */
    DELIVERY,
    /** The station fetches empty containers and brings them back refilled. */
    FETCH_REFILL
}
