package com.h2ok.prannsss.app.ui.owner;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentOwnerStationDetailsBinding;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;
import com.h2ok.prannsss.app.ui.components.ScreenDiscardGuard;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

import java.time.LocalTime;

/**
 * Station details screen: live status, name, phone, closed-today switch, weekly hours and the
 * delivery slots.
 */
@AndroidEntryPoint
public class StationDetailsFragment extends Fragment implements StationDetailsScreen.Host {

    private static final String PICKER_TAG = "ownerTimePicker";

    private final Handler ticker = new Handler(Looper.getMainLooper());
    private FragmentOwnerStationDetailsBinding binding;
    private StationDetailsViewModel viewModel;
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            viewModel.refreshStatus();
            ticker.postDelayed(this, viewModel.millisUntilNextMinute());
        }
    };

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentOwnerStationDetailsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(StationDetailsViewModel.class);
        ScreenDiscardGuard guard = ScreenDiscardGuard.attach(this, this::hasUnsavedChanges);
        binding.ownerDetailsToolbar.setNavigationOnClickListener(v -> guard.requestLeave());
        StationDetailsScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
        reattachPickerListener();
    }

    /** True while the hours, the slots, or a name or phone being typed differ from what is saved. */
    private boolean hasUnsavedChanges() {
        if (binding == null) {
            return false;
        }
        HoursEditorState hours = viewModel.getHoursEditor().getValue();
        SlotsEditorState slots = viewModel.getSlotsEditor().getValue();
        return (hours != null && hours.isDirty()) || (slots != null && slots.isDirty())
                || binding.ownerNameField.isDirty() || binding.ownerPhoneField.isDirty();
    }

    /**
     * After a rotation the framework restores the open time picker but not its listener, so the
     * listener is attached again and answers through the view model's pending request.
     */
    private void reattachPickerListener() {
        Fragment restored = getChildFragmentManager().findFragmentByTag(PICKER_TAG);
        if (restored instanceof MaterialTimePicker) {
            listenTo((MaterialTimePicker) restored, viewModel::applyPickedTime);
        }
    }

    private static void listenTo(@NonNull MaterialTimePicker picker,
            @NonNull StationDetailsScreen.OnTimePickedListener listener) {
        picker.addOnPositiveButtonClickListener(
                v -> listener.onTimePicked(LocalTime.of(picker.getHour(), picker.getMinute())));
    }

    @Override
    public void onStart() {
        super.onStart();
        ticker.post(refresh);
    }

    @Override
    public void onStop() {
        ticker.removeCallbacks(refresh);
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void showMessage(@StringRes int messageRes) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), messageRes, Snackbar.LENGTH_SHORT).show();
        }
    }

    @Override
    public void pickTime(@StringRes int titleRes, @NonNull LocalTime initial,
            @NonNull StationDetailsScreen.OnTimePickedListener listener) {
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_12H)
                .setHour(initial.getHour())
                .setMinute(initial.getMinute())
                .setTitleText(titleRes)
                .build();
        listenTo(picker, listener);
        picker.show(getChildFragmentManager(), PICKER_TAG);
    }

    @Override
    public void confirmDeleteSlot(@NonNull DeliverySlot slot, @NonNull Runnable onConfirm) {
        ConfirmDialog.with(requireContext())
                .action(R.string.confirm_action_delete_slot, slot.display())
                .message(R.string.confirm_delete_slot_message)
                .confirmLabel(R.string.action_delete)
                .destructive(true)
                .onConfirm(onConfirm::run)
                .show();
    }
}
