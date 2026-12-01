package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.os.Bundle;
import android.os.Parcelable;
import android.text.Editable;
import android.text.InputType;
import android.text.Selection;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;

/**
 * The one field used everywhere a Philippine mobile number is typed (plan decision D10).
 *
 * <p>It shows a fixed {@code +63} prefix that cannot be erased (it is the layout's prefix text, not
 * part of what is typed), takes at most ten digits starting with 9 and adds spaces as you type, so
 * the text reads {@code 912 345 6789}. Typing {@code 0912...} or {@code 63912...}, or pasting
 * {@code 0912 345 6789}, {@code 63912...}, {@code +63 912...} or a number with dashes, gives the
 * same clean result. Backspace over a space removes the digit before it.
 *
 * <p>Use it in XML with {@code style="@style/Widget.H2OK.TextInputLayout"} and an
 * {@code android:hint}; give it an id so its state survives rotation. Read the value with
 * {@link #getE164OrNull()} (for example {@code +639123456789}) and show a saved number with
 * {@link #setNumber(PhoneNumber)}. The inner {@link android.widget.EditText} is available from
 * {@link #getEditText()} for focus, IME actions and dirty tracking.
 */
public class PhMobileField extends TextInputLayout {

    /** Called when the typed number becomes valid or stops being valid. */
    @FunctionalInterface
    public interface OnValidityChangedListener {
        /**
         * Called after the text changed so that its validity is different.
         *
         * @param valid true when the field now holds a complete valid number
         */
        void onValidityChanged(boolean valid);
    }

    private static final String COUNTRY_PREFIX = "+63";
    private static final int NATIONAL_LENGTH = 10;
    private static final int FIRST_GROUP = 3;
    private static final int SECOND_GROUP = 6;
    private static final char REQUIRED_FIRST_DIGIT = '9';
    private static final char SPACE = ' ';
    private static final String STATE_SUPER = "super";
    private static final String STATE_DIGITS = "digits";

    private final TextInputEditText input;
    private boolean updating;
    private boolean removedSpace;
    private boolean valid;
    @Nullable
    private OnValidityChangedListener validityListener;

    /**
     * Creates the field in code.
     *
     * @param context the context
     */
    public PhMobileField(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the field from XML.
     *
     * @param context the context
     * @param attrs the attributes, may be null
     */
    public PhMobileField(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.textInputStyle);
    }

    /**
     * Creates the field from XML with a style attribute.
     *
     * @param context the context
     * @param attrs the attributes, may be null
     * @param defStyleAttr the default style attribute
     */
    public PhMobileField(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setPrefixText(COUNTRY_PREFIX);
        input = new TextInputEditText(getContext());
        input.setInputType(InputType.TYPE_CLASS_PHONE);
        input.setSingleLine(true);
        input.setImportantForAutofill(IMPORTANT_FOR_AUTOFILL_NO);
        addView(input, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        input.addTextChangedListener(new Formatter());
    }

    /**
     * Returns the number as a validated value.
     *
     * @return the number, or null while it is empty or incomplete
     */
    @Nullable
    public PhoneNumber getNumberOrNull() {
        String digits = digitsOf(input.getText());
        return digits.length() == NATIONAL_LENGTH ? PhoneNumber.parseFlexible(COUNTRY_PREFIX + digits) : null;
    }

    /**
     * Returns the number in E.164 form.
     *
     * @return for example {@code +639123456789}, or null while the field is empty or incomplete
     */
    @Nullable
    public String getE164OrNull() {
        PhoneNumber number = getNumberOrNull();
        return number == null ? null : number.e164();
    }

    /**
     * Returns what was typed in a form the view models accept: the E.164 number when complete,
     * {@code +63} and the digits so far when incomplete, or an empty string when nothing was typed.
     *
     * @return the typed text, never null
     */
    @NonNull
    public String getTypedText() {
        String digits = getDigits();
        return digits.isEmpty() ? "" : COUNTRY_PREFIX + digits;
    }

    /**
     * Shows a number, replacing what was typed.
     *
     * @param number the number, or null to clear the field
     */
    public void setNumber(@Nullable PhoneNumber number) {
        input.setText(number == null ? "" : groupDigits(number.nationalDigits()));
        input.setSelection(input.length());
    }

    /**
     * Returns the ten (or fewer) national digits typed so far, without spaces.
     *
     * @return digits such as {@code 9123456}, never null
     */
    @NonNull
    public String getDigits() {
        return digitsOf(input.getText());
    }

    /**
     * Tells whether the field holds a complete number.
     *
     * @return true when ten digits starting with 9 are typed
     */
    public boolean isValid() {
        return valid;
    }

    /**
     * Sets the listener told when validity changes.
     *
     * @param listener the listener, or null to remove it
     */
    public void setOnValidityChangedListener(@Nullable OnValidityChangedListener listener) {
        this.validityListener = listener;
    }

    /**
     * Shows or clears an error under the field.
     *
     * @param text the error, or null to clear it
     */
    public void setErrorText(@Nullable CharSequence text) {
        setError(text);
    }

    /**
     * Shows the standard error when the field is incomplete, or clears it when it is fine.
     *
     * @param required true when an empty field is also an error
     * @return true when the field is acceptable
     */
    public boolean validate(boolean required) {
        boolean empty = input.length() == 0;
        if (valid || (empty && !required)) {
            setError(null);
            return true;
        }
        setError(getContext().getString(empty ? R.string.ph_mobile_required : R.string.ph_mobile_invalid));
        return false;
    }

    /**
     * Turns raw typed or pasted text into at most ten national digits starting with 9. Leading
     * digits that cannot start a mobile number (for example the 0 of {@code 0912} or the 63 of
     * {@code 63912}) are dropped.
     *
     * @param raw the raw text
     * @return the national digits, possibly empty
     */
    @NonNull
    static String cleanDigits(@Nullable CharSequence raw) {
        StringBuilder out = new StringBuilder(NATIONAL_LENGTH);
        if (raw == null) {
            return "";
        }
        for (int i = 0; i < raw.length() && out.length() < NATIONAL_LENGTH; i++) {
            char c = raw.charAt(i);
            if (c < '0' || c > '9') {
                continue;
            }
            if (out.length() == 0 && c != REQUIRED_FIRST_DIGIT) {
                continue;
            }
            out.append(c);
        }
        return out.toString();
    }

    private static String digitsOf(@Nullable CharSequence text) {
        return cleanDigits(text);
    }

    private static String groupDigits(String digits) {
        StringBuilder out = new StringBuilder(digits.length() + 2);
        for (int i = 0; i < digits.length(); i++) {
            if (i == FIRST_GROUP || i == SECOND_GROUP) {
                out.append(SPACE);
            }
            out.append(digits.charAt(i));
        }
        return out.toString();
    }

    private void refreshValidity() {
        boolean now = getNumberOrNull() != null;
        if (now) {
            setError(null);
        }
        if (now != valid) {
            valid = now;
            if (validityListener != null) {
                validityListener.onValidityChanged(now);
            }
        }
    }

    @Nullable
    @Override
    public Parcelable onSaveInstanceState() {
        Bundle state = new Bundle();
        state.putParcelable(STATE_SUPER, super.onSaveInstanceState());
        state.putString(STATE_DIGITS, getDigits());
        return state;
    }

    @Override
    protected void onRestoreInstanceState(@Nullable Parcelable state) {
        if (!(state instanceof Bundle)) {
            super.onRestoreInstanceState(state);
            return;
        }
        Bundle bundle = (Bundle) state;
        super.onRestoreInstanceState(bundle.getParcelable(STATE_SUPER));
        String digits = bundle.getString(STATE_DIGITS, "");
        input.setText(groupDigits(cleanDigits(digits)));
        input.setSelection(input.length());
    }

    /**
     * Re-formats the text after every change and keeps the cursor next to the same digit. Typing
     * into a full number is ignored.
     */
    private final class Formatter implements TextWatcher {

        private String previousText = "";
        private int changeStart;
        private boolean pureInsertion;

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            if (updating) {
                return;
            }
            removedSpace = count == 1 && after == 0 && s.charAt(start) == SPACE;
            previousText = s.toString();
            changeStart = start;
            pureInsertion = count == 0 && after > 0;
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
            // Handled in afterTextChanged.
        }

        @Override
        public void afterTextChanged(Editable editable) {
            if (updating) {
                return;
            }
            updating = true;
            try {
                reformat(editable);
            } finally {
                updating = false;
            }
            refreshValidity();
        }

        private void reformat(Editable editable) {
            if (pureInsertion && cleanDigits(previousText).length() == NATIONAL_LENGTH) {
                pureInsertion = false;
                removedSpace = false;
                editable.replace(0, editable.length(), previousText);
                Selection.setSelection(editable, Math.min(changeStart, editable.length()));
                return;
            }
            int cursor = Selection.getSelectionStart(editable);
            if (cursor < 0) {
                cursor = editable.length();
            }
            String digits = cleanDigits(editable);
            int digitsBeforeCursor = Math.min(cleanDigits(editable.subSequence(0, cursor)).length(),
                    digits.length());
            if (removedSpace && digitsBeforeCursor > 0) {
                digits = digits.substring(0, digitsBeforeCursor - 1) + digits.substring(digitsBeforeCursor);
                digitsBeforeCursor--;
            }
            removedSpace = false;
            String formatted = groupDigits(digits);
            if (!formatted.contentEquals(editable)) {
                editable.replace(0, editable.length(), formatted);
            }
            Selection.setSelection(editable, positionAfterDigits(formatted, digitsBeforeCursor));
        }

        private int positionAfterDigits(String formatted, int digitCount) {
            if (digitCount <= 0) {
                return 0;
            }
            int seen = 0;
            for (int i = 0; i < formatted.length(); i++) {
                if (formatted.charAt(i) != SPACE) {
                    seen++;
                    if (seen == digitCount) {
                        return i + 1;
                    }
                }
            }
            return formatted.length();
        }
    }
}
