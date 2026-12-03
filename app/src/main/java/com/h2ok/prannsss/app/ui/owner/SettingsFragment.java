package com.h2ok.prannsss.app.ui.owner;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.FragmentOwnerSettingsBinding;
import com.h2ok.prannsss.app.ui.LauncherActivity;
import com.h2ok.prannsss.app.ui.common.settings.VibrationRow;
import com.h2ok.prannsss.app.ui.common.settings.VibrationViewModel;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;
import com.h2ok.prannsss.app.ui.owner.customers.DefaultCreditLimitSheet;
import com.h2ok.prannsss.app.ui.owner.customers.DefaultCreditLimitViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/** The Settings tab: profile card, station details, catalog and prices, inventory, default utang limit, appearance and sign out. */
@AndroidEntryPoint
public class SettingsFragment extends Fragment {

    private FragmentOwnerSettingsBinding binding;
    private SettingsViewModel viewModel;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forTab(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentOwnerSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(SettingsViewModel.class);
        binding.ownerSettingsProfileCard.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.actionOwnerSettingsToProfile));
        viewModel.getProfile().observe(getViewLifecycleOwner(),
                binding.ownerSettingsProfileCard::setSummary);
        binding.ownerSettingsStationRow.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.actionOwnerSettingsToStationDetails));
        binding.ownerSettingsCatalogRow.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.actionOwnerSettingsToCatalog));
        binding.ownerSettingsInventoryRow.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.actionOwnerSettingsToInventory));
        binding.ownerSettingsReportsRow.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.actionGlobalReports));
        binding.ownerSettingsExpensesRow.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.actionGlobalExpenses));
        binding.ownerSettingsMaintenanceRow.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.actionGlobalMaintenance));
        binding.ownerSettingsAppearanceRow.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.actionOwnerSettingsToAppearance));
        binding.ownerSettingsNotificationsRow.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.actionOwnerSettingsToNotifications));
        VibrationRow.bind(binding.ownerSettingsVibrationRow,
                new ViewModelProvider(this).get(VibrationViewModel.class), getViewLifecycleOwner());
        viewModel.getLowStockCount().observe(getViewLifecycleOwner(), this::renderLowStock);
        DefaultCreditLimitViewModel creditLimit =
                new ViewModelProvider(this).get(DefaultCreditLimitViewModel.class);
        creditLimit.getLimitCentavos().observe(getViewLifecycleOwner(), limit -> binding
                .ownerSettingsCreditRow.setSummary(getString(R.string.default_limit_row_summary,
                        PesoFormatter.format(limit))));
        binding.ownerSettingsCreditRow.setOnClickListener(v -> openDefaultLimit());
        binding.ownerSettingsSignOutRow.setOnClickListener(v -> confirmSignOut());
        viewModel.getSignedOut().observe(getViewLifecycleOwner(), event -> {
            if (event.consume() != null) {
                openLauncher();
            }
        });
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void openDefaultLimit() {
        if (getChildFragmentManager().findFragmentByTag(DefaultCreditLimitSheet.TAG) == null) {
            new DefaultCreditLimitSheet().show(getChildFragmentManager(), DefaultCreditLimitSheet.TAG);
        }
    }

    private void renderLowStock(@Nullable Integer count) {
        int low = count == null ? 0 : count;
        binding.ownerSettingsInventoryRow.setStatus(low == 0 ? null
                : getResources().getQuantityString(R.plurals.owner_settings_low_stock, low, low));
    }

    private void confirmSignOut() {
        ConfirmDialog.with(requireContext())
                .action(R.string.confirm_action_sign_out)
                .message(R.string.owner_sign_out_confirm_message)
                .confirmLabel(R.string.action_sign_out)
                .destructive(true)
                .onConfirm(viewModel::signOut)
                .show();
    }

    private void openLauncher() {
        startActivity(LauncherActivity.restartIntent(requireContext()));
    }
}
