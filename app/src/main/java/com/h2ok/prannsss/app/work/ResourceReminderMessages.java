package com.h2ok.prannsss.app.work;

import android.content.Context;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.schedule.Reminder;
import com.h2ok.prannsss.app.notifications.AlertMessage;
import com.h2ok.prannsss.app.notifications.AlertTarget;
import com.h2ok.prannsss.app.notifications.NotificationChannelId;

import dagger.hilt.android.qualifiers.ApplicationContext;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Objects;

import javax.inject.Inject;

/**
 * {@link ReminderMessages} from string resources, for example the title
 * {@code Delivery tomorrow, 10:00 AM–12:00 PM} and the body {@code 3× Round 5-gal · Purified}.
 */
public final class ResourceReminderMessages implements ReminderMessages {

    private static final String RANGE_DASH = "–";
    private static final DateTimeFormatter PLAIN_TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
    private static final DateTimeFormatter CLOCK_TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    private final Context context;

    /**
     * Creates the messages.
     *
     * @param context the application context, required
     */
    @Inject
    public ResourceReminderMessages(@NonNull @ApplicationContext Context context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    @NonNull
    @Override
    public AlertMessage messageFor(@NonNull Reminder reminder) {
        Objects.requireNonNull(reminder, "reminder");
        String window = clockWindow(reminder.getWindow());
        AlertTarget target = reminder.getOrderId() == null ? AlertTarget.BUYER_SCHEDULES : AlertTarget.BUYER_TRACKING;
        return new AlertMessage(NotificationChannelId.REMINDERS, target, reminder.getOrderId(),
                context.getString(titleRes(reminder), window), body(reminder), notificationId(reminder));
    }

    /**
     * Rewrites a window such as {@code 10:00–12:00} as {@code 10:00 AM–12:00 PM}. Text that is not
     * a window of two 24-hour times is returned as it is, so a reminder is never lost over wording.
     *
     * @param window the window text, required
     * @return the readable window
     */
    @NonNull
    static String clockWindow(@NonNull String window) {
        Objects.requireNonNull(window, "window");
        int dash = window.indexOf(RANGE_DASH);
        if (dash < 0 || window.indexOf(RANGE_DASH, dash + 1) >= 0) {
            return window;
        }
        try {
            return LocalTime.parse(window.substring(0, dash).trim(), PLAIN_TIME).format(CLOCK_TIME) + RANGE_DASH
                    + LocalTime.parse(window.substring(dash + 1).trim(), PLAIN_TIME).format(CLOCK_TIME);
        } catch (DateTimeParseException e) {
            return window;
        }
    }

    private static int titleRes(Reminder reminder) {
        switch (reminder.getFulfilment()) {
            case FETCH_REFILL:
                return R.string.reminder_title_fetch;
            case PICKUP:
                return R.string.reminder_title_pickup;
            case DELIVERY:
            default:
                return R.string.reminder_title_delivery;
        }
    }

    private String body(Reminder reminder) {
        StringBuilder text = new StringBuilder();
        for (Reminder.Item item : reminder.getItems()) {
            if (text.length() > 0) {
                text.append(context.getString(R.string.reminder_item_separator));
            }
            text.append(context.getString(R.string.reminder_item, item.getQuantity(), item.getName()));
        }
        return text.toString();
    }

    /** The same delivery always maps to the same id, so a repeated reminder replaces the earlier one. */
    static int notificationId(Reminder reminder) {
        return Objects.hash(reminder.getScheduleId(), reminder.getDeliveryDate());
    }
}
