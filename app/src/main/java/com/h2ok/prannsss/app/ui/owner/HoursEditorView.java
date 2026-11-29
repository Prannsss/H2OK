package com.h2ok.prannsss.app.ui.owner;

import android.content.Context;
import android.util.AttributeSet;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.divider.MaterialDivider;
import com.h2ok.prannsss.app.R;

import java.time.DayOfWeek;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * The weekly hours editor: seven {@link DayHoursRowView}s, Monday to Sunday, separated by
 * dividers. It only renders a {@link HoursEditorState} and forwards what the owner does.
 */
public class HoursEditorView extends LinearLayout {

    private final Map<DayOfWeek, DayHoursRowView> rows = new EnumMap<>(DayOfWeek.class);

    /**
     * Creates the editor.
     *
     * @param context the view context
     */
    public HoursEditorView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the editor from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes
     */
    public HoursEditorView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    /**
     * Creates the editor from XML with a style.
     *
     * @param context the view context
     * @param attrs the XML attributes
     * @param defStyleAttr the default style attribute
     */
    public HoursEditorView(@NonNull Context context, @Nullable AttributeSet attrs,
            int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);
        int gap = getResources().getDimensionPixelSize(R.dimen.space_sm);
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day != DayOfWeek.MONDAY) {
                MaterialDivider divider = new MaterialDivider(context);
                LayoutParams dividerParams = new LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                dividerParams.topMargin = gap;
                dividerParams.bottomMargin = gap;
                addView(divider, dividerParams);
            }
            DayHoursRowView row = new DayHoursRowView(context);
            rows.put(day, row);
            addView(row, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    /**
     * Sets the listener for the open switch of any day.
     *
     * @param listener the listener, or null
     */
    public void setOnOpenChangedListener(
            @Nullable DayHoursRowView.OnOpenChangedListener listener) {
        for (DayHoursRowView row : rows.values()) {
            row.setOnOpenChangedListener(listener);
        }
    }

    /**
     * Sets the listener for the break switch of any day.
     *
     * @param listener the listener, or null
     */
    public void setOnBreakChangedListener(
            @Nullable DayHoursRowView.OnBreakChangedListener listener) {
        for (DayHoursRowView row : rows.values()) {
            row.setOnBreakChangedListener(listener);
        }
    }

    /**
     * Sets the listener for taps on a time of any day.
     *
     * @param listener the listener, or null
     */
    public void setOnTimeRequestListener(
            @Nullable DayHoursRowView.OnTimeRequestListener listener) {
        for (DayHoursRowView row : rows.values()) {
            row.setOnTimeRequestListener(listener);
        }
    }

    /**
     * Shows the editor state.
     *
     * @param state what to show
     */
    public void render(@NonNull HoursEditorState state) {
        Objects.requireNonNull(state, "state");
        for (DayOfWeek day : DayOfWeek.values()) {
            rows.get(day).bind(state.getDraft().get(day), state.errorFor(day), !state.isSaving());
        }
    }
}
