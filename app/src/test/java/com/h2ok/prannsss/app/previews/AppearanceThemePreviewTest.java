package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentAppearanceBinding;
import com.h2ok.prannsss.app.ui.common.appearance.NavigationAppearance;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Previews of the Appearance screen with its Theme section (Android 12+ look, Dynamic color row shown). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h780dp-xxhdpi")
public class AppearanceThemePreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    @Test
    public void themeLight() throws Exception {
        render("", R.id.appearanceThemeLight, false, "appearance_theme_light");
    }

    @Test
    public void themeDark() throws Exception {
        render("+night", R.id.appearanceThemeDark, true, "appearance_theme_dark");
    }

    private void render(String qualifiers, int selectedMode, boolean dynamicOn, String name) throws Exception {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
        Context context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.Theme_H2OK);
        FragmentAppearanceBinding binding = FragmentAppearanceBinding.inflate(LayoutInflater.from(context));
        binding.appearanceThemeGroup.check(selectedMode);
        binding.appearanceDynamicRow.setVisibility(View.VISIBLE);
        binding.appearanceDynamicColor.setChecked(dynamicOn);
        binding.appearancePreview.setAppearance(NavigationAppearance.DEFAULT);
        assertEquals(selectedMode, binding.appearanceThemeGroup.getCheckedButtonId());
        int width = context.getResources().getDisplayMetrics().widthPixels;
        assertTrue(PreviewRenderer.renderFullHeight(binding.getRoot(), width, surface(context), name).exists());
    }

    private static int surface(Context context) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(com.google.android.material.R.attr.colorSurface, value, true);
        return value.data;
    }
}
