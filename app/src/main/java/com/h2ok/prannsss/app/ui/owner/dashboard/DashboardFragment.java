package com.h2ok.prannsss.app.ui.owner.dashboard;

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
import androidx.navigation.NavGraph;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentOwnerDashboardBinding;
import com.h2ok.prannsss.app.domain.order.OrderQueue;
import com.h2ok.prannsss.app.ui.common.SafeNavigation;
import com.h2ok.prannsss.app.ui.common.ScreenVisibility;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;
import com.h2ok.prannsss.app.ui.owner.alerts.AlertCountViewModel;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrderDetailViewModel;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrdersFragment;

import dagger.hilt.android.AndroidEntryPoint;

import java.util.concurrent.TimeUnit;

/**
 * The owner's Dashboard tab: today's sales, order tiles, low stock, next deliveries and quick
 * links. The screen is brought up to date every minute and when it resumes, so a new day starts
 * fresh at midnight.
 */
@AndroidEntryPoint
public class DashboardFragment extends Fragment implements DashboardScreen.Host {

    private static final long REFRESH_MILLIS = TimeUnit.MINUTES.toMillis(1);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private FragmentOwnerDashboardBinding binding;
    private DashboardViewModel viewModel;

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            if (viewModel != null) {
                viewModel.refresh();
            }
            handler.postDelayed(this, REFRESH_MILLIS);
        }
    };

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forTab(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentOwnerDashboardBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(DashboardViewModel.class);
        DashboardScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
        AlertCountViewModel alerts = new ViewModelProvider(this).get(AlertCountViewModel.class);
        ScreenVisibility.bind(getViewLifecycleOwner(), alerts);
        binding.dashboardBell.setDescriptions(R.string.owner_alerts_bell_description,
                R.plurals.owner_alerts_bell_description_count);
        binding.dashboardBell.setOnClickListener(v -> SafeNavigation.navigate(this, R.id.actionGlobalAlerts));
        alerts.getCount().observe(getViewLifecycleOwner(), count -> binding.dashboardBell.setUnreadCount(count));
    }

    @Override
    public void onResume() {
        super.onResume();
        viewModel.refresh();
        handler.postDelayed(refresh, REFRESH_MILLIS);
    }

    @Override
    public void onPause() {
        handler.removeCallbacks(refresh);
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void openOrders(@NonNull OrderQueue.Segment segment) {
        NavGraph graph = NavHostFragment.findNavController(this).getGraph();
        NavOptions options = new NavOptions.Builder()
                .setLaunchSingleTop(true)
                .setPopUpTo(graph.getStartDestinationId(), false, true)
                .build();
        Bundle args = new Bundle();
        args.putString(OwnerOrdersFragment.ARG_SEGMENT, segment.name());
        SafeNavigation.navigate(this, R.id.navOwnerOrders, args, options);
    }

    @Override
    public void openInventory() {
        SafeNavigation.navigate(this, R.id.actionGlobalOwnerInventory);
    }

    @Override
    public void openOrder(@NonNull String orderId) {
        Bundle args = new Bundle();
        args.putString(OwnerOrderDetailViewModel.ARG_ORDER_ID, orderId);
        SafeNavigation.navigate(this, R.id.actionGlobalOwnerOrderDetail, args);
    }

    @Override
    public void openReports() {
        SafeNavigation.navigate(this, R.id.actionGlobalReports);
    }

    @Override
    public void openExpenses() {
        SafeNavigation.navigate(this, R.id.actionGlobalExpenses);
    }

    @Override
    public void openMaintenance() {
        SafeNavigation.navigate(this, R.id.actionGlobalMaintenance);
    }
}
