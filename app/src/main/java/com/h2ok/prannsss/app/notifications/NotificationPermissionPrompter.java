package com.h2ok.prannsss.app.notifications;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.h2ok.prannsss.app.ui.components.NotificationPermissionCard;

import java.util.Objects;

/**
 * Shows the {@link NotificationPermissionCard} once per phone and opens the system dialog when the
 * person taps "Turn on". The decisions are made by {@link PermissionPromptPolicy}.
 *
 * <p>Use from a fragment that hosts a card (buyer Home, the owner's Orders tab):
 * <pre>
 *   // onCreate (the result launcher must be registered before the fragment starts)
 *   prompter = NotificationPermissionPrompter.create(this, prefs);
 *   // onViewCreated
 *   prompter.bind(binding.notificationCard);
 * </pre>
 */
public final class NotificationPermissionPrompter {

    private final PermissionPromptPolicy policy;
    private final ActivityResultLauncher<String> launcher;

    private NotificationPermissionPrompter(PermissionPromptPolicy policy,
            ActivityResultLauncher<String> launcher) {
        this.policy = policy;
        this.launcher = launcher;
    }

    /**
     * Creates the prompter. Call it in {@code onCreate} (or as the fragment is attached).
     *
     * @param fragment the hosting fragment, required
     * @param prefs the per-phone flag, required
     * @return the prompter
     */
    @NonNull
    public static NotificationPermissionPrompter create(@NonNull Fragment fragment,
            @NonNull NotificationPermissionPrefs prefs) {
        Objects.requireNonNull(fragment, "fragment");
        Objects.requireNonNull(prefs, "prefs");
        PermissionPromptPolicy policy = new PermissionPromptPolicy(prefs,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                () -> isGranted(fragment.requireContext()));
        ActivityResultLauncher<String> launcher = fragment.registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    // Granted or denied, the card is already answered and never comes back.
                });
        return new NotificationPermissionPrompter(policy, launcher);
    }

    /**
     * Shows or hides the card and wires its buttons. Call it in {@code onViewCreated}.
     *
     * @param card the card in the fragment's layout, required
     */
    public void bind(@NonNull NotificationPermissionCard card) {
        Objects.requireNonNull(card, "card");
        card.setVisibility(policy.shouldShowCard() ? View.VISIBLE : View.GONE);
        card.setOnActionListener(new NotificationPermissionCard.OnActionListener() {
            @Override
            public void onTurnOn() {
                boolean ask = policy.onTurnOn();
                card.setVisibility(View.GONE);
                if (ask) {
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS);
                }
            }

            @Override
            public void onNotNow() {
                policy.onNotNow();
                card.setVisibility(View.GONE);
            }
        });
    }

    private static boolean isGranted(@NonNull Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }
}
