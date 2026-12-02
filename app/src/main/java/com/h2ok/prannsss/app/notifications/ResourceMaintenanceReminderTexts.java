package com.h2ok.prannsss.app.notifications;

import android.content.Context;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link MaintenanceReminderTexts} from string resources. */
@Singleton
public final class ResourceMaintenanceReminderTexts implements MaintenanceReminderTexts {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d", Locale.US);

    private final Context context;

    /**
     * Creates the texts.
     *
     * @param context the application context, required
     */
    @Inject
    public ResourceMaintenanceReminderTexts(@NonNull @ApplicationContext Context context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    @NonNull
    @Override
    public String title(@NonNull List<MaintenanceTask> tasks) {
        requireTasks(tasks);
        if (tasks.size() == 1) {
            return context.getString(R.string.alert_maintenance_title_one, tasks.get(0).getName());
        }
        return context.getResources().getQuantityString(R.plurals.alert_maintenance_title_many, tasks.size(),
                tasks.size());
    }

    @NonNull
    @Override
    public String body(@NonNull List<MaintenanceTask> tasks) {
        requireTasks(tasks);
        if (tasks.size() == 1) {
            return context.getString(R.string.alert_maintenance_body_one);
        }
        StringBuilder lines = new StringBuilder();
        for (MaintenanceTask task : tasks) {
            if (lines.length() > 0) {
                lines.append('\n');
            }
            lines.append(context.getString(R.string.alert_maintenance_line, task.getName(),
                    DATE.format(task.getNextDue())));
        }
        return lines.toString();
    }

    private static void requireTasks(List<MaintenanceTask> tasks) {
        if (Objects.requireNonNull(tasks, "tasks").isEmpty()) {
            throw new IllegalArgumentException("tasks must not be empty");
        }
    }
}
