package com.h2ok.prannsss.app.ui.buyer.schedules;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;
import com.h2ok.prannsss.app.work.ScheduleJobs;
import com.h2ok.prannsss.app.databinding.FragmentBuyerSchedulesBinding;

import dagger.hilt.android.AndroidEntryPoint;

import java.time.Clock;

import javax.inject.Inject;

/** Schedules tab: the buyer's repeating deliveries, with on/off, skip, edit and delete. */
@AndroidEntryPoint
public class SchedulesFragment extends Fragment implements SchedulesScreen.Host {

    @Inject
    Clock clock;

    private FragmentBuyerSchedulesBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forTab(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentBuyerSchedulesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SchedulesViewModel viewModel = new ViewModelProvider(this).get(SchedulesViewModel.class);
        SchedulesScreen.bind(binding, viewModel, getViewLifecycleOwner(), this, clock);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void openEditor(@Nullable String scheduleId) {
        Bundle args = new Bundle();
        args.putString(ScheduleEditorViewModel.ARG_SCHEDULE_ID, scheduleId);
        NavHostFragment.findNavController(this).navigate(R.id.actionBuyerSchedulesToEditor, args);
    }

    @Override
    public void onScheduleChanged() {
        ScheduleJobs.runNow(requireContext());
    }

    @Override
    public void showMessage(@StringRes int messageRes) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), messageRes, Snackbar.LENGTH_SHORT).show();
        }
    }
}
