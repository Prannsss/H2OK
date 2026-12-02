package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.os.Looper;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.databinding.FragmentBuyerHomeBinding;
import com.h2ok.prannsss.app.databinding.FragmentBuyerOrdersBinding;
import com.h2ok.prannsss.app.databinding.FragmentOrderTrackingBinding;
import com.h2ok.prannsss.app.databinding.FragmentOwnerStationDetailsBinding;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.ui.buyer.BuyerFixtures;
import com.h2ok.prannsss.app.ui.buyer.home.BuyerHomeScreen;
import com.h2ok.prannsss.app.ui.buyer.home.BuyerHomeViewModel;
import com.h2ok.prannsss.app.ui.buyer.orders.OrderTrackingScreen;
import com.h2ok.prannsss.app.ui.buyer.orders.OrderTrackingViewModel;
import com.h2ok.prannsss.app.ui.buyer.orders.OrdersScreen;
import com.h2ok.prannsss.app.ui.buyer.orders.OrdersViewModel;
import com.h2ok.prannsss.app.ui.owner.SlotField;
import com.h2ok.prannsss.app.ui.owner.StationDetailsScreen;
import com.h2ok.prannsss.app.ui.owner.StationDetailsViewModel;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;

import java.util.Map;

/**
 * Stage 4 previews of buyer Home, the Orders tab, order tracking and the owner delivery slots
 * editor, light and dark, drawn in an Activity window.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class BuyerOrderingPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    private static final Instant NOW = AppOrderFixtures.NOW;
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final int HOME_HEIGHT_DP = 1300;
    private static final int HOME_FONT_HEIGHT_DP = 2400;
    private static final int ORDERS_HEIGHT_DP = 1350;
    private static final int TRACKING_HEIGHT_DP = 1250;
    private static final float BIG_FONT_SCALE = 2.0f;
    private static final String ORDER_ID = "o43";

    @Test
    public void homeActiveLight() throws Exception {
        renderHome("", "buyer_home_active_light", true);
    }

    @Test
    public void homeActiveDark() throws Exception {
        renderHome("+night", "buyer_home_active_dark", true);
    }

    @Test
    public void homeEmptyLight() throws Exception {
        renderHome("", "buyer_home_empty_light", false);
    }

    @Test
    public void homeEmptyDark() throws Exception {
        renderHome("+night", "buyer_home_empty_dark", false);
    }

    @Test
    public void homeFont200Light() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderHome("", "buyer_home_font200_light", true, HOME_FONT_HEIGHT_DP);
    }

    @Test
    public void homeFont200Dark() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderHome("+night", "buyer_home_font200_dark", true, HOME_FONT_HEIGHT_DP);
    }

    @Test
    public void ordersLight() throws Exception {
        renderOrders("", "buyer_orders_light");
    }

    @Test
    public void ordersDark() throws Exception {
        renderOrders("+night", "buyer_orders_dark");
    }

    @Test
    public void trackingPendingLight() throws Exception {
        renderTracking("", "order_tracking_pending_light",
                BuyerFixtures.cashOrder(ORDER_ID, 43, OrderStatus.PENDING, NOW.minusSeconds(120)));
    }

    @Test
    public void trackingPendingDark() throws Exception {
        renderTracking("+night", "order_tracking_pending_dark",
                BuyerFixtures.cashOrder(ORDER_ID, 43, OrderStatus.PENDING, NOW.minusSeconds(120)));
    }

    @Test
    public void trackingOutForDeliveryLight() throws Exception {
        renderTracking("", "order_tracking_out_for_delivery_light", outForDelivery());
    }

    @Test
    public void trackingOutForDeliveryDark() throws Exception {
        renderTracking("+night", "order_tracking_out_for_delivery_dark", outForDelivery());
    }

    @Test
    public void trackingRefundedLight() throws Exception {
        renderTracking("", "order_tracking_refunded_light",
                BuyerFixtures.gcashOrder(ORDER_ID, 43, OrderStatus.CANCELLED, NOW.minusSeconds(3_600)));
    }

    @Test
    public void slotsEditorLight() throws Exception {
        renderSlots("", "owner_slots_editor_light");
    }

    @Test
    public void slotsEditorDark() throws Exception {
        renderSlots("+night", "owner_slots_editor_dark");
    }

    private static Order outForDelivery() {
        return BuyerFixtures.gcashOrder(ORDER_ID, 43, OrderStatus.OUT_FOR_DELIVERY, NOW.minusSeconds(3_600));
    }

    private void renderHome(String qualifiers, String name, boolean withOrders) throws Exception {
        renderHome(qualifiers, name, withOrders, HOME_HEIGHT_DP);
    }

    private void renderHome(String qualifiers, String name, boolean withOrders, int heightDp)
            throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn(AppOrderFixtures.BUYER_UID, "maria@example.com");
        FakeUserRepository users = new FakeUserRepository();
        users.setProfile(AppOrderFixtures.buyer());
        FakeOrderRepository orders = new FakeOrderRepository(CLOCK);
        if (withOrders) {
            orders.putOrder(BuyerFixtures.cashOrder("past", 41, OrderStatus.COMPLETED,
                    NOW.minusSeconds(3 * 86_400L)));
            orders.putOrder(BuyerFixtures.cashOrder(ORDER_ID, 43, OrderStatus.PREPARING,
                    NOW.minusSeconds(1_800)));
        }
        FakeStationRepository station = new FakeStationRepository();
        station.setSettings(StationSettings.defaults());
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        BuyerHomeViewModel viewModel = new BuyerHomeViewModel(auth, users, orders, station, catalog, CLOCK);
        FragmentBuyerHomeBinding binding = FragmentBuyerHomeBinding.inflate(LayoutInflater.from(context));
        BuyerHomeScreen.bind(binding, viewModel, startedOwner(), new IdleHomeHost(), CLOCK);
        show(context, binding.getRoot());
        saveFixed(binding.getRoot(), context, heightDp, name);
    }

    private void renderOrders(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn(AppOrderFixtures.BUYER_UID, "maria@example.com");
        FakeOrderRepository orders = new FakeOrderRepository(CLOCK);
        orders.putOrder(BuyerFixtures.cashOrder("a", 43, OrderStatus.PREPARING, NOW.minusSeconds(1_800)));
        orders.putOrder(BuyerFixtures.gcashOrder("b", 42, OrderStatus.PENDING, NOW.minusSeconds(7_200)));
        orders.putOrder(BuyerFixtures.cashOrder("c", 41, OrderStatus.COMPLETED, NOW.minusSeconds(2 * 86_400L)));
        orders.putOrder(BuyerFixtures.gcashOrder("d", 40, OrderStatus.CANCELLED, NOW.minusSeconds(4 * 86_400L)));
        orders.putOrder(BuyerFixtures.cashOrder("e", 39, OrderStatus.DECLINED, NOW.minusSeconds(6 * 86_400L)));
        OrdersViewModel viewModel = new OrdersViewModel(auth, orders);
        FragmentBuyerOrdersBinding binding = FragmentBuyerOrdersBinding.inflate(LayoutInflater.from(context));
        OrdersScreen.bind(binding, viewModel, startedOwner(), new IdleOrdersHost());
        show(context, binding.getRoot());
        saveFixed(binding.getRoot(), context, ORDERS_HEIGHT_DP, name);
    }

    private void renderTracking(String qualifiers, String name, Order order) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeOrderRepository orders = new FakeOrderRepository(CLOCK);
        orders.putOrder(order);
        FakeStationRepository station = new FakeStationRepository();
        station.setSettings(StationSettings.defaults());
        OrderTrackingViewModel viewModel = new OrderTrackingViewModel(new SavedStateHandle(
                Map.of(OrderTrackingViewModel.ARG_ORDER_ID, order.getId())), orders, station,
                new FakeNetworkStatus());
        FragmentOrderTrackingBinding binding = FragmentOrderTrackingBinding.inflate(
                LayoutInflater.from(context));
        OrderTrackingScreen.bind(binding, viewModel, startedOwner(), new IdleTrackingHost(), CLOCK);
        show(context, binding.getRoot());
        saveFixed(binding.getRoot(), context, TRACKING_HEIGHT_DP, name);
    }

    private void renderSlots(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeStationRepository repository = new FakeStationRepository();
        repository.setSettings(StationSettings.defaults());
        StationDetailsViewModel viewModel = new StationDetailsViewModel(repository, CLOCK,
                new FakeNetworkStatus());
        viewModel.addSlot();
        viewModel.setSlotTime(1, SlotField.START, LocalTime.of(10, 30));
        FragmentOwnerStationDetailsBinding binding = FragmentOwnerStationDetailsBinding.inflate(
                LayoutInflater.from(context));
        StationDetailsScreen.bind(binding, viewModel, startedOwner(), new IdleOwnerHost());
        // Show only the delivery slots section, not the whole long screen.
        View section = binding.ownerSlotsSection;
        ((ViewGroup) section.getParent()).removeView(section);
        FrameLayout frame = new FrameLayout(context);
        int margin = context.getResources().getDimensionPixelSize(R.dimen.screen_margin);
        frame.setPadding(margin, margin, margin, margin);
        frame.addView(section);
        show(context, frame);
        File out = PreviewRenderer.renderFullHeight(frame, width(context), surface(context), name);
        assertTrue(out.exists());
    }

    private static void saveFixed(View root, Context context, int heightDp, String name) throws Exception {
        int widthPx = width(context);
        int heightPx = Math.round(heightDp * context.getResources().getDisplayMetrics().density);
        root.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, widthPx, heightPx);
        File out = PreviewRenderer.render(root, widthPx, heightPx, surface(context), name);
        assertTrue(out.exists());
    }

    private static void applyQualifiers(String qualifiers) {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
    }

    /** An activity whose window shows the view, so progress indicators draw. */
    private static Activity attached() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        return activity;
    }

    private static void show(Activity activity, View root) {
        activity.setContentView(root);
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2));
    }

    private static int width(Context context) {
        return context.getResources().getDisplayMetrics().widthPixels;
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

    private static final class IdleHomeHost implements BuyerHomeScreen.Host {
        @Override
        public void openTracking(@NonNull String orderId) {
        }

        @Override
        public void openReorder(@NonNull String orderId) {
        }

        @Override
        public void openNewOrder() {
        }

        @Override
        public void openInbox() {
        }
    }

    private static final class IdleOrdersHost implements OrdersScreen.Host {
        @Override
        public void openTracking(@NonNull String orderId) {
        }

        @Override
        public void openReorder(@NonNull String orderId) {
        }
    }

    private static final class IdleTrackingHost implements OrderTrackingScreen.Host {
        @Override
        public void showMessage(@StringRes int messageRes) {
        }

        @Override
        public void confirmCancel(@NonNull Order order, @NonNull Runnable onConfirm) {
        }

        @Override
        public void dial(@NonNull PhoneNumber phone) {
        }
    }

    private static final class IdleOwnerHost implements StationDetailsScreen.Host {
        @Override
        public void showMessage(@StringRes int messageRes) {
        }

        @Override
        public void pickTime(@StringRes int titleRes, @NonNull LocalTime initial,
                @NonNull StationDetailsScreen.OnTimePickedListener listener) {
        }

        @Override
        public void confirmDeleteSlot(@NonNull DeliverySlot slot, @NonNull Runnable onConfirm) {
        }
    }
}
