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
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.databinding.FragmentOwnerDashboardBinding;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.order.OrderQueue;
import com.h2ok.prannsss.app.ui.owner.dashboard.DashboardFixtures;
import com.h2ok.prannsss.app.ui.owner.dashboard.DashboardScreen;
import com.h2ok.prannsss.app.ui.owner.dashboard.DashboardViewModel;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

/** Stage 8 previews of the owner Dashboard: a busy day and a quiet day, light and dark, and 200% font. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class DashboardPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    private static final Clock CLOCK = Clock.fixed(DashboardFixtures.NOW, ZoneOffset.UTC);
    private static final float BIG_FONT_SCALE = 2.0f;

    @Test
    public void busyLight() throws Exception {
        render("", busy(), "owner_dashboard_busy_light");
    }

    @Test
    public void busyDark() throws Exception {
        render("+night", busy(), "owner_dashboard_busy_dark");
    }

    @Test
    public void busyBellBadgeLight() throws Exception {
        render("", busy(), "owner_dashboard_bell_badge_light", 3);
    }

    @Test
    public void busyBellOverflowDark() throws Exception {
        render("+night", busy(), "owner_dashboard_bell_badge_dark", 12);
    }

    @Test
    public void quietLight() throws Exception {
        render("", quiet(), "owner_dashboard_quiet_light");
    }

    @Test
    public void quietDark() throws Exception {
        render("+night", quiet(), "owner_dashboard_quiet_dark");
    }

    @Test
    public void busyFont200Light() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        render("", busy(), "owner_dashboard_busy_font200_light");
    }

    @Test
    public void salesFailedLight() throws Exception {
        render("", salesFailed(), "owner_dashboard_sales_failed_light");
    }

    @Test
    public void loadingLight() throws Exception {
        applyQualifiers("");
        Activity context = attached();
        FragmentOwnerDashboardBinding binding = FragmentOwnerDashboardBinding.inflate(LayoutInflater.from(context));
        binding.dashboardContent.setVisibility(View.GONE);
        binding.dashboardLoading.setVisibility(View.VISIBLE);
        show(context, binding.getRoot());
        save(binding.getRoot(), context, "owner_dashboard_loading_light");
    }

    // ---- Data ----

    private static DashboardViewModel busy() {
        FakeOrderRepository orders = new FakeOrderRepository(CLOCK);
        for (Order order : DashboardFixtures.busyDay()) {
            orders.putOrder(order);
        }
        return viewModel(orders, DashboardFixtures.lowItems(), true);
    }

    private static DashboardViewModel quiet() {
        return viewModel(new FakeOrderRepository(CLOCK), DashboardFixtures.fineItems(), false);
    }

    private static DashboardViewModel salesFailed() {
        FakeOrderRepository orders = new FakeOrderRepository(CLOCK) {
            @NonNull
            @Override
            public LiveData<Result<List<Order>>> observeCompletedBetween(@NonNull Instant start,
                    @NonNull Instant end) {
                return new MutableLiveData<>(Result.failure(AppError.of(AppError.Kind.UNKNOWN, "not implemented")));
            }
        };
        for (Order order : DashboardFixtures.busyDay()) {
            orders.putOrder(order);
        }
        return viewModel(orders, DashboardFixtures.lowItems(), true);
    }

    private static DashboardViewModel viewModel(FakeOrderRepository orders, List<InventoryItem> items,
            boolean named) {
        FakeInventoryRepository inventory = new FakeInventoryRepository();
        for (InventoryItem item : items) {
            inventory.putItem(item);
        }
        FakeAuthRepository auth = new FakeAuthRepository();
        FakeUserRepository users = new FakeUserRepository();
        if (named) {
            auth.setSignedIn("owner1", "rosa@example.com");
            users.setProfile(UserProfile.builder().uid("owner1").role(Role.OWNER).fullName("Rosa Dela Cruz")
                    .email("rosa@example.com").onboardingComplete(true).build());
        }
        return new DashboardViewModel(auth, users, orders, inventory, CLOCK);
    }

    // ---- Rendering ----

    private void render(String qualifiers, DashboardViewModel viewModel, String name) throws Exception {
        render(qualifiers, viewModel, name, 0);
    }

    private void render(String qualifiers, DashboardViewModel viewModel, String name, int bellCount)
            throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FragmentOwnerDashboardBinding binding = FragmentOwnerDashboardBinding.inflate(LayoutInflater.from(context));
        binding.dashboardBell.setDescriptions(R.string.owner_alerts_bell_description,
                R.plurals.owner_alerts_bell_description_count);
        binding.dashboardBell.setUnreadCount(bellCount);
        DashboardScreen.bind(binding, viewModel, startedOwner(), new IdleHost());
        show(context, binding.getRoot());
        save(binding.getRoot(), context, name);
    }

    private static void save(View root, Context context, String name) throws Exception {
        int surface = resolve(context, com.google.android.material.R.attr.colorSurface);
        int width = context.getResources().getDisplayMetrics().widthPixels;
        assertTrue(PreviewRenderer.renderFullHeight(root, width, surface, name).exists());
    }

    private static void applyQualifiers(String qualifiers) {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
    }

    private static Activity attached() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        return activity;
    }

    private static void show(Activity activity, View root) {
        activity.setContentView(root);
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(2));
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
    private static final class IdleHost implements DashboardScreen.Host {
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
    }
}
