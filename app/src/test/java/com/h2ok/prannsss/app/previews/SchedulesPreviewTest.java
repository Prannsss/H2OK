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
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeAddressRepository;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeScheduleRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.databinding.FragmentBuyerSchedulesBinding;
import com.h2ok.prannsss.app.databinding.FragmentOwnerOrderDetailBinding;
import com.h2ok.prannsss.app.databinding.FragmentOwnerStationDetailsBinding;
import com.h2ok.prannsss.app.databinding.FragmentScheduleEditorBinding;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.order.CompletionBuilder;
import com.h2ok.prannsss.app.domain.order.OrderDraftPricer;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;
import com.h2ok.prannsss.app.domain.schedule.ScheduleItems;
import com.h2ok.prannsss.app.ui.buyer.schedules.ScheduleEditorScreen;
import com.h2ok.prannsss.app.ui.buyer.schedules.ScheduleEditorViewModel;
import com.h2ok.prannsss.app.ui.buyer.schedules.SchedulesScreen;
import com.h2ok.prannsss.app.ui.buyer.schedules.SchedulesViewModel;
import com.h2ok.prannsss.app.ui.owner.StationDetailsScreen;
import com.h2ok.prannsss.app.ui.owner.StationDetailsViewModel;
import com.h2ok.prannsss.app.ui.owner.orders.OrderCardModel;
import com.h2ok.prannsss.app.ui.owner.orders.OrderCardView;
import com.h2ok.prannsss.app.ui.owner.orders.OrderNotice;
import com.h2ok.prannsss.app.ui.owner.orders.OrderScreenFixtures;
import com.h2ok.prannsss.app.ui.owner.orders.OrderSheetKind;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrderActions;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrderDetailScreen;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrderDetailViewModel;
import com.h2ok.prannsss.app.ui.owner.orders.ScheduledTagTest;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;

/**
 * Stage 6 previews of the buyer Schedules tab and editor, the owner's Scheduled tag and Reminder
 * time row, light and dark, drawn in an Activity window.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class SchedulesPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    private static final Instant NOW = ScheduleFixtures.NOW;
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final String UID = AppOrderFixtures.BUYER_UID;
    private static final int LIST_HEIGHT_DP = 1320;
    private static final int LIST_FONT_HEIGHT_DP = 3300;
    private static final int EMPTY_HEIGHT_DP = 760;
    private static final int EDITOR_HEIGHT_DP = 2600;
    private static final float BIG_FONT_SCALE = 2.0f;

    // ---- Buyer: Schedules tab ----

    @Test
    public void schedulesLight() throws Exception {
        renderSchedules("", "buyer_schedules_light", true, LIST_HEIGHT_DP);
    }

    @Test
    public void schedulesDark() throws Exception {
        renderSchedules("+night", "buyer_schedules_dark", true, LIST_HEIGHT_DP);
    }

    @Test
    public void schedulesEmptyLight() throws Exception {
        renderSchedules("", "buyer_schedules_empty_light", false, EMPTY_HEIGHT_DP);
    }

    @Test
    public void schedulesEmptyDark() throws Exception {
        renderSchedules("+night", "buyer_schedules_empty_dark", false, EMPTY_HEIGHT_DP);
    }

    @Test
    public void schedulesFont200Light() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderSchedules("", "buyer_schedules_font200_light", true, LIST_FONT_HEIGHT_DP);
    }

    @Test
    public void schedulesFont200Dark() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderSchedules("+night", "buyer_schedules_font200_dark", true, LIST_FONT_HEIGHT_DP);
    }

    // ---- Buyer: editor ----

    @Test
    public void editorLight() throws Exception {
        renderEditor("", "schedule_editor_light", false);
    }

    @Test
    public void editorDark() throws Exception {
        renderEditor("+night", "schedule_editor_dark", false);
    }

    @Test
    public void editorErrorsLight() throws Exception {
        renderEditor("", "schedule_editor_errors_light", true);
    }

    @Test
    public void editorErrorsDark() throws Exception {
        renderEditor("+night", "schedule_editor_errors_dark", true);
    }

    // ---- Owner ----

    @Test
    public void ownerScheduledCardLight() throws Exception {
        renderScheduledCard("", "owner_order_card_scheduled_light");
    }

    @Test
    public void ownerScheduledCardDark() throws Exception {
        renderScheduledCard("+night", "owner_order_card_scheduled_dark");
    }

    @Test
    public void ownerScheduledDetailLight() throws Exception {
        renderScheduledDetail("", "owner_order_detail_scheduled_light");
    }

    @Test
    public void ownerScheduledDetailDark() throws Exception {
        renderScheduledDetail("+night", "owner_order_detail_scheduled_dark");
    }

    @Test
    public void ownerReminderTimeLight() throws Exception {
        renderReminder("", "owner_reminder_time_light");
    }

    @Test
    public void ownerReminderTimeDark() throws Exception {
        renderReminder("+night", "owner_reminder_time_dark");
    }

    // ---- Renderers ----

    private Schedule weeklyCash() {
        return ScheduleFixtures.weekly("a", DayOfWeek.MONDAY, DayOfWeek.THURSDAY);
    }

    private void renderSchedules(String qualifiers, String name, boolean withData, int heightDp)
            throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn(UID, "maria@example.com");
        FakeScheduleRepository schedules = new FakeScheduleRepository(CLOCK);
        if (withData) {
            schedules.seed(weeklyCash());
            schedules.seed(ScheduleFixtures.builder("b", Set.of(DayOfWeek.WEDNESDAY))
                    .items(ScheduleItems.of(Map.of(CatalogSeedData.ROUND5, 2), CatalogSeedData.PURIFIED,
                            Map.of(CatalogSeedData.ADDON_CAP, 1)))
                    .fulfilment(Fulfilment.FETCH_REFILL).intervalWeeks(2).slot(AppOrderFixtures.AFTERNOON)
                    .paymentMethod(PaymentMethod.GCASH).startDate(LocalDate.of(2026, 11, 25))
                    .skipDate(LocalDate.of(2026, 12, 2)).build());
            schedules.seed(ScheduleFixtures.builder("c", Set.of(DayOfWeek.SATURDAY))
                    .items(ScheduleItems.of(Map.of(CatalogSeedData.JUG4, 4), CatalogSeedData.PURIFIED, Map.of()))
                    .paymentMethod(PaymentMethod.UTANG).active(false).build());
            schedules.seed(ScheduleFixtures.builder("d", Set.of(DayOfWeek.TUESDAY))
                    .items(ScheduleItems.of(Map.of(CatalogSeedData.ROUND5, 1), CatalogSeedData.MINERAL, Map.of()))
                    .paymentMethod(PaymentMethod.MAYA).build());
        }
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        SchedulesViewModel viewModel = new SchedulesViewModel(auth, schedules, new FakeOrderRepository(CLOCK),
                catalog, new FakeNetworkStatus(), CLOCK);
        FragmentBuyerSchedulesBinding binding = FragmentBuyerSchedulesBinding.inflate(
                LayoutInflater.from(context));
        SchedulesScreen.bind(binding, viewModel, startedOwner(), new IdleSchedulesHost(), CLOCK);
        show(context, binding.getRoot());
        saveFixed(binding.getRoot(), context, heightDp, name);
    }

    private void renderEditor(String qualifiers, String name, boolean errors)
            throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn(UID, "maria@example.com");
        FakeUserRepository users = new FakeUserRepository();
        users.setProfile(AppOrderFixtures.buyer());
        FakeAddressRepository addresses = new FakeAddressRepository();
        if (!errors) {
            addresses.save(UID, AppOrderFixtures.address(), result -> { });
        }
        FakeCustomerRepository customers = new FakeCustomerRepository();
        customers.putCustomer(AppOrderFixtures.customer(true, 50_000L, 0L));
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        FakeStationRepository station = new FakeStationRepository();
        station.setSettings(StationSettings.defaults());
        ScheduleEditorViewModel viewModel = new ScheduleEditorViewModel(new FakeScheduleRepository(CLOCK), catalog,
                station, auth, users, addresses, customers, new FakeNetworkStatus(),
                new OrderDraftPricer(new PriceCalculator()), CLOCK);
        viewModel.start(null);
        if (errors) {
            viewModel.setStartDate(null);
            viewModel.save();
        } else {
            viewModel.setSizeQuantity(CatalogSeedData.ROUND5, 3);
            viewModel.setAddonQuantity(CatalogSeedData.ADDON_CAP, 1);
            viewModel.selectSlot(AppOrderFixtures.MORNING);
            viewModel.setDay(DayOfWeek.MONDAY, true);
            viewModel.setDay(DayOfWeek.THURSDAY, true);
            viewModel.selectPaymentMethod(PaymentMethod.GCASH);
        }
        FragmentScheduleEditorBinding binding = FragmentScheduleEditorBinding.inflate(
                LayoutInflater.from(context));
        ScheduleEditorScreen.bind(binding, viewModel, startedOwner(), new IdleEditorHost());
        show(context, binding.getRoot());
        saveFixed(binding.getRoot(), context, EDITOR_HEIGHT_DP, name);
    }

    private void renderScheduledCard(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FrameLayout frame = new FrameLayout(context);
        int margin = context.getResources().getDimensionPixelSize(R.dimen.screen_margin);
        frame.setPadding(margin, margin, margin, margin);
        Order scheduled = ScheduledTagTest.scheduledOrder().toBuilder()
                .createdAt(OrderScreenFixtures.NOW.minusSeconds(3_600)).build();
        android.widget.LinearLayout column = new android.widget.LinearLayout(context);
        column.setOrientation(android.widget.LinearLayout.VERTICAL);
        OrderCardView card = new OrderCardView(context);
        card.bind(OrderCardModel.of(scheduled, OrderScreenFixtures.NOW));
        column.addView(card);
        OrderCardView plain = new OrderCardView(context);
        plain.bind(OrderCardModel.of(OrderScreenFixtures.pending("o2", 43, Fulfilment.DELIVERY),
                OrderScreenFixtures.NOW));
        android.widget.LinearLayout.LayoutParams params = new android.widget.LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = margin;
        column.addView(plain, params);
        frame.addView(column);
        show(context, frame);
        File out = PreviewRenderer.renderFullHeight(frame, width(context), surface(context), name);
        assertTrue(out.exists());
    }

    private void renderScheduledDetail(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        Order order = ScheduledTagTest.scheduledOrder();
        FakeOrderRepository orders = new FakeOrderRepository(CLOCK);
        orders.putOrder(order);
        FakeCustomerRepository customers = new FakeCustomerRepository();
        customers.putCustomer(OrderScreenFixtures.customer(0L));
        OwnerOrderDetailViewModel viewModel = new OwnerOrderDetailViewModel(new SavedStateHandle(
                Map.of(OwnerOrderDetailViewModel.ARG_ORDER_ID, order.getId())), orders, customers,
                new OwnerOrderActions(orders, new FakeNetworkStatus(),
                        new CompletionBuilder(new StockCalculator(), CLOCK)));
        FragmentOwnerOrderDetailBinding binding = FragmentOwnerOrderDetailBinding.inflate(
                LayoutInflater.from(context));
        OwnerOrderDetailScreen.bind(binding, viewModel, startedOwner(), new IdleDetailHost(), CLOCK);
        show(context, binding.getRoot());
        saveFixed(binding.getRoot(), context, 1500, name);
    }

    private void renderReminder(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeStationRepository repository = new FakeStationRepository();
        repository.setSettings(StationSettings.defaults());
        StationDetailsViewModel viewModel = new StationDetailsViewModel(repository, CLOCK, new FakeNetworkStatus());
        FragmentOwnerStationDetailsBinding binding = FragmentOwnerStationDetailsBinding.inflate(
                LayoutInflater.from(context));
        StationDetailsScreen.bind(binding, viewModel, startedOwner(), new IdleStationHost());
        View section = binding.ownerReminderSection;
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

    private static final class IdleSchedulesHost implements SchedulesScreen.Host {
        @Override
        public void openEditor(@Nullable String scheduleId) {
        }

        @Override
        public void showMessage(@StringRes int messageRes) {
        }
    }

    private static final class IdleEditorHost implements ScheduleEditorScreen.Host {
        @Override
        public void showMessage(@StringRes int messageRes) {
        }

        @Override
        public void openAddAddress() {
        }

        @Override
        public void pickDate(@Nullable LocalDate initial, @Nullable LocalDate earliest,
                @NonNull ScheduleEditorScreen.OnDatePickedListener listener) {
        }

        @Override
        public void onSaved(@NonNull Schedule schedule) {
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

    private static final class IdleStationHost implements StationDetailsScreen.Host {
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
