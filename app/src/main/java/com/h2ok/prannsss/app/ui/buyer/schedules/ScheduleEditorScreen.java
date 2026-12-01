package com.h2ok.prannsss.app.ui.buyer.schedules;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.FragmentScheduleEditorBinding;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.domain.schedule.ScheduleDraft;
import com.h2ok.prannsss.app.domain.schedule.ScheduleDraftError;
import com.h2ok.prannsss.app.ui.buyer.order.WhatStepView;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.components.ChoiceCardView;
import com.h2ok.prannsss.app.ui.components.ChoiceGroupView;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Renders {@link ScheduleEditorViewModel} into the schedule editor layout and forwards taps. The
 * whole schedule is one scrolling screen: items, how, address, window, days, repeat, start date and
 * payment, then the price of one delivery.
 */
public final class ScheduleEditorScreen {

    /** Receives the date the buyer picked. */
    @FunctionalInterface
    public interface OnDatePickedListener {
        /**
         * Called when a date was picked.
         *
         * @param date the date
         */
        void onDatePicked(@NonNull LocalDate date);
    }

    /** What the screen needs from the fragment it lives in. */
    public interface Host {
        /**
         * Shows a short note.
         *
         * @param messageRes the text
         */
        void showMessage(@StringRes int messageRes);

        /** The buyer asked to add an address; the address form is opened by the fragment. */
        void openAddAddress();

        /**
         * Shows a date picker.
         *
         * @param initial the date to start from, or null
         * @param earliest the first date that can be picked, or null for any
         * @param listener called with the picked date
         */
        void pickDate(@Nullable LocalDate initial, @Nullable LocalDate earliest,
                @NonNull OnDatePickedListener listener);

        /**
         * The schedule was saved.
         *
         * @param schedule the saved schedule
         */
        void onSaved(@NonNull Schedule schedule);
    }

    private static final DayOfWeek[] WEEK = DayOfWeek.values();
    private static final String WEEKLY = "1";
    private static final String BIWEEKLY = "2";

    private final FragmentScheduleEditorBinding binding;
    private final ScheduleEditorViewModel viewModel;
    private final Host host;
    private final Context context;
    @Nullable
    private ScheduleEditorState latest;

    private ScheduleEditorScreen(FragmentScheduleEditorBinding binding, ScheduleEditorViewModel viewModel,
            Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated screen
     * @param viewModel the state holder, already started
     * @param owner the lifecycle that limits the observers
     * @param host the fragment helper
     */
    public static void bind(@NonNull FragmentScheduleEditorBinding binding,
            @NonNull ScheduleEditorViewModel viewModel, @NonNull LifecycleOwner owner, @NonNull Host host) {
        ScheduleEditorScreen screen = new ScheduleEditorScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.scheduleWhat.setListener(new WhatStepView.Listener() {
            @Override
            public void onSizeQuantityChanged(@NonNull String sizeId, int quantity) {
                viewModel.setSizeQuantity(sizeId, quantity);
            }

            @Override
            public void onWaterTypeSelected(@NonNull String typeId) {
                viewModel.selectWaterType(typeId);
            }

            @Override
            public void onAddonQuantityChanged(@NonNull String addonId, int quantity) {
                viewModel.setAddonQuantity(addonId, quantity);
            }
        });
        binding.scheduleHowGroup.setAlwaysStacked(true);
        binding.scheduleHowGroup.setOnChoiceSelectedListener(
                id -> viewModel.selectFulfilment(Fulfilment.valueOf(id)));
        binding.scheduleRepeatGroup.setAlwaysStacked(true);
        binding.scheduleRepeatGroup.setOnChoiceSelectedListener(
                id -> viewModel.setIntervalWeeks(Integer.parseInt(id)));
        binding.scheduleAddAddress.setOnClickListener(v -> host.openAddAddress());
        binding.scheduleStartButton.setOnClickListener(v -> askStartDate());
        binding.scheduleSave.setOnClickListener(v -> viewModel.save());
        binding.scheduleRetry.setOnClickListener(v -> viewModel.retry());
        viewModel.getState().observe(owner, this::render);
        viewModel.getMessages().observe(owner, event -> {
            ScheduleEditorMessage message = event.consume();
            if (message != null) {
                host.showMessage(messageText(message));
            }
        });
        viewModel.getSaved().observe(owner, event -> {
            Schedule schedule = event.consume();
            if (schedule != null) {
                host.onSaved(schedule);
            }
        });
    }

    @StringRes
    private static int messageText(ScheduleEditorMessage message) {
        switch (message) {
            case NEEDS_INTERNET:
                return R.string.error_needs_internet;
            case CHECK_FIELDS:
                return R.string.schedule_editor_error_banner;
            default:
                return R.string.schedule_editor_message_failed;
        }
    }

    private void askStartDate() {
        ScheduleEditorState state = latest;
        if (state == null) {
            return;
        }
        host.pickDate(state.getDraft().getStartDate(), state.isEditing() ? null : state.getToday(),
                viewModel::setStartDate);
    }

    private void render(ScheduleEditorState state) {
        latest = state;
        boolean loading = state.getStatus() == ScheduleEditorState.Status.LOADING;
        boolean failed = state.getStatus() == ScheduleEditorState.Status.ERROR;
        boolean ready = !loading && !failed;
        binding.scheduleLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.scheduleError.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.scheduleScroll.setVisibility(ready ? View.VISIBLE : View.GONE);
        binding.scheduleFooter.setVisibility(ready ? View.VISIBLE : View.GONE);
        binding.scheduleSaving.setVisibility(ready && state.isSaving() ? View.VISIBLE : View.GONE);
        if (failed) {
            binding.scheduleErrorText.setText(ErrorMessages.messageFor(Objects.requireNonNull(state.getError())));
        }
        if (!ready) {
            return;
        }
        binding.scheduleToolbar.setTitle(state.isEditing() ? R.string.schedule_editor_title_edit
                : R.string.schedule_editor_title_new);
        binding.scheduleEditNote.setVisibility(state.isEditing() ? View.VISIBLE : View.GONE);
        ScheduleDraft draft = state.getDraft();
        binding.scheduleWhat.render(state.getSizes(), state.getWaterTypes(), state.getAddons(), state.getIssue(),
                draft.getSizeQuantities().isEmpty() && draft.getAddonQuantities().isEmpty());
        renderHow(state);
        renderAddresses(state);
        renderSlots(state);
        renderDays(state);
        renderRepeat(draft);
        renderStart(state);
        renderPayment(state);
        renderPreview(state);
        boolean anyError = state.isShowErrors() && !state.getErrors().isEmpty();
        binding.scheduleErrorBanner.setVisibility(anyError ? View.VISIBLE : View.GONE);
        binding.scheduleSave.setEnabled(!state.isSaving());
    }

    private void renderHow(ScheduleEditorState state) {
        Fees fees = state.getFees();
        Fulfilment chosen = state.getDraft().getFulfilment();
        List<ChoiceGroupView.Choice> choices = new ArrayList<>();
        for (Fulfilment option : new Fulfilment[] {Fulfilment.DELIVERY, Fulfilment.FETCH_REFILL}) {
            long fee = option == Fulfilment.DELIVERY ? fees.getDeliveryPerContainerCentavos()
                    : fees.getFetchPerContainerCentavos();
            String label = context.getString(R.string.order_how_choice,
                    context.getString(ScheduleTexts.fulfilment(option)),
                    context.getString(R.string.order_how_fee_each, PesoFormatter.format(fee)));
            choices.add(new ChoiceGroupView.Choice(option.name(), label, true, option == chosen));
        }
        binding.scheduleHowGroup.setChoices(choices);
        binding.scheduleHowHelp.setText(chosen == Fulfilment.FETCH_REFILL ? R.string.order_how_fetch_help
                : R.string.order_how_delivery_help);
    }

    private void renderAddresses(ScheduleEditorState state) {
        Address chosen = state.getDraft().getAddress();
        binding.scheduleAddressList.removeAllViews();
        for (Address address : state.getAddresses()) {
            ChoiceCardView card = (ChoiceCardView) LayoutInflater.from(context)
                    .inflate(R.layout.item_choice_card, binding.scheduleAddressList, false);
            boolean checked = chosen != null && chosen.singleLine().equals(address.singleLine());
            card.setContent(address.getLine(), ScheduleTexts.addressDetail(context, address), checked, true, false);
            card.setOnClickListener(v -> viewModel.selectAddress(address));
            binding.scheduleAddressList.addView(card);
        }
        binding.scheduleAddressNone.setVisibility(state.getAddresses().isEmpty() ? View.VISIBLE : View.GONE);
        showError(binding.scheduleAddressError, state, R.string.schedule_editor_error_address,
                ScheduleDraftError.MISSING_ADDRESS);
    }

    private void renderSlots(ScheduleEditorState state) {
        ChipGroup group = binding.scheduleSlotChips;
        group.setSelectionRequired(false);
        group.removeAllViews();
        DeliverySlot chosen = state.getDraft().getSlot();
        for (DeliverySlot slot : state.getSlots()) {
            Chip chip = newChip(group);
            chip.setText(ScheduleTexts.window(slot));
            chip.setChecked(slot.equals(chosen));
            chip.setOnClickListener(v -> viewModel.selectSlot(slot));
            group.addView(chip);
        }
        group.setSelectionRequired(chosen != null && state.getSlots().contains(chosen));
        binding.scheduleSlotNone.setVisibility(state.getSlots().isEmpty() ? View.VISIBLE : View.GONE);
        if (state.shows(ScheduleDraftError.SLOT_NOT_OFFERED)) {
            showError(binding.scheduleSlotError, state, R.string.schedule_editor_error_window_gone,
                    ScheduleDraftError.SLOT_NOT_OFFERED);
        } else {
            showError(binding.scheduleSlotError, state, R.string.schedule_editor_error_window,
                    ScheduleDraftError.MISSING_SLOT);
        }
    }

    private void renderDays(ScheduleEditorState state) {
        ChipGroup group = binding.scheduleDayChips;
        group.removeAllViews();
        for (DayOfWeek day : WEEK) {
            Chip chip = newChip(group);
            chip.setText(ScheduleTexts.shortDay(day));
            chip.setChecked(state.getDraft().getDaysOfWeek().contains(day));
            chip.setOnClickListener(v -> viewModel.setDay(day, chip.isChecked()));
            group.addView(chip);
        }
        showError(binding.scheduleDayError, state, R.string.schedule_editor_error_days, ScheduleDraftError.NO_DAYS);
    }

    private void renderRepeat(ScheduleDraft draft) {
        List<ChoiceGroupView.Choice> choices = new ArrayList<>();
        choices.add(new ChoiceGroupView.Choice(WEEKLY, context.getString(R.string.schedule_editor_repeat_weekly),
                true, draft.getIntervalWeeks() == 1));
        choices.add(new ChoiceGroupView.Choice(BIWEEKLY,
                context.getString(R.string.schedule_editor_repeat_biweekly), true, draft.getIntervalWeeks() == 2));
        binding.scheduleRepeatGroup.setChoices(choices);
    }

    private void renderStart(ScheduleEditorState state) {
        LocalDate start = state.getDraft().getStartDate();
        String text = start == null ? context.getString(R.string.schedule_editor_start_choose)
                : ScheduleTexts.date(context, start, state.getToday());
        binding.scheduleStartButton.setText(text);
        binding.scheduleStartButton.setContentDescription(start == null ? text
                : context.getString(R.string.schedule_editor_start_description, text));
        if (state.shows(ScheduleDraftError.START_IN_PAST)) {
            showError(binding.scheduleStartError, state, R.string.schedule_editor_error_start_past,
                    ScheduleDraftError.START_IN_PAST);
        } else {
            showError(binding.scheduleStartError, state, R.string.schedule_editor_error_start_missing,
                    ScheduleDraftError.MISSING_START_DATE);
        }
    }

    private void renderPayment(ScheduleEditorState state) {
        binding.schedulePayList.removeAllViews();
        for (SchedulePayOption option : state.getPayOptions()) {
            ChoiceCardView card = (ChoiceCardView) LayoutInflater.from(context)
                    .inflate(R.layout.item_choice_card, binding.schedulePayList, false);
            PaymentMethod method = option.getMethod();
            card.setContent(context.getString(ScheduleTexts.paymentName(method)), payHelp(method),
                    option.isSelected(), true, false);
            card.setOnClickListener(v -> viewModel.selectPaymentMethod(method));
            binding.schedulePayList.addView(card);
        }
    }

    private String payHelp(PaymentMethod method) {
        switch (method) {
            case GCASH:
            case MAYA:
                return context.getString(R.string.schedule_editor_pay_held_note);
            case UTANG:
                return context.getString(R.string.schedule_editor_pay_utang_help);
            default:
                return context.getString(R.string.schedule_editor_pay_cash_help);
        }
    }

    private void renderPreview(ScheduleEditorState state) {
        Long price = state.getPreviewCentavos();
        binding.schedulePreview.setText(price == null
                ? context.getString(R.string.schedule_editor_preview_none)
                : context.getString(R.string.schedule_editor_preview, PesoFormatter.format(price)));
    }

    private void showError(TextView view, ScheduleEditorState state, @StringRes int text,
            ScheduleDraftError error) {
        boolean show = state.shows(error);
        view.setText(show ? context.getString(text) : null);
        view.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private Chip newChip(ChipGroup parent) {
        return (Chip) LayoutInflater.from(context).inflate(R.layout.item_order_chip, parent, false);
    }
}
