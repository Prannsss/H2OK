package com.h2ok.prannsss.app.ui.buyer.inbox;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.databinding.FragmentBuyerInboxBinding;
import com.h2ok.prannsss.app.ui.motion.ListMotion;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.Objects;

/** Renders {@link InboxViewModel} into the Inbox layout and forwards taps to a {@link Host}. */
public final class InboxScreen {

    /** What a tap on the Inbox leads to. */
    public interface Host {
        /**
         * Opens the tracking screen of an order.
         *
         * @param orderId the order id
         */
        void openTracking(@NonNull String orderId);
    }

    private final FragmentBuyerInboxBinding binding;
    private final InboxViewModel viewModel;
    private final Host host;
    private final InboxAdapter adapter;

    private ListMotion listMotion;

    private InboxScreen(FragmentBuyerInboxBinding binding, InboxViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.adapter = new InboxAdapter(viewModel::onNotificationTapped);
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host receives the taps
     */
    public static void bind(@NonNull FragmentBuyerInboxBinding binding, @NonNull InboxViewModel viewModel,
            @NonNull LifecycleOwner owner, @NonNull Host host) {
        InboxScreen screen = new InboxScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.inboxList.setLayoutManager(new LinearLayoutManager(binding.getRoot().getContext()));
        binding.inboxList.setAdapter(adapter);
        listMotion = ListMotion.attach(binding.inboxList, owner);
        binding.inboxRetry.setOnClickListener(v -> viewModel.retry());
        binding.inboxMarkAllRead.setOnClickListener(v -> viewModel.markAllRead());
        viewModel.getState().observe(owner, this::render);
        viewModel.getOpenOrder().observe(owner, event -> {
            String orderId = event.consume();
            if (orderId != null) {
                host.openTracking(orderId);
            }
        });
        viewModel.getErrors().observe(owner, this::showError);
    }

    private void render(UiState<InboxList> state) {
        InboxList list = state.getStatus() == UiState.Status.SUCCESS ? state.getData() : null;
        boolean loaded = list != null;
        boolean empty = loaded && list.isEmpty();
        binding.inboxList.setVisibility(loaded && !empty ? View.VISIBLE : View.GONE);
        binding.inboxEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.inboxLoading.setVisibility(state.getStatus() == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
        boolean failed = state.getStatus() == UiState.Status.ERROR;
        binding.inboxError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (failed) {
            binding.inboxErrorText.setText(ErrorMessages.messageFor(Objects.requireNonNull(state.getError(), "error")));
        }
        binding.inboxMarkAllRead.setVisibility(loaded && list.getUnreadCount() > 0 ? View.VISIBLE : View.GONE);
        if (loaded) {
            adapter.submit(list);
            listMotion.onSubmitted();
        }
    }

    private void showError(ConsumableEvent<AppError> event) {
        AppError error = event.consume();
        if (error != null) {
            Snackbar.make(binding.getRoot(), ErrorMessages.messageFor(error), Snackbar.LENGTH_SHORT).show();
        }
    }
}
