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
import androidx.navigation.NavController;
import androidx.navigation.NavGraph;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentOwnerDashboardBinding;
import com.h2ok.prannsss.app.domain.order.OrderQueue;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;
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
        NavController controller = NavHostFragment.findNavController(this);
        NavGraph graph = controller.getGraph();
        NavOptions options = new NavOptions.Builder()
                .setLaunchSingleTop(true)
                .setPopUpTo(graph.getStartDestinationId(), false)
                .build();
        Bundle args = new Bundle();
        args.putString(OwnerOrdersFragment.ARG_SEGMENT, segment.name());
        controller.navigate(R.id.navOwnerOrders, args, options);
    }

    @Override
    public void openInventory() {
        NavHostFragment.findNavController(this).navigate(R.id.actionGlobalOwnerInventory);
    }

    @Override
    public void openOrder(@NonNull String orderId) {
        Bundle args = new Bundle();
        args.putString(OwnerOrderDetailViewModel.ARG_ORDER_ID, orderId);
        NavHostFragment.findNavController(this).navigate(R.id.actionGlobalOwnerOrderDetail, args);
    }

    @Override
    public void openReports() {
        NavHostFragment.findNavController(this).navigate(R.id.actionGlobalReports);
    }

    @Override
    public void openExpenses() {
        NavHostFragment.findNavController(this).navigate(R.id.actionGlobalExpenses);
    }

    @Override
    public void openMaintenance() {
        NavHostFragment.findNavController(this).navigate(R.id.actionGlobalMaintenance);
    }
}
