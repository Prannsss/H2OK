package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.h2ok.prannsss.app.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A connected, single-select group of buttons filled from a list of {@link Choice}s. It stacks the
 * buttons vertically when the font is scaled up so labels never get squeezed.
 */
public class ChoiceGroupView extends MaterialButtonToggleGroup {

    /** Font scale from which the buttons stack vertically. */
    private static final float STACK_FONT_SCALE = 1.3f;
    private static final int MAX_LABEL_LINES = 4;

    /** One button of the group. Immutable. */
    public static final class Choice {
        private final String id;
        private final CharSequence label;
        private final boolean enabled;
        private final boolean selected;

        /**
         * Creates a choice.
         *
         * @param id the id handed to the listener
         * @param label the button text, may have several lines
         * @param enabled false greys the button out
         * @param selected true when the button is checked
         */
        public Choice(@NonNull String id, @NonNull CharSequence label, boolean enabled, boolean selected) {
            this.id = Objects.requireNonNull(id, "id");
            this.label = Objects.requireNonNull(label, "label");
            this.enabled = enabled;
            this.selected = selected;
        }

        /** Returns the id. */
        @NonNull
        public String getId() {
            return id;
        }

        /** Returns the label. */
        @NonNull
        public CharSequence getLabel() {
            return label;
        }

        /** Returns true when the button works. */
        public boolean isEnabled() {
            return enabled;
        }

        /** Returns true when the button is checked. */
        public boolean isSelected() {
            return selected;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Choice)) {
                return false;
            }
            Choice other = (Choice) o;
            return enabled == other.enabled && selected == other.selected && id.equals(other.id)
                    && label.toString().equals(other.label.toString());
        }

        @Override
        public int hashCode() {
            return Objects.hash(id, label.toString(), enabled, selected);
        }

        @NonNull
        @Override
        public String toString() {
            return "Choice{" + id + (selected ? " selected" : "") + (enabled ? "" : " disabled") + '}';
        }
    }

    /** Hears which choice the person picked. */
    @FunctionalInterface
    public interface OnChoiceSelectedListener {
        /**
         * Called when a button becomes checked by a tap.
         *
         * @param id the id of the choice
         */
        void onChoiceSelected(@NonNull String id);
    }

    private final List<String> shownIds = new ArrayList<>();
    @Nullable
    private OnChoiceSelectedListener listener;
    private boolean rendering;

    /**
     * Creates an empty group.
     *
     * @param context the view context
     */
    public ChoiceGroupView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates an empty group from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public ChoiceGroupView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.materialButtonToggleGroupStyle);
    }

    /**
     * Creates an empty group from XML with a default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public ChoiceGroupView(@NonNull Context context, @Nullable AttributeSet attrs, @AttrRes int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setSingleSelection(true);
        setOrientation(context.getResources().getConfiguration().fontScale >= STACK_FONT_SCALE
                ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (rendering || !isChecked || listener == null) {
                return;
            }
            View button = findViewById(checkedId);
            if (button != null && button.getTag() instanceof String) {
                listener.onChoiceSelected((String) button.getTag());
            }
        });
    }

    /**
     * Stacks the buttons vertically whatever the font scale, for long labels. Call before
     * {@link #setChoices(List)}.
     *
     * @param stacked true to always stack
     */
    public void setAlwaysStacked(boolean stacked) {
        if (stacked) {
            setOrientation(LinearLayout.VERTICAL);
        }
    }

    /**
     * Sets the listener.
     *
     * @param listener the listener, or null to remove it
     */
    public void setOnChoiceSelectedListener(@Nullable OnChoiceSelectedListener listener) {
        this.listener = listener;
    }

    /**
     * Shows the choices. The same ids as before update the buttons in place. A group with a
     * selected choice cannot be emptied by tapping the selected button again.
     *
     * @param choices the buttons, left to right (top to bottom when stacked)
     */
    public void setChoices(@NonNull List<Choice> choices) {
        Objects.requireNonNull(choices, "choices");
        rendering = true;
        try {
            setSelectionRequired(false);
            List<String> ids = new ArrayList<>();
            for (Choice choice : choices) {
                ids.add(choice.getId());
            }
            if (!ids.equals(shownIds)) {
                rebuild(choices);
                shownIds.clear();
                shownIds.addAll(ids);
            }
            boolean anySelected = false;
            for (int i = 0; i < choices.size(); i++) {
                Choice choice = choices.get(i);
                MaterialButton button = (MaterialButton) getChildAt(i);
                button.setText(choice.getLabel());
                button.setEnabled(choice.isEnabled());
                button.setChecked(choice.isSelected());
                anySelected |= choice.isSelected();
            }
            setSelectionRequired(anySelected);
        } finally {
            rendering = false;
        }
    }

    private void rebuild(List<Choice> choices) {
        setSelectionRequired(false);
        removeAllViews();
        boolean stacked = getOrientation() == LinearLayout.VERTICAL;
        LayoutInflater inflater = LayoutInflater.from(getContext());
        for (Choice choice : choices) {
            MaterialButton button = (MaterialButton) inflater.inflate(R.layout.item_choice_button, this, false);
            button.setId(View.generateViewId());
            button.setTag(choice.getId());
            button.setSingleLine(false);
            button.setMaxLines(MAX_LABEL_LINES);
            button.setEllipsize(null);
            LinearLayout.LayoutParams params = stacked
                    ? new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
                    : new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            addView(button, params);
        }
    }
}
