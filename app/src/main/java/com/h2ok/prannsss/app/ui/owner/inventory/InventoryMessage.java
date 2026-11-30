package com.h2ok.prannsss.app.ui.owner.inventory;

/** One-shot outcomes of an inventory action, shown in a Snackbar. */
public enum InventoryMessage {

    /** A stock in or adjustment was saved. */
    STOCK_UPDATED,
    /** A new item was created. */
    ITEM_ADDED,
    /** A new reorder level was saved. */
    REORDER_SAVED,
    /** The write needs a connection and the phone is offline. */
    ERROR_NEEDS_INTERNET,
    /** The write failed for another reason. */
    ERROR_GENERIC
}
