package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.gallery.ComponentGalleryActivity;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;

/** Stage 0 previews: component gallery (light/dark, phone size) and the launcher/splash icons. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w411dp-h891dp-xxhdpi")
public class DesignSystemPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    @Test
    public void galleryLight() throws Exception {
        renderGallery("", "stage0_gallery_light");
    }

    @Test
    public void galleryDark() throws Exception {
        renderGallery("+night", "stage0_gallery_dark");
    }

    @Test
    public void launcherIcons() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        Drawable icon = ContextCompat.getDrawable(context, R.mipmap.ic_launcher);
        assertTrue(PreviewRenderer.render(icon, 432, Color.WHITE, "stage0_launcher_icon").exists());
        Drawable splash = ContextCompat.getDrawable(context, R.drawable.splash_icon);
        assertTrue(PreviewRenderer.render(splash, 576, 0xFFF9F9FC, "stage0_splash_icon").exists());
    }

    private void renderGallery(String qualifiers, String name) throws Exception {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
        Activity activity = Robolectric.buildActivity(ComponentGalleryActivity.class).setup().get();
        View root = activity.findViewById(R.id.galleryRoot);
        View content = activity.findViewById(R.id.galleryContent);
        View appBar = activity.findViewById(R.id.galleryAppBar);
        int width = activity.getResources().getDisplayMetrics().widthPixels;
        int surface = themeColor(activity, com.google.android.material.R.attr.colorSurface);

        // Full-length page: app bar on top of the whole scroll content.
        File top = PreviewRenderer.renderFullHeight(appBar, width, surface, name + "_appbar");
        File body = PreviewRenderer.renderFullHeight(content, width, surface, name + "_content");
        assertTrue(top.exists() && body.exists());
        // First screen exactly as a phone shows it.
        assertTrue(PreviewRenderer.render(root, root.getWidth(), root.getHeight(), surface, name + "_screen")
                .exists());
    }

    private static int themeColor(Context context, int attr) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attr, value, true);
        return value.data;
    }
}
