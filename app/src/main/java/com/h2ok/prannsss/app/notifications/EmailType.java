package com.h2ok.prannsss.app.notifications;

/** The emails the buyer can switch on or off in Settings. Sent by the push worker, not by the app. */
public enum EmailType {

    /** "Your water is on the way", when the order goes out for delivery. */
    ON_THE_WAY,

    /** The short receipt, when the order is delivered. */
    DELIVERED
}
