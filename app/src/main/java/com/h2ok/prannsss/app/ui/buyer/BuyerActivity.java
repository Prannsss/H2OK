package com.h2ok.prannsss.app.ui.buyer;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ActivityBuyerBinding;
import com.h2ok.prannsss.app.ui.common.EdgeToEdgeInsets;
import com.h2ok.prannsss.app.ui.common.appearance.AppearanceViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Buyer shell: bottom navigation with Home, Orders, Schedules and Profile tabs, drawn in the
 * navigation appearance chosen in Appearance.
 */
@AndroidEntryPoint
public class BuyerActivity extends AppCompatActivity {

    private ActivityBuyerBinding binding;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        binding = ActivityBuyerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeInsets.applyToShell(binding.buyerRoot, binding.buyerBottomNav);

        Fragment host = getSupportFragmentManager().findFragmentById(binding.buyerNavHost.getId());
        NavController navController = ((NavHostFragment) host).getNavController();
        NavigationUI.setupWithNavController(binding.buyerBottomNav.getNavigationView(), navController);
        // The new-order flow is a focused, full-screen task: the tabs hide until it ends.
        navController.addOnDestinationChangedListener((controller, destination, args) ->
                binding.buyerBottomNav.setSuppressed(isInOrderFlow(destination)));
        new ViewModelProvider(this).get(AppearanceViewModel.class).getAppearance()
                .observe(this, binding.buyerBottomNav::setAppearance);
    }

    private static boolean isInOrderFlow(@NonNull NavDestination destination) {
        for (NavDestination d = destination; d != null; d = d.getParent()) {
            if (d.getId() == R.id.navBuyerOrder) {
                return true;
            }
        }
        return false;
    }
}
