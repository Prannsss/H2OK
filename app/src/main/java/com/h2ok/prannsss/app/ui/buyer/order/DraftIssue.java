package com.h2ok.prannsss.app.ui.buyer.order;

/** Why the items of the current draft cannot be priced; shown as an inline message in step 1. */
public enum DraftIssue {
    /** More different products than one order holds. */
    TOO_MANY_LINES,
    /** Sizes are chosen but no water type. */
    MISSING_WATER_TYPE,
    /** A chosen product is no longer offered. */
    NOT_OFFERED
}
