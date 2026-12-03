package com.h2ok.prannsss.app.ui.buyer.order;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.buyer.AddressSheet;
import com.h2ok.prannsss.app.ui.buyer.BuyerNavigator;
import com.h2ok.prannsss.app.databinding.FragmentNewOrderBinding;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.ui.components.ScreenDiscardGuard;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * The buyer's new-order screen: what, how, pay. It is started from Home ("Order water") or from an
 * order's "Reorder" with the optional {@value #ARG_REORDER_ORDER_ID} argument. The screen only draws
 * state and forwards events; leaving with items in the order asks "Discard this order?".
 */
@AndroidEntryPoint
public class NewOrderFragment extends Fragment implements NewOrderScreen.Host, DemoPaySheet.Listener {

    /** Navigation argument: the id of a past order to rebuild at today's prices, or null. */
    public static final String ARG_REORDER_ORDER_ID = "reorderOrderId";

    private FragmentNewOrderBinding binding;
    private NewOrderViewModel viewModel;
    private ScreenDiscardGuard discardGuard;
    @Nullable

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentNewOrderBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(NewOrderViewModel.class);
        Bundle args = getArguments();
        viewModel.start(args == null ? null : args.getString(ARG_REORDER_ORDER_ID));
        discardGuard = ScreenDiscardGuard.attach(this, viewModel::isDirty, R.string.order_discard_title,
                R.string.order_discard_message);
        // Added after the guard, so it runs first: on steps 2 and 3 back goes one step back.
        OnBackPressedCallback stepBack = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                viewModel.back();
            }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), stepBack);
        viewModel.getState().observe(getViewLifecycleOwner(),
                state -> stepBack.setEnabled(state.getStatus() == NewOrderState.Status.READY
                        && state.getStep() != OrderStep.WHAT));
        binding.orderToolbar.setNavigationOnClickListener(v -> onBackRequested());
        NewOrderScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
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
                    .setAnchorView(binding.orderFooter).show();
        }
    }

    @Override
    public void onBackRequested() {
        if (!viewModel.back() && discardGuard != null) {
            discardGuard.requestLeave();
        }
    }

    @Override
    public void showDemoPay(@NonNull DemoPayRequest request) {
        if (getChildFragmentManager().findFragmentByTag(DemoPaySheet.TAG) == null) {
            DemoPaySheet.newInstance(request).show(getChildFragmentManager(), DemoPaySheet.TAG);
        }
    }

    @Override
    public void onDemoPaid() {
        viewModel.onDemoPaid();
    }

    @Override
    public void onOrderPlaced(@NonNull Order order) {
        openTracking(order.getId());
    }

    /**
     * Opens the tracking screen of the order that was just placed; Back from there skips this flow.
     *
     * @param orderId the id of the saved order
     */
    public void openTracking(@NonNull String orderId) {
        BuyerNavigator.openTrackingAfterOrder(this, orderId);
    }

    /** Opens the add-address form; a saved address shows up in the list by itself. */
    @Override
    public void openAddAddress() {
        AddressSheet.newInstance(null).show(getChildFragmentManager(), AddressSheet.TAG);
    }
}
