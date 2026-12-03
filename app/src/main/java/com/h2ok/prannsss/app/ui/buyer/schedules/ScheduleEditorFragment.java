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

import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;
import com.h2ok.prannsss.app.work.ScheduleJobs;
import com.h2ok.prannsss.app.databinding.FragmentScheduleEditorBinding;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.ui.buyer.AddressSheet;
import com.h2ok.prannsss.app.ui.components.ScreenDiscardGuard;

import dagger.hilt.android.AndroidEntryPoint;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * The schedule editor: a new schedule, or an existing one when started with the optional
 * {@value ScheduleEditorViewModel#ARG_SCHEDULE_ID} argument. Leaving with changes asks "Discard
 * changes?".
 */
@AndroidEntryPoint
public class ScheduleEditorFragment extends Fragment implements ScheduleEditorScreen.Host {

    private static final String DATE_PICKER_TAG = "ScheduleStartDatePicker";

    private FragmentScheduleEditorBinding binding;
    private ScheduleEditorViewModel viewModel;
    private ScreenDiscardGuard discardGuard;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentScheduleEditorBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(ScheduleEditorViewModel.class);
        Bundle args = getArguments();
        viewModel.start(args == null ? null : args.getString(ScheduleEditorViewModel.ARG_SCHEDULE_ID));
        discardGuard = ScreenDiscardGuard.attach(this, viewModel::isDirty, R.string.schedule_editor_discard_title,
                R.string.schedule_editor_discard_message);
        binding.scheduleToolbar.setNavigationOnClickListener(v -> discardGuard.requestLeave());
        ScheduleEditorScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
    }

    @Override
    public void onDestroyView() {
        discardGuard = null;
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void showMessage(@StringRes int messageRes) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), messageRes, Snackbar.LENGTH_LONG)
                    .setAnchorView(binding.scheduleFooter).show();
        }
    }

    @Override
    public void openAddAddress() {
        if (getChildFragmentManager().findFragmentByTag(AddressSheet.TAG) == null) {
            AddressSheet.newInstance(null).show(getChildFragmentManager(), AddressSheet.TAG);
        }
    }

    @Override
    public void pickDate(@Nullable LocalDate initial, @Nullable LocalDate earliest,
            @NonNull ScheduleEditorScreen.OnDatePickedListener listener) {
        MaterialDatePicker.Builder<Long> builder = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.schedule_editor_start_picker);
        if (initial != null) {
            builder.setSelection(toMillis(initial));
        }
        if (earliest != null) {
            builder.setCalendarConstraints(new CalendarConstraints.Builder()
                    .setStart(toMillis(earliest))
                    .setValidator(DateValidatorPointForward.from(toMillis(earliest)))
                    .build());
        }
        MaterialDatePicker<Long> picker = builder.build();
        picker.addOnPositiveButtonClickListener(selection -> listener.onDatePicked(
                Instant.ofEpochMilli(selection).atZone(ZoneOffset.UTC).toLocalDate()));
        picker.show(getChildFragmentManager(), DATE_PICKER_TAG);
    }

    @Override
    public void onSaved(@NonNull Schedule schedule) {
        ScheduleJobs.runNow(requireContext());
        NavHostFragment.findNavController(this).popBackStack();
    }

    private static long toMillis(LocalDate date) {
        return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    }
}
