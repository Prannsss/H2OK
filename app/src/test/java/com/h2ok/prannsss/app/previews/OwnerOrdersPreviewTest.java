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
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.databinding.FragmentOwnerOrderDetailBinding;
import com.h2ok.prannsss.app.databinding.FragmentOwnerOrdersBinding;
import com.h2ok.prannsss.app.databinding.SheetCompleteOrderBinding;
import com.h2ok.prannsss.app.databinding.SheetDeclineOrderBinding;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.StatusChange;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.order.CompletionBuilder;
import com.h2ok.prannsss.app.domain.order.HandlingFixtures;
import com.h2ok.prannsss.app.domain.order.OrderQueue;
import com.h2ok.prannsss.app.ui.owner.orders.CompleteScreen;
import com.h2ok.prannsss.app.ui.owner.orders.CompleteViewModel;
import com.h2ok.prannsss.app.ui.owner.orders.OrderFormViewModel;
import com.h2ok.prannsss.app.ui.owner.orders.OrderNotice;
import com.h2ok.prannsss.app.ui.owner.orders.OrderScreenFixtures;
import com.h2ok.prannsss.app.ui.owner.orders.OrderSheetKind;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrderActions;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrderDetailScreen;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrderDetailViewModel;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrdersScreen;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrdersViewModel;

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
import java.util.List;
import java.util.Map;

/** Stage 5 previews of the owner's Orders tab, order detail, decline and complete sheets. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class OwnerOrdersPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    private static final Instant NOW = OrderScreenFixtures.NOW;
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final float BIG_FONT_SCALE = 2.0f;
    private static final String ID = "o43";

    @Test
    public void newLight() throws Exception {
        renderList("", "owner_orders_new_light", OrderQueue.Segment.NEW, 760);
    }

    @Test
    public void newDark() throws Exception {
        renderList("+night", "owner_orders_new_dark", OrderQueue.Segment.NEW, 760);
    }

    @Test
    public void newFont200() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderList("", "owner_orders_new_font200_light", OrderQueue.Segment.NEW, 1900);
    }

    @Test
    public void newFont200Dark() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderList("+night", "owner_orders_new_font200_dark", OrderQueue.Segment.NEW, 1900);
    }

    @Test
    public void activeLight() throws Exception {
        renderList("", "owner_orders_active_light", OrderQueue.Segment.ACTIVE, 980);
    }

    @Test
    public void activeDark() throws Exception {
        renderList("+night", "owner_orders_active_dark", OrderQueue.Segment.ACTIVE, 980);
    }

    @Test
    public void doneLight() throws Exception {
        renderList("", "owner_orders_done_light", OrderQueue.Segment.DONE, 1100);
    }

    @Test
    public void doneDark() throws Exception {
        renderList("+night", "owner_orders_done_dark", OrderQueue.Segment.DONE, 1100);
    }

    @Test
    public void emptyNewLight() throws Exception {
        renderEmpty("", "owner_orders_empty_light");
    }

    @Test
    public void detailLight() throws Exception {
        renderDetail("", "owner_order_detail_light");
    }

    @Test
    public void detailDark() throws Exception {
        renderDetail("+night", "owner_order_detail_dark");
    }

    @Test
    public void declinedDetailLight() throws Exception {
        renderDeclinedDetail("", "owner_order_detail_declined_light");
    }

    @Test
    public void declineSheetLight() throws Exception {
        renderDecline("", "owner_decline_sheet_light");
    }

    @Test
    public void declineSheetDark() throws Exception {
        renderDecline("+night", "owner_decline_sheet_dark");
    }

    @Test
    public void completeCashLight() throws Exception {
        renderComplete("", "owner_complete_cash_light", PaymentMethod.CASH, 0L, "1000");
    }

    @Test
    public void completeCashDark() throws Exception {
        renderComplete("+night", "owner_complete_cash_dark", PaymentMethod.CASH, 0L, "1000");
    }

    @Test
    public void completeUtangLight() throws Exception {
        renderComplete("", "owner_complete_utang_light", PaymentMethod.UTANG, 10_000L, "");
    }

    @Test
    public void completeUtangOverLight() throws Exception {
        renderComplete("", "owner_complete_utang_over_light", PaymentMethod.UTANG, 50_000L, "");
    }

    @Test
    public void completeUtangOverDark() throws Exception {
        renderComplete("+night", "owner_complete_utang_over_dark", PaymentMethod.UTANG, 50_000L, "");
    }

    @Test
    public void completeDemoLight() throws Exception {
        renderComplete("", "owner_complete_demo_light", PaymentMethod.GCASH, 0L, "");
    }

    // Fixtures

    private static Order withHistory(Order order, OrderStatus status, List<OrderStatus> steps) {
        List<StatusChange> history = new java.util.ArrayList<>();
        long minutesAgo = 30L;
        for (OrderStatus step : steps) {
            history.add(new StatusChange(step, NOW.minusSeconds(minutesAgo * 60L)));
            minutesAgo -= 8L;
        }
        return order.toBuilder().status(status).statusHistory(history).build();
    }

    private static Order named(Order order, String name) {
        return order.toBuilder().customer(order.getCustomerId(), name).build();
    }

    private static void fillQueue(FakeOrderRepository orders, OrderQueue.Segment segment) {
        switch (segment) {
            case NEW:
                orders.putOrder(OrderScreenFixtures.pending("n1", 43, Fulfilment.DELIVERY,
                        PaymentMethod.CASH, NOW.minusSeconds(20)));
                orders.putOrder(named(OrderScreenFixtures.pending("n2", 44, Fulfilment.PICKUP,
                        PaymentMethod.GCASH, NOW.minusSeconds(180)), "Aling Nena"));
                break;
            case ACTIVE:
                orders.putOrder(OrderScreenFixtures.pending("n1", 43, Fulfilment.DELIVERY,
                        PaymentMethod.CASH, NOW.minusSeconds(20)));
                orders.putOrder(OrderScreenFixtures.in(OrderScreenFixtures.pending("a1", 40,
                        Fulfilment.DELIVERY), OrderStatus.ACCEPTED));
                orders.putOrder(named(OrderScreenFixtures.in(OrderScreenFixtures.pending("a2", 41,
                        Fulfilment.PICKUP), OrderStatus.PREPARING), "Aling Nena"));
                orders.putOrder(OrderScreenFixtures.in(OrderScreenFixtures.pending("a3", 39,
                        Fulfilment.DELIVERY, PaymentMethod.UTANG, NOW.minusSeconds(3600)),
                        OrderStatus.OUT_FOR_DELIVERY).toBuilder().riderNote("Kuya Jun, blue motorbike").build());
                break;
            default:
                Order completed = HandlingFixtures.completedPaid(Fulfilment.DELIVERY);
                orders.putOrder(completed.toBuilder().id("d1").number(
                        com.h2ok.prannsss.app.domain.model.OrderNumber.assigned(36)).build());
                orders.putOrder(OrderScreenFixtures.pending("d2", 37, Fulfilment.DELIVERY)
                        .declined(DeclineReason.OUT_OF_STOCK, null, NOW));
                orders.putOrder(named(OrderScreenFixtures.pending("d3", 38, Fulfilment.PICKUP,
                        PaymentMethod.GCASH, NOW.minusSeconds(900)).cancelled(NOW), "Aling Nena"));
                orders.putOrder(completed.toBuilder().id("d4").number(
                        com.h2ok.prannsss.app.domain.model.OrderNumber.assigned(35)).build()
                        .voided(VoidReason.WRONG_AMOUNT, null, NOW));
                break;
        }
    }

    private static OwnerOrderActions actions(FakeOrderRepository orders) {
        return new OwnerOrderActions(orders, new FakeNetworkStatus(),
                new CompletionBuilder(new StockCalculator(), CLOCK));
    }

    // Renderers

    private void renderList(String qualifiers, String name, OrderQueue.Segment segment, int heightDp)
            throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeOrderRepository orders = new FakeOrderRepository(CLOCK);
        fillQueue(orders, segment);
        if (segment == OrderQueue.Segment.ACTIVE) {
            // The fresh New order is also in the data so the tab shows its count.
            orders.putOrder(named(OrderScreenFixtures.pending("n2", 44, Fulfilment.PICKUP,
                    PaymentMethod.CASH, NOW.minusSeconds(180)), "Aling Nena"));
        }
        OwnerOrdersViewModel viewModel = new OwnerOrdersViewModel(orders, actions(orders), CLOCK);
        FragmentOwnerOrdersBinding binding = FragmentOwnerOrdersBinding.inflate(
                LayoutInflater.from(context));
        OwnerOrdersScreen.bind(binding, viewModel, startedOwner(), new IdleOrdersHost());
        viewModel.selectSegment(segment);
        show(context, binding.getRoot());
        renderFixedHeight(binding.getRoot(), context, heightDp, name);
    }

    private void renderEmpty(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeOrderRepository orders = new FakeOrderRepository(CLOCK);
        OwnerOrdersViewModel viewModel = new OwnerOrdersViewModel(orders, actions(orders), CLOCK);
        FragmentOwnerOrdersBinding binding = FragmentOwnerOrdersBinding.inflate(
                LayoutInflater.from(context));
        OwnerOrdersScreen.bind(binding, viewModel, startedOwner(), new IdleOrdersHost());
        show(context, binding.getRoot());
        renderFixedHeight(binding.getRoot(), context, 520, name);
    }

    private void renderDetail(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Order order = withHistory(HandlingFixtures.pending(Fulfilment.DELIVERY, PaymentMethod.CASH, 2)
                .toBuilder().id(ID).number(com.h2ok.prannsss.app.domain.model.OrderNumber.assigned(43))
                .riderNote("Kuya Jun, blue motorbike").build(), OrderStatus.OUT_FOR_DELIVERY,
                List.of(OrderStatus.PENDING, OrderStatus.ACCEPTED, OrderStatus.PREPARING,
                        OrderStatus.OUT_FOR_DELIVERY));
        renderDetailOf(order, name, 2050);
    }

    private void renderDeclinedDetail(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Order order = OrderScreenFixtures.pending(ID, 43, Fulfilment.DELIVERY)
                .declined(DeclineReason.OTHER, "We are closing early today", NOW);
        renderDetailOf(order, name, 1700);
    }

    private void renderDetailOf(Order order, String name, int heightDp) throws Exception {
        Activity context = attached();
        FakeOrderRepository orders = new FakeOrderRepository(CLOCK);
        orders.putOrder(order);
        FakeCustomerRepository customers = new FakeCustomerRepository();
        customers.putCustomer(OrderScreenFixtures.customer(0L));
        OwnerOrderDetailViewModel viewModel = new OwnerOrderDetailViewModel(new SavedStateHandle(
                Map.of(OwnerOrderDetailViewModel.ARG_ORDER_ID, order.getId())), orders, customers,
                actions(orders));
        FragmentOwnerOrderDetailBinding binding = FragmentOwnerOrderDetailBinding.inflate(
                LayoutInflater.from(context));
        OwnerOrderDetailScreen.bind(binding, viewModel, startedOwner(), new IdleDetailHost(), CLOCK);
        show(context, binding.getRoot());
        renderFixedHeight(binding.getRoot(), context, heightDp, name);
    }

    private void renderDecline(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetDeclineOrderBinding binding = SheetDeclineOrderBinding.inflate(LayoutInflater.from(context));
        binding.declineSubtitle.setText(context.getString(R.string.owner_orders_decline_subtitle, "WR-0043"));
        binding.declineReasons.check(R.id.declineReasonOther);
        binding.declineNoteLayout.setHint(context.getString(R.string.owner_orders_note_required));
        binding.declineNoteInput.setText("We are closing early today");
        show(context, binding.getRoot());
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(context),
                sheetSurface(context), name);
        assertTrue(out.exists());
    }

    private void renderComplete(String qualifiers, String name, PaymentMethod method, long balance,
            String cash) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeOrderRepository orders = new FakeOrderRepository(CLOCK);
        FakeCustomerRepository customers = new FakeCustomerRepository();
        orders.link(new FakeInventoryRepository(), customers);
        customers.putCustomer(OrderScreenFixtures.customer(balance));
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        Order order = OrderScreenFixtures.in(OrderScreenFixtures.pending(ID, 43, Fulfilment.DELIVERY,
                method, NOW.minusSeconds(900)), OrderStatus.OUT_FOR_DELIVERY);
        orders.putOrder(order);
        CompleteViewModel viewModel = new CompleteViewModel(new SavedStateHandle(Map.of(
                OrderFormViewModel.ARG_ORDER_ID, ID)), orders, catalog, customers, actions(orders));
        SheetCompleteOrderBinding binding = SheetCompleteOrderBinding.inflate(LayoutInflater.from(context));
        CompleteScreen.bind(binding, viewModel, startedOwner(), new IdleCompleteHost());
        if (!cash.isEmpty()) {
            viewModel.setCashText(cash);
        }
        show(context, binding.getRoot());
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(context),
                sheetSurface(context), name);
        assertTrue(out.exists());
    }

    private static void renderFixedHeight(View root, Context context, int heightDp, String name)
            throws Exception {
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

    private static final class IdleOrdersHost implements OwnerOrdersScreen.Host {
        @Override
        public void showNotice(@NonNull OrderNotice notice) {
        }

        @Override
        public void openOrder(@NonNull String orderId) {
        }

        @Override
        public void openSheet(@NonNull OrderSheetKind sheet, @NonNull String orderId) {
        }
    }

    private static final class IdleDetailHost implements OwnerOrderDetailScreen.Host {
        @Override
        public void showNotice(@NonNull OrderNotice notice) {
        }

        @Override
        public void openSheet(@NonNull OrderSheetKind sheet, @NonNull String orderId) {
        }

        @Override
        public void dial(@NonNull PhoneNumber phone) {
        }

        @Override
        public void text(@NonNull PhoneNumber phone) {
        }
    }

    private static final class IdleCompleteHost implements CompleteScreen.Host {
        @Override
        public void requestClose() {
        }

        @Override
        public void onOutcome(@NonNull OrderNotice notice) {
        }
    }
}
