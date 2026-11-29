package com.h2ok.prannsss.app.ui.owner;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.google.android.material.button.MaterialButton;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewOwnerDayHoursRowBinding;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Objects;

/**
 * One weekday of the hours editor: an open switch, opening and closing times, an optional break
 * and an inline error. It only renders a {@link DayHoursDraft} and forwards what the owner does.
 */
public class DayHoursRowView extends LinearLayout {

    /** Called when the day's open switch changes. */
    @FunctionalInterface
    public interface OnOpenChangedListener {
        /**
         * Called when the owner opens or closes the day.
         *
         * @param day the weekday
         * @param open the new value
         */
        void onOpenChanged(@NonNull DayOfWeek day, boolean open);
    }

    /** Called when the day's break switch changes. */
    @FunctionalInterface
    public interface OnBreakChangedListener {
        /**
         * Called when the owner turns the break on or off.
         *
         * @param day the weekday
         * @param enabled the new value
         */
        void onBreakChanged(@NonNull DayOfWeek day, boolean enabled);
    }

    /** Called when the owner taps a time to change it. */
    @FunctionalInterface
    public interface OnTimeRequestListener {
        /**
         * Called when a time button is tapped.
         *
         * @param day the weekday
         * @param field which time
         * @param current the time now shown
         */
        void onTimeRequested(@NonNull DayOfWeek day, @NonNull HoursField field,
                @NonNull LocalTime current);
    }

    private final ViewOwnerDayHoursRowBinding binding;
    private DayOfWeek day;
    private DayHoursDraft shown;
    private boolean rendering;
    @Nullable
    private OnOpenChangedListener openListener;
    @Nullable
    private OnBreakChangedListener breakListener;
    @Nullable
    private OnTimeRequestListener timeListener;

    /**
     * Creates a row.
     *
     * @param context the view context
     */
    public DayHoursRowView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates a row from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes
     */
    public DayHoursRowView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    /**
     * Creates a row from XML with a style.
     *
     * @param context the view context
     * @param attrs the XML attributes
     * @param defStyleAttr the default style attribute
     */
    public DayHoursRowView(@NonNull Context context, @Nullable AttributeSet attrs,
            int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);
        binding = ViewOwnerDayHoursRowBinding.inflate(LayoutInflater.from(context), this);
        binding.ownerDayOpenSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (!rendering && openListener != null && day != null) {
                openListener.onOpenChanged(day, checked);
            }
        });
        binding.ownerBreakSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (!rendering && breakListener != null && day != null) {
                breakListener.onBreakChanged(day, checked);
            }
        });
        bindTimeButton(binding.ownerOpenTime, HoursField.OPEN);
        bindTimeButton(binding.ownerCloseTime, HoursField.CLOSE);
        bindTimeButton(binding.ownerBreakStartTime, HoursField.BREAK_START);
        bindTimeButton(binding.ownerBreakEndTime, HoursField.BREAK_END);
    }

    /**
     * Sets the listener for the open switch.
     *
     * @param listener the listener, or null
     */
    public void setOnOpenChangedListener(@Nullable OnOpenChangedListener listener) {
        this.openListener = listener;
    }

    /**
     * Sets the listener for the break switch.
     *
     * @param listener the listener, or null
     */
    public void setOnBreakChangedListener(@Nullable OnBreakChangedListener listener) {
        this.breakListener = listener;
    }

    /**
     * Sets the listener for taps on a time.
     *
     * @param listener the listener, or null
     */
    public void setOnTimeRequestListener(@Nullable OnTimeRequestListener listener) {
        this.timeListener = listener;
    }

    /**
     * Shows a day.
     *
     * @param draft the day to show
     * @param error the problem to show under the row, or null
     * @param editable false while a save runs, to disable the controls
     */
    public void bind(@NonNull DayHoursDraft draft, @Nullable DayError error, boolean editable) {
        Objects.requireNonNull(draft, "draft");
        rendering = true;
        try {
            shown = draft;
            day = draft.getDay();
            String dayName = day.getDisplayName(TextStyle.FULL, Locale.ENGLISH);
            binding.ownerDayName.setText(dayName);
            binding.ownerDayState.setText(draft.isOpen()
                    ? R.string.owner_hours_open : R.string.owner_hours_closed);
            binding.ownerDayOpenSwitch.setChecked(draft.isOpen());
            binding.ownerDayOpenSwitch.setContentDescription(
                    getContext().getString(R.string.owner_hours_day_switch, dayName));
            binding.ownerDayOpenSwitch.setEnabled(editable);

            binding.ownerDayDetails.setVisibility(draft.isOpen() ? VISIBLE : GONE);
            bindTime(binding.ownerOpenTime, draft, HoursField.OPEN, R.string.owner_hours_opens,
                    editable);
            bindTime(binding.ownerCloseTime, draft, HoursField.CLOSE, R.string.owner_hours_closes,
                    editable);
            binding.ownerBreakSwitch.setChecked(draft.isBreakEnabled());
            binding.ownerBreakSwitch.setEnabled(editable);
            binding.ownerBreakTimes.setVisibility(draft.isBreakEnabled() ? VISIBLE : GONE);
            bindTime(binding.ownerBreakStartTime, draft, HoursField.BREAK_START,
                    R.string.owner_hours_break_starts, editable);
            bindTime(binding.ownerBreakEndTime, draft, HoursField.BREAK_END,
                    R.string.owner_hours_break_ends, editable);

            if (error == null || !draft.isOpen()) {
                binding.ownerDayError.setVisibility(GONE);
            } else {
                binding.ownerDayError.setText(errorText(error));
                binding.ownerDayError.setVisibility(VISIBLE);
            }
        } finally {
            rendering = false;
        }
    }

    private void bindTime(MaterialButton button, DayHoursDraft draft, HoursField field,
            @StringRes int label, boolean editable) {
        String time = TimeFormats.format(draft.getTime(field));
        button.setText(time);
        button.setEnabled(editable);
        button.setContentDescription(getContext().getString(R.string.owner_hours_time_description,
                draft.getDay().getDisplayName(TextStyle.FULL, Locale.ENGLISH),
                getContext().getString(label), time));
    }

    private void bindTimeButton(MaterialButton button, HoursField field) {
        button.setOnClickListener((View v) -> {
            if (timeListener != null && day != null) {
                timeListener.onTimeRequested(day, field, shown.getTime(field));
            }
        });
    }

    @StringRes
    private static int errorText(DayError error) {
        switch (error) {
            case CLOSE_NOT_AFTER_OPEN:
                return R.string.owner_hours_error_close_before_open;
            case BREAK_END_NOT_AFTER_START:
                return R.string.owner_hours_error_break_order;
            case BREAK_OUTSIDE_HOURS:
                return R.string.owner_hours_error_break_outside;
            default:
                throw new IllegalArgumentException("Unknown error " + error);
        }
    }
}
