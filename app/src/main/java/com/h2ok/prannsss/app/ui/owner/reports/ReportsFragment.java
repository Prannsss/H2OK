package com.h2ok.prannsss.app.ui.owner.reports;

import android.content.ActivityNotFoundException;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.util.Pair;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointBackward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.FragmentOwnerReportsBinding;
import com.h2ok.prannsss.app.domain.report.ReportCsv;
import com.h2ok.prannsss.app.domain.report.ReportRange;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;
import com.h2ok.prannsss.app.ui.owner.sales.SaleReceiptViewModel;
import com.h2ok.prannsss.app.ui.owner.orders.OwnerOrderDetailViewModel;

import dagger.hilt.android.AndroidEntryPoint;

import java.io.File;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * The owner's Reports screen: pick a period, read sales, expenses and net, and export the month to
 * a spreadsheet through the share sheet.
 */
@AndroidEntryPoint
public class ReportsFragment extends Fragment implements ReportsScreen.Host {

    private static final String PICKER_TAG = "ReportsRangePicker";

    private FragmentOwnerReportsBinding binding;
    private ReportsViewModel viewModel;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentOwnerReportsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(ReportsViewModel.class);
        binding.reportsToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        ReportsScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
        reattachPickerListener();
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void chooseCustomRange(@NonNull ReportRange current, @NonNull LocalDate today) {
        long todayMillis = toMillis(today);
        CalendarConstraints constraints = new CalendarConstraints.Builder()
                .setEnd(todayMillis)
                .setOpenAt(toMillis(current.getEndDate().isAfter(today) ? today : current.getEndDate()))
                .setValidator(DateValidatorPointBackward.before(todayMillis))
                .build();
        MaterialDatePicker<Pair<Long, Long>> picker = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText(R.string.reports_picker_title)
                .setSelection(new Pair<>(toMillis(current.getStartDate()),
                        toMillis(current.getEndDate().isAfter(today) ? today : current.getEndDate())))
                .setCalendarConstraints(constraints)
                .build();
        listenTo(picker);
        picker.show(getChildFragmentManager(), PICKER_TAG);
    }

    private void listenTo(MaterialDatePicker<Pair<Long, Long>> picker) {
        picker.addOnPositiveButtonClickListener(selection -> {
            if (selection == null || selection.first == null || selection.second == null) {
                return;
            }
            ReportsViewModel.RangeProblem problem = viewModel.setCustomRange(toDate(selection.first),
                    toDate(selection.second));
            if (problem != null) {
                showMessage(messageFor(problem));
            }
        });
    }

    /** After a rotation the framework restores the open picker but not its listener. */
    @SuppressWarnings("unchecked")
    private void reattachPickerListener() {
        Fragment restored = getChildFragmentManager().findFragmentByTag(PICKER_TAG);
        if (restored instanceof MaterialDatePicker) {
            listenTo((MaterialDatePicker<Pair<Long, Long>>) restored);
        }
    }

    @StringRes
    private static int messageFor(ReportsViewModel.RangeProblem problem) {
        switch (problem) {
            case TOO_LONG:
                return R.string.reports_problem_too_long;
            case IN_FUTURE:
                return R.string.reports_problem_future;
            default:
                return R.string.reports_problem_order;
        }
    }

    private static long toMillis(LocalDate date) {
        return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
    }

    private static LocalDate toDate(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate();
    }

    @Override
    public void openReceipt(@NonNull String orderId) {
        Bundle args = new Bundle();
        args.putString(SaleReceiptViewModel.ARG_ORDER_ID, orderId);
        args.putBoolean(SaleReceiptViewModel.ARG_FROM_COUNTER, false);
        NavHostFragment.findNavController(this).navigate(R.id.actionGlobalSaleReceipt, args);
    }

    @Override
    public void openOrder(@NonNull String orderId) {
        Bundle args = new Bundle();
        args.putString(OwnerOrderDetailViewModel.ARG_ORDER_ID, orderId);
        NavHostFragment.findNavController(this).navigate(R.id.actionGlobalOwnerOrderDetail, args);
    }

    @Override
    public void shareReport(@NonNull File file, @NonNull ReportRange range) {
        String subject = getString(R.string.reports_export_subject, ReportCsv.fileName(range));
        try {
            startActivity(ReportShare.chooser(requireContext(), file, subject,
                    getString(R.string.reports_export_chooser)));
        } catch (ActivityNotFoundException e) {
            showMessage(R.string.reports_export_no_app);
        }
    }

    @Override
    public void showMessage(@StringRes int message) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
        }
    }
}
