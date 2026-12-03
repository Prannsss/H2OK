package com.h2ok.prannsss.app.ui.owner.reports;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.widget.TextView;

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
import com.h2ok.prannsss.app.ui.motion.AnimatorScale;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** The summary cards count up on first open and when values change, with the sign right at every frame. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class ReportsScreenMotionTest {

    private static final Pattern PESO = Pattern.compile("^-?₱\\d{1,3}(,\\d{3})*\\.\\d{2}$");
    private static final String ZERO = "₱0.00";
    private static final long FRAME_MS = 16L;
    private static final long COUNT_MS = 600L;

    private FragmentOwnerReportsBinding binding;
    private ReportsViewModel viewModel;

    @After
    public void restoreScale() {
        AnimatorScale.reset();
    }

    /** Picks the text view to watch once the layout is inflated. */
    @FunctionalInterface
    private interface TextViewPicker {
        TextView pick(FragmentOwnerReportsBinding binding);
    }

    private List<String> open(ReportsFixtures.Sources sources, float scale, TextViewPicker picker) {
        viewModel = new ReportsViewModel(new SavedStateHandle(), sources.orders, sources.expenses, sources.inventory,
                sources.customers, new PlainReportLabels(), (name, text) -> new File(name), ReportsFixtures.clock());
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        AnimatorScale.set(activity, scale);
        binding = FragmentOwnerReportsBinding.inflate(LayoutInflater.from(activity));
        activity.setContentView(binding.getRoot());
        List<String> seen = new ArrayList<>();
        watch(picker.pick(binding), seen);
        ReportsScreen.bind(binding, viewModel, started(), new ReportsScreen.Host() {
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
        });
        return seen;
    }

    private static void watch(TextView view, List<String> seen) {
        view.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                seen.add(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private static void runFrames() {
        for (long t = 0; t < COUNT_MS; t += FRAME_MS) {
            ShadowLooper.idleMainLooper(FRAME_MS, TimeUnit.MILLISECONDS);
        }
    }

    private static LifecycleOwner started() {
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

    private static ReportsFixtures.Sources lossSources() {
        ReportsFixtures.Sources sources = new ReportsFixtures.Sources(ReportsFixtures.clock());
        sources.orders.putOrder(ReportsFixtures.walkIn("a1", "2026-12-02T09:00", 4));
        sources.orders.putOrder(ReportsFixtures.walkIn("a2", "2026-12-09T09:00", 6));
        sources.expenses.putExpense(ReportsFixtures.expense("e1", "2026-12-01", ExpenseCategory.RENT, 500_000L, null));
        return sources;
    }

    @Test
    public void aLossCountsFromZeroWithTheMinusSignAtEveryFrame() {
        List<String> seen = open(lossSources(), 1f, b -> b.reportsNetTotal);
        runFrames();

        String last = binding.reportsNetTotal.getText().toString();
        assertTrue("ends on a loss: " + last, last.startsWith("-"));
        assertTrue(seen.size() >= 2);
        for (String frame : seen) {
            assertTrue("valid peso text at every frame: " + frame, PESO.matcher(frame).matches());
            assertTrue("never a positive amount on a loss: " + frame, frame.startsWith("-") || frame.equals(ZERO));
        }
        assertEquals("TalkBack reads the final value", last, binding.reportsNetTotal.getContentDescription());
    }

    @Test
    public void totalsAreSetAtOnceWithAnimationsOff() {
        List<String> seen = open(lossSources(), 0f, b -> b.reportsNetTotal);

        assertTrue(binding.reportsNetTotal.getText().toString().startsWith("-"));
        assertFalse("no counting frames", seen.contains(ZERO));
    }

    @Test
    public void salesTotalCountsUpFromZeroOnFirstOpenAndEndsOnTheTotal() {
        List<String> seen = open(new ReportsFixtures.Sources(ReportsFixtures.clock()).withBusyMonth(), 1f,
                b -> b.reportsSalesTotal);
        runFrames();

        String last = binding.reportsSalesTotal.getText().toString();
        assertTrue(PESO.matcher(last).matches());
        assertFalse(ZERO.equals(last));
        assertEquals(ZERO, seen.get(0));
        assertEquals(last, seen.get(seen.size() - 1));
    }

    @Test
    public void anIdenticalRefreshDoesNotCountAgain() {
        List<String> seen = open(new ReportsFixtures.Sources(ReportsFixtures.clock()).withBusyMonth(), 1f,
                b -> b.reportsSalesTotal);
        runFrames();
        String settled = binding.reportsSalesTotal.getText().toString();
        seen.clear();

        viewModel.retry();
        Robolectric.flushForegroundThreadScheduler();
        runFrames();

        for (String frame : seen) {
            assertEquals("same value, nothing in between", settled, frame);
        }
        assertEquals(settled, binding.reportsSalesTotal.getText().toString());
    }
}
