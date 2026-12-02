package com.h2ok.prannsss.app.ui.owner.maintenance;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentOwnerMaintenanceBinding;
import com.h2ok.prannsss.app.ui.motion.ListMotion;
import com.h2ok.prannsss.app.domain.maintenance.MaintenanceTask;
import com.h2ok.prannsss.app.domain.maintenance.NextDue;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

import java.util.Objects;

/** Renders {@link MaintenanceViewModel} into the Maintenance layout and forwards taps to a {@link Host}. */
public final class MaintenanceScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /** Opens the add task sheet. */
        void openAddTask();

        /**
         * Opens the edit task sheet.
         *
         * @param taskId the task to edit
         */
        void openEditTask(@NonNull String taskId);

        /**
         * Shows a short message.
         *
         * @param text the words
         */
        void showMessage(@NonNull String text);

        /** A task was marked done (after the owner confirmed). Used for feedback such as a haptic. */
        default void onMarkedDone() { }
    }

    private final FragmentOwnerMaintenanceBinding binding;
    private final MaintenanceViewModel viewModel;
    private final Host host;
    private final Context context;
    private final MaintenanceRowAdapter adapter;

    private ListMotion listMotion;

    private MaintenanceScreen(FragmentOwnerMaintenanceBinding binding, MaintenanceViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
        this.adapter = new MaintenanceRowAdapter(row -> host.openEditTask(row.getTask().getId()),
                this::confirmMarkDone);
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentOwnerMaintenanceBinding binding,
            @NonNull MaintenanceViewModel viewModel, @NonNull LifecycleOwner owner, @NonNull Host host) {
        new MaintenanceScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"))
                .setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.maintenanceList.setAdapter(adapter);
        listMotion = ListMotion.attach(binding.maintenanceList, owner);
        binding.maintenanceRetry.setOnClickListener(v -> viewModel.retry());
        binding.maintenanceSeedRetry.setOnClickListener(v -> viewModel.retrySeed());
        binding.maintenanceAddFab.setOnClickListener(v -> host.openAddTask());
        viewModel.getState().observe(owner, this::render);
        viewModel.getSeedFailed().observe(owner, failed -> binding.maintenanceSeedError
                .setVisibility(Boolean.TRUE.equals(failed) ? View.VISIBLE : View.GONE));
        viewModel.getResults().observe(owner, event -> {
            MaintenanceResult result = event == null ? null : event.consume();
            if (result != null) {
                if (result.getMessage() == MaintenanceMessage.MARKED_DONE) {
                    host.onMarkedDone();
                }
                host.showMessage(MaintenanceTexts.text(context, result, viewModel.today()));
            }
        });
    }

    private void confirmMarkDone(MaintenanceRow row) {
        MaintenanceTask task = row.getTask();
        String nextDue = MaintenanceTexts.date(NextDue.afterDone(task, viewModel.today()), viewModel.today());
        ConfirmDialog.with(context)
                .action(R.string.maintenance_confirm_action_mark_done, task.getName())
                .message(R.string.maintenance_confirm_mark_done_message, task.getName(), nextDue)
                .confirmLabel(R.string.maintenance_mark_done)
                .onConfirm(() -> viewModel.markDone(task))
                .show();
    }

    private void render(UiState<MaintenanceContent> state) {
        MaintenanceContent data = state.getData();
        boolean loading = state.isLoading() && data == null;
        boolean failed = state.getError() != null && data == null;
        binding.maintenanceLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.maintenanceError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (state.getError() != null) {
            binding.maintenanceErrorText.setText(ErrorMessages.messageFor(state.getError()));
        }
        boolean show = data != null;
        binding.maintenanceList.setVisibility(show && !data.isEmpty() ? View.VISIBLE : View.GONE);
        binding.maintenanceEmpty.setVisibility(show && data.isEmpty() ? View.VISIBLE : View.GONE);
        if (!show) {
            adapter.submitList(null);
            listMotion.onSubmitted();
            return;
        }
        adapter.setToday(data.getToday());
        adapter.submitList(data.getRows());
        listMotion.onSubmitted();
    }
}
