package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.os.Looper;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentOwnerReportsBinding;
import com.h2ok.prannsss.app.domain.model.ExpenseCategory;
import com.h2ok.prannsss.app.domain.report.PlainReportLabels;
import com.h2ok.prannsss.app.domain.report.ReportRange;
import com.h2ok.prannsss.app.ui.owner.reports.ReportsFixtures;
import com.h2ok.prannsss.app.ui.owner.reports.ReportsScreen;
import com.h2ok.prannsss.app.ui.owner.reports.ReportsViewModel;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.time.LocalDate;

/** Stage 8 previews of the owner Reports screen: a busy month, an empty one and a loss. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class ReportsPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    private static final float BIG_FONT_SCALE = 2.0f;

    @Test
    public void monthLight() throws Exception {
        render("", busy(), "owner_reports_month_light");
    }

    @Test
    public void monthDark() throws Exception {
        render("+night", busy(), "owner_reports_month_dark");
    }

    @Test
    public void monthFont200Light() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        render("", busy(), "owner_reports_month_font200_light");
    }

    @Test
    public void emptyLight() throws Exception {
        render("", viewModel(new ReportsFixtures.Sources(ReportsFixtures.clock())), "owner_reports_empty_light");
    }

    @Test
    public void lossLight() throws Exception {
        ReportsFixtures.Sources sources = new ReportsFixtures.Sources(ReportsFixtures.clock());
        sources.orders.putOrder(ReportsFixtures.walkIn("a1", "2026-12-02T09:00", 4));
        sources.orders.putOrder(ReportsFixtures.walkIn("a2", "2026-12-09T09:00", 6));
        sources.expenses.putExpense(ReportsFixtures.expense("e1", "2026-12-01", ExpenseCategory.RENT, 500_000L, null));
        sources.expenses.putExpense(ReportsFixtures.expense("e2", "2026-12-10", ExpenseCategory.ELECTRICITY, 320_000L,
                null));
        render("", viewModel(sources), "owner_reports_loss_light");
    }

    @Test
    public void customRangeLight() throws Exception {
        ReportsFixtures.Sources sources = new ReportsFixtures.Sources(ReportsFixtures.clock()).withBusyMonth();
        ReportsViewModel viewModel = viewModel(sources);
        viewModel.setCustomRange(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 14));
        render("", viewModel, "owner_reports_custom_light");
    }

    // ---- Data ----

    private static ReportsViewModel busy() {
        return viewModel(new ReportsFixtures.Sources(ReportsFixtures.clock()).withBusyMonth());
    }

    private static ReportsViewModel viewModel(ReportsFixtures.Sources sources) {
        return new ReportsViewModel(new SavedStateHandle(), sources.orders, sources.expenses, sources.inventory,
                sources.customers, new PlainReportLabels(), (name, text) -> new File(name),
                ReportsFixtures.clock());
    }

    // ---- Rendering ----

    private void render(String qualifiers, ReportsViewModel viewModel, String name) throws Exception {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
        Activity context = Robolectric.buildActivity(Activity.class).setup().get();
        context.setTheme(R.style.Theme_H2OK);
        FragmentOwnerReportsBinding binding = FragmentOwnerReportsBinding.inflate(LayoutInflater.from(context));
        ReportsScreen.bind(binding, viewModel, startedOwner(), new IdleHost());
        context.setContentView(binding.getRoot());
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(2));
        int surface = resolve(context, com.google.android.material.R.attr.colorSurface);
        int width = context.getResources().getDisplayMetrics().widthPixels;
        assertTrue(PreviewRenderer.renderFullHeight(binding.getRoot(), width, surface, name).exists());
    }

    private static int resolve(Context context, int attr) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attr, value, true);
        return value.data;
    }

    private static LifecycleOwner startedOwner() {
        return new LifecycleOwner() {
            private final LifecycleRegistry registry = new LifecycleRegistry(this);

            {
                registry.setCurrentState(Lifecycle.State.RESUMED);
            }

            @NonNull
            @Override
            public Lifecycle getLifecycle() {
                return registry;
            }
        };
    }

    /** A host that is only rendered, never tapped. */
    private static final class IdleHost implements ReportsScreen.Host {
        @Override
        public void chooseCustomRange(@NonNull ReportRange current, @NonNull LocalDate today) {
        }

        @Override
        public void openReceipt(@NonNull String orderId) {
        }

        @Override
        public void openOrder(@NonNull String orderId) {
        }

        @Override
        public void shareReport(@NonNull File file, @NonNull ReportRange range) {
        }

        @Override
        public void showMessage(int message) {
        }
    }
}
