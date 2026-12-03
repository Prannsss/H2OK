package com.h2ok.prannsss.app.ui.buyer.schedules;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentBuyerSchedulesBinding;
import com.h2ok.prannsss.app.ui.motion.ListMotion;
import com.h2ok.prannsss.app.domain.order.SlotRules;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

import java.time.Clock;
import java.util.Objects;

/**
 * Renders {@link SchedulesViewModel} into the Schedules layout and forwards taps. It asks "Are you
 * sure you want to...?" before pausing, skipping or deleting.
 */
public final class SchedulesScreen {

    /** What the screen needs from the fragment it lives in. */
    public interface Host {
        /**
         * Opens the schedule editor.
         *
         * @param scheduleId the schedule to edit, or null to set up a new one
         */
        void openEditor(@Nullable String scheduleId);

        /**
         * Shows a short note.
         *
         * @param messageRes the text
         */
        void showMessage(@StringRes int messageRes);

        /** A schedule was paused, resumed, skipped, un-skipped or deleted; jobs should re-plan. */
        default void onScheduleChanged() {
        }
    }

    private final FragmentBuyerSchedulesBinding binding;
    private final SchedulesViewModel viewModel;
    private final Host host;
    private final Context context;
    private final SchedulesAdapter adapter;

    private ListMotion listMotion;

    private SchedulesScreen(FragmentBuyerSchedulesBinding binding, SchedulesViewModel viewModel, Host host,
            Clock clock) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
        this.adapter = new SchedulesAdapter(new SchedulesAdapter.Listener() {
            @Override
            public void onSwitch(@NonNull String scheduleId, boolean active) {
                viewModel.requestSetActive(scheduleId, active);
            }

            @Override
            public void onMenu(@NonNull String scheduleId, @NonNull SchedulesAdapter.MenuAction action) {
                switch (action) {
                    case SKIP:
                        viewModel.requestSkip(scheduleId);
                        break;
                    case UNDO_SKIP:
                        viewModel.undoSkip(scheduleId);
                        break;
                    case EDIT:
                        host.openEditor(scheduleId);
                        break;
                    default:
                        viewModel.requestDelete(scheduleId);
                        break;
                }
            }
        }, SlotRules.today(clock.instant()));
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the fragment helper
     * @param clock tells today's date
     */
    public static void bind(@NonNull FragmentBuyerSchedulesBinding binding, @NonNull SchedulesViewModel viewModel,
            @NonNull LifecycleOwner owner, @NonNull Host host, @NonNull Clock clock) {
        SchedulesScreen screen = new SchedulesScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"),
                Objects.requireNonNull(clock, "clock"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.buyerSchedulesList.setLayoutManager(new LinearLayoutManager(context));
        binding.buyerSchedulesList.setAdapter(adapter);
        listMotion = ListMotion.attach(binding.buyerSchedulesList, owner);
        binding.buyerSchedulesRetry.setOnClickListener(v -> viewModel.retry());
        binding.buyerSchedulesAdd.setOnClickListener(v -> host.openEditor(null));
        binding.buyerSchedulesEmptyAction.setOnClickListener(v -> host.openEditor(null));
        viewModel.getState().observe(owner, this::render);
        viewModel.getConfirmations().observe(owner, event -> {
            ScheduleConfirmation confirmation = event.consume();
            if (confirmation != null) {
                ask(confirmation);
            }
        });
        viewModel.getMessages().observe(owner, event -> {
            SchedulesMessage message = event.consume();
            if (message != null) {
                host.showMessage(messageText(message));
                if (changesSchedule(message)) {
                    host.onScheduleChanged();
                }
            }
        });
    }

    private void render(UiState<SchedulesContent> state) {
        SchedulesContent content = state.getStatus() == UiState.Status.SUCCESS ? state.getData() : null;
        boolean loaded = content != null;
        boolean hasCards = loaded && !content.isEmpty();
        boolean failed = state.getStatus() == UiState.Status.ERROR;
        binding.buyerSchedulesLoading.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
        binding.buyerSchedulesError.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.buyerSchedulesList.setVisibility(hasCards ? View.VISIBLE : View.GONE);
        binding.buyerSchedulesEmpty.setVisibility(loaded && !hasCards ? View.VISIBLE : View.GONE);
        binding.buyerSchedulesAdd.setVisibility(hasCards ? View.VISIBLE : View.GONE);
        binding.buyerSchedulesSummary.setVisibility(hasCards ? View.VISIBLE : View.GONE);
        if (failed) {
            binding.buyerSchedulesErrorText.setText(ErrorMessages.messageFor(
                    Objects.requireNonNull(state.getError(), "error")));
        }
        if (hasCards) {
            binding.buyerSchedulesSummary.setText(context.getString(R.string.schedules_summary,
                    content.getActiveCount(), content.getPausedCount()));
            adapter.submitList(content.getCards());
            listMotion.onSubmitted();
        } else if (loaded) {
            adapter.submitList(java.util.List.of());
            listMotion.onSubmitted();
        }
    }

    private void ask(ScheduleConfirmation confirmation) {
        String id = confirmation.getScheduleId();
        ConfirmDialog.Builder dialog = ConfirmDialog.with(context);
        switch (confirmation.getKind()) {
            case PAUSE:
                dialog.action(R.string.schedules_confirm_action_pause)
                        .message(R.string.schedules_confirm_pause_message)
                        .confirmLabel(R.string.schedules_confirm_pause_button)
                        .onConfirm(() -> viewModel.confirmPause(id));
                break;
            case SKIP:
                dialog.action(R.string.schedules_confirm_action_skip,
                                ScheduleTexts.fullDate(context, Objects.requireNonNull(confirmation.getDate())))
                        .message(R.string.schedules_confirm_skip_message)
                        .confirmLabel(R.string.schedules_confirm_skip_button)
                        .onConfirm(() -> viewModel.confirmSkip(id));
                break;
            default:
                dialog.action(R.string.schedules_confirm_action_delete)
                        .message(R.string.schedules_confirm_delete_message)
                        .confirmLabel(R.string.action_delete)
                        .destructive(true)
                        .onConfirm(() -> viewModel.confirmDelete(id));
                break;
        }
        dialog.show();
    }

    private static boolean changesSchedule(SchedulesMessage message) {
        switch (message) {
            case PAUSED:
            case RESUMED:
            case SKIPPED:
            case SKIP_UNDONE:
            case DELETED:
                return true;
            default:
                return false;
        }
    }

    @StringRes
    private static int messageText(SchedulesMessage message) {
        switch (message) {
            case NEEDS_INTERNET:
                return R.string.error_needs_internet;
            case PAUSED:
                return R.string.schedules_message_paused;
            case RESUMED:
                return R.string.schedules_message_resumed;
            case SKIPPED:
                return R.string.schedules_message_skipped;
            case SKIP_UNDONE:
                return R.string.schedules_message_skip_undone;
            case NOTHING_TO_SKIP:
                return R.string.schedules_message_nothing_to_skip;
            case DELETED:
                return R.string.schedules_message_deleted;
            default:
                return R.string.schedules_message_failed;
        }
    }
}
