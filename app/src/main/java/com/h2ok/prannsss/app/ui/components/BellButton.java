package com.h2ok.prannsss.app.ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.PluralsRes;
import androidx.annotation.StringRes;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ViewBellButtonBinding;

/**
 * The notification bell with a count badge. The badge shows the unread count (9+ when there are many)
 * and disappears at zero. The whole 48dp button is the tap target.
 */
public class BellButton extends FrameLayout {

    private static final int MAX_SHOWN = 9;

    private final ViewBellButtonBinding binding;
    private int unreadCount;
    @StringRes
    private int noneDescription = R.string.bell_description;
    @PluralsRes
    private int countDescription = R.plurals.bell_description_unread;

    /**
     * Creates the button.
     *
     * @param context the view context
     */
    public BellButton(@NonNull Context context) {
        this(context, null);
    }

    /**
     * Creates the button from XML.
     *
     * @param context the view context
     * @param attrs the XML attributes, may be null
     */
    public BellButton(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        binding = ViewBellButtonBinding.inflate(LayoutInflater.from(context), this);
        setClickable(true);
        setFocusable(true);
        TypedValue ripple = new TypedValue();
        if (context.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true)) {
            setBackgroundResource(ripple.resourceId);
        }
        render();
    }

    /**
     * Sets the number of unread notifications.
     *
     * @param count how many are unread; negative counts as 0
     */
    public void setUnreadCount(int count) {
        this.unreadCount = Math.max(0, count);
        render();
    }

    /**
     * Changes the spoken description, for a bell that is not about notifications.
     *
     * @param none the description at zero
     * @param withCount the description with a count, as a plural taking the count
     */
    public void setDescriptions(@StringRes int none, @PluralsRes int withCount) {
        this.noneDescription = none;
        this.countDescription = withCount;
        render();
    }

    /**
     * Returns the unread count shown.
     *
     * @return the count, 0 when the badge is hidden
     */
    public int getUnreadCount() {
        return unreadCount;
    }

    private void render() {
        if (unreadCount == 0) {
            binding.bellBadge.setVisibility(View.GONE);
            setContentDescription(getContext().getString(noneDescription));
            return;
        }
        binding.bellBadge.setText(unreadCount > MAX_SHOWN
                ? getContext().getString(R.string.bell_badge_overflow, MAX_SHOWN)
                : String.valueOf(unreadCount));
        binding.bellBadge.setVisibility(View.VISIBLE);
        setContentDescription(getResources().getQuantityString(countDescription,
                unreadCount, unreadCount));
    }
}
