package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;

import java.util.List;

/** The words of the maintenance reminder notification, behind an interface so the alerter stays plain Java. */
public interface MaintenanceReminderTexts {

    /**
     * Returns the notification title.
     *
     * @param tasks the tasks that are due, never empty
     * @return for one task "Maintenance due: Filter change", for several "2 maintenance tasks due"
     */
    @NonNull
    String title(@NonNull List<MaintenanceTask> tasks);

    /**
     * Returns the notification text.
     *
     * @param tasks the tasks that are due, never empty
     * @return one line for each task when there are several
     */
    @NonNull
    String body(@NonNull List<MaintenanceTask> tasks);
}
