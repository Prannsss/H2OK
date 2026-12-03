package com.h2ok.prannsss.app.ui.owner.customers;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.FragmentCustomerProfileBinding;
import com.h2ok.prannsss.app.domain.customer.CreditStatus;
import com.h2ok.prannsss.app.domain.model.Channel;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;
import com.h2ok.prannsss.app.ui.motion.CountUpAnimator;

import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Renders {@link CustomerProfileViewModel} into the profile layout and forwards the owner's taps.
 * The fragment supplies a {@link Host} for what needs navigation, a sheet or another app.
 */
public final class CustomerProfileScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /**
         * Shows a short message, for example in a Snackbar.
         *
         * @param messageRes the message
         */
        void showMessage(@StringRes int messageRes);

        /** Opens the Record payment sheet. */
        void openRecordPayment();

        /** Opens the Adjust sheet. */
        void openAdjust();

        /** Opens the Lend gallons sheet. */
        void openLend();

        /** Opens the Return gallons sheet. */
        void openReturn();

        /**
         * Opens the edit sheet.
         *
         * @param customerId the customer to edit
         */
        void openEdit(@NonNull String customerId);

        /**
         * Opens the history, on the utang or on the gallons.
         *
         * @param customerId the customer
         * @param gallons true to open on the gallon history
         */
        void openHistory(@NonNull String customerId, boolean gallons);

        /**
         * Starts a phone call.
         *
         * @param number the number to dial
         */
        void call(@NonNull PhoneNumber number);

        /**
         * Starts a text message.
         *
         * @param number the number to text
         */
        void text(@NonNull PhoneNumber number);

        /**
         * Opens the receipt of a walk-in sale.
         *
         * @param orderId the order id
         */
        void openReceipt(@NonNull String orderId);

        /**
         * Opens the detail of an app order.
         *
         * @param orderId the order id
         */
        void openOrder(@NonNull String orderId);
    }

    private final FragmentCustomerProfileBinding binding;
    private final CustomerProfileViewModel viewModel;
    private final Host host;
    private final Context context;
    private final CustomerOrderAdapter orders;

    private CustomerProfileScreen(FragmentCustomerProfileBinding binding,
            CustomerProfileViewModel viewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
        this.orders = new CustomerOrderAdapter(this::onOrderClicked);
    }

    /**
     * Connects a layout to a view model for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentCustomerProfileBinding binding,
            @NonNull CustomerProfileViewModel viewModel, @NonNull LifecycleOwner owner,
            @NonNull Host host) {
        CustomerProfileScreen screen = new CustomerProfileScreen(
                Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"), Objects.requireNonNull(host, "host"));
        screen.setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        binding.customerOrdersList.setAdapter(orders);
        binding.customerProfileRetry.setOnClickListener(v -> viewModel.retry());
        binding.customerProfileEdit.setOnClickListener(v -> host.openEdit(viewModel.getCustomerId()));
        binding.customerProfileCall.setOnClickListener(v -> withMobile(host::call));
        binding.customerProfileText.setOnClickListener(v -> withMobile(host::text));
        binding.customerUtangPay.setOnClickListener(v -> host.openRecordPayment());
        binding.customerUtangAdjust.setOnClickListener(v -> host.openAdjust());
        binding.customerUtangClose.setOnClickListener(v -> confirmCloseUtang());
        binding.customerUtangHistory.setOnClickListener(
                v -> host.openHistory(viewModel.getCustomerId(), false));
        binding.customerGallonsLend.setOnClickListener(v -> host.openLend());
        binding.customerGallonsReturn.setOnClickListener(v -> host.openReturn());
        binding.customerGallonsHistory.setOnClickListener(
                v -> host.openHistory(viewModel.getCustomerId(), true));
        binding.customerSameLink.setOnClickListener(v -> confirmLink());
        viewModel.getContent().observe(owner, this::render);
        viewModel.getMessages().observe(owner, event -> {
            CustomerMessage message = event.consume();
            if (message != null) {
                host.showMessage(CustomerTexts.message(message));
            }
        });
    }

    private void withMobile(Consumer<PhoneNumber> action) {
        Customer customer = viewModel.currentCustomer();
        if (customer != null && customer.getMobile() != null) {
            action.accept(customer.getMobile());
        }
    }

    private void onOrderClicked(Order order) {
        if (order.getChannel() == Channel.WALK_IN) {
            host.openReceipt(order.getId());
        } else {
            host.openOrder(order.getId());
        }
    }

    private void render(UiState<CustomerProfileContent> state) {
        CustomerProfileContent data = state.getData();
        boolean loading = state.isLoading() && data == null;
        boolean failed = state.getError() != null && data == null;
        binding.customerProfileLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.customerProfileError.setVisibility(failed ? View.VISIBLE : View.GONE);
        binding.customerProfileContent.setVisibility(data == null ? View.GONE : View.VISIBLE);
        if (state.getError() != null) {
            binding.customerProfileErrorText.setText(ErrorMessages.messageFor(state.getError()));
        }
        if (data == null) {
            return;
        }
        Customer customer = data.getCustomer();
        renderHeader(customer);
        renderStats(customer);
        renderSamePerson(data);
        renderUtang(data);
        renderGallons(customer);
        orders.submitList(data.getRecentOrders());
        binding.customerOrdersEmpty.setVisibility(data.getRecentOrders().isEmpty()
                ? View.VISIBLE : View.GONE);
    }

    private void renderHeader(Customer customer) {
        String name = customer.getName();
        binding.customerProfileAvatar.setText(name.isEmpty() ? ""
                : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT));
        binding.customerProfileName.setText(name);
        binding.customerProfileSince.setText(context.getString(R.string.customers_profile_since,
                CustomerTexts.day(customer.getCreatedAt())));
        binding.customerProfileAppTag.setVisibility(customer.isAppBuyer() ? View.VISIBLE : View.GONE);
        binding.customerProfileMobile.setText(CustomerTexts.mobile(context, customer));
        boolean hasMobile = customer.getMobile() != null;
        binding.customerProfileActions.setVisibility(hasMobile ? View.VISIBLE : View.GONE);
        binding.customerProfileAddress.setVisibility(customer.getAddress().isEmpty()
                ? View.GONE : View.VISIBLE);
        binding.customerProfileAddress.setText(customer.getAddress());
        binding.customerProfileLandmark.setVisibility(customer.getLandmark().isEmpty()
                ? View.GONE : View.VISIBLE);
        binding.customerProfileLandmark.setText(context.getString(R.string.customers_profile_landmark,
                customer.getLandmark()));
    }

    private void renderStats(Customer customer) {
        binding.customerStatOrders.setText(String.valueOf(customer.getOrderCount()));
        binding.customerStatUtang.setText(PesoFormatter.format(customer.getBalanceCentavos()));
        binding.customerStatGallons.setText(String.valueOf(customer.getGallonsHeld()));
        binding.customerStatSpent.setText(PesoFormatter.format(customer.getTotalSpentCentavos()));
    }

    private void renderSamePerson(CustomerProfileContent data) {
        Customer other = data.getSamePerson();
        binding.customerSameCard.setVisibility(other == null ? View.GONE : View.VISIBLE);
        if (other != null) {
            binding.customerSameBody.setText(data.getCustomer().isAppBuyer()
                    ? context.getString(R.string.customers_same_body_buyer, other.getName())
                    : context.getString(R.string.customers_same_body_walk_in, other.getName()));
        }
    }

    private void renderUtang(CustomerProfileContent data) {
        Customer customer = data.getCustomer();
        CreditStatus status = data.getStatus();
        long balance = customer.getBalanceCentavos();
        int label = CustomerTexts.statusLabel(status);
        binding.customerUtangStatus.setVisibility(label == 0 ? View.GONE : View.VISIBLE);
        if (label != 0) {
            binding.customerUtangStatus.setText(label);
            binding.customerUtangStatus.setTone(CustomerTexts.statusTone(status));
        }
        CountUpAnimator.animateMoney(binding.customerUtangBalance, balance, true);
        binding.customerUtangMeter.setVisibility(customer.isCreditEnabled() ? View.VISIBLE : View.GONE);
        if (customer.isCreditEnabled()) {
            binding.customerUtangMeter.setCustomer(customer);
        }
        binding.customerUtangOff.setVisibility(customer.isCreditEnabled() ? View.GONE : View.VISIBLE);
        boolean owing = balance > 0L && customer.getOwingSince() != null;
        binding.customerUtangSince.setVisibility(owing ? View.VISIBLE : View.GONE);
        if (owing) {
            binding.customerUtangSince.setText(CustomerTexts.owingSince(context,
                    customer.getOwingSince(), viewModel.now()));
        }
        binding.customerUtangPay.setEnabled(balance > 0L);
        binding.customerUtangClose.setVisibility(data.canCloseUtang() ? View.VISIBLE : View.GONE);
    }

    private void renderGallons(Customer customer) {
        binding.customerGallonsHeld.setText(context.getString(R.string.customers_row_gallons,
                CustomerTexts.gallons(context, customer.getGallonsHeld())));
        binding.customerGallonsDeposit.setText(context.getString(R.string.customers_gallons_deposit,
                PesoFormatter.format(customer.getDepositHeldCentavos())));
        binding.customerGallonsReturn.setEnabled(customer.getGallonsHeld() > 0);
    }

    private void confirmCloseUtang() {
        Customer customer = viewModel.currentCustomer();
        if (customer == null) {
            return;
        }
        ConfirmDialog.with(context)
                .action(R.string.customers_confirm_action_close, customer.getName())
                .message(R.string.customers_confirm_close_message)
                .confirmLabel(R.string.customers_action_close_utang)
                .onConfirm(viewModel::closeUtang)
                .show();
    }

    private void confirmLink() {
        UiState<CustomerProfileContent> state = viewModel.getContent().getValue();
        CustomerProfileContent data = state == null ? null : state.getData();
        if (data == null || data.getSamePerson() == null) {
            return;
        }
        Customer walkIn = data.getCustomer().isAppBuyer() ? data.getSamePerson() : data.getCustomer();
        ConfirmDialog.with(context)
                .action(R.string.customers_confirm_action_link, walkIn.getName())
                .message(R.string.customers_confirm_link_message,
                        PesoFormatter.format(walkIn.getBalanceCentavos()),
                        PesoFormatter.format(walkIn.getDepositHeldCentavos()),
                        CustomerTexts.gallons(context, walkIn.getGallonsHeld()))
                .confirmLabel(R.string.customers_same_link)
                .onConfirm(viewModel::link)
                .show();
    }
}
