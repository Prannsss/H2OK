package com.h2ok.prannsss.app.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;
import androidx.lifecycle.ViewModelProvider;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.databinding.AuthLauncherErrorBinding;
import com.h2ok.prannsss.app.ui.auth.AuthDestination;
import com.h2ok.prannsss.app.ui.auth.AuthErrorMessages;
import com.h2ok.prannsss.app.ui.auth.AuthRouter;
import com.h2ok.prannsss.app.ui.auth.LauncherViewModel;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Entry activity and auth gate. Keeps the splash screen up while the destination is decided
 * (sign-in, onboarding, buyer shell or owner shell), then replaces itself.
 */
@AndroidEntryPoint
public class LauncherActivity extends AppCompatActivity {

    private LauncherViewModel viewModel;
    private boolean routed;

    /**
     * Builds an intent that restarts routing from scratch (new task, cleared stack).
     *
     * @param context any context
     * @return the intent
     */
    @NonNull
    public static Intent restartIntent(@NonNull Context context) {
        return new Intent(context, LauncherActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        SplashScreen splashScreen = SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        viewModel = new ViewModelProvider(this).get(LauncherViewModel.class);
        splashScreen.setKeepOnScreenCondition(() -> viewModel.isDeciding() && !routed);
        viewModel.getState().observe(this, this::render);
    }

    private void render(@Nullable UiState<AuthDestination> state) {
        if (state == null || state.isLoading()) {
            return;
        }
        if (state.getStatus() == UiState.Status.SUCCESS && state.getData() != null) {
            if (!routed) {
                routed = true;
                AuthRouter.launch(this, state.getData());
                finish();
            }
            return;
        }
        showError(state.getError());
    }

    private void showError(@Nullable AppError error) {
        AuthLauncherErrorBinding binding = AuthLauncherErrorBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.launcherErrorMessage.setText(error == null
                ? R.string.error_generic
                : AuthErrorMessages.messageFor(error));
        binding.launcherRetry.setOnClickListener(v -> viewModel.retry());
        binding.launcherSignOut.setOnClickListener(v -> viewModel.signOut());
    }
}
