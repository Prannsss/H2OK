package com.h2ok.prannsss.app.ui.owner;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ActivityOwnerBinding;
import com.h2ok.prannsss.app.ui.common.EdgeToEdgeInsets;
import com.h2ok.prannsss.app.ui.common.appearance.AppearanceViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Home of the station owner: a bottom navigation with Dashboard, Counter, Orders, Customers and
 * Settings. Only Settings has content so far; the others show a coming soon screen. The bar
 * follows the navigation appearance chosen in Settings.
 */
@AndroidEntryPoint
public class OwnerActivity extends AppCompatActivity {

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
        NavigationUI.setupWithNavController(binding.ownerBottomNav.getNavigationView(), controller);
        new ViewModelProvider(this).get(AppearanceViewModel.class).getAppearance()
                .observe(this, binding.ownerBottomNav::setAppearance);
    }
}
