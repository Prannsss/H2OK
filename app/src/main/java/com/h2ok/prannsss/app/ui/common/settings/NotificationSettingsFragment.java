package com.h2ok.prannsss.app.ui.common.settings;

import android.content.ActivityNotFoundException;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentNotificationSettingsBinding;
import com.h2ok.prannsss.app.notifications.NotificationType;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * The Notifications screen shared by the owner and buyer shells: a master switch, one switch for each
 * kind of alert of the person's role, and a row that opens Android's own notification settings. The
 * role comes from the {@link #ARG_AUDIENCE} navigation argument.
 */
@AndroidEntryPoint
public class NotificationSettingsFragment extends Fragment {

    /** Navigation argument: {@code owner} or {@code buyer}. */
    public static final String ARG_AUDIENCE = "audience";

    private FragmentNotificationSettingsBinding binding;

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentNotificationSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Bundle args = getArguments();
        NotificationType.Audience audience = NotificationType.Audience.fromArgument(
                args == null ? null : args.getString(ARG_AUDIENCE));
        binding.notificationSettingsToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        NotificationSettingsViewModel viewModel =
                new ViewModelProvider(this).get(NotificationSettingsViewModel.class);
        NotificationSettingsScreen.bind(binding, viewModel, getViewLifecycleOwner(), audience,
                this::openSystemSettings);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void openSystemSettings() {
        try {
            startActivity(SystemNotificationSettings.intent(requireContext()));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(requireContext(), R.string.notifications_system_unavailable,
                    Toast.LENGTH_SHORT).show();
        }
    }
}
