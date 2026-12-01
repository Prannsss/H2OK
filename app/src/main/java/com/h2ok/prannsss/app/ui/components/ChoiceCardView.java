package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewChoiceCardBinding;

import java.util.Objects;

/**
 * A whole-card radio choice with a title and an optional second line, for address and payment
 * pickers. The card draws a primary outline while checked; the owner of the list unchecks the others.
 */
public class ChoiceCardView extends MaterialCardView {

    private static final float DISABLED_ALPHA = 0.6f;

    private final ViewChoiceCardBinding binding;

    /**
     * Creates a card.
     *
     * @param context the view context
     */
    public ChoiceCardView(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates a card from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public ChoiceCardView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, com.google.android.material.R.attr.materialCardViewStyle);
    }

    /**
     * Creates a card from XML with a default style.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     * @param defStyleAttr theme attribute holding the default style
     */
    public ChoiceCardView(@NonNull Context context, @Nullable AttributeSet attrs, @AttrRes int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        binding = ViewChoiceCardBinding.inflate(LayoutInflater.from(context), this);
        setCheckable(true);
        setClickable(true);
        setFocusable(true);
        setCheckedIcon(null);
        setStrokeColor(context.getColorStateList(R.color.choice_card_stroke));
        setStrokeWidth(getResources().getDimensionPixelSize(R.dimen.choice_card_stroke));
    }

    /**
     * Fills the card.
     *
     * @param title the first line
     * @param subtitle the second line, or null for none
     * @param checked true for the chosen card
     * @param enabled false greys the card out and ignores taps
     * @param subtitleIsError true to draw the second line as an error
     */
    public void setContent(@NonNull CharSequence title, @Nullable CharSequence subtitle, boolean checked,
            boolean enabled, boolean subtitleIsError) {
        binding.choiceTitle.setText(Objects.requireNonNull(title, "title"));
        boolean hasSubtitle = subtitle != null && subtitle.length() > 0;
        binding.choiceSubtitle.setText(subtitle);
        binding.choiceSubtitle.setVisibility(hasSubtitle ? VISIBLE : GONE);
        binding.choiceSubtitle.setTextColor(MaterialColors.getColor(this, subtitleIsError
                ? androidx.appcompat.R.attr.colorError
                : com.google.android.material.R.attr.colorOnSurfaceVariant));
        binding.choiceRadio.setChecked(checked);
        setChecked(checked);
        setEnabled(enabled);
        binding.choiceRadio.setEnabled(enabled);
        setAlpha(enabled ? 1f : DISABLED_ALPHA);
        setContentDescription(hasSubtitle ? title + ", " + subtitle : title);
    }

    @Override
    public void toggle() {
        // The list that owns the cards decides what is checked; a tap never unchecks by itself.
    }
}
