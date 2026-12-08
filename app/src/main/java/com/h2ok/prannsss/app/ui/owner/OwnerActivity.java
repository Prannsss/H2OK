package com.h2ok.prannsss.app.ui.owner;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.navigation.NavigationBarView;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ActivityOwnerBinding;
import com.h2ok.prannsss.app.notifications.NotificationIntents;
import com.h2ok.prannsss.app.ui.common.EdgeToEdgeInsets;
import com.h2ok.prannsss.app.ui.common.appearance.AppearanceViewModel;
import com.h2ok.prannsss.app.ui.motion.TabSwitchTransitions;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Home of the station owner: a bottom navigation with Dashboard, Counter, Orders, Customers and
 * Settings. Only Settings has content so far; the others show a coming soon screen. The bar
 * follows the navigation appearance chosen in Settings, and the Settings tab shows a badge with
 * the number of inventory items that are low.
 */
@AndroidEntryPoint
public class OwnerActivity extends AppCompatActivity {

    /**
     * The menu ids the Orders tab can have, newest first: the Orders graph once it is wired, and the
     * placeholder destination used until then. The first one that exists in the bar is selected.
     */
    private static final int[] ORDERS_TAB_IDS = {R.id.navOwnerOrders, R.id.ownerOrdersFragment};

    private ActivityOwnerBinding binding;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityOwnerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeInsets.applyToShell(binding.ownerRoot, binding.ownerBottomNav);
        Fragment host = getSupportFragmentManager().findFragmentById(R.id.ownerNavHost);
        NavController controller = ((NavHostFragment) host).getNavController();
        TabSwitchTransitions.setUp(binding.ownerBottomNav.getNavigationView(), controller,
                host.getChildFragmentManager());
        new ViewModelProvider(this).get(AppearanceViewModel.class).getAppearance()
                .observe(this, binding.ownerBottomNav::setAppearance);
        new ViewModelProvider(this).get(OwnerShellViewModel.class).getLowStockCount()
                .observe(this, this::renderLowStockBadge);
        if (savedInstanceState == null) {
            openOrdersFromNotification(getIntent());
            openInventoryFromNotification(getIntent());
            openMaintenanceFromNotification(getIntent());
        }
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openOrdersFromNotification(intent);
        openInventoryFromNotification(intent);
        openMaintenanceFromNotification(intent);
    }

    /** A tap on a maintenance reminder opens the Maintenance screen. */
    private void openMaintenanceFromNotification(@Nullable Intent intent) {
        if (intent == null || !NotificationIntents.opensOwnerMaintenance(intent)) {
            return;
        }
        NotificationIntents.consume(intent);
        Fragment host = getSupportFragmentManager().findFragmentById(R.id.ownerNavHost);
        NavController controller = ((NavHostFragment) host).getNavController();
        if (controller.getCurrentDestination() == null
                || controller.getCurrentDestination().getId() != R.id.ownerMaintenanceFragment) {
            controller.navigate(R.id.actionGlobalMaintenance);
        }
    }

    /** A tap on a low-stock notification asks for Settings, then Inventory. */
    private void openInventoryFromNotification(@Nullable Intent intent) {
        if (intent == null || !NotificationIntents.opensOwnerInventory(intent)) {
            return;
        }
        NotificationIntents.consume(intent);
        binding.ownerBottomNav.getNavigationView().setSelectedItemId(R.id.ownerSettingsGraph);
        Fragment host = getSupportFragmentManager().findFragmentById(R.id.ownerNavHost);
        NavController controller = ((NavHostFragment) host).getNavController();
        // Back to the Settings list first, so Inventory opens once and Back leads to Settings.
        if (controller.popBackStack(R.id.ownerSettingsFragment, false)) {
            controller.navigate(R.id.actionOwnerSettingsToInventory);
        }
    }

    /** A tap on a new-order notification asks for the Orders tab. */
    private void openOrdersFromNotification(@Nullable Intent intent) {
        if (intent == null || !NotificationIntents.opensOwnerOrders(intent)) {
            return;
        }
        NotificationIntents.consume(intent);
        NavigationBarView bar = binding.ownerBottomNav.getNavigationView();
        for (int id : ORDERS_TAB_IDS) {
            if (bar.getMenu().findItem(id) != null) {
                bar.setSelectedItemId(id);
                return;
            }
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        new ViewModelProvider(this).get(OwnerShellViewModel.class).syncPendingNumbers();
    }

    private void renderLowStockBadge(@Nullable Integer count) {
        NavigationBarView bar = binding.ownerBottomNav.getNavigationView();
        int low = count == null ? 0 : count;
        if (low == 0) {
            bar.removeBadge(R.id.ownerSettingsGraph);
            return;
        }
        BadgeDrawable badge = bar.getOrCreateBadge(R.id.ownerSettingsGraph);
        badge.setNumber(low);
        badge.setContentDescriptionQuantityStringsResource(R.plurals.owner_nav_settings_badge);
    }
}
