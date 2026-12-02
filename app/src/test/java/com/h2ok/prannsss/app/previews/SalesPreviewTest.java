package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.os.Looper;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.databinding.FragmentSaleReceiptBinding;
import com.h2ok.prannsss.app.databinding.FragmentTodaySalesBinding;
import com.h2ok.prannsss.app.databinding.SheetVoidSaleBinding;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.ui.owner.sales.ReceiptFiles;
import com.h2ok.prannsss.app.ui.owner.sales.ReceiptModel;
import com.h2ok.prannsss.app.ui.owner.sales.ReceiptRenderer;
import com.h2ok.prannsss.app.ui.owner.sales.SaleReceiptScreen;
import com.h2ok.prannsss.app.ui.owner.sales.SaleReceiptViewModel;
import com.h2ok.prannsss.app.ui.owner.sales.SalesFixtures;
import com.h2ok.prannsss.app.ui.owner.sales.TodaySalesScreen;
import com.h2ok.prannsss.app.ui.owner.sales.TodaySalesViewModel;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

/** Stage 3 previews of the receipt, today's sales and the void sheet, light and dark. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class SalesPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    private static final Instant NOW = SalesFixtures.SALE_TIME;
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final String ORDER_ID = "o42";
    private static final int TODAY_HEIGHT_DP = 900;

    @Test
    public void receiptCashLight() throws Exception {
        renderReceipt("", "receipt_cash_light", SalesFixtures.cashSale(ORDER_ID, 42, NOW), true);
    }

    @Test
    public void receiptCashDark() throws Exception {
        renderReceipt("+night", "receipt_cash_dark", SalesFixtures.cashSale(ORDER_ID, 42, NOW),
                true);
    }

    @Test
    public void receiptGcashLight() throws Exception {
        renderReceipt("", "receipt_gcash_demo_light",
                SalesFixtures.gcashSale(ORDER_ID, 43, NOW), false);
    }

    @Test
    public void receiptGcashDark() throws Exception {
        renderReceipt("+night", "receipt_gcash_demo_dark",
                SalesFixtures.gcashSale(ORDER_ID, 43, NOW), false);
    }

    @Test
    public void receiptPendingLight() throws Exception {
        renderReceipt("", "receipt_pending_light", SalesFixtures.pendingSale(ORDER_ID, NOW), true);
    }

    @Test
    public void receiptPendingDark() throws Exception {
        renderReceipt("+night", "receipt_pending_dark",
                SalesFixtures.pendingSale(ORDER_ID, NOW), true);
    }

    @Test
    public void receiptVoidedLight() throws Exception {
        renderReceipt("", "receipt_voided_light", voidedSale(), false);
    }

    @Test
    public void receiptVoidedDark() throws Exception {
        renderReceipt("+night", "receipt_voided_dark", voidedSale(), false);
    }

    @Test
    public void todaySalesLight() throws Exception {
        renderToday("", "today_sales_light");
    }

    @Test
    public void todaySalesDark() throws Exception {
        renderToday("+night", "today_sales_dark");
    }

    @Test
    public void voidSheetLight() throws Exception {
        renderVoidSheet("", "void_sheet_light");
    }

    @Test
    public void voidSheetDark() throws Exception {
        renderVoidSheet("+night", "void_sheet_dark");
    }

    @Test
    public void sharedImage() throws Exception {
        File folder = new File(PreviewRenderer.outputDir(), "receipt_share_cache");
        ReceiptRenderer renderer = new ReceiptRenderer(RuntimeEnvironment.getApplication(),
                new ReceiptFiles(folder, ReceiptFiles.DEFAULT_KEEP));
        Order sale = SalesFixtures.cashSale(ORDER_ID, 42, NOW);
        ReceiptModel model = ReceiptModel.from(sale, "H2OK", "0995 395 2134");
        Bitmap bitmap = renderer.render(model);
        File out = new File(PreviewRenderer.outputDir(), "receipt_share_image.png");
        try (FileOutputStream stream = new FileOutputStream(out)) {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream));
        }
        assertTrue(out.length() > 0);
    }

    private static Order voidedSale() {
        return SalesFixtures.voided(SalesFixtures.cashSale(ORDER_ID, 42, NOW),
                VoidReason.OTHER, "Customer changed their mind");
    }

    private void renderReceipt(String qualifiers, String name, Order order, boolean fromCounter)
            throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeOrderRepository orders = new FakeOrderRepository(CLOCK);
        orders.putOrder(order);
        FakeStationRepository station = new FakeStationRepository();
        station.setSettings(SalesFixtures.station());
        SaleReceiptViewModel viewModel = new SaleReceiptViewModel(new SavedStateHandle(Map.of(
                SaleReceiptViewModel.ARG_ORDER_ID, order.getId(),
                SaleReceiptViewModel.ARG_FROM_COUNTER, fromCounter)), orders, station);
        FragmentSaleReceiptBinding binding = FragmentSaleReceiptBinding.inflate(
                LayoutInflater.from(context));
        SaleReceiptScreen.bind(binding, viewModel, startedOwner(), new IdleReceiptHost());
        show(context, binding.getRoot());
        save(binding.getRoot(), context, surface(context), name);
    }

    private void renderToday(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeOrderRepository orders = new FakeOrderRepository(CLOCK);
        orders.putOrder(SalesFixtures.cashSale("a", 38, Instant.parse("2026-11-30T01:10:00Z")));
        orders.putOrder(SalesFixtures.gcashSale("b", 39, Instant.parse("2026-11-30T03:25:00Z")));
        orders.putOrder(SalesFixtures.voided(SalesFixtures.cashSale("c", 40,
                Instant.parse("2026-11-30T05:40:00Z")), VoidReason.WRONG_AMOUNT, null));
        orders.putOrder(SalesFixtures.utangSale("d", 41, Instant.parse("2026-11-30T06:15:00Z"),
                "c1", "Aling Nena"));
        orders.putOrder(SalesFixtures.pendingSale("e", Instant.parse("2026-11-30T08:05:00Z")));
        TodaySalesViewModel viewModel = new TodaySalesViewModel(orders, CLOCK);
        FragmentTodaySalesBinding binding = FragmentTodaySalesBinding.inflate(
                LayoutInflater.from(context));
        TodaySalesScreen.bind(binding, viewModel, startedOwner(), orderId -> { });
        show(context, binding.getRoot());
        int widthPx = width(context);
        int heightPx = Math.round(TODAY_HEIGHT_DP * context.getResources().getDisplayMetrics().density);
        View root = binding.getRoot();
        root.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, widthPx, heightPx);
        File out = PreviewRenderer.render(root, widthPx, heightPx, surface(context), name);
        assertTrue(out.exists());
    }

    private void renderVoidSheet(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetVoidSaleBinding binding = SheetVoidSaleBinding.inflate(LayoutInflater.from(context));
        binding.voidSubtitle.setText(context.getString(R.string.sales_void_subtitle, "WR-0042"));
        binding.voidReasons.check(R.id.voidReasonOther);
        binding.voidNoteLayout.setHint(context.getString(R.string.sales_void_note_required));
        binding.voidNoteInput.setText("Customer changed their mind");
        show(context, binding.getRoot());
        save(binding.getRoot(), context, sheetSurface(context), name);
    }

    private static void save(View root, Context context, int background, String name)
            throws Exception {
        File out = PreviewRenderer.renderFullHeight(root, width(context), background, name);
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

    /** A host for screens that are only rendered, never interacted with. */
    private static final class IdleReceiptHost implements SaleReceiptScreen.Host {
        @Override
        public void showMessage(@StringRes int messageRes) {
        }

        @Override
        public void share(@NonNull ReceiptModel receipt) {
        }

        @Override
        public void startNewSale() {
        }

        @Override
        public void openVoid() {
        }
    }
}
