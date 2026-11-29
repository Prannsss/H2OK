package com.h2ok.prannsss.app.ui.auth;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavGraph;
import androidx.navigation.fragment.NavHostFragment;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ActivityAuthBinding;

import dagger.hilt.android.AndroidEntryPoint;

/** Hosts the intro carousel, sign-in and buyer onboarding. */
@AndroidEntryPoint
public class AuthActivity extends AppCompatActivity {

    /** Intent extra naming the {@link AuthDestination} to open (INTRO, SIGN_IN or ONBOARDING). */
    static final String EXTRA_START = "com.h2ok.prannsss.app.auth.START";

    /**
     * Builds the intent other shells use after sign-out or account deletion. It opens the
     * sign-in screen in a fresh task (the intro only shows before the first sign-in).
     *
     * @param context any context
     * @return an intent with new-task and clear-task flags
     */
    @NonNull
    public static Intent signedOutIntent(@NonNull Context context) {
        return AuthRouter.intentFor(context, AuthDestination.SIGN_IN);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActivityAuthBinding binding = ActivityAuthBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return WindowInsetsCompat.CONSUMED;
        });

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
