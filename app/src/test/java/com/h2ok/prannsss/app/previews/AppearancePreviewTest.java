package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentAppearanceBinding;
import com.h2ok.prannsss.app.ui.buyer.BuyerActivity;
import com.h2ok.prannsss.app.ui.common.appearance.NavigationAppearance;
import com.h2ok.prannsss.app.ui.common.appearance.NavigationStyle;
import com.h2ok.prannsss.app.ui.components.PillNavigationBar;
import com.h2ok.prannsss.app.ui.owner.OwnerActivity;

import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import dagger.hilt.android.testing.HiltTestApplication;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.concurrent.TimeUnit;

/** Previews of the navigation styles in both shells and of the Appearance screen. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h780dp-xxhdpi", application = HiltTestApplication.class)
public class AppearancePreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    @Rule
    public HiltAndroidRule hiltRule = new HiltAndroidRule(this);

    @Before
    public void injectHilt() {
        hiltRule.inject();
    }


    private static final int GESTURE_INSET_DP = 16;
    private static final long SETTLE_MS = 2000L;

    private static final NavigationAppearance COMPACT_LABELS =
            new NavigationAppearance(NavigationStyle.COMPACT, true);
    private static final NavigationAppearance COMPACT_NO_LABELS =
            new NavigationAppearance(NavigationStyle.COMPACT, false);
    private static final NavigationAppearance FLOAT_LABELS =
            new NavigationAppearance(NavigationStyle.FLOAT, true);
    private static final NavigationAppearance FLOAT_NO_LABELS =
            new NavigationAppearance(NavigationStyle.FLOAT, false);

    @Test
    public void ownerCompactLabelsLight() throws Exception {
        renderOwner("", COMPACT_LABELS, "nav_owner_compact_labels_light");
    }

    @Test
    public void ownerCompactLabelsDark() throws Exception {
        renderOwner("+night", COMPACT_LABELS, "nav_owner_compact_labels_dark");
    }

    @Test
    public void ownerFloatLabelsLight() throws Exception {
        renderOwner("", FLOAT_LABELS, "nav_owner_float_labels_light");
    }

    @Test
    public void ownerFloatLabelsDark() throws Exception {
        renderOwner("+night", FLOAT_LABELS, "nav_owner_float_labels_dark");
    }

    @Test
    public void ownerCounterFloatLight() throws Exception {
        renderOwnerCounter("", FLOAT_NO_LABELS, "nav_owner_counter_float_light");
    }

    @Test
    public void ownerCounterFloatDark() throws Exception {
        renderOwnerCounter("+night", FLOAT_NO_LABELS, "nav_owner_counter_float_dark");
    }

    @Test
    public void ownerCounterCompactDark() throws Exception {
        renderOwnerCounter("+night", COMPACT_NO_LABELS, "nav_owner_counter_compact_dark");
    }

    @Test
    public void ownerFloatNoLabelsLight() throws Exception {
        renderOwner("", FLOAT_NO_LABELS, "nav_owner_float_no_labels_light");
    }

    @Test
    public void ownerFloatNoLabelsDark() throws Exception {
        renderOwner("+night", FLOAT_NO_LABELS, "nav_owner_float_no_labels_dark");
    }

    @Test
    public void buyerCompactNoLabelsLight() throws Exception {
        renderBuyer("", COMPACT_NO_LABELS, "nav_buyer_compact_no_labels_light");
    }

    @Test
    public void buyerCompactNoLabelsDark() throws Exception {
        renderBuyer("+night", COMPACT_NO_LABELS, "nav_buyer_compact_no_labels_dark");
    }

    @Test
    public void appearanceScreenCompactLight() throws Exception {
        renderScreen("", COMPACT_LABELS, "appearance_compact_light");
    }

    @Test
    public void appearanceScreenCompactDark() throws Exception {
        renderScreen("+night", COMPACT_LABELS, "appearance_compact_dark");
    }

    @Test
    public void appearanceScreenFloatNoLabelsLight() throws Exception {
        renderScreen("", FLOAT_NO_LABELS, "appearance_float_no_labels_light");
    }

    @Test
    public void appearanceScreenFloatNoLabelsDark() throws Exception {
        renderScreen("+night", FLOAT_NO_LABELS, "appearance_float_no_labels_dark");
    }

    private void renderOwner(String qualifiers, NavigationAppearance appearance, String name)
            throws Exception {
        applyQualifiers(qualifiers);
        Activity activity = Robolectric.buildActivity(OwnerActivity.class).setup().get();
        renderShell(activity, R.id.ownerRoot, R.id.ownerBottomNav, appearance, name);
    }

    /** The Counter tab, whose cart card sits right above the bar: checks the gap between them. */
    private void renderOwnerCounter(String qualifiers, NavigationAppearance appearance,
            String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity activity = Robolectric.buildActivity(OwnerActivity.class).setup().get();
        PillNavigationBar bar = activity.findViewById(R.id.ownerBottomNav);
        bar.getNavigationView().setSelectedItemId(R.id.navOwnerCounter);
        ShadowLooper.idleMainLooper();
        renderShell(activity, R.id.ownerRoot, R.id.ownerBottomNav, appearance, name);
    }

    private void renderBuyer(String qualifiers, NavigationAppearance appearance, String name)
            throws Exception {
        applyQualifiers(qualifiers);
        Activity activity = Robolectric.buildActivity(BuyerActivity.class).setup().get();
        renderShell(activity, R.id.buyerRoot, R.id.buyerBottomNav, appearance, name);
    }

    private void renderShell(Activity activity, int rootId, int barId,
            NavigationAppearance appearance, String name) throws Exception {
        View root = activity.findViewById(rootId);
        PillNavigationBar bar = activity.findViewById(barId);
        float density = activity.getResources().getDisplayMetrics().density;
        bar.setBottomSystemInset(Math.round(GESTURE_INSET_DP * density));
        bar.setAppearance(appearance, false);
        layOut(root);
        // The navigation indicator springs to a new selection; let it settle for the preview.
        ShadowLooper.idleMainLooper(SETTLE_MS, TimeUnit.MILLISECONDS);
        assertTrue(PreviewRenderer.render(root, root.getWidth(), root.getHeight(),
                surface(activity), name).exists());
    }

    private void renderScreen(String qualifiers, NavigationAppearance appearance, String name)
            throws Exception {
        applyQualifiers(qualifiers);
        Context context = new ContextThemeWrapper(RuntimeEnvironment.getApplication(),
                R.style.Theme_H2OK);
        FragmentAppearanceBinding binding = FragmentAppearanceBinding.inflate(
                LayoutInflater.from(context));
        binding.appearanceStyleGroup.check(appearance.getStyle() == NavigationStyle.FLOAT
                ? R.id.appearanceStyleFloat : R.id.appearanceStyleCompact);
        binding.appearanceShowLabels.setChecked(appearance.isShowLabels());
        binding.appearancePreview.setAppearance(appearance);
        int width = context.getResources().getDisplayMetrics().widthPixels;
        assertTrue(PreviewRenderer.renderFullHeight(binding.getRoot(), width, surface(context),
                name).exists());
    }

    private static void applyQualifiers(String qualifiers) {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
    }

    private static void layOut(View root) {
        Context context = root.getContext();
        int width = context.getResources().getDisplayMetrics().widthPixels;
        int height = context.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
    }

    private static int surface(Context context) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(
                com.google.android.material.R.attr.colorSurface, value, true);
        return value.data;
    }
}
