package com.h2ok.prannsss.app.ui.owner.maintenance;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.databinding.FragmentOwnerMaintenanceBinding;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import com.h2ok.prannsss.app.ui.motion.Haptics;
import com.h2ok.prannsss.app.ui.common.ScreenVisibility;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/** The Maintenance screen: tasks by next due date with status chips, Mark done and Add task. */
@AndroidEntryPoint
public class MaintenanceFragment extends Fragment implements MaintenanceScreen.Host {

    @Inject
    Haptics haptics;

    private FragmentOwnerMaintenanceBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentOwnerMaintenanceBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        MaintenanceViewModel viewModel = new ViewModelProvider(this).get(MaintenanceViewModel.class);
        ScreenVisibility.bind(getViewLifecycleOwner(), viewModel);
        binding.maintenanceToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        MaintenanceScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void openAddTask() {
        showSheet(null);
    }

    @Override
    public void openEditTask(@NonNull String taskId) {
        showSheet(taskId);
    }

    @Override
    public void showMessage(@NonNull String text) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), text, Snackbar.LENGTH_SHORT)
                    .setAnchorView(binding.maintenanceAddFab).show();
        }
    }

    @Override
    public void onMarkedDone() {
        if (binding != null) {
            haptics.confirm(binding.getRoot());
        }
    }

    private void showSheet(@Nullable String taskId) {
        if (getChildFragmentManager().findFragmentByTag(MaintenanceTaskSheet.TAG) == null) {
            MaintenanceTaskSheet.newInstance(taskId).show(getChildFragmentManager(), MaintenanceTaskSheet.TAG);
        }
    }
}
