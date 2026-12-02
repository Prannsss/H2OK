package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.os.Looper;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeNotificationRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.databinding.FragmentBuyerHomeBinding;
import com.h2ok.prannsss.app.databinding.FragmentBuyerInboxBinding;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.ui.buyer.BuyerFixtures;
import com.h2ok.prannsss.app.ui.buyer.home.BuyerHomeScreen;
import com.h2ok.prannsss.app.ui.buyer.home.BuyerHomeViewModel;
import com.h2ok.prannsss.app.ui.buyer.inbox.InboxScreen;
import com.h2ok.prannsss.app.ui.buyer.inbox.InboxViewModel;
import com.h2ok.prannsss.app.ui.buyer.inbox.UnreadCountViewModel;
import com.h2ok.prannsss.app.ui.components.NotificationPermissionCard;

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

/** Stage 5 previews of the buyer inbox, the home bell and the notification permission card. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class NotificationPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    private static final Instant NOW = AppOrderFixtures.NOW;
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final String UID = AppOrderFixtures.BUYER_UID;
    private static final int HEIGHT_DP = 780;

    @Test
    public void inboxLight() throws Exception {
        renderInbox("", "buyer_inbox_light", true);
    }

    @Test
    public void inboxDark() throws Exception {
        renderInbox("+night", "buyer_inbox_dark", true);
    }

    @Test
    public void inboxEmptyLight() throws Exception {
        renderInbox("", "buyer_inbox_empty_light", false);
    }

    @Test
    public void inboxEmptyDark() throws Exception {
        renderInbox("+night", "buyer_inbox_empty_dark", false);
    }

    @Test
    public void inboxFont200() throws Exception {
        applyQualifiers("");
        RuntimeEnvironment.setFontScale(2.0f);
        renderInbox("", "buyer_inbox_font200_light", true);
    }

    @Test
    public void homeBellUnreadLight() throws Exception {
        renderHome("", "buyer_home_bell_unread_light", false);
    }

    @Test
    public void homeBellUnreadDark() throws Exception {
        renderHome("+night", "buyer_home_bell_unread_dark", false);
    }

    @Test
    public void homeWithPermissionCardLight() throws Exception {
        renderHome("", "buyer_home_permission_card_light", true);
    }

    @Test
    public void permissionCardLight() throws Exception {
        renderCard("", "notification_permission_card_light");
    }

    @Test
    public void permissionCardDark() throws Exception {
        renderCard("+night", "notification_permission_card_dark");
    }

    private void renderInbox(String qualifiers, String name, boolean withItems) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn(UID, "maria@example.com");
        FakeNotificationRepository notifications = new FakeNotificationRepository();
        if (withItems) {
            notifications.add(UID, note("Station said yes", "Order WR-0043 was accepted.", "a", 4));
            notifications.add(UID, note("Gallons being filled", "Order WR-0043 is being prepared.", "a", 2));
            notifications.markRead(UID, "n1", result -> { });
            notifications.add(UID, note("Delivered and paid", "Order WR-0041 is complete. Thank you!", "c", 65));
            notifications.add(UID, note("Station couldn't take it",
                    "Order WR-0040 was declined: We are out of stock. Your demo payment is refunded (demo).",
                    "d", 26 * 60));
            notifications.markRead(UID, "n4", result -> { });
            notifications.add(UID, note("Voided by the station", "Order WR-0038 was voided by the station.",
                    "e", 5 * 24 * 60));
            notifications.markRead(UID, "n5", result -> { });
        }
        InboxViewModel viewModel = new InboxViewModel(auth, notifications, CLOCK);
        FragmentBuyerInboxBinding binding = FragmentBuyerInboxBinding.inflate(LayoutInflater.from(context));
        InboxScreen.bind(binding, viewModel, startedOwner(), orderId -> { });
        show(context, binding.getRoot());
        save(binding.getRoot(), context, HEIGHT_DP, name);
    }

    private static BuyerNotification note(String title, String body, String order, int minutesAgo) {
        return BuyerNotification.forOrder(title, body, "order-" + order, NOW.minusSeconds(minutesAgo * 60L));
    }

    private void renderHome(String qualifiers, String name, boolean showCard) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn(UID, "maria@example.com");
        FakeUserRepository users = new FakeUserRepository();
        users.setProfile(AppOrderFixtures.buyer());
        FakeOrderRepository orders = new FakeOrderRepository(CLOCK);
        orders.putOrder(BuyerFixtures.cashOrder("order-a", 43, OrderStatus.PREPARING, NOW.minusSeconds(1_800)));
        FakeStationRepository station = new FakeStationRepository();
        station.setSettings(StationSettings.defaults());
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        FakeNotificationRepository notifications = new FakeNotificationRepository();
        notifications.add(UID, note("Station said yes", "Order WR-0043 was accepted.", "a", 4));
        notifications.add(UID, note("Gallons being filled", "Order WR-0043 is being prepared.", "a", 2));
        notifications.add(UID, note("Station said yes", "Order WR-0042 was accepted.", "b", 90));
        BuyerHomeViewModel viewModel = new BuyerHomeViewModel(auth, users, orders, station, catalog, CLOCK);
        FragmentBuyerHomeBinding binding = FragmentBuyerHomeBinding.inflate(LayoutInflater.from(context));
        BuyerHomeScreen.bind(binding, viewModel, startedOwner(), new IdleHomeHost(), CLOCK);
        UnreadCountViewModel unread = new UnreadCountViewModel(auth, notifications);
        unread.getUnreadCount().observeForever(count -> binding.buyerHomeBell.setUnreadCount(count));
        binding.buyerHomePermissionCard.setVisibility(showCard ? View.VISIBLE : View.GONE);
        show(context, binding.getRoot());
        save(binding.getRoot(), context, HEIGHT_DP, name);
    }

    private void renderCard(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        NotificationPermissionCard card = new NotificationPermissionCard(context);
        FrameLayout frame = new FrameLayout(context);
        int margin = context.getResources().getDimensionPixelSize(R.dimen.screen_margin);
        frame.setPadding(margin, margin, margin, margin);
        frame.addView(card);
        show(context, frame);
        File out = PreviewRenderer.renderFullHeight(frame, width(context), surface(context), name);
        assertTrue(out.exists());
    }

    private static void save(View root, Context context, int heightDp, String name) throws Exception {
        int widthPx = width(context);
        int heightPx = Math.round(heightDp * context.getResources().getDisplayMetrics().density);
        root.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, widthPx, heightPx);
        File out = PreviewRenderer.render(root, widthPx, heightPx, surface(context), name);
        assertTrue(out.exists());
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
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(com.google.android.material.R.attr.colorSurface, value, true);
        return value.data;
    }

    private static void applyQualifiers(String qualifiers) {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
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
}
