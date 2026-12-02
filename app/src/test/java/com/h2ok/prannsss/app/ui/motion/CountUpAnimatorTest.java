package com.h2ok.prannsss.app.ui.motion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.view.ContextThemeWrapper;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.components.MoneyTextView;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Pattern;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class CountUpAnimatorTest {

    private static final Pattern PESO = Pattern.compile("^-?₱\\d{1,3}(,\\d{3})*\\.\\d{2}$");
    private static final String ONE_THOUSAND = "₱1,000.00";

    private Activity activity;

    @After
    public void restoreScale() {
        AnimatorScale.reset();
    }

    private <T extends TextView> T attach(Function<Context, T> factory) {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        AnimatorScale.set(activity, 1f);
        ContextThemeWrapper themed = new ContextThemeWrapper(activity, R.style.Theme_H2OK);
        T view = factory.apply(themed);
        FrameLayout root = new FrameLayout(themed);
        root.addView(view);
        activity.setContentView(root);
        Robolectric.flushForegroundThreadScheduler();
        return view;
    }

    /**
     * Steps the running count through {@code count} evenly spaced points of its duration and
     * returns the text seen at each one. Robolectric's paused clock cannot step a ValueAnimator
     * reliably, so the play time is set directly.
     */
    private static List<String> frames(TextView view, int count) {
        List<String> seen = new ArrayList<>();
        ValueAnimator animator = CountUpAnimator.runningAnimator(view);
        if (animator == null) {
            seen.add(view.getText().toString());
            return seen;
        }
        long duration = animator.getDuration();
        for (int i = 1; i <= count; i++) {
            animator.setCurrentPlayTime(duration * i / count);
            seen.add(view.getText().toString());
        }
        return seen;
    }

    @Test
    public void everyFrameIsAValidPesoStringAndEndsAtTheValue() {
        TextView view = attach(TextView::new);
        CountUpAnimator.animateMoney(view, 123456, false);
        assertEquals("₱1,234.56", view.getText().toString());
        CountUpAnimator.animateMoney(view, 9876543, true);
        assertEquals("TalkBack reads the final value at once", "₱98,765.43",
                view.getContentDescription().toString());
        List<String> seen = frames(view, 40);
        for (String text : seen) {
            assertTrue("valid peso text: " + text, PESO.matcher(text).matches());
        }
        assertEquals("₱98,765.43", view.getText().toString());
        assertTrue("passed through a middle value", seen.stream()
                .anyMatch(t -> !t.equals("₱1,234.56") && !t.equals("₱98,765.43")));
    }

    @Test
    public void countsDownAndHandlesNegative() {
        TextView view = attach(TextView::new);
        CountUpAnimator.animateMoney(view, 5000, false);
        CountUpAnimator.animateMoney(view, -3500, true);
        for (String text : frames(view, 40)) {
            assertTrue("valid peso text: " + text, PESO.matcher(text).matches());
        }
        assertEquals("-₱35.00", view.getText().toString());
    }

    @Test
    public void firstAnimatedShowStartsFromZero() {
        TextView view = attach(TextView::new);
        CountUpAnimator.animateMoney(view, 100000, true);
        assertEquals("\u20b10.00", view.getText().toString());
        List<String> seen = frames(view, 40);
        assertTrue("grows from zero: " + seen.get(0), !seen.get(0).equals(ONE_THOUSAND));
        assertEquals(ONE_THOUSAND, view.getText().toString());
    }

    @Test
    public void animationsOffJumpToTheEnd() {
        TextView view = attach(TextView::new);
        AnimatorScale.set(activity, 0f);
        CountUpAnimator.animateMoney(view, 250000, true);
        assertEquals("₱2,500.00", view.getText().toString());
        CountUpAnimator.animateCount(view, 42, true);
        assertEquals("42", view.getText().toString());
    }

    @Test
    public void countsWholeNumbers() {
        TextView view = attach(TextView::new);
        CountUpAnimator.animateCount(view, 0, false);
        CountUpAnimator.animateCount(view, 30, true);
        for (String text : frames(view, 40)) {
            assertTrue("whole number: " + text, text.matches("\\d+"));
        }
        assertEquals("30", view.getText().toString());
        assertEquals("30", view.getContentDescription().toString());
    }

    @Test
    public void detachingEndsAtTheFinalValue() {
        TextView view = attach(TextView::new);
        CountUpAnimator.animateMoney(view, 0, false);
        CountUpAnimator.animateMoney(view, 100000, true);
        CountUpAnimator.runningAnimator(view).setCurrentPlayTime(100);
        assertTrue(!view.getText().toString().equals(ONE_THOUSAND));
        ((FrameLayout) view.getParent()).removeView(view);
        assertEquals(ONE_THOUSAND, view.getText().toString());
    }

    @Test
    public void moneyTextViewIsDelegated() {
        MoneyTextView view = attach(MoneyTextView::new);
        CountUpAnimator.animateMoney(view, 100000, true);
        assertEquals("the target is set at once, the text counts", 100000, view.getAmount());
        assertTrue(PESO.matcher(view.getText()).matches());
        assertEquals("1,000 pesos", view.getContentDescription().toString());
        CountUpAnimator.animateMoney(view, 5000, false);
        assertEquals("\u20b150.00", view.getText().toString());
        assertEquals(5000, view.getAmount());
        assertTrue("the view keeps its own setting", !view.isAnimateChanges());
    }
}
