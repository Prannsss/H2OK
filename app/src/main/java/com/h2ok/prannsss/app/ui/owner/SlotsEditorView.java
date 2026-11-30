package com.h2ok.prannsss.app.ui.owner;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.TextViewCompat;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.divider.MaterialDivider;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewOwnerSlotRowBinding;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.ui.common.MaterialAttrs;

import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

/**
 * The daily delivery slots: one row per window with a start and an end time to tap and a Delete
 * action, or a note when there are none. It only renders a {@link SlotsEditorState} and forwards
 * what the owner does.
 */
public class SlotsEditorView extends LinearLayout {

    /** Called when the owner taps a time of a slot. */
    @FunctionalInterface
    public interface OnTimeRequestListener {
        /**
         * Called when a time button is tapped.
         *
         * @param index the position of the slot
         * @param field which end of the slot
         * @param current the time now shown
         */
        void onTimeRequested(int index, @NonNull SlotField field, @NonNull LocalTime current);
    }

    /** Called when the owner taps Delete on a slot. */
    @FunctionalInterface
    public interface OnDeleteListener {
        /**
         * Called when Delete is tapped.
         *
         * @param index the position of the slot
         * @param slot the window to delete
         */
        void onDelete(int index, @NonNull DeliverySlot slot);
    }

    private final TextView emptyNote;
    @Nullable
    private OnTimeRequestListener timeListener;
    @Nullable
    private OnDeleteListener deleteListener;

    /**
     * Creates the editor.
     *
     * @param context the view context
     */
    public SlotsEditorView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the editor from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes
     */
    public SlotsEditorView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    /**
     * Creates the editor from XML with a style.
     *
     * @param context the view context
     * @param attrs the XML attributes
     * @param defStyleAttr the default style attribute
     */
    public SlotsEditorView(@NonNull Context context, @Nullable AttributeSet attrs,
            int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);
        emptyNote = new TextView(context);
        emptyNote.setText(R.string.owner_slots_empty);
        TextViewCompat.setTextAppearance(emptyNote, R.style.TextAppearance_H2OK_BodyMedium);
        emptyNote.setTextColor(MaterialColors.getColor(emptyNote, MaterialAttrs.ON_SURFACE));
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
     * Sets the listener for taps on Delete.
     *
     * @param listener the listener, or null
     */
    public void setOnDeleteListener(@Nullable OnDeleteListener listener) {
        this.deleteListener = listener;
    }

    /**
     * Shows the editor state.
     *
     * @param state what to show
     */
    public void render(@NonNull SlotsEditorState state) {
        Objects.requireNonNull(state, "state");
        removeAllViews();
        List<DeliverySlot> slots = state.getSlots();
        if (slots.isEmpty()) {
            addView(emptyNote, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            return;
        }
        int gap = getResources().getDimensionPixelSize(R.dimen.space_sm);
        LayoutInflater inflater = LayoutInflater.from(getContext());
        for (int i = 0; i < slots.size(); i++) {
            if (i > 0) {
                MaterialDivider divider = new MaterialDivider(getContext());
                LayoutParams dividerParams = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                dividerParams.topMargin = gap;
                dividerParams.bottomMargin = gap;
                addView(divider, dividerParams);
            }
            addView(createRow(inflater, i, slots.get(i), state));
        }
    }

    private View createRow(LayoutInflater inflater, int index, DeliverySlot slot,
            SlotsEditorState state) {
        ViewOwnerSlotRowBinding row = ViewOwnerSlotRowBinding.inflate(inflater, this, false);
        LocalTime start = slot.getRange().getStart();
        LocalTime end = slot.getRange().getEnd();
        boolean enabled = !state.isSaving();
        row.ownerSlotStart.setText(TimeFormats.format(start));
        row.ownerSlotEnd.setText(TimeFormats.format(end));
        row.ownerSlotStart.setContentDescription(getContext().getString(
                R.string.owner_slot_start_description, slot.display()));
        row.ownerSlotEnd.setContentDescription(getContext().getString(
                R.string.owner_slot_end_description, slot.display()));
        row.ownerSlotDelete.setContentDescription(getContext().getString(
                R.string.owner_slot_delete_description, slot.display()));
        row.ownerSlotStart.setEnabled(enabled);
        row.ownerSlotEnd.setEnabled(enabled);
        row.ownerSlotDelete.setEnabled(enabled);
        row.ownerSlotWarning.setVisibility(state.isOutsideHours(slot) ? View.VISIBLE : View.GONE);
        row.ownerSlotStart.setOnClickListener(v -> {
            if (timeListener != null) {
                timeListener.onTimeRequested(index, SlotField.START, start);
            }
        });
        row.ownerSlotEnd.setOnClickListener(v -> {
            if (timeListener != null) {
                timeListener.onTimeRequested(index, SlotField.END, end);
            }
        });
        row.ownerSlotDelete.setOnClickListener(v -> {
            if (deleteListener != null) {
                deleteListener.onDelete(index, slot);
            }
        });
        return row.getRoot();
    }
}
