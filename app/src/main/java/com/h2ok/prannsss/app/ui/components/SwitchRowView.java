package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewSwitchRowBinding;

/**
 * A settings card with an on/off switch: an optional icon in a circle, a title, a summary and the
 * switch. Tapping anywhere on the card flips the switch. A disabled row is dimmed and ignores taps,
 * but still shows its state.
 */
public class SwitchRowView extends MaterialCardView {

    /** Hears when the person flips the switch (not when the app sets it with {@link #setSwitchChecked}). */
    @FunctionalInterface
    public interface OnSwitchChangeListener {

        /**
         * Called after the person flipped the switch.
         *
         * @param row the row
         * @param checked the new state
         */
        void onSwitchChanged(@NonNull SwitchRowView row, boolean checked);
    }

    private static final float DISABLED_ALPHA = 0.38f;

    private final ViewSwitchRowBinding binding;
    @Nullable
    private OnSwitchChangeListener listener;

    /**
     * Creates the row in code.
     *
     * @param context the view context
     */
    public SwitchRowView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the row from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public SwitchRowView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, R.attr.settingsRowStyle);
    }

    /**
     * Creates the row from XML with an explicit default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public SwitchRowView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        binding = ViewSwitchRowBinding.inflate(LayoutInflater.from(context), this);
        setClickable(true);
        setFocusable(true);
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.SwitchRowView, defStyleAttr, 0);
        try {
            setIcon(a.getDrawable(R.styleable.SwitchRowView_rowIcon));
            setTitle(a.getText(R.styleable.SwitchRowView_rowTitle));
            setSummary(a.getText(R.styleable.SwitchRowView_rowSummary));
        } finally {
            a.recycle();
        }
        binding.switchRowSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (listener != null) {
                listener.onSwitchChanged(this, checked);
            }
        });
        super.setOnClickListener(v -> {
            if (isEnabled()) {
                binding.switchRowSwitch.toggle();
            }
        });
    }

    /**
     * Sets the icon shown in a circle before the title; null hides it.
     *
     * @param icon the icon
     */
    public void setIcon(@Nullable Drawable icon) {
        binding.switchRowIcon.setImageDrawable(icon);
        boolean shown = icon != null;
        binding.switchRowIcon.setVisibility(shown ? View.VISIBLE : View.GONE);
        ViewGroup.MarginLayoutParams params =
                (ViewGroup.MarginLayoutParams) binding.switchRowTexts.getLayoutParams();
        params.setMarginStart(shown ? getResources().getDimensionPixelSize(R.dimen.space_lg) : 0);
        binding.switchRowTexts.setLayoutParams(params);
    }

    /**
     * Sets the title and the switch's accessibility label.
     *
     * @param title the title text
     */
    public void setTitle(@Nullable CharSequence title) {
        binding.switchRowTitle.setText(title);
        binding.switchRowSwitch.setContentDescription(title);
    }

    /**
     * Sets the line under the title; null or empty hides it.
     *
     * @param summary the summary text
     */
    public void setSummary(@Nullable CharSequence summary) {
        binding.switchRowSummary.setText(summary);
        binding.switchRowSummary.setVisibility(summary == null || summary.length() == 0
                ? View.GONE : View.VISIBLE);
    }

    /**
     * Sets the switch state without telling the listener.
     *
     * @param checked the new state
     */
    public void setSwitchChecked(boolean checked) {
        if (binding.switchRowSwitch.isChecked() == checked) {
            return;
        }
        OnSwitchChangeListener held = listener;
        listener = null;
        binding.switchRowSwitch.setChecked(checked);
        listener = held;
    }

    /**
     * Returns the switch state.
     *
     * @return true when on
     */
    public boolean isSwitchChecked() {
        return binding.switchRowSwitch.isChecked();
    }

    /**
     * Sets who hears the person flip the switch.
     *
     * @param listener the listener, or null for none
     */
    public void setOnSwitchChangeListener(@Nullable OnSwitchChangeListener listener) {
        this.listener = listener;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        binding.switchRowSwitch.setEnabled(enabled);
        binding.switchRowContent.setAlpha(enabled ? 1f : DISABLED_ALPHA);
    }
}
