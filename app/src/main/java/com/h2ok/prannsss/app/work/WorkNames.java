package com.h2ok.prannsss.app.work;

/** Names of the unique works, so each kind of job exists at most once. */
public final class WorkNames {

    /** The daily periodic run that creates due scheduled orders. */
    public static final String DAILY_ORDERS = "h2ok.schedule.orders.daily";

    /** The one-time run on app open or after a schedule change. */
    public static final String ORDERS_NOW = "h2ok.schedule.orders.now";

    /** The one-time run that works out the next reminder and queues it. */
    public static final String REMINDER_PLAN = "h2ok.schedule.reminder.plan";

    /** The delayed one-time run that shows the next reminder. */
    public static final String REMINDER_FIRE = "h2ok.schedule.reminder.fire";

    /** The owner's periodic low-stock check for when the app is closed. */
    public static final String LOW_STOCK_DAILY = "h2ok.stock.low.daily";

    /** The one-time run that shows the owner's next maintenance reminder. */
    public static final String MAINTENANCE_REMINDER = "h2ok.maintenance.reminder";

    private WorkNames() {
    }
}
