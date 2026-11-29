package com.h2ok.prannsss.app.ui.auth;

import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavGraph;
import androidx.navigation.fragment.NavHostFragment;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ActivityAuthBinding;
import com.h2ok.prannsss.app.ui.common.EdgeToEdgeInsets;

import dagger.hilt.android.AndroidEntryPoint;

/** Hosts the intro carousel, sign-in and buyer onboarding. */
@AndroidEntryPoint
public class AuthActivity extends AppCompatActivity {

    /** Intent extra naming the {@link AuthDestination} to open (INTRO, SIGN_IN or ONBOARDING). */
    static final String EXTRA_START = "com.h2ok.prannsss.app.auth.START";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityAuthBinding binding = ActivityAuthBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeInsets.applyToScreen(binding.getRoot());

        Fragment host = getSupportFragmentManager().findFragmentById(R.id.authNavHost);
        NavController controller = ((NavHostFragment) host).getNavController();
        NavGraph graph = controller.getNavInflater().inflate(R.navigation.nav_auth);
        graph.setStartDestination(startDestinationId());
        controller.setGraph(graph, null);
    }

    private int startDestinationId() {
        String name = getIntent().getStringExtra(EXTRA_START);
        AuthDestination start = AuthDestination.SIGN_IN;
        if (name != null) {
            try {
                start = AuthDestination.valueOf(name);
            } catch (IllegalArgumentException e) {
                start = AuthDestination.SIGN_IN;
            }
        }
        switch (start) {
            case INTRO:
                return R.id.introFragment;
            case ONBOARDING:
                return R.id.onboardingFragment;
            default:
                return R.id.signInFragment;
        }
    }
}
