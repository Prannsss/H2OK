package com.h2ok.prannsss.app.ui.buyer;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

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
        new ViewModelProvider(this).get(AppearanceViewModel.class).getAppearance()
                .observe(this, binding.buyerBottomNav::setAppearance);
    }
}
