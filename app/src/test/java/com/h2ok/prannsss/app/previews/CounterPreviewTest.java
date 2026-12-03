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
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.databinding.FragmentCounterBinding;
import com.h2ok.prannsss.app.databinding.SheetCustomerPickerBinding;
import com.h2ok.prannsss.app.databinding.SheetPaymentBinding;
import com.h2ok.prannsss.app.domain.CartLine;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.SaleBuilder;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.ui.owner.counter.CounterScreen;
import com.h2ok.prannsss.app.ui.owner.counter.CounterViewModel;
import com.h2ok.prannsss.app.ui.owner.counter.CustomerPickerScreen;
import com.h2ok.prannsss.app.ui.owner.counter.CustomerPickerViewModel;
import com.h2ok.prannsss.app.ui.owner.counter.PaymentScreen;
import com.h2ok.prannsss.app.ui.owner.counter.PaymentViewModel;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Random;

/** Stage 3 previews of the counter, the payment sheet and the customer picker, light and dark. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class CounterPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    private static final Instant NOW = Instant.parse("2026-11-30T09:30:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final float BIG_FONT_SCALE = 2.0f;

    @Test
    public void counterCartLight() throws Exception {
        renderCounter("", "counter_cart_light", true, false);
    }

    @Test
    public void counterCartDark() throws Exception {
        renderCounter("+night", "counter_cart_dark", true, false);
    }

    @Test
    public void counterEmptyLight() throws Exception {
        renderCounter("", "counter_empty_light", false, true);
    }

    @Test
    public void counterEmptyDark() throws Exception {
        renderCounter("+night", "counter_empty_dark", false, true);
    }

    @Test
    public void counterBigFont() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderCounter("", "counter_cart_font200", true, false);
    }

    @Test
    public void paymentCashLight() throws Exception {
        renderPayment("", "payment_cash_light", PaymentMethod.CASH, false);
    }

    @Test
    public void paymentCashDark() throws Exception {
        renderPayment("+night", "payment_cash_dark", PaymentMethod.CASH, false);
    }

    @Test
    public void paymentGcashLight() throws Exception {
        renderPayment("", "payment_gcash_light", PaymentMethod.GCASH, false);
    }

    @Test
    public void paymentGcashDark() throws Exception {
        renderPayment("+night", "payment_gcash_dark", PaymentMethod.GCASH, false);
    }

    @Test
    public void paymentUtangOverLight() throws Exception {
        renderPayment("", "payment_utang_over_light", PaymentMethod.UTANG, true);
    }

    @Test
    public void paymentUtangOverDark() throws Exception {
        renderPayment("+night", "payment_utang_over_dark", PaymentMethod.UTANG, true);
    }

    @Test
    public void customerPickerLight() throws Exception {
        renderPicker("", "customer_picker_light");
    }

    @Test
    public void customerPickerDark() throws Exception {
        renderPicker("+night", "customer_picker_dark");
    }

    private void renderCounter(String qualifiers, String name, boolean withCart, boolean emptyCatalog)
            throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        FakeNetworkStatus network = new FakeNetworkStatus();
        if (emptyCatalog) {
            network.setOnline(false);
        } else {
            catalog.ensureSeeded(result -> { });
        }
        CounterViewModel viewModel = new CounterViewModel(catalog, new FakeStationRepository(), network);
        if (withCart) {
            fillWalkInCart(viewModel);
        }
        FragmentCounterBinding binding = FragmentCounterBinding.inflate(LayoutInflater.from(context));
        CounterScreen.bind(binding, viewModel, startedOwner(), new IdleCounterHost());
        show(context, binding.getRoot());
        File out = PreviewRenderer.render(layOut(binding.getRoot(), context), width(context),
                height(context), surface(context), name);
        assertTrue(out.exists());
    }

    private void renderPayment(String qualifiers, String name, PaymentMethod method, boolean overLimit)
            throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        CounterViewModel counter = new CounterViewModel(catalog, new FakeStationRepository(),
                new FakeNetworkStatus());
        fillWalkInCart(counter);
        PaymentViewModel viewModel = new PaymentViewModel(new FakeOrderRepository(CLOCK),
                new SaleBuilder(new PriceCalculator(), new StockCalculator(), CLOCK, new Random(7)));
        viewModel.start(counter.saleContext());
        viewModel.selectMethod(method);
        if (method == PaymentMethod.CASH) {
            viewModel.setCashText("100");
        } else if (method == PaymentMethod.UTANG) {
            viewModel.selectCustomer(Customer.of("c1", "Maria Santos", PhoneNumber.parse("0917 123 4567"),
                    true, 50_000L, overLimit ? 49_000L : 10_000L, 120_000L, 14, NOW));
        }
        SheetPaymentBinding binding = SheetPaymentBinding.inflate(LayoutInflater.from(context));
        PaymentScreen.bind(binding, viewModel, startedOwner(), new IdlePaymentHost());
        show(context, binding.getRoot());
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(context),
                sheetSurface(context), name);
        assertTrue(out.exists());
    }

    private void renderPicker(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeCustomerRepository customers = new FakeCustomerRepository();
        customers.putCustomer(Customer.of("c1", "Maria Santos", PhoneNumber.parse("0917 123 4567"), true,
                50_000L, 12_000L, 0L, 0, NOW));
        customers.putCustomer(Customer.of("c2", "Ana Reyes", PhoneNumber.parse("0928 555 0101"), true,
                50_000L, 0L, 0L, 0, NOW));
        customers.putCustomer(Customer.of("c3", "Kuya Boy (sari-sari store)", null, false, 0L, 0L, 0L, 0, NOW));
        customers.putCustomer(Customer.of("c4", "Pedro Cruz", PhoneNumber.parse("0999 888 7777"), true,
                100_000L, 35_000L, 0L, 0, NOW));
        CustomerPickerViewModel viewModel = new CustomerPickerViewModel(customers, CLOCK);
        SheetCustomerPickerBinding binding = SheetCustomerPickerBinding.inflate(LayoutInflater.from(context));
        CustomerPickerScreen.bind(binding, viewModel, startedOwner(), customer -> { });
        show(context, binding.getRoot());
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(context),
                sheetSurface(context), name);
        assertTrue(out.exists());
    }

    private static void fillWalkInCart(CounterViewModel viewModel) {
        viewModel.add(CartLine.refill(CatalogSeedData.ROUND5, CatalogSeedData.PURIFIED, 1));
        viewModel.add(CartLine.refill(CatalogSeedData.ROUND5, CatalogSeedData.PURIFIED, 1));
        viewModel.add(CartLine.addon(CatalogSeedData.ADDON_CAP, 1));
    }

    private static View layOut(View root, Context context) {
        root.measure(View.MeasureSpec.makeMeasureSpec(width(context), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height(context), View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width(context), height(context));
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

    private static int height(Context context) {
        return context.getResources().getDisplayMetrics().heightPixels;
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

    /** A host for a counter that is only rendered. */
    private static final class IdleCounterHost implements CounterScreen.Host {
        @Override
        public void showMessage(@StringRes int messageRes) {
        }

        @Override
        public void openPayment() {
        }

        @Override
        public void openTodaySales() {
        }
    }

    /** A host for a payment sheet that is only rendered. */
    private static final class IdlePaymentHost implements PaymentScreen.Host {
        @Override
        public void chooseCustomer() {
        }

        @Override
        public void requestClose() {
        }

        @Override
        public void onSaleCompleted(@NonNull Order order) {
        }
    }
}
