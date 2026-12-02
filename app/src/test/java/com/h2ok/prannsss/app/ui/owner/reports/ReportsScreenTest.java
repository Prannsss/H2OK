package com.h2ok.prannsss.app.ui.owner.reports;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.Looper;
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

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class ReportsScreenTest {

    private ReportsFixtures.Sources sources;
    private final List<File> shared = new ArrayList<>();
    private final List<String> receipts = new ArrayList<>();
    private final List<String> opened = new ArrayList<>();
    private int pickerAsked;
    private FragmentOwnerReportsBinding binding;
    private ReportsViewModel viewModel;

    @Before
    public void setUp() {
        sources = new ReportsFixtures.Sources(ReportsFixtures.clock());
    }

    private void open() {
        viewModel = new ReportsViewModel(new SavedStateHandle(), sources.orders, sources.expenses, sources.inventory,
                sources.customers, new PlainReportLabels(), (name, text) -> new File(name), ReportsFixtures.clock());
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        binding = FragmentOwnerReportsBinding.inflate(LayoutInflater.from(activity));
        ReportsScreen.bind(binding, viewModel, started(), new ReportsScreen.Host() {
            @Override
            public void chooseCustomRange(@NonNull ReportRange current, @NonNull LocalDate today) {
                pickerAsked++;
            }

            @Override
            public void openReceipt(@NonNull String orderId) {
                receipts.add(orderId);
            }

            @Override
            public void openOrder(@NonNull String orderId) {
                opened.add(orderId);
            }

            @Override
            public void shareReport(@NonNull File file, @NonNull ReportRange range) {
                shared.add(file);
            }

            @Override
            public void showMessage(int message) {
            }
        });
        activity.setContentView(binding.getRoot());
        shadowOf(Looper.getMainLooper()).idle();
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

    @Test
    public void exportIsDisabledWhileLoading() {
        sources.orders.hangCompleted = true;

        open();

        assertEquals(View.VISIBLE, binding.reportsLoading.getVisibility());
        assertEquals(View.GONE, binding.reportsContent.getVisibility());
        assertFalse(binding.reportsExport.isEnabled());
    }

    @Test
    public void exportIsDisabledAndTheErrorCardOffersRetryWhenASourceFailed() {
        sources.withBusyMonth();
        sources.inventory.fail = true;

        open();

        assertFalse(binding.reportsExport.isEnabled());
        assertEquals(1, binding.reportsErrors.getChildCount());
        sources.inventory.fail = false;
        binding.reportsErrors.getChildAt(0).findViewById(R.id.reportErrorRetry).performClick();
        assertEquals(0, binding.reportsErrors.getChildCount());
        assertTrue(binding.reportsExport.isEnabled());
    }

    @Test
    public void aBusyMonthShowsTheHeaderTheCardsAndSharesTheExport() {
        sources.withBusyMonth();

        open();

        assertEquals("December 2026", binding.reportsPeriod.getText().toString());
        assertTrue(binding.reportsRangeMonth.isChecked());
        assertFalse("the next month starts after today", binding.reportsNext.isEnabled());
        assertTrue(binding.reportsPrevious.isEnabled());
        assertEquals(View.VISIBLE, binding.reportsNetCard.getVisibility());
        assertEquals(View.VISIBLE, binding.reportsVoidedSection.getVisibility());
        assertEquals(1, binding.reportsVoidedList.getChildCount());
        assertEquals(View.GONE, binding.reportsEmptyCard.getVisibility());
        assertEquals(4, binding.reportsMethodsList.getChildCount());
        assertTrue(binding.reportsExport.isEnabled());
        assertTrue(binding.reportsExport.getMinHeight() >= 56 * 3);

        binding.reportsExport.performClick();

        assertEquals(1, shared.size());
        assertEquals("H2OK-report-2026-12.csv", shared.get(0).getName());
    }

    @Test
    public void steppingBackEnablesTheNextArrow() {
        sources.withBusyMonth();
        open();

        binding.reportsPrevious.performClick();

        assertEquals("November 2026", binding.reportsPeriod.getText().toString());
        assertTrue(binding.reportsNext.isEnabled());
        assertEquals(View.VISIBLE, binding.reportsEmptyCard.getVisibility());
        assertEquals(View.GONE, binding.reportsProductsSection.getVisibility());
    }

    @Test
    public void tappingCustomAsksForARangeAndKeepsTheCurrentToggle() {
        open();

        binding.reportsRangeCustom.performClick();
        shadowOf(Looper.getMainLooper()).idle();

        assertEquals(1, pickerAsked);
        assertTrue(binding.reportsRangeMonth.isChecked());
    }

    @Test
    public void aCustomRangeShowsItsLabelAndDisablesTheArrows() {
        open();

        viewModel.setCustomRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15));
        shadowOf(Looper.getMainLooper()).idle();

        assertEquals("Nov 1 – Nov 15, 2026", binding.reportsPeriod.getText().toString());
        assertTrue(binding.reportsRangeCustom.isChecked());
        assertFalse(binding.reportsPrevious.isEnabled());
        assertFalse(binding.reportsNext.isEnabled());
    }

    @Test
    public void aLossIsShownWithAMinusSignAndTheLossNote() {
        sources.orders.putOrder(ReportsFixtures.walkIn("a1", "2026-12-02T09:00", 1));
        sources.expenses.putExpense(ReportsFixtures.expense("e1", "2026-12-05", ExpenseCategory.RENT, 10_000L, null));

        open();

        assertEquals("-₱75.00", binding.reportsNetTotal.getText().toString());
        assertEquals(binding.getRoot().getContext().getString(R.string.reports_net_loss_note),
                binding.reportsNetNote.getText().toString());
    }

    @Test
    public void tappingAVoidedWalkInOpensItsReceiptAndAnAppOrderOpensTheDetail() {
        sources.orders.putOrder(ReportsFixtures.voidedAt(ReportsFixtures.walkIn("v1", "2026-12-07T09:00", 1),
                "2026-12-07T09:10"));
        sources.orders.putOrder(ReportsFixtures.voidedAt(ReportsFixtures.sale("v2", "2026-12-08T09:00",
                com.h2ok.prannsss.app.domain.model.Channel.APP, com.h2ok.prannsss.app.domain.model.Fulfilment.PICKUP,
                com.h2ok.prannsss.app.domain.model.PaymentMethod.CASH, ReportsFixtures.refill(1)),
                "2026-12-08T09:10"));

        open();

        assertEquals(2, binding.reportsVoidedList.getChildCount());
        for (int i = 0; i < 2; i++) {
            binding.reportsVoidedList.getChildAt(i).performClick();
        }
        assertEquals(List.of("v1"), receipts);
        assertEquals(List.of("v2"), opened);
    }
}
