package com.h2ok.prannsss.app.ui.gallery;

import android.content.res.Configuration;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;

import androidx.activity.EdgeToEdge;
import androidx.annotation.AttrRes;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.ActivityComponentGalleryBinding;
import com.h2ok.prannsss.app.databinding.GallerySwatchBinding;
import com.h2ok.prannsss.app.ui.components.BounceTouchHelper;
import com.h2ok.prannsss.app.ui.components.QuantityStepperView;
import com.h2ok.prannsss.app.ui.components.StatusTimelineView;
import com.h2ok.prannsss.app.ui.components.StatusTimelineView.State;
import com.h2ok.prannsss.app.ui.components.StatusTimelineView.Step;

import java.util.Arrays;
import java.util.List;

/** Debug screen that shows every reusable H2OK component and theme role. */
public class ComponentGalleryActivity extends AppCompatActivity {

    private static final long PRICE_ROUND = 3000;
    private static final long PRICE_SLIM = 3000;
    private static final long PRICE_JUG = 1000;
    private static final long[] MONEY_SAMPLES = {234000, 5050, 1250000, 0, 234000};

    private ActivityComponentGalleryBinding binding;
    private int moneyIndex;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityComponentGalleryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        applyInsets();
        setUpToolbar();
        buildSwatches();
        setUpSteppers();
        setUpTimeline();
        setUpLockedField();
        setUpMoney();
        attachBounce(binding.galleryContent);
    }

    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.galleryRoot, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            binding.galleryAppBar.setPadding(bars.left, bars.top, bars.right, 0);
            binding.galleryScroll.setPadding(bars.left, 0, bars.right, bars.bottom);
            return windowInsets;
        });
    }

    private void setUpToolbar() {
        Menu menu = binding.galleryToolbar.getMenu();
        MenuItem toggle = menu.add(R.string.gallery_toggle_theme);
        toggle.setIcon(R.drawable.ic_dark_mode);
        toggle.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        toggle.setOnMenuItemClickListener(item -> {
            boolean night = (getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            AppCompatDelegate.setDefaultNightMode(night
                    ? AppCompatDelegate.MODE_NIGHT_NO : AppCompatDelegate.MODE_NIGHT_YES);
            return true;
        });
    }

    private void buildSwatches() {
        addSwatch(R.string.gallery_swatch_primary, androidx.appcompat.R.attr.colorPrimary,
                com.google.android.material.R.attr.colorOnPrimary);
        addSwatch(R.string.gallery_swatch_primary_container,
                com.google.android.material.R.attr.colorPrimaryContainer,
                com.google.android.material.R.attr.colorOnPrimaryContainer);
        addSwatch(R.string.gallery_swatch_secondary_container,
                com.google.android.material.R.attr.colorSecondaryContainer,
                com.google.android.material.R.attr.colorOnSecondaryContainer);
        addSwatch(R.string.gallery_swatch_tertiary_container,
                com.google.android.material.R.attr.colorTertiaryContainer,
                com.google.android.material.R.attr.colorOnTertiaryContainer);
        addSwatch(R.string.gallery_swatch_success_container, R.attr.colorSuccessContainer,
                R.attr.colorOnSuccessContainer);
        addSwatch(R.string.gallery_swatch_warning_container, R.attr.colorWarningContainer,
                R.attr.colorOnWarningContainer);
        addSwatch(R.string.gallery_swatch_error_container,
                com.google.android.material.R.attr.colorErrorContainer,
                com.google.android.material.R.attr.colorOnErrorContainer);
        addSwatch(R.string.gallery_swatch_surface, com.google.android.material.R.attr.colorSurface,
                com.google.android.material.R.attr.colorOnSurface);
        addSwatch(R.string.gallery_swatch_surface_low,
                com.google.android.material.R.attr.colorSurfaceContainerLow,
                com.google.android.material.R.attr.colorOnSurface);
        addSwatch(R.string.gallery_swatch_surface_highest,
                com.google.android.material.R.attr.colorSurfaceContainerHighest,
                com.google.android.material.R.attr.colorOnSurface);
    }

    private void addSwatch(@StringRes int label, @AttrRes int background, @AttrRes int onColor) {
        GallerySwatchBinding swatch = GallerySwatchBinding.inflate(LayoutInflater.from(this),
                binding.gallerySwatchGrid, false);
        swatch.getRoot().setCardBackgroundColor(MaterialColors.getColor(swatch.getRoot(),
                background));
        swatch.swatchLabel.setText(label);
        swatch.swatchLabel.setTextColor(MaterialColors.getColor(swatch.getRoot(), onColor));
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        int margin = getResources().getDimensionPixelSize(R.dimen.space_xs);
        lp.setMargins(margin, margin, margin, margin);
        binding.gallerySwatchGrid.addView(swatch.getRoot(), lp);
    }

    private void setUpSteppers() {
        QuantityStepperView.OnValueChangeListener listener = (v, value) -> updateTotal();
        binding.stepper1.setOnValueChangeListener(listener);
        binding.stepper2.setOnValueChangeListener(listener);
        binding.stepper3.setOnValueChangeListener(listener);
        updateTotal();
    }

    private void updateTotal() {
        long total = binding.stepper1.getValue() * PRICE_ROUND
                + binding.stepper2.getValue() * PRICE_SLIM
                + binding.stepper3.getValue() * PRICE_JUG;
        binding.buttonNext.setText(getString(R.string.gallery_next_total,
                PesoFormatter.format(total)));
        binding.buttonNext.setEnabled(total > 0);
    }

    private void setUpTimeline() {
        List<Step> steps = Arrays.asList(
                new Step(getString(R.string.gallery_step_pending),
                        getString(R.string.gallery_time_pending), State.DONE),
                new Step(getString(R.string.gallery_step_accepted),
                        getString(R.string.gallery_time_accepted), State.DONE),
                new Step(getString(R.string.gallery_step_preparing),
                        getString(R.string.gallery_time_preparing), State.DONE),
                new Step(getString(R.string.gallery_step_on_the_way),
                        getString(R.string.gallery_time_on_the_way), State.CURRENT),
                new Step(getString(R.string.gallery_step_completed), null, State.UPCOMING));
        StatusTimelineView timeline = binding.galleryTimeline;
        timeline.setSteps(steps);
    }

    private void setUpLockedField() {
        binding.lockedMobile.setOnSaveListener((view, newValue) -> {
            if (newValue.isEmpty()) {
                view.setError(getString(R.string.gallery_field_error_empty));
                return false;
            }
            Snackbar.make(binding.galleryRoot, R.string.gallery_field_saved,
                    Snackbar.LENGTH_SHORT).show();
            return true;
        });
    }

    private void setUpMoney() {
        binding.buttonMoneyChange.setOnClickListener(v -> {
            moneyIndex = (moneyIndex + 1) % MONEY_SAMPLES.length;
            binding.moneyHero.setAmount(MONEY_SAMPLES[moneyIndex]);
        });
    }

    /** Adds the press bounce to every button and card below {@code view}. */
    private static void attachBounce(View view) {
        if (view instanceof MaterialButton || view instanceof MaterialCardView) {
            if (view.isClickable()) {
                BounceTouchHelper.attach(view);
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                attachBounce(group.getChildAt(i));
            }
        }
    }
}
