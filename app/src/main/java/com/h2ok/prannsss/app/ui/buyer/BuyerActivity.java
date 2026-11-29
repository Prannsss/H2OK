package com.h2ok.prannsss.app.ui.buyer;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.h2ok.prannsss.app.databinding.ActivityBuyerBinding;

import dagger.hilt.android.AndroidEntryPoint;

/** Buyer shell: bottom navigation with Home, Orders, Schedules and Profile tabs. */
@AndroidEntryPoint
public class BuyerActivity extends AppCompatActivity {

    private ActivityBuyerBinding binding;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        binding = ActivityBuyerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applyTopInset();

        Fragment host = getSupportFragmentManager().findFragmentById(binding.buyerNavHost.getId());
        NavController navController = ((NavHostFragment) host).getNavController();
        NavigationUI.setupWithNavController(binding.buyerBottomNav, navController);
    }

    /** The bottom bar insets itself; the content area keeps clear of the status bar. */
    private void applyTopInset() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.buyerNavHost, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, 0);
            return windowInsets;
        });
    }
}
