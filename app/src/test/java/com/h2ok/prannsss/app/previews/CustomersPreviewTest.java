package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.os.Looper;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.databinding.FragmentCustomerLedgerBinding;
import com.h2ok.prannsss.app.databinding.FragmentCustomerProfileBinding;
import com.h2ok.prannsss.app.databinding.FragmentOwnerCustomersBinding;
import com.h2ok.prannsss.app.databinding.FragmentUtangLedgerBinding;
import com.h2ok.prannsss.app.databinding.SheetCustomerAdjustBinding;
import com.h2ok.prannsss.app.databinding.SheetCustomerFormBinding;
import com.h2ok.prannsss.app.databinding.SheetCustomerLendBinding;
import com.h2ok.prannsss.app.databinding.SheetCustomerPaymentBinding;
import com.h2ok.prannsss.app.databinding.SheetCustomerReturnBinding;
import com.h2ok.prannsss.app.databinding.SheetDefaultCreditLimitBinding;
import com.h2ok.prannsss.app.domain.customer.AdjustmentBuilder;
import com.h2ok.prannsss.app.domain.customer.CloseUtang;
import com.h2ok.prannsss.app.domain.customer.ContainerBuilder;
import com.h2ok.prannsss.app.domain.customer.LinkBuilder;
import com.h2ok.prannsss.app.domain.customer.PaymentBuilder;
import com.h2ok.prannsss.app.domain.customer.RefundMode;
import com.h2ok.prannsss.app.domain.model.CreditAdjustReason;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.order.HandlingFixtures;
import com.h2ok.prannsss.app.ui.owner.customers.CustomerLedgerScreen;
import com.h2ok.prannsss.app.ui.owner.customers.CustomerLedgerViewModel;
import com.h2ok.prannsss.app.ui.owner.customers.CustomerProfileScreen;
import com.h2ok.prannsss.app.ui.owner.customers.CustomerProfileViewModel;
import com.h2ok.prannsss.app.ui.owner.customers.CustomerTexts;
import com.h2ok.prannsss.app.ui.owner.customers.CustomersScreen;
import com.h2ok.prannsss.app.ui.owner.customers.CustomersViewModel;
import com.h2ok.prannsss.app.ui.owner.customers.UtangLedgerScreen;
import com.h2ok.prannsss.app.ui.owner.customers.UtangLedgerViewModel;
import com.h2ok.prannsss.app.ui.owner.sales.SalesFixtures;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Stage 7 previews of the owner customer screens and sheets, light and dark. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class CustomersPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    private static final Instant NOW = Instant.parse("2026-12-01T09:30:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Instant JOINED = Instant.parse("2026-09-12T03:00:00Z");
    private static final float BIG_FONT_SCALE = 2.0f;

    // ---- Screens ----

    @Test
    public void customersLight() throws Exception {
        renderCustomers("", "owner_customers_light");
    }

    @Test
    public void customersDark() throws Exception {
        renderCustomers("+night", "owner_customers_dark");
    }

    @Test
    public void customersFont200() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderCustomers("", "owner_customers_font200");
    }

    @Test
    public void profileLight() throws Exception {
        renderProfile("", "owner_customer_profile_light");
    }

    @Test
    public void profileDark() throws Exception {
        renderProfile("+night", "owner_customer_profile_dark");
    }

    @Test
    public void profileFont200() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderProfile("", "owner_customer_profile_font200");
    }

    @Test
    public void utangLedgerLight() throws Exception {
        renderUtangLedger("", "owner_utang_ledger_light");
    }

    @Test
    public void utangLedgerDark() throws Exception {
        renderUtangLedger("+night", "owner_utang_ledger_dark");
    }

    @Test
    public void historyLight() throws Exception {
        renderHistory("", "owner_customer_history_light");
    }

    @Test
    public void historyDark() throws Exception {
        renderHistory("+night", "owner_customer_history_dark");
    }

    // ---- Sheets ----

    @Test
    public void recordPaymentLight() throws Exception {
        renderPayment("", "owner_record_payment_light");
    }

    @Test
    public void recordPaymentDark() throws Exception {
        renderPayment("+night", "owner_record_payment_dark");
    }

    @Test
    public void adjustLight() throws Exception {
        renderAdjust("", "owner_adjust_light");
    }

    @Test
    public void adjustDark() throws Exception {
        renderAdjust("+night", "owner_adjust_dark");
    }

    @Test
    public void lendLight() throws Exception {
        renderLend("", "owner_lend_light");
    }

    @Test
    public void lendDark() throws Exception {
        renderLend("+night", "owner_lend_dark");
    }

    @Test
    public void returnLight() throws Exception {
        renderReturn("", "owner_return_light");
    }

    @Test
    public void returnDark() throws Exception {
        renderReturn("+night", "owner_return_dark");
    }

    @Test
    public void addCustomerLight() throws Exception {
        renderAddCustomer("", "owner_add_customer_light");
    }

    @Test
    public void addCustomerDark() throws Exception {
        renderAddCustomer("+night", "owner_add_customer_dark");
    }

    @Test
    public void defaultLimitLight() throws Exception {
        renderDefaultLimit("", "owner_default_limit_light");
    }

    @Test
    public void defaultLimitDark() throws Exception {
        renderDefaultLimit("+night", "owner_default_limit_dark");
    }

    // ---- Loading states ----

    @Test
    public void customersLoadingLight() throws Exception {
        renderCustomersLoading("", "owner_customers_loading_light");
    }

    @Test
    public void customersLoadingDark() throws Exception {
        renderCustomersLoading("+night", "owner_customers_loading_dark");
    }

    @Test
    public void paymentSavingLight() throws Exception {
        renderPaymentSaving("", "owner_record_payment_saving_light");
    }

    @Test
    public void paymentSavingDark() throws Exception {
        renderPaymentSaving("+night", "owner_record_payment_saving_dark");
    }

    // ---- Rendering ----

    private void renderCustomers(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        CustomersViewModel viewModel = new CustomersViewModel(seededCustomers());
        FragmentOwnerCustomersBinding binding = FragmentOwnerCustomersBinding.inflate(
                LayoutInflater.from(context));
        CustomersScreen.bind(binding, viewModel, startedOwner(), new IdleCustomersHost());
        show(context, binding.getRoot());
        save(binding.getRoot(), context, surface(context), name);
    }

    private void renderCustomersLoading(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FragmentOwnerCustomersBinding binding = FragmentOwnerCustomersBinding.inflate(
                LayoutInflater.from(context));
        binding.customersLoading.setVisibility(View.VISIBLE);
        show(context, binding.getRoot());
        save(binding.getRoot(), context, surface(context), name);
    }

    private void renderPaymentSaving(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetCustomerPaymentBinding binding = SheetCustomerPaymentBinding.inflate(
                LayoutInflater.from(context));
        String owed = PesoFormatter.format(40_000L);
        binding.customerPayOwes.setText(context.getString(R.string.customers_pay_owes, owed));
        binding.customerPayFull.setText(context.getString(R.string.customers_pay_full, owed));
        binding.customerPayAmount.setCentavos(10_000L);
        binding.customerPayMethods.check(R.id.customerPayGcash);
        binding.customerPaySaving.setVisibility(View.VISIBLE);
        show(context, binding.getRoot());
        save(binding.getRoot(), context, sheetSurface(context), name);
    }

    private void renderProfile(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        CustomerProfileViewModel viewModel = profileViewModel("w1");
        FragmentCustomerProfileBinding binding = FragmentCustomerProfileBinding.inflate(
                LayoutInflater.from(context));
        CustomerProfileScreen.bind(binding, viewModel, startedOwner(), new IdleProfileHost());
        show(context, binding.getRoot());
        save(binding.getRoot(), context, surface(context), name);
    }

    private void renderUtangLedger(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        UtangLedgerViewModel viewModel = new UtangLedgerViewModel(seededCustomers(), CLOCK);
        FragmentUtangLedgerBinding binding = FragmentUtangLedgerBinding.inflate(
                LayoutInflater.from(context));
        UtangLedgerScreen.bind(binding, viewModel, startedOwner(), id -> { });
        show(context, binding.getRoot());
        save(binding.getRoot(), context, surface(context), name);
    }

    private void renderHistory(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeCustomerRepository customers = seededCustomers();
        Customer maria = customers.getCustomer("w1");
        customers.recordPayment(new PaymentBuilder(CLOCK, new Random(3))
                .build(maria, 10_000L, PaymentMethod.GCASH), r -> { });
        customers.adjust(new AdjustmentBuilder(CLOCK).build(customers.getCustomer("w1"),
                CreditAdjustReason.FORGIVEN, -5_000L, "Typhoon week"), r -> { });
        customers.lend(new ContainerBuilder(CLOCK).lend(customers.getCustomer("w1"), 1, 15_000L),
                r -> { });
        CustomerLedgerViewModel viewModel = new CustomerLedgerViewModel(new SavedStateHandle(Map.of(
                CustomerLedgerViewModel.ARG_CUSTOMER_ID, "w1")), customers);
        FragmentCustomerLedgerBinding binding = FragmentCustomerLedgerBinding.inflate(
                LayoutInflater.from(context));
        CustomerLedgerScreen.bind(binding, viewModel, startedOwner());
        show(context, binding.getRoot());
        save(binding.getRoot(), context, surface(context), name);
    }

    private void renderPayment(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetCustomerPaymentBinding binding = SheetCustomerPaymentBinding.inflate(
                LayoutInflater.from(context));
        String owed = PesoFormatter.format(40_000L);
        binding.customerPayOwes.setText(context.getString(R.string.customers_pay_owes, owed));
        binding.customerPayFull.setText(context.getString(R.string.customers_pay_full, owed));
        binding.customerPayAmount.setCentavos(10_000L);
        binding.customerPayMethods.check(R.id.customerPayGcash);
        binding.customerPayDemoNote.setVisibility(View.VISIBLE);
        show(context, binding.getRoot());
        save(binding.getRoot(), context, sheetSurface(context), name);
    }

    private void renderAdjust(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetCustomerAdjustBinding binding = SheetCustomerAdjustBinding.inflate(
                LayoutInflater.from(context));
        binding.customerAdjustOwes.setText(context.getString(R.string.customers_pay_owes,
                PesoFormatter.format(40_000L)));
        binding.customerAdjustAmount.setCentavos(5_000L);
        binding.customerAdjustReasons.check(R.id.customerReasonOther);
        binding.customerAdjustNoteLayout.setHint(context.getString(R.string.customers_adjust_note_required));
        binding.customerAdjustNoteInput.setText("Paid with a sack of rice");
        binding.customerAdjustPreview.setText(context.getString(R.string.customers_adjust_preview,
                PesoFormatter.format(40_000L), PesoFormatter.format(35_000L)));
        show(context, binding.getRoot());
        save(binding.getRoot(), context, sheetSurface(context), name);
    }

    private void renderLend(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetCustomerLendBinding binding = SheetCustomerLendBinding.inflate(LayoutInflater.from(context));
        binding.customerLendHint.setText(context.getString(R.string.customers_lend_hint,
                PesoFormatter.format(15_000L)));
        binding.customerLendStepper.setValue(2);
        binding.customerLendDeposit.setText(PesoFormatter.format(30_000L));
        binding.customerLendBreakdown.setText(context.getString(R.string.customers_lend_breakdown, 2,
                PesoFormatter.format(15_000L)));
        show(context, binding.getRoot());
        save(binding.getRoot(), context, sheetSurface(context), name);
    }

    private void renderReturn(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetCustomerReturnBinding binding = SheetCustomerReturnBinding.inflate(
                LayoutInflater.from(context));
        binding.customerReturnStepper.setMaxValue(2);
        binding.customerReturnStepper.setValue(1);
        binding.customerReturnHint.setText(context.getString(R.string.customers_return_hint,
                CustomerTexts.gallons(context, 2)));
        binding.customerReturnModes.check(R.id.customerReturnOff);
        binding.customerReturnRefund.setText(PesoFormatter.format(15_000L));
        binding.customerReturnBreakdown.setText(context.getString(R.string.customers_return_breakdown,
                PesoFormatter.format(15_000L), PesoFormatter.format(0L)));
        show(context, binding.getRoot());
        save(binding.getRoot(), context, sheetSurface(context), name);
    }

    private void renderAddCustomer(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetCustomerFormBinding binding = SheetCustomerFormBinding.inflate(LayoutInflater.from(context));
        binding.customerFormNameInput.setText("Maria Dela Cruz");
        binding.customerFormMobile.setNumber(PhoneNumber.parse("0912 345 6789"));
        binding.customerFormAddressInput.setText("12 Rizal St, Brgy 5");
        binding.customerFormLandmarkInput.setText("Beside the blue chapel");
        binding.customerFormLimit.setCentavos(50_000L);
        show(context, binding.getRoot());
        save(binding.getRoot(), context, sheetSurface(context), name);
    }

    private void renderDefaultLimit(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        SheetDefaultCreditLimitBinding binding = SheetDefaultCreditLimitBinding.inflate(
                LayoutInflater.from(context));
        binding.defaultLimitAmount.setCentavos(50_000L);
        show(context, binding.getRoot());
        save(binding.getRoot(), context, sheetSurface(context), name);
    }

    // ---- Data ----

    private static Customer.Builder base(String id, String name, String mobile) {
        return Customer.builder().id(id).name(name).mobile(PhoneNumber.parse(mobile)).creditEnabled(true)
                .creditLimitCentavos(50_000L).createdAt(JOINED);
    }

    private static FakeCustomerRepository seededCustomers() {
        FakeCustomerRepository customers = new FakeCustomerRepository(CLOCK);
        customers.putCustomer(base("w1", "Maria Dela Cruz", "0912 345 6789").balanceCentavos(40_000L)
                .owingSince(Instant.parse("2026-11-19T03:00:00Z")).gallonsHeld(2)
                .depositHeldCentavos(30_000L).orderCount(14).totalSpentCentavos(186_500L)
                .address("12 Rizal St, Brgy 5").landmark("Beside the blue chapel").build());
        customers.putCustomer(base("b1", "Maria Dela Cruz", "0912 345 6789").uid("uid-maria")
                .orderCount(3).totalSpentCentavos(9_000L).build());
        customers.putCustomer(base("j1", "Jose Santos", "0917 222 3333").balanceCentavos(50_000L)
                .owingSince(Instant.parse("2026-10-30T03:00:00Z")).orderCount(22)
                .totalSpentCentavos(240_000L).build());
        customers.putCustomer(base("a1", "Ana Reyes", "0918 444 5555").balanceCentavos(7_500L)
                .owingSince(Instant.parse("2026-11-28T03:00:00Z")).gallonsHeld(1)
                .depositHeldCentavos(15_000L).build());
        customers.putCustomer(base("e1", "Ben Lim", "0919 666 7777").utangClosedAt(NOW).build());
        customers.putCustomer(base("c1", "Cora Tan", "0920 888 9999").uid("uid-cora").build());
        return customers;
    }

    private static CustomerProfileViewModel profileViewModel(String id) {
        FakeCustomerRepository seeded = seededCustomers();
        FakeCustomerRepository withOrders = new FakeCustomerRepository(CLOCK) {
            @NonNull
            @Override
            public LiveData<Result<List<Order>>> observeCustomerOrders(@NonNull String customerId) {
                Order app = HandlingFixtures.completedPaid(Fulfilment.DELIVERY);
                return new MutableLiveData<>(Result.success(List.of(
                        SalesFixtures.utangSale("s2", 43, Instant.parse("2026-11-30T08:05:00Z"), "w1",
                                "Maria Dela Cruz"),
                        app,
                        SalesFixtures.cashSale("s1", 38, Instant.parse("2026-11-24T05:20:00Z")))));
            }
        };
        for (String each : List.of("w1", "b1", "j1", "a1", "e1", "c1")) {
            withOrders.putCustomer(seeded.getCustomer(each));
        }
        FakeStationRepository station = new FakeStationRepository();
        station.setSettings(StationSettings.defaults());
        return new CustomerProfileViewModel(
                new SavedStateHandle(Map.of(CustomerProfileViewModel.ARG_CUSTOMER_ID, id)),
                withOrders, station, new FakeNetworkStatus(), CLOCK, new PaymentBuilder(CLOCK, new Random(1)),
                new AdjustmentBuilder(CLOCK), new ContainerBuilder(CLOCK), new CloseUtang(CLOCK),
                new LinkBuilder(CLOCK));
    }

    // ---- Helpers ----

    private static void save(View root, Context context, int background, String name) throws Exception {
        File out = PreviewRenderer.renderFullHeight(root, width(context), background, name);
        assertTrue(out.exists());
    }

    private static void applyQualifiers(String qualifiers) {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
    }

    /** An activity whose window shows the view, so progress indicators draw. */
    private static Activity attached() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.setTheme(R.style.Theme_H2OK);
        return activity;
    }

    private static void show(Activity activity, View root) {
        activity.setContentView(root);
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(2));
    }

    private static int width(Context context) {
        return context.getResources().getDisplayMetrics().widthPixels;
    }

    private static int surface(Context context) {
        return resolve(context, com.google.android.material.R.attr.colorSurface);
    }

    private static int sheetSurface(Context context) {
        return resolve(context, com.google.android.material.R.attr.colorSurfaceContainerLow);
    }

    private static int resolve(Context context, int attr) {
        TypedValue value = new TypedValue();
        context.getTheme().resolveAttribute(attr, value, true);
        return value.data;
    }

    private static LifecycleOwner startedOwner() {
        return new LifecycleOwner() {
            private final LifecycleRegistry registry = new LifecycleRegistry(this);

            {
                registry.setCurrentState(Lifecycle.State.RESUMED);
            }

            @NonNull
            @Override
            public Lifecycle getLifecycle() {
                return registry;
            }
        };
    }

    /** A host for the list that is only rendered, never interacted with. */
    private static final class IdleCustomersHost implements CustomersScreen.Host {
        @Override
        public void openProfile(@NonNull String customerId) {
        }

        @Override
        public void openUtangLedger() {
        }

        @Override
        public void openAddCustomer() {
        }
    }

    /** A host for the profile that is only rendered, never interacted with. */
    private static final class IdleProfileHost implements CustomerProfileScreen.Host {
        @Override
        public void showMessage(@StringRes int messageRes) {
        }

        @Override
        public void openRecordPayment() {
        }

        @Override
        public void openAdjust() {
        }

        @Override
        public void openLend() {
        }

        @Override
        public void openReturn() {
        }

        @Override
        public void openEdit(@NonNull String customerId) {
        }

        @Override
        public void openHistory(@NonNull String customerId, boolean gallons) {
        }

        @Override
        public void call(@NonNull PhoneNumber number) {
        }

        @Override
        public void text(@NonNull PhoneNumber number) {
        }

        @Override
        public void openReceipt(@NonNull String orderId) {
        }

        @Override
        public void openOrder(@NonNull String orderId) {
        }
    }
}
