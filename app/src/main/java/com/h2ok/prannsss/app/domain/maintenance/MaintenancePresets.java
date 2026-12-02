package com.h2ok.prannsss.app.domain.maintenance;

import androidx.annotation.NonNull;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The starting maintenance tasks (plan decision D5); the owner can edit them all. Utility class. */
public final class MaintenancePresets {

    /** Name of the filter change preset. */
    public static final String FILTER_CHANGE = "Filter change";
    /** Name of the sanitation preset. */
    public static final String SANITATION = "Sanitation";
    /** Name of the UV lamp check preset. */
    public static final String UV_LAMP_CHECK = "UV lamp check";

    /** Days between filter changes. */
    public static final int FILTER_CHANGE_DAYS = 30;
    /** Days between sanitations. */
    public static final int SANITATION_DAYS = 7;
    /** Days between UV lamp checks. */
    public static final int UV_LAMP_CHECK_DAYS = 90;

    private MaintenancePresets() {
    }

    /**
     * Builds the starting tasks. None was done yet, so each is first due one interval from today.
     *
     * @param today today in Manila, required
     * @param now the current time for the created and updated stamps, required
     * @return three tasks with id {@link MaintenanceTask#NEW_ID}: filter change (30 days),
     *         sanitation (7 days), UV lamp check (90 days)
     */
    @NonNull
    public static List<MaintenanceTask> create(@NonNull LocalDate today, @NonNull Instant now) {
        Objects.requireNonNull(today, "today");
        Objects.requireNonNull(now, "now");
        List<MaintenanceTask> tasks = new ArrayList<>();
        tasks.add(preset(FILTER_CHANGE, FILTER_CHANGE_DAYS, today, now));
        tasks.add(preset(SANITATION, SANITATION_DAYS, today, now));
        tasks.add(preset(UV_LAMP_CHECK, UV_LAMP_CHECK_DAYS, today, now));
        return List.copyOf(tasks);
    }

    private static MaintenanceTask preset(String name, int days, LocalDate today, Instant now) {
        return new MaintenanceTask.Builder().name(name).intervalDays(days).nextDue(today.plusDays(days))
                .createdAt(now).updatedAt(now).build();
    }
}
