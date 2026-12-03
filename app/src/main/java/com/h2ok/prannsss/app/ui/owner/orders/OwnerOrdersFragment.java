package com.h2ok.prannsss.app.ui.owner.orders;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentOwnerOrdersBinding;
import com.h2ok.prannsss.app.domain.order.OrderQueue;
import com.h2ok.prannsss.app.notifications.NotificationPermissionPrefs;
import com.h2ok.prannsss.app.notifications.NotificationPermissionPrompter;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;

import dagger.hilt.android.AndroidEntryPoint;

import java.util.concurrent.TimeUnit;

import javax.inject.Inject;

/**
 * The owner's Orders tab: New, Active and Done segments with a live list of order cards. The list
 * is grouped again every minute so the "New order" highlight and the Done window stay right.
 */
@AndroidEntryPoint
public class OwnerOrdersFragment extends Fragment implements OwnerOrdersScreen.Host {

    /** Argument naming the {@link OrderQueue.Segment} to open (for example from the Dashboard). */
    public static final String ARG_SEGMENT = "segment";

    private static final long REGROUP_MILLIS = TimeUnit.MINUTES.toMillis(1);
    /** From this font scale the three segments stack so "Active (n)" never breaks mid-word. */
    private static final float STACK_SEGMENTS_FONT_SCALE = 1.5f;

    private final Handler handler = new Handler(Looper.getMainLooper());
    @Inject
    NotificationPermissionPrefs permissionPrefs;

    private FragmentOwnerOrdersBinding binding;
    private OwnerOrdersViewModel viewModel;
    private NotificationPermissionPrompter permissionPrompter;

    private final Runnable regroup = new Runnable() {
        @Override
        public void run() {
            if (viewModel != null) {
                viewModel.regroup();
            }
            handler.postDelayed(this, REGROUP_MILLIS);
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
        binding = FragmentOwnerOrdersBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(OwnerOrdersViewModel.class);
        if (savedInstanceState == null) {
            applyRequestedSegment();
        }
        OwnerOrdersScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
        permissionPrompter.bind(binding.ownerOrdersPermissionCard);
        if (getResources().getConfiguration().fontScale >= STACK_SEGMENTS_FONT_SCALE) {
            binding.ownerOrdersSegments.setOrientation(LinearLayout.VERTICAL);
        }
    }

    /** Opens the segment the Dashboard asked for with {@link #ARG_SEGMENT}, if any. */
    private void applyRequestedSegment() {
        Bundle args = getArguments();
        String name = args == null ? null : args.getString(ARG_SEGMENT);
        if (name == null) {
            return;
        }
        try {
            viewModel.selectSegment(OrderQueue.Segment.valueOf(name));
        } catch (IllegalArgumentException unknown) {
            // An unknown segment name leaves the default segment; nothing else to do.
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        viewModel.regroup();
        handler.postDelayed(regroup, REGROUP_MILLIS);
    }

    @Override
    public void onPause() {
        handler.removeCallbacks(regroup);
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void showNotice(@NonNull OrderNotice notice) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), OwnerOrderTexts.notice(requireContext(), notice),
                    Snackbar.LENGTH_LONG).show();
        }
    }

    @Override
    public void openOrder(@NonNull String orderId) {
        Bundle args = new Bundle();
        args.putString(OwnerOrderDetailViewModel.ARG_ORDER_ID, orderId);
        NavHostFragment.findNavController(this).navigate(R.id.actionOwnerOrdersToDetail, args);
    }

    @Override
    public void openSheet(@NonNull OrderSheetKind sheet, @NonNull String orderId) {
        OrderSheets.show(getChildFragmentManager(), sheet, orderId);
    }
}
