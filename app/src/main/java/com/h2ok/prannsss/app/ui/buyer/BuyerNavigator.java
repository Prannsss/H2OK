package com.h2ok.prannsss.app.ui.buyer;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.ui.buyer.order.NewOrderFragment;
import com.h2ok.prannsss.app.ui.buyer.orders.OrderTrackingViewModel;

import java.util.Objects;

/** Moves between the buyer screens that live in different tabs' graphs. */
public final class BuyerNavigator {

    private BuyerNavigator() {
    }

    /**
     * Opens the new-order flow.
     *
     * @param from the fragment navigating, required
     * @param reorderOrderId a past order to pre-fill from, or null for an empty order
     */
    public static void openNewOrder(@NonNull Fragment from, @Nullable String reorderOrderId) {
        Bundle args = new Bundle();
        args.putString(NewOrderFragment.ARG_REORDER_ORDER_ID, reorderOrderId);
        NavHostFragment.findNavController(Objects.requireNonNull(from, "from"))
                .navigate(R.id.actionGlobalNewOrder, args);
    }

    /**
     * Opens the tracking screen of an order.
     *
     * @param from the fragment navigating, required
     * @param orderId the order to track, required
     */
    public static void openTracking(@NonNull Fragment from, @NonNull String orderId) {
        NavHostFragment.findNavController(Objects.requireNonNull(from, "from"))
                .navigate(R.id.actionGlobalTracking, trackingArgs(orderId));
    }

    /**
     * Opens the tracking screen of an order from a notification tap.
     *
     * @param controller the buyer graph's controller, required
     * @param orderId the order to track, required
     */
    public static void openTracking(@NonNull NavController controller, @NonNull String orderId) {
        Objects.requireNonNull(controller, "controller")
                .navigate(R.id.actionGlobalTracking, trackingArgs(orderId));
    }

    /**
     * Opens the tracking screen of an order that was just placed, removing the new-order flow from
     * the back stack so Back returns to where the buyer started.
     *
     * @param from the new-order fragment, required
     * @param orderId the order to track, required
     */
    public static void openTrackingAfterOrder(@NonNull Fragment from, @NonNull String orderId) {
        NavHostFragment.findNavController(Objects.requireNonNull(from, "from"))
                .navigate(R.id.actionGlobalTrackingAfterOrder, trackingArgs(orderId));
    }

    private static Bundle trackingArgs(@NonNull String orderId) {
        Bundle args = new Bundle();
        args.putString(OrderTrackingViewModel.ARG_ORDER_ID, Objects.requireNonNull(orderId, "orderId"));
        return args;
    }
}
