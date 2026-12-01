package com.h2ok.prannsss.app.ui.buyer;

import android.content.Context;
import android.os.Bundle;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewProfileMobileFieldBinding;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

/**
 * "Locked until Edit" mobile number card for the buyer Profile. Read mode shows the number with
 * its spacing; edit mode shows the shared {@code PhMobileField} (fixed +63 prefix) with Cancel and
 * Save.
 */
public class ProfileMobileFieldView extends MaterialCardView {

    /** Called when Save is tapped. */
    @FunctionalInterface
    public interface OnSaveListener {
        /**
         * Called when Save is tapped.
         *
         * @param view the field being saved
         * @param mobile the full number such as {@code +639123456789}, the {@code +63} digits typed
         *     so far when incomplete, or empty when nothing was typed
         * @return true to accept the value and leave edit mode; false to stay in edit mode
         */
        boolean onSave(@NonNull ProfileMobileFieldView view, @NonNull String mobile);
    }

    private static final int EDIT_STROKE_DP = 2;
    private static final String STATE_SUPER = "super";
    private static final String STATE_EDITING = "editing";
    private static final String STATE_VALUE = "value";
    private static final String COUNTRY_PREFIX = "+63";

    private final ViewProfileMobileFieldBinding binding;
    @Nullable
    private PhoneNumber value;
    private boolean editing;
    @Nullable
    private OnSaveListener saveListener;

    /**
     * Creates the field in code.
     *
     * @param context the view context
     */
    public ProfileMobileFieldView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the field from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public ProfileMobileFieldView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs, com.google.android.material.R.attr.materialCardViewStyle);
        binding = ViewProfileMobileFieldBinding.inflate(LayoutInflater.from(context), this);
        binding.mobileEditButton.setOnClickListener(v -> setEditing(true));
        binding.mobileCancelButton.setOnClickListener(v -> cancel());
        binding.mobileSaveButton.setOnClickListener(v -> save());
        applyValue();
        applyMode();
    }

    /**
     * Sets the saved number.
     *
     * @param number the number, or null when none is saved
     */
    public void setValue(@Nullable PhoneNumber number) {
        value = number;
        applyValue();
        if (editing) {
            binding.mobileInput.setNumber(number);
        }
    }

    /**
     * Sets what runs when Save is tapped.
     *
     * @param listener the listener, or null to always accept
     */
    public void setOnSaveListener(@Nullable OnSaveListener listener) {
        this.saveListener = listener;
    }

    /** Returns true while the field is in edit mode. */
    public boolean isEditing() {
        return editing;
    }

    /**
     * Shows or clears an error under the field.
     *
     * @param error the message, or null to clear
     */
    public void setError(@Nullable CharSequence error) {
        binding.mobileInput.setErrorText(error);
    }

    /**
     * Tells whether the typed digits differ from the saved number while editing.
     *
     * @return true when leaving edit mode now would lose typed digits
     */
    public boolean isDirty() {
        if (!editing) {
            return false;
        }
        String saved = value == null ? "" : value.nationalDigits();
        return !saved.equals(binding.mobileInput.getDigits());
    }

    private void setEditing(boolean edit) {
        if (editing == edit) {
            return;
        }
        editing = edit;
        if (edit) {
            binding.mobileInput.setNumber(value);
        }
        setError(null);
        applyMode();
        if (edit) {
            binding.mobileInput.requestFocus();
        }
    }

    private void cancel() {
        if (isDirty()) {
            ConfirmDialog.confirmDiscard(getContext(), () -> setEditing(false));
        } else {
            setEditing(false);
        }
    }

    private void save() {
        String digits = binding.mobileInput.getDigits();
        String typed = digits.isEmpty() ? "" : COUNTRY_PREFIX + digits;
        String full = binding.mobileInput.getE164OrNull();
        if (saveListener == null || saveListener.onSave(this, full != null ? full : typed)) {
            PhoneNumber saved = binding.mobileInput.getNumberOrNull();
            if (saved != null) {
                value = saved;
            }
            applyValue();
            setEditing(false);
        }
    }

    private void applyValue() {
        binding.mobileValue.setText(value == null
                ? getContext().getString(R.string.locked_field_not_set) : value.display());
    }

    private void applyMode() {
        binding.mobileReadGroup.setVisibility(editing ? View.GONE : View.VISIBLE);
        binding.mobileEditGroup.setVisibility(editing ? View.VISIBLE : View.GONE);
        if (editing) {
            setStrokeColor(MaterialColors.getColor(this, androidx.appcompat.R.attr.colorPrimary));
            setStrokeWidth(Math.round(EDIT_STROKE_DP * getResources().getDisplayMetrics().density));
        } else {
            setStrokeWidth(0);
        }
    }

    @Nullable
    @Override
    protected Parcelable onSaveInstanceState() {
        Bundle state = new Bundle();
        state.putParcelable(STATE_SUPER, super.onSaveInstanceState());
        state.putBoolean(STATE_EDITING, editing);
        state.putString(STATE_VALUE, value == null ? null : value.e164());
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
        String saved = bundle.getString(STATE_VALUE);
        value = saved == null ? null : PhoneNumber.parseFlexible(saved);
        applyValue();
        editing = bundle.getBoolean(STATE_EDITING);
        applyMode();
    }
}
