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

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeMaintenanceRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.databinding.FragmentOwnerAlertsBinding;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.ui.owner.alerts.OwnerAlertsScreen;
import com.h2ok.prannsss.app.ui.owner.alerts.OwnerAlertsViewModel;
import com.h2ok.prannsss.app.ui.owner.dashboard.DashboardFixtures;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

/** Previews of the owner Alerts screen: every section, and nothing to do. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class OwnerAlertsPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    private static final Instant NOW = DashboardFixtures.NOW;
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);
    private static final int FULL_HEIGHT_DP = 1_150;
    private static final int EMPTY_HEIGHT_DP = 640;

    @Test
    public void alertsLight() throws Exception {
        render("", true, "owner_alerts_light", FULL_HEIGHT_DP);
    }

    @Test
    public void alertsDark() throws Exception {
        render("+night", true, "owner_alerts_dark", FULL_HEIGHT_DP);
    }

    @Test
    public void alertsEmptyLight() throws Exception {
        render("", false, "owner_alerts_empty_light", EMPTY_HEIGHT_DP);
    }

    private void render(String qualifiers, boolean withAlerts, String name, int heightDp) throws Exception {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
        FakeOrderRepository orders = new FakeOrderRepository(CLOCK);
        FakeInventoryRepository inventory = new FakeInventoryRepository();
        FakeMaintenanceRepository maintenance = new FakeMaintenanceRepository(CLOCK);
        if (withAlerts) {
            orders.putOrder(pending("new1", "2026-12-01T10:12", "Maria Santos"));
            orders.putOrder(pending("new2", "2026-12-01T09:20", "Jun Cruz"));
            orders.putOrder(pending("gone", "2026-12-01T08:00", "Ana Reyes")
                    .cancelled(DashboardFixtures.manila("2026-12-01T09:40")));
            inventory.putItem(DashboardFixtures.item("caps", "Caps", 3, 20));
            inventory.putItem(DashboardFixtures.item("seals", "Seals", 5, 20));
            maintenance.putTask(task("t1", "Filter change", TODAY.minusDays(3)));
            maintenance.putTask(task("t2", "Tank cleaning", TODAY.plusDays(2)));
        }
        Activity context = Robolectric.buildActivity(Activity.class).setup().get();
        context.setTheme(R.style.Theme_H2OK);
        FragmentOwnerAlertsBinding binding = FragmentOwnerAlertsBinding.inflate(LayoutInflater.from(context));
        OwnerAlertsScreen.bind(binding, new OwnerAlertsViewModel(orders, inventory, maintenance, CLOCK),
                startedOwner(), new IdleHost());
        context.setContentView(binding.getRoot());
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(2));

        int widthPx = context.getResources().getDisplayMetrics().widthPixels;
        int heightPx = Math.round(heightDp * context.getResources().getDisplayMetrics().density);
        View root = binding.getRoot();
        root.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, widthPx, heightPx);
        assertTrue(PreviewRenderer.render(root, widthPx, heightPx, surface(context), name).exists());
    }

    private static Order pending(String id, String createdAt, String customer) {
        Order base = DashboardFixtures.appOrder(id, OrderStatus.PENDING, PaymentStatus.UNPAID, Fulfilment.PICKUP,
                null, 1, customer, null);
        Instant at = DashboardFixtures.manila(createdAt);
        return base.toBuilder().createdAt(at)
                .statusHistory(List.of(new StatusChange(OrderStatus.PENDING, at)))
                .build();
    }

    private static MaintenanceTask task(String id, String name, LocalDate nextDue) {
        return new MaintenanceTask.Builder().id(id).name(name).intervalDays(30).nextDue(nextDue)
                .createdAt(NOW).updatedAt(NOW).build();
    }

    private static int surface(Context context) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(com.google.android.material.R.attr.colorSurface, value, true);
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
    private static final class IdleHost implements OwnerAlertsScreen.Host {
        @Override
        public void openOrder(@NonNull String orderId) {
        }

        @Override
        public void openInventory() {
        }

        @Override
        public void openMaintenance() {
        }
    }
}
