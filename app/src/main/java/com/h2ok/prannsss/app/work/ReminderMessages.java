package com.h2ok.prannsss.app.work;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.schedule.Reminder;
import com.h2ok.prannsss.app.notifications.AlertMessage;

/** Words a {@link Reminder} as a notification. */
@FunctionalInterface
public interface ReminderMessages {

    /**
     * Builds the notification for a reminder: it opens the order's tracking screen when the order
     * exists, otherwise the Schedules tab.
     *
     * @param reminder the reminder, required
     * @return the message on the Reminders channel
     */
    @NonNull
    AlertMessage messageFor(@NonNull Reminder reminder);
}
