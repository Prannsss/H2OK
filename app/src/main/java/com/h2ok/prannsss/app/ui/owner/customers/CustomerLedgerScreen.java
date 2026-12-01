package com.h2ok.prannsss.app.ui.owner.customers;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.FragmentCustomerLedgerBinding;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Renders {@link CustomerLedgerViewModel} into the history layout: utang entries or gallon entries. */
public final class CustomerLedgerScreen {

    private final FragmentCustomerLedgerBinding binding;
    private final CustomerLedgerViewModel viewModel;
    private final Context context;
    private final LedgerLineAdapter adapter = new LedgerLineAdapter();

    private CustomerLedgerViewModel.LedgerContent latest;

    private CustomerLedgerScreen(FragmentCustomerLedgerBinding binding, CustomerLedgerViewModel viewModel) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.context = binding.getRoot().getContext();
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     */
    public static void bind(@NonNull FragmentCustomerLedgerBinding binding,
            @NonNull CustomerLedgerViewModel viewModel, @NonNull LifecycleOwner owner) {
        CustomerLedgerScreen screen = new CustomerLedgerScreen(
                Objects.requireNonNull(binding, "binding"), Objects.requireNonNull(viewModel, "viewModel"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.customerLedgerList.setAdapter(adapter);
        if (viewModel.startsOnGallons()) {
            binding.customerLedgerTabs.check(R.id.customerLedgerTabGallons);
        }
        binding.customerLedgerTabs.addOnButtonCheckedListener((group, id, checked) -> {
            if (checked) {
                renderLines();
            }
        });
        viewModel.getContent().observe(owner, this::render);
    }

    private boolean showingGallons() {
        return binding.customerLedgerTabs.getCheckedButtonId() == R.id.customerLedgerTabGallons;
    }

    private void render(UiState<CustomerLedgerViewModel.LedgerContent> state) {
        latest = state.getData();
        boolean loading = state.isLoading() && latest == null;
        boolean failed = state.getError() != null && latest == null;
        binding.customerLedgerLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.customerLedgerError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (state.getError() != null) {
            binding.customerLedgerErrorText.setText(ErrorMessages.messageFor(state.getError()));
        }
        renderLines();
    }

    private void renderLines() {
        if (latest == null) {
            binding.customerLedgerHeader.setVisibility(View.GONE);
            binding.customerLedgerEmpty.setVisibility(View.GONE);
            adapter.submitList(List.of());
            return;
        }
        Customer customer = latest.getCustomer();
        boolean gallons = showingGallons();
        List<CustomerTexts.LedgerLine> lines = new ArrayList<>();
        if (gallons) {
            for (ContainerEntry entry : latest.getContainerEntries()) {
                lines.add(CustomerTexts.containerLine(context, entry));
            }
        } else {
            for (CreditEntry entry : latest.getCreditEntries()) {
                lines.add(CustomerTexts.creditLine(context, entry));
            }
        }
        binding.customerLedgerHeader.setVisibility(View.VISIBLE);
        binding.customerLedgerHeader.setText(gallons
                ? context.getString(R.string.customer_ledger_header_gallons, customer.getName(),
                        CustomerTexts.gallons(context, customer.getGallonsHeld()),
                        PesoFormatter.format(customer.getDepositHeldCentavos()))
                : context.getString(R.string.customer_ledger_header_utang, customer.getName(),
                        PesoFormatter.format(customer.getBalanceCentavos())));
        binding.customerLedgerEmpty.setVisibility(lines.isEmpty() ? View.VISIBLE : View.GONE);
        binding.customerLedgerEmpty.setText(gallons ? R.string.customer_ledger_empty_gallons
                : R.string.customer_ledger_empty_utang);
        adapter.submitList(lines);
    }
}
