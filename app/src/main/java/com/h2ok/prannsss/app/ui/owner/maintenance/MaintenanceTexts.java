package com.h2ok.prannsss.app.ui.owner.maintenance;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.domain.maintenance.DueStatus;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/** Words of the Maintenance screen, kept out of the view model so it stays testable. */
public final class MaintenanceTexts {

    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("MMM d", Locale.US);
    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US);

    private MaintenanceTexts() {
    }

    /**
     * Formats a date: "Jan 1" in the current year, "Jan 1, 2027" in another.
     *
     * @param date the date, required
     * @param today today in Manila, required
     * @return the text
     */
    @NonNull
    public static String date(@NonNull LocalDate date, @NonNull LocalDate today) {
        Objects.requireNonNull(date, "date");
        return (date.getYear() == Objects.requireNonNull(today, "today").getYear() ? SHORT_DATE : LONG_DATE)
                .format(date);
    }

    /**
     * Returns the words of a status chip.
     *
     * @param status the status, required
     * @return a string resource
     */
    @StringRes
    public static int status(@NonNull DueStatus status) {
        switch (Objects.requireNonNull(status, "status")) {
            case OVERDUE:
                return R.string.maintenance_status_overdue;
            case DUE_SOON:
                return R.string.maintenance_status_due_soon;
            case OK:
            default:
                return R.string.maintenance_status_ok;
        }
    }

    /**
     * Returns the words for a field problem.
     *
     * @param error the problem, required
     * @return a string resource
     */
    @StringRes
    public static int error(@NonNull MaintenanceFormError error) {
        switch (Objects.requireNonNull(error, "error")) {
            case NAME_REQUIRED:
                return R.string.maintenance_error_name_required;
            case NAME_TOO_LONG:
                return R.string.maintenance_error_name_too_long;
            case INTERVAL_REQUIRED:
                return R.string.maintenance_error_interval_required;
            case INTERVAL_OUT_OF_RANGE:
                return R.string.maintenance_error_interval_range;
            case NOTE_TOO_LONG:
            default:
                return R.string.maintenance_error_note_too_long;
        }
    }

    /**
     * Returns the words of a one-shot result.
     *
     * @param context any context, required
     * @param result the result, required
     * @param today today in Manila, required
     * @return the text to show
     */
    @NonNull
    public static String text(@NonNull Context context, @NonNull MaintenanceResult result,
            @NonNull LocalDate today) {
        Objects.requireNonNull(context, "context");
        switch (Objects.requireNonNull(result, "result").getMessage()) {
            case ADDED:
                return context.getString(R.string.maintenance_message_added);
            case SAVED:
                return context.getString(R.string.maintenance_message_saved);
            case DELETED:
                return context.getString(R.string.maintenance_message_deleted);
            case MARKED_DONE:
                return context.getString(R.string.maintenance_message_marked_done,
                        result.getTaskName() == null ? "" : result.getTaskName(),
                        result.getNextDue() == null ? "" : date(result.getNextDue(), today));
            case NEEDS_INTERNET:
                return context.getString(R.string.error_needs_internet);
            case NOT_FOUND:
                return context.getString(R.string.maintenance_message_not_found);
            case FAILED:
            default:
                return context.getString(R.string.error_generic);
        }
    }

    /**
     * Maps a failed write to a message.
     *
     * @param error what went wrong, required
     * @return the message
     */
    @NonNull
    public static MaintenanceMessage of(@NonNull AppError error) {
        switch (Objects.requireNonNull(error, "error").getKind()) {
            case NETWORK:
                return MaintenanceMessage.NEEDS_INTERNET;
            case NOT_FOUND:
                return MaintenanceMessage.NOT_FOUND;
            default:
                return MaintenanceMessage.FAILED;
        }
    }
}
