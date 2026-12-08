package com.h2ok.prannsss.app.ui.owner.alerts;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.h2ok.prannsss.app.databinding.FragmentOwnerAlertsBinding;
import com.h2ok.prannsss.app.domain.report.OwnerAlerts;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.motion.ListMotion;

import java.util.Objects;

/** Renders {@link OwnerAlertsViewModel} into the Alerts layout and forwards taps to a {@link Host}. */
public final class OwnerAlertsScreen {

    /** Where a tap on an alert leads. */
    public interface Host {
        /**
         * Opens an order's detail.
         *
         * @param orderId the order id
         */
        void openOrder(@NonNull String orderId);

        /** Opens the Inventory list. */
        void openInventory();

        /** Opens Maintenance. */
        void openMaintenance();
    }

    private final FragmentOwnerAlertsBinding binding;
    private final OwnerAlertsViewModel viewModel;
    private final Host host;
    private final AlertsAdapter adapter;

    private ListMotion listMotion;

    private OwnerAlertsScreen(FragmentOwnerAlertsBinding binding, OwnerAlertsViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.adapter = new AlertsAdapter(this::onRowClick);
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host receives the taps
     */
    public static void bind(@NonNull FragmentOwnerAlertsBinding binding, @NonNull OwnerAlertsViewModel viewModel,
            @NonNull LifecycleOwner owner, @NonNull Host host) {
        OwnerAlertsScreen screen = new OwnerAlertsScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.alertsList.setLayoutManager(new LinearLayoutManager(binding.getRoot().getContext()));
        binding.alertsList.setAdapter(adapter);
        listMotion = ListMotion.attach(binding.alertsList, owner);
        binding.alertsRetry.setOnClickListener(v -> viewModel.retry());
        viewModel.getState().observe(owner, this::render);
    }

    private void onRowClick(AlertRow row) {
        switch (row.getKind()) {
            case NEW_ORDER:
            case CANCELLED_ORDER:
                host.openOrder(Objects.requireNonNull(row.getOrder(), "order").getId());
                break;
            case LOW_STOCK:
                host.openInventory();
                break;
            case MAINTENANCE:
                host.openMaintenance();
                break;
            default:
                break;
        }
    }

    private void render(UiState<OwnerAlerts> state) {
        OwnerAlerts alerts = state.getStatus() == UiState.Status.SUCCESS ? state.getData() : null;
        boolean loaded = alerts != null;
        boolean empty = loaded && alerts.isEmpty();
        binding.alertsList.setVisibility(loaded && !empty ? View.VISIBLE : View.GONE);
        binding.alertsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.alertsLoading.setVisibility(state.getStatus() == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        boolean failed = state.getStatus() == UiState.Status.ERROR;
        binding.alertsError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (failed) {
            binding.alertsErrorText.setText(ErrorMessages.messageFor(Objects.requireNonNull(state.getError(), "error")));
        }
        if (loaded) {
            adapter.submit(alerts);
            listMotion.onSubmitted();
        }
    }
}
