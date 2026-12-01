package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.os.Bundle;
import android.os.Parcelable;
import android.text.Editable;
import android.text.InputType;
import android.text.Selection;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.util.AttributeSet;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.Money;
import com.h2ok.prannsss.app.core.PesoFormatter;

/**
 * The one field used everywhere a peso amount is typed (plan decision D11).
 *
 * <p>It shows a fixed peso prefix and formats as you type: comma groups are added, at most two
 * decimals are kept, and the amount cannot pass {@value #MAX_PESOS_TEXT} (nine whole-peso digits).
 * Letters, a minus sign and a second dot are ignored, and pasting {@code ₱1,250.5} works. Backspace
 * over a comma removes the digit before it. The cursor stays next to the same digit.
 *
 * <p>Use it in XML with {@code style="@style/Widget.H2OK.TextInputLayout"} and an
 * {@code android:hint}; give it an id so its state survives rotation. Read the value with
 * {@link #getCentavosOrNull()} and set one with {@link #setCentavos(long)}. The inner
 * {@link android.widget.EditText} is available from {@link #getEditText()} for focus and IME actions.
 */
public class AmountField extends TextInputLayout {

    /** Called whenever the typed amount changes. */
    @FunctionalInterface
    public interface OnAmountChangedListener {
        /**
         * Called after the text was formatted.
         *
         * @param centavos the amount, or null while the field is empty
         */
        void onAmountChanged(@Nullable Long centavos);
    }

    /** The largest amount a field accepts: 999,999,999.99 pesos. */
    public static final long MAX_CENTAVOS = 99_999_999_999L;

    static final String MAX_PESOS_TEXT = "999,999,999.99";

    private static final int MAX_WHOLE_DIGITS = 9;
    private static final int MAX_DECIMALS = 2;
    private static final int GROUP_SIZE = 3;
    private static final String ACCEPTED_CHARACTERS = "0123456789.,";
    private static final char DOT = '.';
    private static final char COMMA = ',';
    private static final String ZERO = "0";
    private static final String STATE_SUPER = "super";
    private static final String STATE_TEXT = "text";

    private final TextInputEditText input;
    private boolean updating;
    private boolean removedComma;
    @Nullable
    private OnAmountChangedListener changedListener;

    /**
     * Creates the field in code.
     *
     * @param context the context
     */
    public AmountField(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the field from XML.
     *
     * @param context the context
     * @param attrs the attributes, may be null
     */
    public AmountField(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.textInputStyle);
    }

    /**
     * Creates the field from XML with a style attribute.
     *
     * @param context the context
     * @param attrs the attributes, may be null
     * @param defStyleAttr the default style attribute
     */
    public AmountField(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setPrefixText(PesoFormatter.PESO_SIGN);
        input = new TextInputEditText(getContext());
        // The default decimal key listener would strip the commas this field adds, so accept them.
        input.setKeyListener(DigitsKeyListener.getInstance(ACCEPTED_CHARACTERS));
        input.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setSingleLine(true);
        input.setImportantForAutofill(IMPORTANT_FOR_AUTOFILL_NO);
        setPlaceholderText(getContext().getString(R.string.amount_field_placeholder));
        addView(input, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        input.addTextChangedListener(new Formatter());
    }

    /**
     * Returns the typed amount.
     *
     * @return centavos (0 is possible for {@code 0}), or null while the field is empty
     */
    @Nullable
    public Long getCentavosOrNull() {
        String text = input.getText() == null ? "" : input.getText().toString();
        if (text.endsWith(String.valueOf(DOT))) {
            text = text.substring(0, text.length() - 1);
        }
        if (text.isEmpty()) {
            return null;
        }
        return Money.parse(text);
    }

    /**
     * Shows an amount, replacing what was typed, with comma groups and two decimals.
     *
     * @param centavos the amount, from 0 to {@link #MAX_CENTAVOS}
     * @throws IllegalArgumentException if the amount is negative or too large
     */
    public void setCentavos(long centavos) {
        if (centavos < 0 || centavos > MAX_CENTAVOS) {
            throw new IllegalArgumentException("amount out of range: " + centavos);
        }
        input.setText(PesoFormatter.format(centavos).substring(PesoFormatter.PESO_SIGN.length()));
        input.setSelection(input.length());
    }

    /** Empties the field. */
    public void clear() {
        input.setText("");
    }

    /**
     * Sets the listener told after every change.
     *
     * @param listener the listener, or null to remove it
     */
    public void setOnAmountChangedListener(@Nullable OnAmountChangedListener listener) {
        this.changedListener = listener;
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
     * Keeps only digits and the first dot, at most nine whole digits and two decimals, drops
     * leading zeros and adds the commas. Exposed for the tests.
     *
     * @param raw the raw text
     * @return the formatted text such as {@code 1,250.5}
     */
    @NonNull
    static String format(@NonNull CharSequence raw) {
        return new Cleaned(raw, raw.length(), false).formatted();
    }

    @Nullable
    @Override
    public Parcelable onSaveInstanceState() {
        Bundle state = new Bundle();
        state.putParcelable(STATE_SUPER, super.onSaveInstanceState());
        state.putString(STATE_TEXT, input.getText() == null ? "" : input.getText().toString());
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
        input.setText(format(bundle.getString(STATE_TEXT, "")));
        input.setSelection(input.length());
    }

    /** The typed text reduced to digits and one dot, with the cursor position kept. */
    private static final class Cleaned {
        private final StringBuilder text = new StringBuilder();
        private int cursor;
        private boolean hitLimit;

        Cleaned(CharSequence raw, int rawCursor, boolean dropDigitBeforeCursor) {
            boolean seenDot = false;
            int whole = 0;
            int decimals = 0;
            for (int i = 0; i < raw.length(); i++) {
                char c = raw.charAt(i);
                boolean keep = false;
                if (c >= '0' && c <= '9') {
                    if (!seenDot && whole < MAX_WHOLE_DIGITS) {
                        whole++;
                        keep = true;
                    } else if (seenDot && decimals < MAX_DECIMALS) {
                        decimals++;
                        keep = true;
                    } else {
                        hitLimit = true;
                    }
                } else if (c == DOT) {
                    if (seenDot) {
                        hitLimit = true;
                    } else {
                        seenDot = true;
                        keep = true;
                    }
                }
                if (keep) {
                    text.append(c);
                    if (i < rawCursor) {
                        cursor++;
                    }
                }
            }
            if (dropDigitBeforeCursor && cursor > 0) {
                text.deleteCharAt(cursor - 1);
                cursor--;
            }
            while (text.length() >= 2 && text.charAt(0) == '0' && text.charAt(1) != DOT) {
                text.deleteCharAt(0);
                if (cursor > 0) {
                    cursor--;
                }
            }
            if (text.length() > 0 && text.charAt(0) == DOT) {
                text.insert(0, ZERO);
                if (cursor > 0) {
                    cursor++;
                }
            }
        }

        String formatted() {
            int dot = text.indexOf(String.valueOf(DOT));
            String whole = dot < 0 ? text.toString() : text.substring(0, dot);
            String rest = dot < 0 ? "" : text.substring(dot);
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < whole.length(); i++) {
                if (i > 0 && (whole.length() - i) % GROUP_SIZE == 0) {
                    out.append(COMMA);
                }
                out.append(whole.charAt(i));
            }
            return out.append(rest).toString();
        }

        int formattedCursor(String formatted) {
            if (cursor <= 0) {
                return 0;
            }
            int seen = 0;
            for (int i = 0; i < formatted.length(); i++) {
                if (formatted.charAt(i) != COMMA) {
                    seen++;
                    if (seen == cursor) {
                        return i + 1;
                    }
                }
            }
            return formatted.length();
        }
    }

    /** Re-formats after every change; typing past a limit (nine whole digits, two decimals) is ignored. */
    private final class Formatter implements TextWatcher {

        private String previousText = "";
        private int changeStart;
        private boolean pureInsertion;

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            if (updating) {
                return;
            }
            removedComma = count == 1 && after == 0 && s.charAt(start) == COMMA;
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
                int selection = Selection.getSelectionStart(editable);
                Cleaned cleaned = new Cleaned(editable, selection < 0 ? editable.length() : selection,
                        removedComma);
                removedComma = false;
                if (pureInsertion && cleaned.hitLimit) {
                    pureInsertion = false;
                    editable.replace(0, editable.length(), previousText);
                    Selection.setSelection(editable, Math.min(changeStart, editable.length()));
                    return;
                }
                String formatted = cleaned.formatted();
                if (!formatted.contentEquals(editable)) {
                    editable.replace(0, editable.length(), formatted);
                }
                Selection.setSelection(editable, cleaned.formattedCursor(formatted));
            } finally {
                updating = false;
            }
            if (changedListener != null) {
                changedListener.onAmountChanged(safeAmount());
            }
        }

        @Nullable
        private Long safeAmount() {
            return getCentavosOrNull();
        }
    }
}
