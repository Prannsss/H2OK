package com.h2ok.prannsss.app.ui.owner.reports;

/** The groups of data a report is built from; each can fail on its own. */
public enum ReportSource {
    /** Completed and voided orders. */
    SALES,
    /** Expenses and stock-in costs. */
    EXPENSES,
    /** Utang payments collected. */
    UTANG
}
