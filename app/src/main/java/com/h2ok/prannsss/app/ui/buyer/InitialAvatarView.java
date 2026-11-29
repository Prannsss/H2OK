package com.h2ok.prannsss.app.ui.buyer;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.textview.MaterialTextView;
import com.h2ok.prannsss.app.R;

import java.util.Locale;

/**
 * A circle showing the first letter of a name, in primary container colors. Give it a square size
 * in the layout, for example 96dp.
 */
public class InitialAvatarView extends MaterialTextView {

    private static final String FALLBACK_INITIAL = "?";

    /**
     * Creates an avatar in code.
     *
     * @param context the view context
     */
    public InitialAvatarView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates an avatar from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public InitialAvatarView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, android.R.attr.textViewStyle);
    }

    /**
     * Creates an avatar from XML with an explicit default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public InitialAvatarView(@NonNull Context context, @Nullable AttributeSet attrs,
            int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setGravity(Gravity.CENTER);
        setMaxLines(1);
        setTextAppearance(R.style.TextAppearance_H2OK_HeadlineMedium_Emphasized);
        setTextColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnPrimaryContainer));
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimaryContainer));
        setBackground(circle);
        setName(null);
    }

    /**
     * Shows the first letter of a name.
     *
     * @param name the full name, or null/blank to show a question mark
     */
    public void setName(@Nullable String name) {
        String initial = FALLBACK_INITIAL;
        if (name != null && !name.trim().isEmpty()) {
            String trimmed = name.trim();
            initial = new String(Character.toChars(trimmed.codePointAt(0)))
                    .toUpperCase(Locale.getDefault());
        }
        setText(initial);
        setContentDescription(getContext().getString(
                R.string.buyer_profile_avatar_description, initial));
    }
}
