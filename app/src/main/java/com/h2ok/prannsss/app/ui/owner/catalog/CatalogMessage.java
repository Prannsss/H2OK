package com.h2ok.prannsss.app.ui.owner.catalog;

/** One-shot results the catalog screens show in a Snackbar. */
public enum CatalogMessage {
    /** A write finished. */
    SAVED,
    /** A write was not started, or failed, because the device is offline. */
    ERROR_NEEDS_INTERNET,
    /** A write failed for another reason. */
    ERROR_GENERIC
}
