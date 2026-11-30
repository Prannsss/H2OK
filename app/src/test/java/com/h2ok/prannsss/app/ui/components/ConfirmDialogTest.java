package com.h2ok.prannsss.app.ui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.Looper;
import android.util.TypedValue;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.h2ok.prannsss.app.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.concurrent.atomic.AtomicInteger;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ConfirmDialogTest {

    private static Activity activity() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        return activity;
    }

    private static AlertDialog show(Activity activity, boolean destructive,
            AtomicInteger confirmed, AtomicInteger cancelled) {
        AlertDialog dialog = ConfirmDialog.with(activity)
                .action(R.string.confirm_action_sign_out)
                .message(R.string.buyer_profile_sign_out_message)
                .confirmLabel(R.string.action_sign_out)
                .destructive(destructive)
                .onConfirm(confirmed::incrementAndGet)
                .onCancel(cancelled::incrementAndGet)
                .show();
        idle();
        return dialog;
    }

    private static void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void asksAreYouSureAndConfirms() {
        AtomicInteger confirmed = new AtomicInteger();
        AtomicInteger cancelled = new AtomicInteger();
        AlertDialog dialog = show(activity(), true, confirmed, cancelled);

        assertTrue(dialog.isShowing());
        TextView title = dialog.findViewById(androidx.appcompat.R.id.alertTitle);
        assertEquals("Are you sure you want to sign out?", title.getText().toString());
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        idle();
        assertEquals(1, confirmed.get());
        assertEquals(0, cancelled.get());
    }

    @Test
    public void cancelButtonCancels() {
        AtomicInteger confirmed = new AtomicInteger();
        AtomicInteger cancelled = new AtomicInteger();
        AlertDialog dialog = show(activity(), false, confirmed, cancelled);

        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        idle();

        assertEquals(0, confirmed.get());
        assertEquals(1, cancelled.get());
    }

    @Test
    public void backKeyCancelsToo() {
        AtomicInteger confirmed = new AtomicInteger();
        AtomicInteger cancelled = new AtomicInteger();
        AlertDialog dialog = show(activity(), false, confirmed, cancelled);

        dialog.cancel();
        idle();

        assertEquals(0, confirmed.get());
        assertEquals(1, cancelled.get());
    }

    @Test
    public void destructiveConfirmButtonUsesTheErrorColor() {
        Activity activity = activity();
        AlertDialog destructive = show(activity, true, new AtomicInteger(), new AtomicInteger());
        AlertDialog plain = show(activity, false, new AtomicInteger(), new AtomicInteger());

        TypedValue error = new TypedValue();
        activity.getTheme().resolveAttribute(androidx.appcompat.R.attr.colorError, error, true);
        assertEquals(error.data,
                destructive.getButton(AlertDialog.BUTTON_POSITIVE).getCurrentTextColor());
        assertNotEquals(error.data,
                plain.getButton(AlertDialog.BUTTON_POSITIVE).getCurrentTextColor());
    }

    @Test
    public void discardDialogUsesKeepEditingAndDiscard() {
        AtomicInteger discarded = new AtomicInteger();
        AlertDialog dialog = ConfirmDialog.confirmDiscard(activity(), discarded::incrementAndGet);
        idle();

        assertEquals("Discard", dialog.getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
        assertEquals("Keep editing",
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).getText().toString());
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        idle();
        assertEquals(0, discarded.get());
        assertFalse(dialog.isShowing());
    }
}
