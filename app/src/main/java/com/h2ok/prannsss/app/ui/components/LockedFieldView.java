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
import android.widget.EditText;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.Money;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ViewLockedFieldBinding;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import java.util.Objects;

/**
 * "Locked until Edit" profile field. Read mode shows label, value, a lock and an Edit button; edit
 * mode shows an outlined text field with Cancel and Save and a 2dp primary stroke on the card.
 *
 * <p>Two input modes reuse the shared fields: {@code fieldInputType="money"} edits with an
 * {@link AmountField} (peso prefix, commas as you type) and {@code "mobile"} with a
 * {@link PhMobileField} (+63 prefix, spaced digits). The value shown in read mode stays the text
 * the screen sets, such as {@code ₱1,250.00} or {@code +63 912 345 6789}, and the text given to
 * {@link OnSaveListener} is in the same shape, so the view model can parse it.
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
    private static final int INPUT_MONEY = 6;
    private static final int INPUT_MOBILE = 7;
    private static final String COUNTRY_PREFIX = "+63";

    /** Which editor the edit mode uses. */
    private enum Editor {
        TEXT, MONEY, MOBILE
    }

    private final ViewLockedFieldBinding binding;
    private CharSequence label = "";
    private String value = "";
    private CharSequence emptyText = "";
    private boolean editing;
    private Editor editor = Editor.TEXT;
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
                int declared = a.getInt(R.styleable.LockedFieldView_fieldInputType, 0);
                editor = toEditor(declared);
                inputType = toInputType(declared);
            } finally {
                a.recycle();
            }
        }
        binding.lockedInput.setInputType(inputType);
        applyEditor();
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

    private static Editor toEditor(int enumValue) {
        switch (enumValue) {
            case INPUT_MONEY:
                return Editor.MONEY;
            case INPUT_MOBILE:
                return Editor.MOBILE;
            default:
                return Editor.TEXT;
        }
    }

    private void applyEditor() {
        binding.lockedInputLayout.setVisibility(editor == Editor.TEXT ? View.VISIBLE : View.GONE);
        binding.lockedAmountInput.setVisibility(editor == Editor.MONEY ? View.VISIBLE : View.GONE);
        binding.lockedMobileInput.setVisibility(editor == Editor.MOBILE ? View.VISIBLE : View.GONE);
    }

    @NonNull
    private EditText activeInput() {
        switch (editor) {
            case MONEY:
                return Objects.requireNonNull(binding.lockedAmountInput.getEditText());
            case MOBILE:
                return Objects.requireNonNull(binding.lockedMobileInput.getEditText());
            default:
                return binding.lockedInput;
        }
    }

    /** Puts a saved value into the active editor, the way each editor wants it. */
    private void seedEditor(@NonNull String saved) {
        switch (editor) {
            case MONEY:
                try {
                    binding.lockedAmountInput.setCentavos(Money.parse(saved));
                } catch (IllegalArgumentException e) {
                    // An empty or unreadable saved value simply starts the field empty.
                    binding.lockedAmountInput.clear();
                }
                break;
            case MOBILE:
                binding.lockedMobileInput.setNumber(PhoneNumber.parseFlexible(saved));
                break;
            default:
                binding.lockedInput.setText(saved);
                break;
        }
        EditText input = activeInput();
        input.setSelection(input.length());
    }

    /** Returns what is typed, in the same shape as a saved value (see the class comment). */
    @NonNull
    private String typedText() {
        switch (editor) {
            case MONEY: {
                CharSequence text = binding.lockedAmountInput.getEditText().getText();
                String amount = text == null ? "" : text.toString().trim();
                return amount.isEmpty() ? "" : PesoFormatter.PESO_SIGN + amount;
            }
            case MOBILE: {
                String digits = binding.lockedMobileInput.getDigits();
                if (digits.isEmpty()) {
                    return "";
                }
                PhoneNumber number = binding.lockedMobileInput.getNumberOrNull();
                return number != null ? number.display() : COUNTRY_PREFIX + digits;
            }
            default: {
                CharSequence text = binding.lockedInput.getText();
                return text == null ? "" : text.toString().trim();
            }
        }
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
            seedEditor(value);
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
            seedEditor(value);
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
        editor = Editor.TEXT;
        applyEditor();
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
        binding.lockedAmountInput.setErrorText(error);
        binding.lockedMobileInput.setErrorText(error);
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
        return !sameAsSaved(typedText());
    }

    private boolean sameAsSaved(@NonNull String typed) {
        if (editor == Editor.MONEY) {
            return amountOf(typed) == amountOf(value);
        }
        if (editor == Editor.MOBILE) {
            return normalizedDigits(typed).equals(normalizedDigits(value));
        }
        return value.equals(typed);
    }

    private static long amountOf(@NonNull String text) {
        try {
            return Money.parse(text);
        } catch (IllegalArgumentException e) {
            return -1L;
        }
    }

    @NonNull
    private static String normalizedDigits(@NonNull String text) {
        PhoneNumber number = PhoneNumber.parseFlexible(text);
        return number == null ? asciiDigitsOf(text) : number.nationalDigits();
    }

    /** Keeps only the digits 0-9 (a loop, not a regex: Android's regex engine differs from the JVM's). */
    @NonNull
    private static String asciiDigitsOf(@NonNull String text) {
        StringBuilder digits = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            }
        }
        return digits.toString();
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
        setEditing(false);
    }

    private void save() {
        String newValue = typedText();
        if (saveListener == null || saveListener.onSave(this, newValue)) {
            value = editor == Editor.MONEY && amountOf(newValue) >= 0
                    ? PesoFormatter.format(amountOf(newValue)) : newValue;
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
        CharSequence typed = activeInput().getText();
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
            EditText input = activeInput();
            input.setText(saved.draft);
            input.setSelection(input.length());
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
