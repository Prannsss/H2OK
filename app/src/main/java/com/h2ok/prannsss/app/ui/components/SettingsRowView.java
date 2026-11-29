package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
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

    private static boolean isEmpty(@Nullable CharSequence text) {
        return text == null || text.length() == 0;
    }
}
