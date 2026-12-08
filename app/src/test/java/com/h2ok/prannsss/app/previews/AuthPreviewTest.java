package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.AuthItemIntroSlideBinding;
import com.h2ok.prannsss.app.databinding.FragmentAuthIntroBinding;
import com.h2ok.prannsss.app.databinding.FragmentAuthOnboardingBinding;
import com.h2ok.prannsss.app.databinding.FragmentAuthSignInBinding;
import com.h2ok.prannsss.app.ui.auth.IntroSlide;
import com.h2ok.prannsss.app.ui.auth.IntroViewModel;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;

/** Stage 1 previews of the auth screens (phone size, light and dark). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class AuthPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    @Test
    public void introLight() throws Exception {
        renderIntro("", "auth_intro_light");
    }

    @Test
    public void introDark() throws Exception {
        renderIntro("+night", "auth_intro_dark");
    }

    @Test
    public void signInLight() throws Exception {
        renderSignIn("", "auth_signin_light");
    }

    @Test
    public void signInDark() throws Exception {
        renderSignIn("+night", "auth_signin_dark");
    }

    @Test
    public void onboardingStep1Light() throws Exception {
        renderOnboarding("", "auth_onboarding_step1_light", false);
    }

    @Test
    public void onboardingMobileIncompleteLight() throws Exception {
        android.app.Activity context = themedActivity("");
        FragmentAuthOnboardingBinding binding = FragmentAuthOnboardingBinding.inflate(
                LayoutInflater.from(context));
        attach(binding.getRoot(), context);
        binding.onboardingHeader.setStep(1, 3, context.getString(
                R.string.auth_onboarding_about_title));
        binding.onboardingName.setText("Maria Santos");
        binding.onboardingMobileLayout.getEditText().setText("91234");
        binding.onboardingMobileLayout.validate(true);
        org.robolectric.shadows.ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS);
        assertTrue(draw(binding.getRoot(), context, "auth_onboarding_mobile_incomplete_light")
                .exists());
    }

    @Test
    public void onboardingStep1Dark() throws Exception {
        renderOnboarding("+night", "auth_onboarding_step1_dark", false);
    }

    @Test
    public void onboardingStep2Light() throws Exception {
        renderOnboarding("", "auth_onboarding_step2_light", true);
    }

    @Test
    public void onboardingStep2Dark() throws Exception {
        renderOnboarding("+night", "auth_onboarding_step2_dark", true);
    }

    private void renderIntro(String qualifiers, String name) throws Exception {
        Context context = themed(qualifiers);
        FragmentAuthIntroBinding binding = FragmentAuthIntroBinding.inflate(
                LayoutInflater.from(context));
        // ViewPager2 needs a real window to lay out pages; show the first slide in its place.
        IntroSlide slide = new IntroViewModel(new NoopStore()).getSlides().get(0);
        AuthItemIntroSlideBinding page = AuthItemIntroSlideBinding.inflate(
                LayoutInflater.from(context));
        page.slideImage.setImageResource(slide.getImageRes());
        page.slideTitle.setText(slide.getTitleRes());
        page.slideBody.setText(slide.getBodyRes());
        ViewGroup parent = (ViewGroup) binding.introPager.getParent();
        ViewGroup.LayoutParams params = binding.introPager.getLayoutParams();
        int index = parent.indexOfChild(binding.introPager);
        parent.removeView(binding.introPager);
        parent.addView(page.getRoot(), index, params);
        binding.introDots.setPages(3, 0);
        binding.introNext.setText(R.string.auth_next);
        assertTrue(draw(binding.getRoot(), context, name).exists());
    }

    private void renderSignIn(String qualifiers, String name) throws Exception {
        Context context = themed(qualifiers);
        FragmentAuthSignInBinding binding = FragmentAuthSignInBinding.inflate(
                LayoutInflater.from(context));
        assertTrue(draw(binding.getRoot(), context, name).exists());
    }

    private void renderOnboarding(String qualifiers, String name, boolean addressStep)
            throws Exception {
        android.app.Activity context = themedActivity(qualifiers);
        FragmentAuthOnboardingBinding binding = FragmentAuthOnboardingBinding.inflate(
                LayoutInflater.from(context));
        attach(binding.getRoot(), context);
        if (!addressStep) {
            binding.onboardingHeader.setStep(1, 3, context.getString(
                    R.string.auth_onboarding_about_title));
            binding.onboardingName.setText("Maria Santos");
            binding.onboardingMobileLayout.getEditText().setText("0917 123 4567");
        } else {
            binding.onboardingHeader.setStep(2, 3, context.getString(
                    R.string.auth_onboarding_address_title));
            binding.onboardingAboutGroup.setVisibility(View.GONE);
            binding.onboardingAddressGroup.setVisibility(View.VISIBLE);
            binding.onboardingBack.setVisibility(View.VISIBLE);
            binding.onboardingPrimary.setText(R.string.auth_continue);
            binding.onboardingLine.setText("12 Mabini Street");
            binding.onboardingBarangayLayout.setError(
                    context.getString(R.string.auth_error_barangay_required));
            binding.onboardingCityLayout.setError(
                    context.getString(R.string.auth_error_city_required));
            binding.onboardingConsentError.setVisibility(View.VISIBLE);
        }
        org.robolectric.shadows.ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS);
        assertTrue(draw(binding.getRoot(), context, name).exists());
    }

    /** An activity that shows the view, so floating labels and prefixes settle as on a device. */
    private static void attach(View root, android.app.Activity activity) {
        activity.setContentView(root);
        org.robolectric.shadows.ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS);
    }

    private static android.app.Activity themedActivity(String qualifiers) {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
        android.app.Activity activity = org.robolectric.Robolectric.buildActivity(
                android.app.Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        return activity;
    }

    private static Context themed(String qualifiers) {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
        return new ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.Theme_H2OK);
    }

    private static File draw(View root, Context context, String name) throws Exception {
        int width = context.getResources().getDisplayMetrics().widthPixels;
        int height = context.getResources().getDisplayMetrics().heightPixels;
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, height);
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(
                com.google.android.material.R.attr.colorSurface, value, true);
        return PreviewRenderer.render(root, width, height, value.data, name);
    }

    /** Inert intro store for building the view model. */
    private static final class NoopStore implements com.h2ok.prannsss.app.ui.auth.IntroSeenStore {
        @Override
        public boolean isIntroSeen() {
            return false;
        }

        @Override
        public void markIntroSeen() {
            // Nothing to store in previews.
        }
    }
}
