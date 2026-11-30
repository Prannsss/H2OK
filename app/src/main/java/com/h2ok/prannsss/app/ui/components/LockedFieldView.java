package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.content.res.TypedArray;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.InputType;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.SparseArray;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewLockedFieldBinding;

/**
 * "Locked until Edit" profile field. Read mode shows label, value, a lock and an Edit button; edit
 * mode shows an outlined text field with Cancel and Save and a 2dp primary stroke on the card.
 */
public class LockedFieldView extends MaterialCardView {

    /** Called when Save is tapped. */
    @FunctionalInterface
    public interface OnSaveListener {
        /**
         * Called when Save is tapped.
         *
         * @param view the field being saved
         * @param newValue the trimmed text the user typed
         * @return true to accept the value and leave edit mode; false to stay in edit mode (for
         *     example after calling {@link LockedFieldView#setError(CharSequence)}).
         */
        boolean onSave(@NonNull LockedFieldView view, @NonNull String newValue);
    }

    private static final int EDIT_STROKE_DP = 2;
    private static final int INPUT_NUMBER = 1;
    private static final int INPUT_PHONE = 2;
    private static final int INPUT_EMAIL = 3;
    private static final int INPUT_PERSON_NAME = 4;
    private static final int INPUT_MULTI_LINE = 5;

    private final ViewLockedFieldBinding binding;
    private CharSequence label = "";
    private String value = "";
    private CharSequence emptyText = "";
    private boolean editing;
    @Nullable
    private OnSaveListener saveListener;

    /**
     * Creates an empty field.
     *
     * @param context the view context
     */
    public LockedFieldView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates a field from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public LockedFieldView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.materialCardViewStyle);
    }

    /**
     * Creates a field from XML with an explicit default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public LockedFieldView(@NonNull Context context, @Nullable AttributeSet attrs,
            @AttrRes int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        binding = ViewLockedFieldBinding.inflate(LayoutInflater.from(context), this);

        emptyText = context.getString(R.string.locked_field_not_set);
        String initialLabel = "";
        String initialValue = "";
        int inputType = InputType.TYPE_CLASS_TEXT;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.LockedFieldView,
                    defStyleAttr, 0);
            try {
                String l = a.getString(R.styleable.LockedFieldView_label);
                String v = a.getString(R.styleable.LockedFieldView_fieldValue);
                initialLabel = l == null ? "" : l;
                initialValue = v == null ? "" : v;
                String empty = a.getString(R.styleable.LockedFieldView_emptyText);
                emptyText = empty == null ? context.getString(R.string.locked_field_not_set) : empty;
                inputType = toInputType(a.getInt(R.styleable.LockedFieldView_fieldInputType, 0));
            } finally {
                a.recycle();
            }
        }
        binding.lockedInput.setInputType(inputType);
        binding.lockedEditButton.setOnClickListener(v -> setEditing(true));
        binding.lockedCancelButton.setOnClickListener(v -> cancel());
        binding.lockedSaveButton.setOnClickListener(v -> save());
        BounceTouchHelper.attach(binding.lockedEditButton);
        BounceTouchHelper.attach(binding.lockedSaveButton);
        BounceTouchHelper.attach(binding.lockedCancelButton);
        applyLabel(initialLabel);
        applyValue(initialValue);
        applyMode();
    }

    private static int toInputType(int enumValue) {
        switch (enumValue) {
            case INPUT_NUMBER:
                return InputType.TYPE_CLASS_NUMBER;
            case INPUT_PHONE:
                return InputType.TYPE_CLASS_PHONE;
            case INPUT_EMAIL:
                return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;
            case INPUT_PERSON_NAME:
                return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME
                        | InputType.TYPE_TEXT_FLAG_CAP_WORDS;
            case INPUT_MULTI_LINE:
                return InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
            default:
                return InputType.TYPE_CLASS_TEXT;
        }
    }

    /**
     * Sets the field label (also used as the edit hint).
     *
     * @param label the label, null for none
     */
    public void setLabel(@Nullable CharSequence label) {
        applyLabel(label);
    }

    private void applyLabel(@Nullable CharSequence label) {
        this.label = label == null ? "" : label;
        binding.lockedLabel.setText(this.label);
        binding.lockedInputLayout.setHint(this.label);
        binding.lockedEditButton.setContentDescription(
                TextUtils.isEmpty(this.label) ? null
                        : getContext().getString(R.string.locked_field_edit_description,
                                this.label));
    }

    /**
     * Returns the label.
     *
     * @return the label, empty when none
     */
    @NonNull
    public CharSequence getLabel() {
        return label;
    }

    /**
     * Sets the saved value (also refreshes the edit box while editing).
     *
     * @param newValue the value, null for empty
     */
    public void setValue(@Nullable String newValue) {
        applyValue(newValue);
    }

    private void applyValue(@Nullable String newValue) {
        value = newValue == null ? "" : newValue;
        showValue();
        if (editing) {
            binding.lockedInput.setText(value);
        }
    }

    /** Shows the saved value in read mode, or the "not set" text when it is empty. */
    private void showValue() {
        binding.lockedValue.setText(value.isEmpty() ? emptyText : value);
    }

    /**
     * Returns the saved value.
     *
     * @return the value, empty when none
     */
    @NonNull
    public String getValue() {
        return value;
    }

    /**
     * Tells whether the field is in edit mode.
     *
     * @return true while editing
     */
    public boolean isEditing() {
        return editing;
    }

    /**
     * Switches between read and edit mode.
     *
     * @param editing true to edit
     */
    public void setEditing(boolean editing) {
        if (this.editing == editing) {
            return;
        }
        this.editing = editing;
        if (editing) {
            binding.lockedInput.setText(value);
            binding.lockedInput.setSelection(binding.lockedInput.length());
        }
        setError(null);
        applyMode();
        if (editing) {
            binding.lockedInput.requestFocus();
        }
    }

    /**
     * Sets the input type of the edit box.
     *
     * @param inputType an {@link InputType} value
     */
    public void setInputType(int inputType) {
        binding.lockedInput.setInputType(inputType);
    }

    /**
     * Sets the save listener.
     *
     * @param listener the listener, or null to always accept
     */
    public void setOnSaveListener(@Nullable OnSaveListener listener) {
        this.saveListener = listener;
    }

    /**
     * Shows (or with null, clears) a validation error under the text field.
     *
     * @param error the message, or null to clear
     */
    public void setError(@Nullable CharSequence error) {
        binding.lockedInputLayout.setError(error);
    }

    /**
     * Tells whether the field is being edited and the typed text differs from the saved value.
     *
     * @return true when leaving edit mode now would lose typed text
     */
    public boolean isDirty() {
        if (!editing) {
            return false;
        }
        CharSequence typed = binding.lockedInput.getText();
        return !value.equals(typed == null ? "" : typed.toString().trim());
    }

    /** Leaves edit mode, asking "Discard your changes?" first when text was typed. */
    private void cancel() {
        if (isDirty()) {
            ConfirmDialog.confirmDiscard(getContext(), this::discardEdit);
        } else {
            discardEdit();
        }
    }

    private void discardEdit() {
        binding.lockedInput.setText(value);
        setEditing(false);
    }

    private void save() {
        CharSequence text = binding.lockedInput.getText();
        String newValue = text == null ? "" : text.toString().trim();
        if (saveListener == null || saveListener.onSave(this, newValue)) {
            value = newValue;
            showValue();
            setEditing(false);
        }
    }

    private void applyMode() {
        binding.lockedReadGroup.setVisibility(editing ? View.GONE : View.VISIBLE);
        binding.lockedEditGroup.setVisibility(editing ? View.VISIBLE : View.GONE);
        if (editing) {
            setStrokeColor(MaterialColors.getColor(this,
                    androidx.appcompat.R.attr.colorPrimary));
            setStrokeWidth(Math.round(EDIT_STROKE_DP * getResources().getDisplayMetrics().density));
        } else {
            setStrokeWidth(0);
        }
    }

    @Override
    protected void dispatchSaveInstanceState(@NonNull SparseArray<Parcelable> container) {
        dispatchFreezeSelfOnly(container);
    }

    @Override
    protected void dispatchRestoreInstanceState(@NonNull SparseArray<Parcelable> container) {
        dispatchThawSelfOnly(container);
    }

    @Nullable
    @Override
    protected Parcelable onSaveInstanceState() {
        SavedState state = new SavedState(super.onSaveInstanceState());
        state.value = value;
        state.editing = editing;
        CharSequence typed = binding.lockedInput.getText();
        state.draft = typed == null ? "" : typed.toString();
        return state;
    }

    @Override
    protected void onRestoreInstanceState(@Nullable Parcelable state) {
        if (!(state instanceof SavedState)) {
            super.onRestoreInstanceState(state);
            return;
        }
        SavedState saved = (SavedState) state;
        super.onRestoreInstanceState(saved.getSuperState());
        editing = false;
        applyValue(saved.value);
        setEditing(saved.editing);
        if (saved.editing) {
            binding.lockedInput.setText(saved.draft);
            binding.lockedInput.setSelection(binding.lockedInput.length());
        }
    }

    static final class SavedState extends BaseSavedState {
        private String value = "";
        private boolean editing;
        private String draft = "";

        SavedState(@Nullable Parcelable superState) {
            super(superState);
        }

        private SavedState(Parcel in) {
            super(in);
            value = in.readString();
            editing = in.readInt() != 0;
            draft = in.readString();
        }

        @Override
        public void writeToParcel(@NonNull Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeString(value);
            out.writeInt(editing ? 1 : 0);
            out.writeString(draft);
        }

        public static final Creator<SavedState> CREATOR = new Creator<SavedState>() {
            @Override
            public SavedState createFromParcel(Parcel in) {
                return new SavedState(in);
            }

            @Override
            public SavedState[] newArray(int size) {
                return new SavedState[size];
            }
        };
    }
}
