package com.h2ok.prannsss.app.ui.owner.dashboard;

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

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.databinding.FragmentOwnerDashboardBinding;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.order.OrderQueue;
import com.h2ok.prannsss.app.ui.motion.AnimatorScale;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Today's total and the three tiles count up on first open and on a change, not on an identical refresh. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class DashboardScreenMotionTest {

    private static final Clock CLOCK = Clock.fixed(DashboardFixtures.NOW, ZoneOffset.UTC);
    private static final Pattern PESO = Pattern.compile("^-?₱\\d{1,3}(,\\d{3})*\\.\\d{2}$");
    private static final String ZERO = "₱0.00";
    private static final long FRAME_MS = 16L;
    private static final long COUNT_MS = 600L;

    private FragmentOwnerDashboardBinding binding;
    private FakeOrderRepository orders;
    private DashboardViewModel viewModel;

    @After
    public void restoreScale() {
        AnimatorScale.reset();
    }

    private List<String> open(float scale) {
        orders = new FakeOrderRepository(CLOCK);
        for (Order order : DashboardFixtures.busyDay()) {
            orders.putOrder(order);
        }
        FakeInventoryRepository inventory = new FakeInventoryRepository();
        for (InventoryItem item : DashboardFixtures.fineItems()) {
            inventory.putItem(item);
        }
        viewModel = new DashboardViewModel(new FakeAuthRepository(), new FakeUserRepository(), orders, inventory,
                CLOCK);
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        AnimatorScale.set(activity, scale);
        binding = FragmentOwnerDashboardBinding.inflate(LayoutInflater.from(activity));
        activity.setContentView(binding.getRoot());
        List<String> seen = new ArrayList<>();
        watch(binding.dashboardSalesTotal, seen);
        DashboardScreen.bind(binding, viewModel, started(), new DashboardScreen.Host() {
            @Override
            public void openOrders(@NonNull OrderQueue.Segment segment) {
            }

            @Override
            public void openInventory() {
            }

            @Override
            public void openOrder(@NonNull String orderId) {
            }

            @Override
            public void openReports() {
            }

            @Override
            public void openExpenses() {
            }

            @Override
            public void openMaintenance() {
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

    @Test
    public void todaysTotalCountsUpFromZeroOnFirstOpen() {
        List<String> seen = open(1f);
        runFrames();

        String last = binding.dashboardSalesTotal.getText().toString();
        assertTrue(PESO.matcher(last).matches());
        assertFalse("there are sales today", ZERO.equals(last));
        assertEquals("starts from zero", ZERO, seen.get(0));
        assertEquals(last, seen.get(seen.size() - 1));
        for (String frame : seen) {
            assertTrue("valid peso text at every frame: " + frame, PESO.matcher(frame).matches());
        }
        assertEquals(last, binding.dashboardSalesTotal.getContentDescription());
    }

    @Test
    public void tilesShowTheirValuesAndAreDescribedWithTheFinalValue() {
        open(1f);
        runFrames();

        String unpaid = binding.dashboardTileUnpaid.getContentDescription().toString();
        String shown = ((TextView) binding.dashboardTileUnpaid.findViewById(R.id.dashboardTileValue))
                .getText().toString();
        assertTrue(PESO.matcher(shown).matches());
        assertTrue("the tile reads the final amount: " + unpaid, unpaid.contains(shown));
        String newCount = ((TextView) binding.dashboardTileNew.findViewById(R.id.dashboardTileValue))
                .getText().toString();
        assertTrue(binding.dashboardTileNew.getContentDescription().toString().contains(newCount));
    }

    @Test
    public void animationsOffShowTheEndStateAtOnce() {
        List<String> seen = open(0f);

        assertFalse(ZERO.equals(binding.dashboardSalesTotal.getText().toString()));
        assertFalse("no counting frames", seen.contains(ZERO));
    }

    @Test
    public void aNewSaleCountsFromTheOldTotalAndAnIdenticalRefreshDoesNot() {
        List<String> seen = open(1f);
        runFrames();
        String before = binding.dashboardSalesTotal.getText().toString();

        seen.clear();
        viewModel.retry();
        Robolectric.flushForegroundThreadScheduler();
        runFrames();
        for (String frame : seen) {
            assertEquals("an identical refresh shows no frames in between", before, frame);
        }

        seen.clear();
        orders.putOrder(DashboardFixtures.walkIn("late", "2026-12-01T10:00", 9));
        Robolectric.flushForegroundThreadScheduler();
        runFrames();
        String after = binding.dashboardSalesTotal.getText().toString();
        assertFalse("the total grew", before.equals(after));
        assertEquals("counts on from the old total, not from zero", before, seen.get(0));
        assertEquals(after, seen.get(seen.size() - 1));
    }
}
