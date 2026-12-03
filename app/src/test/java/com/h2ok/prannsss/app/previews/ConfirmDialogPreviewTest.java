package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.os.Looper;
import android.util.TypedValue;
import android.view.View;

import androidx.appcompat.app.AlertDialog;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Previews of the shared confirm dialog: a destructive question and the discard question. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class ConfirmDialogPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    @Test
    public void signOutLight() throws Exception {
        render("", "confirm_sign_out_light", false);
    }

    @Test
    public void signOutDark() throws Exception {
        render("+night", "confirm_sign_out_dark", false);
    }

    @Test
    public void discardLight() throws Exception {
        render("", "confirm_discard_light", true);
    }

    @Test
    public void discardDark() throws Exception {
        render("+night", "confirm_discard_dark", true);
    }

    private void render(String qualifiers, String name, boolean discard) throws Exception {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        AlertDialog dialog = discard
                ? ConfirmDialog.confirmDiscard(activity, () -> { })
                : ConfirmDialog.with(activity)
                        .action(R.string.confirm_action_sign_out)
                        .message(R.string.buyer_profile_sign_out_message)
                        .confirmLabel(R.string.action_sign_out)
                        .destructive(true)
                        .onConfirm(() -> { })
                        .show();
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1));
        View decor = dialog.getWindow().getDecorView();
        int width = activity.getResources().getDisplayMetrics().widthPixels;
        int pad = width / 12;
        // The dialog window is as wide as the screen minus its margins; draw it on the scrim.
        decor.measure(View.MeasureSpec.makeMeasureSpec(width - 2 * pad, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.AT_MOST));
        decor.layout(0, 0, decor.getMeasuredWidth(), decor.getMeasuredHeight());
        int height = decor.getMeasuredHeight();
        assertTrue(PreviewRenderer.render(decor, decor.getMeasuredWidth(), height,
                themeColor(activity, com.google.android.material.R.attr.colorSurfaceContainerHigh),
                name).exists());
    }

    private static int themeColor(Context context, int attr) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attr, value, true);
        return value.data;
    }
}
