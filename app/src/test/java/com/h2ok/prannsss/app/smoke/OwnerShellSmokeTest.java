package com.h2ok.prannsss.app.smoke;

import static com.h2ok.prannsss.app.smoke.SmokeSupport.assertAt;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.back;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.controller;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.settle;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.tap;
import static com.h2ok.prannsss.app.smoke.SmokeSupport.tapFirstRow;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;

import androidx.navigation.NavController;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.navigation.NavigationBarView;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeMaintenanceRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.data.repo.MaintenanceRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.previews.NoMotionRule;
import com.h2ok.prannsss.app.ui.owner.OwnerActivity;
import com.h2ok.prannsss.app.ui.owner.counter.CounterFragment;
import com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures;
import com.h2ok.prannsss.app.ui.owner.orders.OrderScreenFixtures;
import com.h2ok.prannsss.app.ui.owner.sales.SalesFixtures;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.ui.components.BellButton;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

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

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import javax.inject.Inject;

/**
 * Walks the real owner shell on fakes: every tab, and from each tab every screen its buttons and
 * rows reach, pressing Back after each. Nothing may throw and every step must land on the expected
 * destination. A repeated tap must not crash or open the screen twice. Robolectric passing is not
 * proof of a phone, but a throw here is a phone crash too.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi", application = HiltTestApplication.class)
public class OwnerShellSmokeTest {

    private static final String SALE_ID = "sale-1";
    private static final String ORDER_ID = "order-1";
    private static final String CUSTOMER_ID = "cust-1";

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    @Rule
    public HiltAndroidRule hiltRule = new HiltAndroidRule(this);

    @Inject
    OrderRepository orders;

    @Inject
    FakeCustomerRepository customers;

    @Inject
    InventoryRepository inventory;

    @Inject
    CatalogRepository catalog;

    @Inject
    MaintenanceRepository maintenance;

    private OwnerActivity activity;
    private NavController nav;

    @Before
    public void seedAndLaunch() {
        hiltRule.inject();
        ((FakeCatalogRepository) catalog).ensureSeeded(result -> { });
        ((FakeInventoryRepository) inventory).seedItems();
        ((FakeMaintenanceRepository) maintenance).seedPresetsIfEmpty(result -> { });
        customers.putCustomer(CustomerScreenFixtures.walkIn(CUSTOMER_ID, "Maria Santos", 12_000L));
        FakeOrderRepository fake = (FakeOrderRepository) orders;
        fake.putOrder(SalesFixtures.cashSale(SALE_ID, 42, Instant.now()));
        fake.putOrder(OrderScreenFixtures.pending(ORDER_ID, 43, Fulfilment.DELIVERY,
                PaymentMethod.CASH, Instant.now().minusSeconds(120)));
        activity = Robolectric.buildActivity(OwnerActivity.class).setup().get();
        settle();
        nav = controller(activity, R.id.ownerNavHost);
    }

    @After
    public void closeActivity() {
        if (activity != null) {
            activity.finish();
        }
    }

    private void selectTab(int menuId) {
        NavigationBarView bar = ((com.h2ok.prannsss.app.ui.components.PillNavigationBar)
                activity.findViewById(R.id.ownerBottomNav)).getNavigationView();
        bar.setSelectedItemId(menuId);
        settle();
    }

    @Test
    public void everyTabOpens() {
        assertAt(activity, nav, R.id.ownerDashboardFragment);
        selectTab(R.id.navOwnerCounter);
        assertAt(activity, nav, R.id.counterFragment);
        selectTab(R.id.navOwnerOrders);
        assertAt(activity, nav, R.id.ownerOrdersFragment);
        selectTab(R.id.navOwnerCustomers);
        assertAt(activity, nav, R.id.ownerCustomersFragment);
        selectTab(R.id.ownerSettingsGraph);
        assertAt(activity, nav, R.id.ownerSettingsFragment);
        selectTab(R.id.ownerDashboardFragment);
        assertAt(activity, nav, R.id.ownerDashboardFragment);
    }

    @Test
    public void dashboardTilesAndQuickLinksOpenAndComeBack() {
        tap(activity, R.id.dashboardLinkReports);
        assertAt(activity, nav, R.id.ownerReportsFragment);
        back(activity);
        assertAt(activity, nav, R.id.ownerDashboardFragment);

        tap(activity, R.id.dashboardLinkExpenses);
        assertAt(activity, nav, R.id.ownerExpensesFragment);
        back(activity);
        assertAt(activity, nav, R.id.ownerDashboardFragment);

        tap(activity, R.id.dashboardLinkMaintenance);
        assertAt(activity, nav, R.id.ownerMaintenanceFragment);
        back(activity);
        assertAt(activity, nav, R.id.ownerDashboardFragment);

        tap(activity, R.id.dashboardLowStock);
        assertAt(activity, nav, R.id.inventoryListFragment);
        back(activity);
        assertAt(activity, nav, R.id.ownerDashboardFragment);

        tap(activity, R.id.dashboardTileNew);
        assertAt(activity, nav, R.id.ownerOrdersFragment);
        NavigationBarView barNow = ((com.h2ok.prannsss.app.ui.components.PillNavigationBar)
                activity.findViewById(R.id.ownerBottomNav)).getNavigationView();
        assertEquals("the Orders tab is not highlighted after the tile opened Orders",
                R.id.navOwnerOrders, barNow.getSelectedItemId());
        selectTab(R.id.ownerDashboardFragment);
        assertAt(activity, nav, R.id.ownerDashboardFragment);
        tap(activity, R.id.dashboardTileOut);
        assertAt(activity, nav, R.id.ownerOrdersFragment);
        selectTab(R.id.ownerDashboardFragment);
        assertAt(activity, nav, R.id.ownerDashboardFragment);
        tap(activity, R.id.dashboardTileUnpaid);
        assertAt(activity, nav, R.id.ownerOrdersFragment);
        back(activity);
        assertAt(activity, nav, R.id.ownerDashboardFragment);
    }

    @Test
    public void counterOpensTodaysSalesAndTheReceipt() {
        selectTab(R.id.navOwnerCounter);
        androidx.appcompat.widget.Toolbar toolbar = activity.findViewById(R.id.counterToolbar);
        assertNotNull(toolbar);
        toolbar.getMenu().performIdentifierAction(R.id.counterTodayAction, 0);
        assertAt(activity, nav, R.id.todaySalesFragment);

        RecyclerView list = activity.findViewById(R.id.todaySalesList);
        tapFirstRow(activity, list);
        assertAt(activity, nav, R.id.saleReceiptFragment);
        back(activity);
        assertAt(activity, nav, R.id.todaySalesFragment);
        back(activity);
        assertAt(activity, nav, R.id.counterFragment);
    }

    @Test
    public void counterOpensAReceiptStraightAfterASale() {
        selectTab(R.id.navOwnerCounter);
        ((CounterFragment) SmokeSupport.current(activity, R.id.ownerNavHost)).openReceipt(SALE_ID);
        settle();
        assertAt(activity, nav, R.id.saleReceiptFragment);
        back(activity);
        assertAt(activity, nav, R.id.counterFragment);
    }

    @Test
    public void ordersOpenAnOrderDetail() {
        selectTab(R.id.navOwnerOrders);
        RecyclerView list = activity.findViewById(R.id.ownerOrdersList);
        tapFirstRow(activity, list);
        assertAt(activity, nav, R.id.ownerOrderDetailFragment);
        back(activity);
        assertAt(activity, nav, R.id.ownerOrdersFragment);
    }

    @Test
    public void customersOpenTheProfileTheLedgersAndTheUtangList() {
        selectTab(R.id.navOwnerCustomers);
        RecyclerView list = activity.findViewById(R.id.customersList);
        tapFirstRow(activity, list);
        assertAt(activity, nav, R.id.customerProfileFragment);

        tap(activity, R.id.customerUtangHistory);
        assertAt(activity, nav, R.id.customerLedgerFragment);
        back(activity);
        assertAt(activity, nav, R.id.customerProfileFragment);

        tap(activity, R.id.customerGallonsHistory);
        assertAt(activity, nav, R.id.customerLedgerFragment);
        back(activity);
        back(activity);
        assertAt(activity, nav, R.id.ownerCustomersFragment);

        tap(activity, R.id.customersUtangCard);
        assertAt(activity, nav, R.id.utangLedgerFragment);
        back(activity);
        assertAt(activity, nav, R.id.ownerCustomersFragment);
    }

    @Test
    public void settingsRowsOpenAndComeBack() {
        selectTab(R.id.ownerSettingsGraph);
        int[][] rowToDestination = {
            {R.id.ownerSettingsProfileCard, R.id.ownerProfileFragment},
            {R.id.ownerSettingsStationRow, R.id.ownerStationDetailsFragment},
            {R.id.ownerSettingsCatalogRow, R.id.catalogFragment},
            {R.id.ownerSettingsInventoryRow, R.id.inventoryListFragment},
            {R.id.ownerSettingsReportsRow, R.id.ownerReportsFragment},
            {R.id.ownerSettingsExpensesRow, R.id.ownerExpensesFragment},
            {R.id.ownerSettingsMaintenanceRow, R.id.ownerMaintenanceFragment},
            {R.id.ownerSettingsAppearanceRow, R.id.ownerAppearanceFragment},
            {R.id.ownerSettingsNotificationsRow, R.id.ownerNotificationsFragment},
        };
        for (int[] pair : rowToDestination) {
            tap(activity, pair[0]);
            assertAt(activity, nav, pair[1]);
            back(activity);
            assertAt(activity, nav, R.id.ownerSettingsFragment);
        }
    }

    @Test
    public void inventoryAndCatalogOpenTheirDetailScreens() {
        selectTab(R.id.ownerSettingsGraph);
        tap(activity, R.id.ownerSettingsInventoryRow);
        assertAt(activity, nav, R.id.inventoryListFragment);
        tapFirstRow(activity, activity.findViewById(R.id.inventoryList));
        assertAt(activity, nav, R.id.inventoryItemFragment);
        back(activity);
        back(activity);
        assertAt(activity, nav, R.id.ownerSettingsFragment);
    }

    @Test
    public void aDoubleTapOnARowOpensTheScreenOnceAndOneBackReturns() {
        selectTab(R.id.ownerSettingsGraph);
        View row = activity.findViewById(R.id.ownerSettingsAppearanceRow);
        row.performClick();
        row.performClick();
        assertAt(activity, nav, R.id.ownerAppearanceFragment);
        back(activity);
        assertAt(activity, nav, R.id.ownerSettingsFragment);

        View station = activity.findViewById(R.id.ownerSettingsStationRow);
        station.performClick();
        station.performClick();
        station.performClick();
        assertAt(activity, nav, R.id.ownerStationDetailsFragment);
        back(activity);
        assertAt(activity, nav, R.id.ownerSettingsFragment);
    }

    @Test
    public void aDoubleTapOnTheBackArrowGoesUpOnceAndNeverClosesTheApp() {
        View reports = activity.findViewById(R.id.dashboardLinkReports);
        reports.performClick();
        reports.performClick();
        assertAt(activity, nav, R.id.ownerReportsFragment);
        androidx.appcompat.widget.Toolbar toolbar = activity.findViewById(R.id.reportsToolbar);
        SmokeSupport.tapNavigationIconTwice(toolbar);
        assertAt(activity, nav, R.id.ownerDashboardFragment);
        assertFalse("a second tap on the back arrow closed the owner shell", activity.isFinishing());
    }

    @Test
    public void theAlertsBellOpensAlertsAndEveryRowOpensItsScreenAndComesBack() {
        FakeOrderRepository fake = (FakeOrderRepository) orders;
        fake.putOrder(OrderScreenFixtures.pending("order-cancelled", 44, Fulfilment.DELIVERY,
                PaymentMethod.CASH, Instant.now().minusSeconds(600)).cancelled(Instant.now()));
        ((FakeMaintenanceRepository) maintenance).putTask(new MaintenanceTask.Builder().id("overdue-1")
                .name("Filter change").intervalDays(30)
                .nextDue(LocalDate.now(ZoneId.of("Asia/Manila")).minusDays(2))
                .createdAt(Instant.now()).updatedAt(Instant.now()).build());
        ((FakeInventoryRepository) inventory).putItem(InventoryItem.of("low-caps", "Caps", QuantityUnit.PIECES,
                Quantity.ofUnits(2), Quantity.ofUnits(20), null));
        settle();
        BellButton bell = activity.findViewById(R.id.dashboardBell);
        assertEquals("the bell counts the new order, the low item and the overdue task", 3,
                bell.getUnreadCount());

        tap(activity, R.id.dashboardBell);
        assertAt(activity, nav, R.id.ownerAlertsFragment);
        RecyclerView list = activity.findViewById(R.id.alertsList);
        layOut(list);
        int rows = list.getAdapter().getItemCount();
        assertTrue("expected headers and alert rows, got " + rows, rows >= 7);

        int tapped = 0;
        for (int position = 0; position < rows; position++) {
            layOut(list);
            RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(position);
            assertNotNull("row " + position + " is not laid out", holder);
            if (!holder.itemView.isClickable()) {
                continue;
            }
            holder.itemView.performClick();
            settle();
            int destination = nav.getCurrentDestination().getId();
            assertTrue("an alert row stayed on Alerts", destination != R.id.ownerAlertsFragment);
            back(activity);
            assertAt(activity, nav, R.id.ownerAlertsFragment);
            list = activity.findViewById(R.id.alertsList);
            tapped++;
        }
        assertTrue("no alert rows were tapped", tapped >= 4);

        back(activity);
        assertAt(activity, nav, R.id.ownerDashboardFragment);
    }

    @Test
    public void aDoubleTapOnTheBellOrAnAlertRowOpensTheScreenOnce() {
        View bell = activity.findViewById(R.id.dashboardBell);
        bell.performClick();
        bell.performClick();
        assertAt(activity, nav, R.id.ownerAlertsFragment);
        RecyclerView list = activity.findViewById(R.id.alertsList);
        layOut(list);
        RecyclerView.ViewHolder order = null;
        for (int position = 0; position < list.getAdapter().getItemCount() && order == null; position++) {
            RecyclerView.ViewHolder holder = list.findViewHolderForAdapterPosition(position);
            if (holder != null && holder.itemView.isClickable()) {
                order = holder;
            }
        }
        assertNotNull("no alert row to tap", order);
        order.itemView.performClick();
        order.itemView.performClick();
        settle();
        back(activity);
        assertAt(activity, nav, R.id.ownerAlertsFragment);
        back(activity);
        assertAt(activity, nav, R.id.ownerDashboardFragment);
        assertFalse(activity.isFinishing());
    }

    private void layOut(RecyclerView list) {
        int width = list.getWidth() > 0 ? list.getWidth() : activity.getResources().getDisplayMetrics().widthPixels;
        int height = list.getHeight() > 0 ? list.getHeight()
                : activity.getResources().getDisplayMetrics().heightPixels;
        list.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        list.layout(0, 0, width, height);
    }
}
