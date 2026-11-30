package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.ImageViewCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewSettingsRowBinding;

/**
 * A tappable settings card: an icon in a circle, a title, a summary and an optional warning tag on
 * the end (for example "2 low").
 */
public class SettingsRowView extends MaterialCardView {

    private final ViewSettingsRowBinding binding;

    /**
     * Creates the row in code.
     *
     * @param context the view context
     */
    public SettingsRowView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the row from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public SettingsRowView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, R.attr.settingsRowStyle);
    }

    /**
     * Creates the row from XML with an explicit default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public SettingsRowView(@NonNull Context context, @Nullable AttributeSet attrs,
            int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        binding = ViewSettingsRowBinding.inflate(LayoutInflater.from(context), this);
        setClickable(true);
        setFocusable(true);
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.SettingsRowView,
                defStyleAttr, 0);
        try {
            binding.settingsRowIcon.setImageDrawable(a.getDrawable(R.styleable.SettingsRowView_rowIcon));
            binding.settingsRowTitle.setText(a.getText(R.styleable.SettingsRowView_rowTitle));
            setSummary(a.getText(R.styleable.SettingsRowView_rowSummary));
            setDestructive(a.getBoolean(R.styleable.SettingsRowView_rowDestructive, false));
        } finally {
            a.recycle();
        }
    }

    /**
     * Sets the line under the title; null or empty hides it.
     *
     * @param summary the summary text
     */
    public void setSummary(@Nullable CharSequence summary) {
        binding.settingsRowSummary.setText(summary);
        binding.settingsRowSummary.setVisibility(isEmpty(summary) ? View.GONE : View.VISIBLE);
    }

    /**
     * Shows a warning tag at the end of the row; null or empty hides it.
     *
     * @param status the tag text
     */
    public void setStatus(@Nullable CharSequence status) {
        binding.settingsRowStatus.setText(status);
        binding.settingsRowStatus.setVisibility(isEmpty(status) ? View.GONE : View.VISIBLE);
    }

    /**
     * Shows the row in the error colors, for actions that cannot be undone such as signing out
     * or deleting an account.
     *
     * @param destructive true for the error look
     */
    public void setDestructive(boolean destructive) {
        binding.settingsRowIcon.setBackgroundResource(destructive
                ? R.drawable.bg_owner_icon_circle_error : R.drawable.bg_owner_icon_circle);
        ImageViewCompat.setImageTintList(binding.settingsRowIcon, ColorStateList.valueOf(
                MaterialColors.getColor(this, destructive
                        ? androidx.appcompat.R.attr.colorError
                        : com.google.android.material.R.attr.colorOnSecondaryContainer)));
        binding.settingsRowTitle.setTextColor(MaterialColors.getColor(this, destructive
                ? androidx.appcompat.R.attr.colorError
                : com.google.android.material.R.attr.colorOnSurface));
    }

    private static boolean isEmpty(@Nullable CharSequence text) {
        return text == null || text.length() == 0;
    }
}
