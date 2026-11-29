package com.h2ok.prannsss.app.ui.owner;

import android.os.Bundle;
import android.view.View;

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

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ActivityOwnerBinding;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Home of the station owner: a bottom navigation with Dashboard, Counter, Orders, Customers and
 * More. Only More has content so far; the others show a coming soon screen.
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
        applyInsets();
        Fragment host = getSupportFragmentManager().findFragmentById(R.id.ownerNavHost);
        NavController controller = ((NavHostFragment) host).getNavController();
        NavigationUI.setupWithNavController(binding.ownerBottomNav, controller);
    }

    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.ownerRoot, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            int keyboard = windowInsets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            boolean keyboardShown = keyboard > bars.bottom;
            binding.ownerRoot.setPadding(bars.left, bars.top, bars.right,
                    keyboardShown ? keyboard : 0);
            binding.ownerBottomNav.setPadding(0, 0, 0, bars.bottom);
            binding.ownerBottomNav.setVisibility(keyboardShown ? View.GONE : View.VISIBLE);
            return windowInsets;
        });
    }
}
