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
import androidx.annotation.StringRes;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeAddressRepository;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.databinding.FragmentNewOrderBinding;
import com.h2ok.prannsss.app.databinding.SheetDemoPayBinding;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.OrderDraftPricer;
import com.h2ok.prannsss.app.domain.order.OrderPlacementBuilder;
import com.h2ok.prannsss.app.domain.order.ReorderBuilder;
import com.h2ok.prannsss.app.domain.order.SlotOption;
import com.h2ok.prannsss.app.ui.buyer.order.DemoPayRequest;
import com.h2ok.prannsss.app.ui.buyer.order.DemoPayScreen;
import com.h2ok.prannsss.app.ui.buyer.order.DemoPayViewModel;
import com.h2ok.prannsss.app.ui.buyer.order.NewOrderScreen;
import com.h2ok.prannsss.app.ui.buyer.order.NewOrderViewModel;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.Random;

/** Stage 4 previews of the buyer's new-order steps and the demo pay sheet, light and dark. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class BuyerOrderPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    private static final Clock CLOCK = Clock.fixed(AppOrderFixtures.NOW, ZoneOffset.UTC);
    private static final float BIG_FONT_SCALE = 2.0f;
    private static final int TALL_HEIGHT_DP = 1300;
    private static final String ROUND = CatalogSeedData.ROUND5;
    private static final String JUG4 = CatalogSeedData.JUG4;

    @Test
    public void orderWhatLight() throws Exception {
        renderOrder("", "order_what_light", Stage.WHAT, TALL_HEIGHT_DP);
    }

    @Test
    public void orderWhatDark() throws Exception {
        renderOrder("+night", "order_what_dark", Stage.WHAT, TALL_HEIGHT_DP);
    }

    @Test
    public void orderWhatFont200() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderOrder("", "order_what_font200", Stage.WHAT, 2200);
    }

    @Test
    public void orderHowDeliveryLight() throws Exception {
        renderOrder("", "order_how_delivery_light", Stage.HOW, 1500);
    }

    @Test
    public void orderHowDeliveryDark() throws Exception {
        renderOrder("+night", "order_how_delivery_dark", Stage.HOW, 1500);
    }

    @Test
    public void orderPayReviewLight() throws Exception {
        renderOrder("", "order_pay_review_light", Stage.PAY, 1500);
    }

    @Test
    public void orderPayReviewDark() throws Exception {
        renderOrder("+night", "order_pay_review_dark", Stage.PAY, 1500);
    }

    @Test
    public void orderDemoPayLight() throws Exception {
        renderDemoPay("", "order_demo_pay_light");
    }

    @Test
    public void orderDemoPayDark() throws Exception {
        renderDemoPay("+night", "order_demo_pay_dark");
    }

    private enum Stage { WHAT, HOW, PAY }

    private void renderOrder(String qualifiers, String name, Stage stage, int heightDp) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        NewOrderViewModel viewModel = viewModel(stage);
        FragmentNewOrderBinding binding = FragmentNewOrderBinding.inflate(LayoutInflater.from(context));
        NewOrderScreen.bind(binding, viewModel, startedOwner(), new IdleHost());
        show(context, binding.getRoot());
        float density = context.getResources().getDisplayMetrics().density;
        File out = PreviewRenderer.render(layOut(binding.getRoot(), width(context), (int) (heightDp * density)),
                width(context), (int) (heightDp * density), surface(context), name);
        assertTrue(out.exists());
    }

    private void renderDemoPay(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        DemoPayViewModel viewModel = new DemoPayViewModel(
                (task, delay) -> () -> { });
        SheetDemoPayBinding binding = SheetDemoPayBinding.inflate(LayoutInflater.from(context));
        DemoPayScreen.bind(binding, viewModel, startedOwner(), new IdleDemoHost(),
                new DemoPayRequest(PaymentMethod.GCASH, 12_000L), true);
        show(context, binding.getRoot());
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(context), sheetSurface(context), name);
        assertTrue(out.exists());
    }

    private NewOrderViewModel viewModel(Stage stage) {
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        FakeStationRepository station = new FakeStationRepository();
        station.setSettings(StationSettings.defaults());
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn(AppOrderFixtures.BUYER_UID, "maria@example.com");
        FakeUserRepository users = new FakeUserRepository();
        users.setProfile(AppOrderFixtures.buyer());
        FakeAddressRepository addresses = new FakeAddressRepository();
        addresses.save(AppOrderFixtures.BUYER_UID, AppOrderFixtures.address(), result -> { });
        addresses.save(AppOrderFixtures.BUYER_UID, Address.builder().id("a2").line("Lot 5 Mabini Ave")
                .barangay("Dela Paz").city("Antipolo").landmark("").isDefault(false).build(), result -> { });
        FakeCustomerRepository customers = new FakeCustomerRepository();
        customers.putCustomer(AppOrderFixtures.customer(true, 50_000L, 45_000L));
        OrderDraftPricer pricer = new OrderDraftPricer(new PriceCalculator());
        NewOrderViewModel viewModel = new NewOrderViewModel(catalog, station, auth, users, addresses, customers,
                new FakeOrderRepository(CLOCK), new FakeNetworkStatus(), pricer,
                new OrderPlacementBuilder(pricer, CLOCK, new Random(7)), new ReorderBuilder(), CLOCK);
        viewModel.start(null);
        viewModel.setSizeQuantity(ROUND, 3);
        if (stage == Stage.WHAT) {
            viewModel.setSizeQuantity(JUG4, 0);
            viewModel.setAddonQuantity(CatalogSeedData.ADDON_CAP, 1);
            return viewModel;
        }
        viewModel.next();
        viewModel.selectFulfilment(Fulfilment.DELIVERY);
        SlotOption slot = viewModel.getState().getValue().getSlots().get(0);
        viewModel.selectSlot(slot);
        viewModel.setBorrowedGallons(1);
        if (stage == Stage.HOW) {
            return viewModel;
        }
        viewModel.next();
        viewModel.selectPaymentMethod(PaymentMethod.GCASH);
        return viewModel;
    }

    private static View layOut(View root, int widthPx, int heightPx) {
        root.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, widthPx, heightPx);
        return root;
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
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(2));
    }

    private static int width(Context context) {
        return context.getResources().getDisplayMetrics().widthPixels;
    }

    private static int surface(Context context) {
        return resolve(context, com.google.android.material.R.attr.colorSurface);
    }

    private static int sheetSurface(Context context) {
        return resolve(context, com.google.android.material.R.attr.colorSurfaceContainerLow);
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

    /** A host for a screen that is only rendered. */
    private static final class IdleHost implements NewOrderScreen.Host {
        @Override
        public void showMessage(@StringRes int messageRes) {
        }

        @Override
        public void openAddAddress() {
        }

        @Override
        public void onOrderPlaced(@NonNull Order order) {
        }

        @Override
        public void showDemoPay(@NonNull DemoPayRequest request) {
        }

        @Override
        public void onBackRequested() {
        }
    }

    /** A host for a demo pay sheet that is only rendered. */
    private static final class IdleDemoHost implements DemoPayScreen.Host {
        @Override
        public void onDemoPaid() {
        }

        @Override
        public void requestClose() {
        }
    }
}
