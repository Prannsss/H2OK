package com.h2ok.prannsss.app.ui.owner.customers;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.FragmentOwnerCustomersBinding;
import com.h2ok.prannsss.app.ui.motion.ListMotion;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.List;
import java.util.Objects;

/**
 * Renders {@link CustomersViewModel} into the Customers tab layout and forwards the owner's actions
 * to it. The fragment supplies a {@link Host} for what needs navigation or a sheet.
 */
public final class CustomersScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /**
         * Opens a customer's profile.
         *
         * @param customerId the id of the tapped customer
         */
        void openProfile(@NonNull String customerId);

        /** Opens the Utang ledger. */
        void openUtangLedger();

        /** Opens the sheet to add a customer. */
        void openAddCustomer();
    }

    private final FragmentOwnerCustomersBinding binding;
    private final CustomersViewModel viewModel;
    private final Context context;
    private final CustomerRowAdapter adapter;

    private ListMotion listMotion;

    private CustomersScreen(FragmentOwnerCustomersBinding binding, CustomersViewModel viewModel,
            Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.context = binding.getRoot().getContext();
        this.adapter = new CustomerRowAdapter(row -> host.openProfile(row.getId()));
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentOwnerCustomersBinding binding,
            @NonNull CustomersViewModel viewModel, @NonNull LifecycleOwner owner, @NonNull Host host) {
        CustomersScreen screen = new CustomersScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"), host);
    }

    private void setUp(LifecycleOwner owner, Host host) {
        binding.customersList.setAdapter(adapter);
        listMotion = ListMotion.attach(binding.customersList, owner);
        binding.customersAddFab.setOnClickListener(v -> host.openAddCustomer());
        binding.customersUtangCard.setOnClickListener(v -> host.openUtangLedger());
        binding.customersRetry.setOnClickListener(v -> viewModel.retry());
        binding.customersSearchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                viewModel.setQuery(s == null ? "" : s.toString());
            }
        });
        binding.customersFilters.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                viewModel.setFilter(filterOf(ids.get(0)));
            }
        });
        viewModel.getFilter().observe(owner, filter -> {
            int id = chipOf(filter);
            if (binding.customersFilters.getCheckedChipId() != id) {
                binding.customersFilters.check(id);
            }
        });
        viewModel.getContent().observe(owner, this::render);
    }

    private void render(UiState<CustomersContent> state) {
        CustomersContent data = state.getData();
        boolean loading = state.isLoading() && data == null;
        boolean failed = state.getError() != null && data == null;
        binding.customersLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.customersError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (state.getError() != null) {
            binding.customersErrorText.setText(ErrorMessages.messageFor(state.getError()));
        }
        binding.customersUtangCard.setVisibility(data == null ? View.GONE : View.VISIBLE);
        boolean empty = data != null && data.getRows().isEmpty();
        binding.customersEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (data == null) {
            adapter.submitList(List.of());
            listMotion.onSubmitted();
            return;
        }
        renderUtangCard(data);
        boolean narrowed = viewModel.getFilter().getValue() != CustomerFilter.ALL
                || binding.customersSearchInput.length() > 0;
        binding.customersEmptyTitle.setText(narrowed ? R.string.customers_no_match_title
                : R.string.customers_empty_title);
        binding.customersEmptyBody.setText(narrowed ? R.string.customers_no_match_body
                : R.string.customers_empty_body);
        adapter.submitList(data.getRows());
        listMotion.onSubmitted();
    }

    private void renderUtangCard(CustomersContent data) {
        String total = PesoFormatter.format(data.getTotalUtangCentavos());
        String from = context.getResources().getQuantityString(R.plurals.customers_total_from,
                data.getOwingCount(), data.getOwingCount());
        binding.customersUtangTotal.setText(context.getString(R.string.customers_total_utang, total));
        binding.customersUtangFrom.setText(from);
        binding.customersUtangCard.setContentDescription(context.getString(
                R.string.customers_total_description, total, from));
    }

    private static CustomerFilter filterOf(int chipId) {
        if (chipId == R.id.customersFilterOwes) {
            return CustomerFilter.OWES_UTANG;
        }
        if (chipId == R.id.customersFilterGallons) {
            return CustomerFilter.HOLDS_GALLONS;
        }
        if (chipId == R.id.customersFilterApp) {
            return CustomerFilter.APP_BUYERS;
        }
        return CustomerFilter.ALL;
    }

    private static int chipOf(CustomerFilter filter) {
        switch (filter) {
            case OWES_UTANG:
                return R.id.customersFilterOwes;
            case HOLDS_GALLONS:
                return R.id.customersFilterGallons;
            case APP_BUYERS:
                return R.id.customersFilterApp;
            case ALL:
            default:
                return R.id.customersFilterAll;
        }
    }
}
