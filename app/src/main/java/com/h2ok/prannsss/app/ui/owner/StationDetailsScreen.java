package com.h2ok.prannsss.app.ui.owner;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.View;

import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.databinding.FragmentOwnerStationDetailsBinding;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.MaterialAttrs;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Objects;

/**
 * Renders {@link StationDetailsViewModel} into the station details layout and forwards the
 * owner's actions to it. The fragment supplies a {@link Host} for the parts that need a window
 * (time picker, Snackbar).
 */
public final class StationDetailsScreen {

    /** Receives the time the owner picked. */
    @FunctionalInterface
    public interface OnTimePickedListener {
        /**
         * Called when a time was picked.
         *
         * @param time the picked time
         */
        void onTimePicked(@NonNull LocalTime time);
    }

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /**
         * Shows a short message, for example in a Snackbar.
         *
         * @param messageRes the message
         */
        void showMessage(@StringRes int messageRes);

        /**
         * Shows a time picker.
         *
         * @param titleRes the picker title
         * @param initial the time to start from
         * @param listener called with the picked time
         */
        void pickTime(@StringRes int titleRes, @NonNull LocalTime initial,
                @NonNull OnTimePickedListener listener);

        /**
         * Asks "Are you sure you want to delete this slot?" and runs the callback on yes.
         *
         * @param slot the window that would be deleted
         * @param onConfirm what to do when the owner confirms
         */
        void confirmDeleteSlot(@NonNull DeliverySlot slot, @NonNull Runnable onConfirm);
    }

    private final FragmentOwnerStationDetailsBinding binding;
    private final StationDetailsViewModel viewModel;
    private final Host host;
    private final Context context;
    @Nullable
    private StationSettings latest;

    private StationDetailsScreen(FragmentOwnerStationDetailsBinding binding,
            StationDetailsViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentOwnerStationDetailsBinding binding,
            @NonNull StationDetailsViewModel viewModel, @NonNull LifecycleOwner owner,
            @NonNull Host host) {
        StationDetailsScreen screen = new StationDetailsScreen(
                Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"),
                Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.ownerNameField.setOnSaveListener((view, value) -> {
            InputError error = viewModel.submitName(value);
            view.setError(error == null ? null : errorText(error));
            view.post(this::renderFields);
            return error == null;
        });
        binding.ownerPhoneField.setOnSaveListener((view, value) -> {
            InputError error = viewModel.submitPhone(value);
            view.setError(error == null ? null : errorText(error));
            view.post(this::renderFields);
            return error == null;
        });
        binding.ownerClosedTodaySwitch.setOnCheckedChangeListener(
                (button, checked) -> viewModel.setClosedToday(checked));
        binding.ownerHoursEditor.setOnOpenChangedListener(viewModel::setDayOpen);
        binding.ownerHoursEditor.setOnBreakChangedListener(viewModel::setBreakEnabled);
        binding.ownerHoursEditor.setOnTimeRequestListener(this::requestTime);
        binding.ownerHoursSave.setOnClickListener(v -> viewModel.saveHours());
        binding.ownerDetailsRetry.setOnClickListener(v -> viewModel.retry());
        binding.ownerSlotsEditor.setOnTimeRequestListener(this::requestSlotTime);
        binding.ownerSlotsEditor.setOnDeleteListener((index, slot) ->
                host.confirmDeleteSlot(slot, () -> viewModel.deleteSlot(index)));
        binding.ownerSlotsAdd.setOnClickListener(v -> viewModel.addSlot());
        binding.ownerSlotsSave.setOnClickListener(v -> viewModel.saveSlots());
        binding.ownerReminderRow.setOnClickListener(v -> requestReminderTime());
        binding.ownerReminderChange.setOnClickListener(v -> requestReminderTime());

        viewModel.getSettingsState().observe(owner, this::renderSettings);
        viewModel.getStatus().observe(owner, this::renderStatus);
        viewModel.getClosedToday().observe(owner, this::renderClosedToday);
        viewModel.getHoursEditor().observe(owner, this::renderEditor);
        viewModel.getSlotsEditor().observe(owner, this::renderSlots);
        viewModel.getMessages().observe(owner, event -> {
            StationMessage message = event.consume();
            if (message != null) {
                host.showMessage(messageText(message));
            }
        });
    }

    private void requestTime(DayOfWeek day, HoursField field, LocalTime current) {
        viewModel.requestTimeEdit(day, field);
        host.pickTime(pickerTitle(field), current, viewModel::applyPickedTime);
    }

    private void requestSlotTime(int index, SlotField field, LocalTime current) {
        viewModel.requestSlotTimeEdit(index, field);
        host.pickTime(field == SlotField.START ? R.string.owner_picker_slot_start
                : R.string.owner_picker_slot_end, current, viewModel::applyPickedTime);
    }

    private void requestReminderTime() {
        StationSettings settings = latest;
        if (settings == null) {
            return;
        }
        viewModel.requestReminderTimeEdit();
        host.pickTime(R.string.owner_picker_reminder, settings.getReminderTime(), viewModel::applyPickedTime);
    }

    private void renderSlots(SlotsEditorState state) {
        binding.ownerSlotsEditor.render(state);
        binding.ownerSlotsAdd.setEnabled(!state.isSaving());
        binding.ownerSlotsSave.setEnabled(state.canSave());
        binding.ownerSlotsProgress.setVisibility(state.isSaving() ? View.VISIBLE : View.GONE);
    }

    private void renderSettings(UiState<StationSettings> state) {
        boolean hasData = state.getStatus() == UiState.Status.SUCCESS && state.getData() != null;
        binding.ownerDetailsScroll.setVisibility(hasData ? View.VISIBLE : View.GONE);
        binding.ownerDetailsLoading.setVisibility(
                state.getStatus() == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        boolean failed = state.getStatus() == UiState.Status.ERROR;
        binding.ownerDetailsError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (failed) {
            AppError error = Objects.requireNonNull(state.getError(), "error");
            binding.ownerDetailsErrorText.setText(ErrorMessages.messageFor(error));
        }
        if (hasData) {
            latest = state.getData();
            renderFields();
        }
    }

    private void renderFields() {
        if (latest == null) {
            return;
        }
        if (!binding.ownerNameField.isEditing()) {
            binding.ownerNameField.setValue(latest.getName());
        }
        if (!binding.ownerPhoneField.isEditing()) {
            binding.ownerPhoneField.setValue(latest.getPhone().display());
        }
        String reminder = TimeFormats.format(latest.getReminderTime());
        binding.ownerReminderValue.setText(reminder);
        binding.ownerReminderRow.setContentDescription(
                context.getString(R.string.owner_reminder_row_description, reminder));
    }

    private void renderClosedToday(Boolean closed) {
        binding.ownerClosedTodaySwitch.setOnCheckedChangeListener(null);
        binding.ownerClosedTodaySwitch.setChecked(Boolean.TRUE.equals(closed));
        binding.ownerClosedTodaySwitch.setOnCheckedChangeListener(
                (button, checked) -> viewModel.setClosedToday(checked));
    }

    private void renderEditor(HoursEditorState state) {
        binding.ownerHoursEditor.render(state);
        binding.ownerHoursSave.setEnabled(state.canSave());
        binding.ownerHoursProgress.setVisibility(state.isSaving() ? View.VISIBLE : View.GONE);
    }

    private void renderStatus(StationStatusUi status) {
        @AttrRes int container;
        @AttrRes int onContainer;
        @StringRes int title;
        switch (status.getState()) {
            case OPEN:
                container = R.attr.colorSuccessContainer;
                onContainer = R.attr.colorOnSuccessContainer;
                title = R.string.owner_status_open;
                break;
            case ON_BREAK:
                container = R.attr.colorWarningContainer;
                onContainer = R.attr.colorOnWarningContainer;
                title = R.string.owner_status_on_break;
                break;
            case CLOSED_TODAY:
                container = MaterialAttrs.ERROR_CONTAINER;
                onContainer = MaterialAttrs.ON_ERROR_CONTAINER;
                title = R.string.owner_status_closed_today;
                break;
            case CLOSED:
            default:
                container = MaterialAttrs.SURFACE_CONTAINER_HIGHEST;
                onContainer = MaterialAttrs.ON_SURFACE;
                title = R.string.owner_status_closed;
                break;
        }
        int textColor = MaterialColors.getColor(binding.ownerStatusCard, onContainer);
        binding.ownerStatusCard.setCardBackgroundColor(
                MaterialColors.getColor(binding.ownerStatusCard, container));
        binding.ownerStatusOverline.setTextColor(textColor);
        binding.ownerStatusTitle.setTextColor(textColor);
        binding.ownerStatusNext.setTextColor(textColor);
        binding.ownerStatusIcon.setImageTintList(
                ColorStateList.valueOf(textColor));
        binding.ownerStatusTitle.setText(title);
        binding.ownerStatusNext.setText(StationStatusTexts.nextChange(context, status));
    }

    private String errorText(InputError error) {
        switch (error) {
            case NAME_EMPTY:
                return context.getString(R.string.owner_error_name_empty);
            case NAME_TOO_LONG:
                return context.getString(R.string.owner_error_name_too_long,
                        StationDetailsViewModel.MAX_NAME_LENGTH);
            case PHONE_INVALID:
            default:
                return context.getString(R.string.owner_error_phone_invalid);
        }
    }

    @StringRes
    private static int messageText(StationMessage message) {
        switch (message) {
            case HOURS_SAVED:
                return R.string.owner_hours_saved;
            case SLOTS_SAVED:
                return R.string.owner_slots_saved;
            case REMINDER_SAVED:
                return R.string.owner_reminder_saved;
            case SLOT_OVERLAP:
                return R.string.owner_slot_error_overlap;
            case SLOT_END_BEFORE_START:
                return R.string.owner_slot_error_end_before_start;
            case SLOT_NO_ROOM:
                return R.string.owner_slot_error_no_room;
            case NAME_SAVED:
                return R.string.owner_name_saved;
            case PHONE_SAVED:
                return R.string.owner_phone_saved;
            case CLOSED_TODAY_ON:
                return R.string.owner_closed_today_on;
            case CLOSED_TODAY_OFF:
                return R.string.owner_closed_today_off;
            case ERROR_NEEDS_INTERNET:
                return ErrorMessages.messageFor(AppError.Kind.NETWORK);
            case ERROR_GENERIC:
            default:
                return ErrorMessages.messageFor(AppError.Kind.UNKNOWN);
        }
    }

    @StringRes
    private static int pickerTitle(HoursField field) {
        switch (field) {
            case OPEN:
                return R.string.owner_picker_opens;
            case CLOSE:
                return R.string.owner_picker_closes;
            case BREAK_START:
                return R.string.owner_picker_break_start;
            case BREAK_END:
            default:
                return R.string.owner_picker_break_end;
        }
    }
}
