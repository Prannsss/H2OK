package com.h2ok.prannsss.app.ui.owner.counter;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.snackbar.Snackbar;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.SheetCustomerPickerBinding;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Renders {@link CustomerPickerViewModel} into the picker layout: the search box and customer list,
 * and the quick "New customer" form.
 */
public final class CustomerPickerScreen {

    /** What the screen needs from the sheet it lives in. */
    public interface Host {
        /**
         * A customer was tapped or just created.
         *
         * @param customer the chosen customer
         */
        void onCustomerChosen(@NonNull Customer customer);
    }

    /** The most rows shown at once; searching narrows the list. */
    static final int MAX_ROWS = 50;

    private final SheetCustomerPickerBinding binding;
    private final CustomerPickerViewModel viewModel;
    private final Host host;
    private final Context context;
    private final CustomerRowAdapter adapter;
    private String query = "";

    private CustomerPickerScreen(SheetCustomerPickerBinding binding, CustomerPickerViewModel viewModel,
            Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
        this.adapter = new CustomerRowAdapter(host::onCustomerChosen);
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated sheet
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the sheet helper
     */
    public static void bind(@NonNull SheetCustomerPickerBinding binding,
            @NonNull CustomerPickerViewModel viewModel, @NonNull LifecycleOwner owner,
            @NonNull Host host) {
        CustomerPickerScreen screen = new CustomerPickerScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.pickerList.setAdapter(adapter);
        binding.pickerSearchInput.addTextChangedListener(new AfterTextChanged(text -> {
            query = text;
            viewModel.setQuery(text);
        }));
        binding.pickerNew.setOnClickListener(v -> viewModel.setCreating(true));
        binding.newBack.setOnClickListener(v -> viewModel.setCreating(false));
        binding.newCreditSwitch.setOnCheckedChangeListener((button, checked) ->
                binding.newLimitLayout.setEnabled(checked));
        binding.newLimitLayout.setCentavos(Customer.DEFAULT_CREDIT_LIMIT_CENTAVOS);
        binding.newSave.setOnClickListener(v -> submit());
        viewModel.getCustomers().observe(owner, this::renderCustomers);
        viewModel.getCreating().observe(owner, creating -> {
            binding.pickerListSection.setVisibility(creating ? View.GONE : View.VISIBLE);
            binding.pickerFormSection.setVisibility(creating ? View.VISIBLE : View.GONE);
        });
        viewModel.getSaving().observe(owner, saving -> {
            binding.newSaving.setVisibility(saving ? View.VISIBLE : View.GONE);
            binding.newSave.setEnabled(!saving);
            binding.newBack.setEnabled(!saving);
        });
        viewModel.getCreated().observe(owner, event -> {
            Customer customer = event.consume();
            if (customer != null) {
                host.onCustomerChosen(customer);
            }
        });
        viewModel.getCreateFailures().observe(owner, event -> {
            if (event.consume() != null) {
                Snackbar.make(binding.getRoot(), R.string.counter_new_save_failed, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void submit() {
        Long limit = binding.newLimitLayout.getCentavosOrNull();
        Set<CustomerInputError> errors = viewModel.createCustomer(text(binding.newNameInput.getText()),
                mobileText(), binding.newCreditSwitch.isChecked(),
                limit == null ? "" : PesoFormatter.formatPlain(limit));
        binding.newNameLayout.setError(null);
        binding.newMobileLayout.setError(null);
        binding.newLimitLayout.setError(null);
        for (CustomerInputError error : errors) {
            String message = context.getString(CounterTexts.customerError(error));
            switch (error) {
                case NAME_REQUIRED:
                case NAME_TOO_LONG:
                    binding.newNameLayout.setError(message);
                    break;
                case MOBILE_INVALID:
                    binding.newMobileLayout.setError(message);
                    break;
                case LIMIT_INVALID:
                    binding.newLimitLayout.setError(message);
                    break;
                default:
                    break;
            }
        }
    }

    /** The full number when complete, the +63 digits typed so far when incomplete, empty when blank. */
    private String mobileText() {
        String e164 = binding.newMobileLayout.getE164OrNull();
        if (e164 != null) {
            return e164;
        }
        String digits = binding.newMobileLayout.getDigits();
        return digits.isEmpty() ? "" : "+63" + digits;
    }

    private static String text(CharSequence value) {
        return value == null ? "" : value.toString();
    }

    private void renderCustomers(UiState<List<Customer>> state) {
        List<Customer> data = state.getData() == null ? List.of() : state.getData();
        boolean loading = state.isLoading();
        boolean failed = state.getError() != null;
        boolean empty = !loading && !failed && data.isEmpty();
        binding.pickerLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.pickerError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (failed) {
            binding.pickerError.setText(ErrorMessages.messageFor(state.getError()));
        }
        binding.pickerEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            binding.pickerEmpty.setText(query.trim().isEmpty()
                    ? R.string.counter_picker_empty : R.string.counter_picker_no_match);
        }
        binding.pickerMore.setVisibility(data.size() > MAX_ROWS ? View.VISIBLE : View.GONE);
        adapter.submitList(data.size() > MAX_ROWS ? List.copyOf(data.subList(0, MAX_ROWS)) : data);
    }
}
