package com.h2ok.prannsss.app.ui.owner.expenses;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.databinding.FragmentOwnerExpensesBinding;
import com.h2ok.prannsss.app.ui.motion.ScreenTransitions;
import com.h2ok.prannsss.app.ui.common.ScreenVisibility;

import dagger.hilt.android.AndroidEntryPoint;

/** The Expenses screen: month header, the month's expenses by date and Add expense. */
@AndroidEntryPoint
public class ExpensesFragment extends Fragment implements ExpensesScreen.Host {

    private FragmentOwnerExpensesBinding binding;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenTransitions.forDetail(this);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        binding = FragmentOwnerExpensesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ExpensesViewModel viewModel = new ViewModelProvider(this).get(ExpensesViewModel.class);
        ScreenVisibility.bind(getViewLifecycleOwner(), viewModel);
        binding.expensesToolbar.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        ExpensesScreen.bind(binding, viewModel, getViewLifecycleOwner(), this);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    @Override
    public void openAddExpense() {
        showSheet(null);
    }

    @Override
    public void openEditExpense(@NonNull String expenseId) {
        showSheet(expenseId);
    }

    @Override
    public void showMessage(@StringRes int messageRes) {
        if (binding != null) {
            Snackbar.make(binding.getRoot(), messageRes, Snackbar.LENGTH_SHORT)
                    .setAnchorView(binding.expensesAddFab).show();
        }
    }

    private void showSheet(@Nullable String expenseId) {
        if (getChildFragmentManager().findFragmentByTag(ExpenseSheet.TAG) == null) {
            ExpenseSheet.newInstance(expenseId).show(getChildFragmentManager(), ExpenseSheet.TAG);
        }
    }
}
