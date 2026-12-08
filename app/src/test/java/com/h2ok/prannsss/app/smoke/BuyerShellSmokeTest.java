package com.h2ok.prannsss.app.smoke;

import static com.h2ok.prannsss.app.smoke.SmokeSupport.assertAt;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.back;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.controller;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.settle;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.tap;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.tapFirstRow;
import static org.junit.Assert.assertFalse;

import android.view.View;

import androidx.navigation.NavController;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.navigation.NavigationBarView;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeAddressRepository;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeNotificationRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeScheduleRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.data.repo.AddressRepository;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.data.repo.ScheduleRepository;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.order.AppOrderFixtures;
import com.h2ok.prannsss.app.domain.schedule.ScheduleFixtures;
import com.h2ok.prannsss.app.previews.NoMotionRule;
import com.h2ok.prannsss.app.ui.buyer.BuyerActivity;
import com.h2ok.prannsss.app.ui.buyer.BuyerNavigator;
import com.h2ok.prannsss.app.ui.buyer.schedules.SchedulesScreen;

import dagger.hilt.android.testing.HiltAndroidRule;
import dagger.hilt.android.testing.HiltAndroidTest;
import dagger.hilt.android.testing.HiltTestApplication;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.DayOfWeek;
import java.time.Instant;

import javax.inject.Inject;

/**
 * Walks the real buyer shell on fakes: every tab, and from each tab every screen its buttons and
 * rows reach, pressing Back after each, plus repeated taps. A throw here is a phone crash too.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi", application = HiltTestApplication.class)
public class BuyerShellSmokeTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    @Rule
    public HiltAndroidRule hiltRule = new HiltAndroidRule(this);

    @Inject
    AuthRepository auth;

    @Inject
    UserRepository users;

    @Inject
    AddressRepository addresses;

    @Inject
    StationRepository station;

    @Inject
    CatalogRepository catalog;

    @Inject
    OrderRepository orders;

    @Inject
    ScheduleRepository schedules;

    @Inject
    FakeCustomerRepository customers;

    @Inject
    FakeNotificationRepository notifications;

    private BuyerActivity activity;
    private NavController nav;
    private Order placed;

    @Before
    public void seedAndLaunch() {
        hiltRule.inject();
        ((FakeAuthRepository) auth).setSignedIn(AppOrderFixtures.BUYER_UID, "maria@example.com");
        ((FakeUserRepository) users).setProfile(AppOrderFixtures.buyer());
        ((FakeAddressRepository) addresses).save(AppOrderFixtures.BUYER_UID, AppOrderFixtures.address(),
                result -> { });
        ((FakeStationRepository) station).setSettings(AppOrderFixtures.settings());
        ((FakeCatalogRepository) catalog).ensureSeeded(result -> { });
        customers.putCustomer(AppOrderFixtures.customer(true, 50_000L, 12_000L));
        placed = AppOrderFixtures.placedDelivery().toBuilder().createdAt(Instant.now().minusSeconds(300)).build();
        ((FakeOrderRepository) orders).putOrder(placed);
        ((FakeScheduleRepository) schedules).seed(ScheduleFixtures.weekly("s1", DayOfWeek.MONDAY));
        notifications.add(AppOrderFixtures.BUYER_UID, BuyerNotification.forOrder("Order placed", "We got it",
                placed.getId(), Instant.now()));
        activity = Robolectric.buildActivity(BuyerActivity.class).setup().get();
        settle();
        nav = controller(activity, R.id.buyerNavHost);
    }

    @After
    public void closeActivity() {
        if (activity != null) {
            activity.finish();
        }
    }

    private void selectTab(int menuId) {
        NavigationBarView bar = ((com.h2ok.prannsss.app.ui.components.PillNavigationBar)
                activity.findViewById(R.id.buyerBottomNav)).getNavigationView();
        bar.setSelectedItemId(menuId);
        settle();
    }

    @Test
    public void everyTabOpens() {
        assertAt(activity, nav, R.id.buyerHomeFragment);
        selectTab(R.id.navBuyerOrders);
        assertAt(activity, nav, R.id.buyerOrdersFragment);
        selectTab(R.id.navBuyerSchedules);
        assertAt(activity, nav, R.id.buyerSchedulesFragment);
        selectTab(R.id.buyerProfileGraph);
        assertAt(activity, nav, R.id.buyerProfileFragment);
        selectTab(R.id.navBuyerHome);
        assertAt(activity, nav, R.id.buyerHomeFragment);
    }

    @Test
    public void homeOpensNewOrderTheInboxAndTheActiveOrder() {
        tap(activity, R.id.buyerHomeOrderButton);
        assertAt(activity, nav, R.id.newOrderFragment);
        back(activity);
        assertAt(activity, nav, R.id.buyerHomeFragment);

        tap(activity, R.id.buyerHomeBell);
        assertAt(activity, nav, R.id.buyerInboxFragment);
        tapFirstRow(activity, activity.findViewById(R.id.inboxList));
        assertAt(activity, nav, R.id.orderTrackingFragment);
        back(activity);
        assertAt(activity, nav, R.id.buyerInboxFragment);
        back(activity);
        assertAt(activity, nav, R.id.buyerHomeFragment);

        tap(activity, R.id.buyerHomeActiveCard);
        assertAt(activity, nav, R.id.orderTrackingFragment);
        back(activity);
        assertAt(activity, nav, R.id.buyerHomeFragment);
    }

    @Test
    public void aPlacedOrderLandsOnTrackingAndBackReturnsToHome() {
        tap(activity, R.id.buyerHomeOrderButton);
        assertAt(activity, nav, R.id.newOrderFragment);
        BuyerNavigator.openTrackingAfterOrder(
                SmokeSupport.current(activity, R.id.buyerNavHost), placed.getId());
        settle();
        assertAt(activity, nav, R.id.orderTrackingFragment);
        back(activity);
        assertAt(activity, nav, R.id.buyerHomeFragment);
    }

    @Test
    public void ordersOpenTrackingFromTheListAndFromAnotherTab() {
        selectTab(R.id.navBuyerOrders);
        tapFirstRow(activity, activity.findViewById(R.id.buyerOrdersList));
        assertAt(activity, nav, R.id.orderTrackingFragment);
        back(activity);
        assertAt(activity, nav, R.id.buyerOrdersFragment);
        selectTab(R.id.navBuyerHome);
        BuyerNavigator.openTracking(SmokeSupport.current(activity, R.id.buyerNavHost), placed.getId());
        settle();
        assertAt(activity, nav, R.id.orderTrackingFragment);
        back(activity);
        assertAt(activity, nav, R.id.buyerHomeFragment);
    }

    @Test
    public void schedulesOpenTheEditorFromTheButtonAndFromARow() {
        selectTab(R.id.navBuyerSchedules);
        tap(activity, R.id.buyerSchedulesAdd);
        assertAt(activity, nav, R.id.scheduleEditorFragment);
        back(activity);
        assertAt(activity, nav, R.id.buyerSchedulesFragment);
        // A schedule row opens its editor from the row's "more" menu; the screen's host does the same.
        ((SchedulesScreen.Host) SmokeSupport.current(activity, R.id.buyerNavHost)).openEditor("s1");
        settle();
        assertAt(activity, nav, R.id.scheduleEditorFragment);
        back(activity);
        assertAt(activity, nav, R.id.buyerSchedulesFragment);
    }

    @Test
    public void profileOpensCreditHistoryAppearanceAndNotifications() {
        selectTab(R.id.buyerProfileGraph);
        tap(activity, R.id.profileUtangCard);
        assertAt(activity, nav, R.id.buyerCreditHistoryFragment);
        back(activity);
        assertAt(activity, nav, R.id.buyerProfileFragment);
        tap(activity, R.id.profileGallonsCard);
        assertAt(activity, nav, R.id.buyerCreditHistoryFragment);
        back(activity);
        tap(activity, R.id.profileAppearanceRow);
        assertAt(activity, nav, R.id.buyerAppearanceFragment);
        back(activity);
        assertAt(activity, nav, R.id.buyerProfileFragment);
        tap(activity, R.id.profileNotificationsRow);
        assertAt(activity, nav, R.id.buyerNotificationsFragment);
        back(activity);
        assertAt(activity, nav, R.id.buyerProfileFragment);
    }

    @Test
    public void repeatedTapsOpenEachScreenOnceAndTheBackArrowGoesUpOnce() {
        View order = activity.findViewById(R.id.buyerHomeOrderButton);
        order.performClick();
        order.performClick();
        assertAt(activity, nav, R.id.newOrderFragment);
        back(activity);
        assertAt(activity, nav, R.id.buyerHomeFragment);

        View bell = activity.findViewById(R.id.buyerHomeBell);
        bell.performClick();
        bell.performClick();
        assertAt(activity, nav, R.id.buyerInboxFragment);
        androidx.appcompat.widget.Toolbar toolbar = activity.findViewById(R.id.inboxToolbar);
        SmokeSupport.tapNavigationIconTwice(toolbar);
        assertAt(activity, nav, R.id.buyerHomeFragment);
        assertFalse("a second tap on the back arrow closed the buyer shell", activity.isFinishing());

        selectTab(R.id.buyerProfileGraph);
        View appearance = activity.findViewById(R.id.profileAppearanceRow);
        appearance.performClick();
        appearance.performClick();
        assertAt(activity, nav, R.id.buyerAppearanceFragment);
        back(activity);
        assertAt(activity, nav, R.id.buyerProfileFragment);
    }
}
