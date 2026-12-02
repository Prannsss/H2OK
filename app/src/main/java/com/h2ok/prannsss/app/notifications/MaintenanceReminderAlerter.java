package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Posts the owner's maintenance reminder (plan decision D5): one notification for every task due
 * today or overdue, on the stock and maintenance channel. Tapping it opens Maintenance. Without the
 * posting permission nothing is shown. Pure Java: Android sits behind the interfaces.
 */
@Singleton
public final class MaintenanceReminderAlerter {

    /** The one notification id, so the next reminder replaces the earlier note instead of piling up. */
    static final int NOTIFICATION_ID = "maintenance_due".hashCode();

    private final AlertSink sink;
    private final PostingPermission permission;
    private final MaintenanceReminderTexts texts;

    /**
     * Creates the alerter.
     *
     * @param sink shows the alert
     * @param permission tells whether posting is allowed
     * @param texts the alert words
     */
    @Inject
    public MaintenanceReminderAlerter(@NonNull AlertSink sink, @NonNull PostingPermission permission,
            @NonNull MaintenanceReminderTexts texts) {
        this.sink = Objects.requireNonNull(sink, "sink");
        this.permission = Objects.requireNonNull(permission, "permission");
        this.texts = Objects.requireNonNull(texts, "texts");
    }

    /**
     * Posts one notification for the tasks that are due.
     *
     * @param due the tasks due today or overdue, required; nothing is posted when empty
     * @return how many tasks were announced
     */
    public int announce(@NonNull List<MaintenanceTask> due) {
        Objects.requireNonNull(due, "due");
        if (due.isEmpty() || !permission.canPost()) {
            return 0;
        }
        sink.post(new AlertMessage(NotificationChannelId.STOCK_MAINTENANCE, AlertTarget.OWNER_MAINTENANCE, null,
                texts.title(due), texts.body(due), NOTIFICATION_ID));
        return due.size();
    }
}
