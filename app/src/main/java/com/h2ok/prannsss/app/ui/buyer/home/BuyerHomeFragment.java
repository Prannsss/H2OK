package com.h2ok.prannsss.app.ui.buyer.home;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.notifications.NotificationPermissionPrefs;
import com.h2ok.prannsss.app.notifications.NotificationPermissionPrompter;
import com.h2ok.prannsss.app.ui.buyer.inbox.UnreadCountViewModel;
import com.h2ok.prannsss.app.ui.buyer.BuyerNavigator;
import com.h2ok.prannsss.app.databinding.FragmentBuyerHomeBinding;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

import java.time.Clock;

import javax.inject.Inject;

/**
 * Buyer Home tab. The taps are hooks: until the ordering screens are connected they only show a
 * message, see {@link #openTracking}, {@link #openReorder} and {@link #openNewOrder}.
 */
@AndroidEntryPoint
public class BuyerHomeFragment extends Fragment implements BuyerHomeScreen.Host {

    @Inject
    Clock clock;

    @Inject
    NotificationPermissionPrefs permissionPrefs;

    private NotificationPermissionPrompter permissionPrompter;

    private final Handler ticker = new Handler(Looper.getMainLooper());
    private FragmentBuyerHomeBinding binding;
    private BuyerHomeViewModel viewModel;
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            viewModel.refresh();
            ticker.postDelayed(this, viewModel.millisUntilNextMinute());
        }
    };

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forTab(this);
        permissionPrompter = NotificationPermissionPrompter.create(this, permissionPrefs);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentBuyerHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(BuyerHomeViewModel.class);
        BuyerHomeScreen.bind(binding, viewModel, getViewLifecycleOwner(), this, clock);
        permissionPrompter.bind(binding.buyerHomePermissionCard);
        new ViewModelProvider(this).get(UnreadCountViewModel.class).getUnreadCount()
                .observe(getViewLifecycleOwner(), count -> binding.buyerHomeBell.setUnreadCount(count));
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

    /** Opens the tracking screen of an order. */
    @Override
    public void openTracking(@NonNull String orderId) {
        BuyerNavigator.openTracking(this, orderId);
    }

    /** Starts a new order pre-filled from a past order, at today's prices. */
    @Override
    public void openReorder(@NonNull String orderId) {
        BuyerNavigator.openNewOrder(this, orderId);
    }

    /** Starts a new, empty order. */
    @Override
    public void openNewOrder() {
        BuyerNavigator.openNewOrder(this, null);
    }

    /** Opens the notification inbox. */
    @Override
    public void openInbox() {
        NavHostFragment.findNavController(this).navigate(R.id.actionGlobalInbox);
    }
}
