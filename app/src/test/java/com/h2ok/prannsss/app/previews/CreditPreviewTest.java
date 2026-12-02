package com.h2ok.prannsss.app.previews;

import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Context;
import android.os.Looper;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.databinding.FragmentBuyerCreditHistoryBinding;
import com.h2ok.prannsss.app.databinding.FragmentBuyerProfileBinding;
import com.h2ok.prannsss.app.databinding.SheetPaymentBinding;
import com.h2ok.prannsss.app.domain.Cart;
import com.h2ok.prannsss.app.domain.CartLine;
import com.h2ok.prannsss.app.domain.Payment;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.SaleBuilder;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.customer.ContainerBuilder;
import com.h2ok.prannsss.app.domain.customer.PaymentBuilder;
import com.h2ok.prannsss.app.domain.customer.RefundMode;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.ui.buyer.AddressAdapter;
import com.h2ok.prannsss.app.ui.components.LockedFieldView;
import com.h2ok.prannsss.app.ui.buyer.ProfileRenderer;
import com.h2ok.prannsss.app.ui.buyer.credit.BuyerCreditSummary;
import com.h2ok.prannsss.app.ui.buyer.credit.CreditHistoryScreen;
import com.h2ok.prannsss.app.ui.buyer.credit.CreditHistoryViewModel;
import com.h2ok.prannsss.app.ui.owner.counter.CounterViewModel;
import com.h2ok.prannsss.app.ui.owner.counter.PaymentScreen;
import com.h2ok.prannsss.app.ui.owner.counter.PaymentViewModel;
import com.h2ok.prannsss.app.ui.owner.sales.ReceiptModel;
import com.h2ok.prannsss.app.ui.owner.sales.ReceiptView;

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
import java.util.Random;

/** Stage 7 previews: borrowing at the counter, the receipt line, buyer utang and gallons, light and dark. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class CreditPreviewTest {

    @Rule
    public final NoMotionRule noMotion = new NoMotionRule();

    private static final Instant NOW = Instant.parse("2026-11-30T09:30:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final float BIG_FONT_SCALE = 2.0f;
    private static final String BUYER_UID = "buyer1";
    private static final long DEPOSIT = 15_000L;

    @Test
    public void paymentCashBorrowLight() throws Exception {
        renderPayment("", "payment_cash_borrow_light");
    }

    @Test
    public void paymentCashBorrowDark() throws Exception {
        renderPayment("+night", "payment_cash_borrow_dark");
    }

    @Test
    public void receiptBorrowLight() throws Exception {
        renderReceipt("", "receipt_borrow_light");
    }

    @Test
    public void receiptBorrowDark() throws Exception {
        renderReceipt("+night", "receipt_borrow_dark");
    }

    @Test
    public void buyerProfileCreditLight() throws Exception {
        renderProfile("", "buyer_profile_credit_light", 20_000L, 2);
    }

    @Test
    public void buyerProfileCreditDark() throws Exception {
        renderProfile("+night", "buyer_profile_credit_dark", 45_000L, 2);
    }

    @Test
    public void buyerProfileCreditFont200() throws Exception {
        RuntimeEnvironment.setFontScale(BIG_FONT_SCALE);
        renderProfile("", "buyer_profile_credit_font200", 50_000L, 2);
    }

    @Test
    public void buyerCreditHistoryLight() throws Exception {
        renderHistory("", "buyer_credit_history_light");
    }

    @Test
    public void buyerCreditHistoryDark() throws Exception {
        renderHistory("+night", "buyer_credit_history_dark");
    }

    @Test
    public void onboardingMobileFieldLight() throws Exception {
        renderMobileField("", "onboarding_mobile_field_light");
    }

    @Test
    public void onboardingMobileFieldDark() throws Exception {
        renderMobileField("+night", "onboarding_mobile_field_dark");
    }

    private void renderPayment(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        CounterViewModel counter = new CounterViewModel(catalog, new FakeStationRepository(),
                new FakeNetworkStatus());
        counter.add(CartLine.refill(CatalogSeedData.ROUND5, CatalogSeedData.PURIFIED, 1));
        counter.add(CartLine.refill(CatalogSeedData.ROUND5, CatalogSeedData.PURIFIED, 1));
        counter.add(CartLine.addon(CatalogSeedData.ADDON_CAP, 1));
        PaymentViewModel viewModel = new PaymentViewModel(new FakeOrderRepository(CLOCK),
                new SaleBuilder(new PriceCalculator(), new StockCalculator(), CLOCK, new Random(7)));
        viewModel.start(counter.saleContext());
        viewModel.selectCustomer(Customer.of("c1", "Maria Santos", PhoneNumber.parse("0917 123 4567"),
                true, 50_000L, 0L, 0L, 0, NOW));
        viewModel.setBorrowedGallons(2);
        viewModel.setCashAmount(40_000L);
        SheetPaymentBinding binding = SheetPaymentBinding.inflate(LayoutInflater.from(context));
        PaymentScreen.bind(binding, viewModel, startedOwner(), new PaymentScreen.Host() {
            @Override
            public void chooseCustomer() {
            }

            @Override
            public void requestClose() {
            }

            @Override
            public void onSaleCompleted(@NonNull Order order) {
            }
        });
        show(context, binding.getRoot());
        File out = PreviewRenderer.renderFullHeight(binding.getRoot(), width(context),
                resolve(context, com.google.android.material.R.attr.colorSurfaceContainerLow), name);
        assertTrue(out.exists());
    }

    private void renderReceipt(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeCatalogRepository catalogRepository = new FakeCatalogRepository();
        catalogRepository.ensureSeeded(result -> { });
        Catalog catalog = catalogRepository.observeCatalog().getValue().getValue();
        Customer maria = Customer.of("c1", "Maria Santos", PhoneNumber.parse("0917 123 4567"), true,
                50_000L, 0L, 0L, 0, NOW);
        Cart cart = Cart.empty()
                .add(CartLine.refill(CatalogSeedData.ROUND5, CatalogSeedData.PURIFIED, 2))
                .add(CartLine.addon(CatalogSeedData.ADDON_CAP, 1));
        Order order = new SaleBuilder(new PriceCalculator(), new StockCalculator(), CLOCK, new Random(7))
                .build(cart, catalog, Fees.from(StationSettings.defaults()),
                        Payment.cash(40_000L).forCustomer(maria).withBorrowedGallons(2))
                .getOrder();
        ReceiptView receipt = new ReceiptView(context);
        receipt.bind(ReceiptModel.from(order, "Aqua Hub Water Station", "+63 917 123 4567"));
        show(context, receipt);
        File out = PreviewRenderer.renderFullHeight(receipt, width(context), surface(context), name);
        assertTrue(out.exists());
    }

    private void renderProfile(String qualifiers, String name, long owed, int gallons) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FragmentBuyerProfileBinding binding = FragmentBuyerProfileBinding.inflate(LayoutInflater.from(context));
        UserProfile maria = UserProfile.builder().uid(BUYER_UID).role(Role.BUYER)
                .fullName("Maria Santos").email("maria@example.com")
                .mobile(PhoneNumber.parse("0917 123 4567")).onboardingComplete(true).build();
        ProfileRenderer.renderProfile(binding, maria);
        AddressAdapter adapter = new AddressAdapter(null);
        binding.profileAddressList.setLayoutManager(new LinearLayoutManager(context));
        binding.profileAddressList.setAdapter(adapter);
        ProfileRenderer.renderAddresses(binding, adapter, List.of(
                Address.builder().id("a1").line("12 Mabini Street").barangay("Brgy. San Roque")
                        .city("Quezon City").isDefault(true).build()));
        ProfileRenderer.renderCredit(binding, BuyerCreditSummary.from(Customer.builder().id(BUYER_UID)
                .uid(BUYER_UID).name("Maria Santos").createdAt(NOW).creditEnabled(true)
                .creditLimitCentavos(50_000L).balanceCentavos(owed).gallonsHeld(gallons)
                .depositHeldCentavos(gallons * DEPOSIT).build()));
        show(context, binding.getRoot());
        File out = PreviewRenderer.renderFullHeight(binding.profileContent, width(context), surface(context),
                name);
        assertTrue(out.exists());
    }

    private void renderHistory(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FakeAuthRepository auth = new FakeAuthRepository();
        auth.setSignedIn(BUYER_UID, "maria@example.com");
        Clock early = Clock.fixed(Instant.parse("2026-11-26T02:10:00Z"), ZoneOffset.UTC);
        Clock mid = Clock.fixed(Instant.parse("2026-11-28T06:45:00Z"), ZoneOffset.UTC);
        Clock late = Clock.fixed(Instant.parse("2026-11-30T01:20:00Z"), ZoneOffset.UTC);
        FakeCustomerRepository customers = new FakeCustomerRepository(early);
        FakeOrderRepository orders = new FakeOrderRepository(early);
        orders.link(new FakeInventoryRepository(), customers);
        FakeCatalogRepository catalogRepository = new FakeCatalogRepository();
        catalogRepository.ensureSeeded(result -> { });
        Catalog catalog = catalogRepository.observeCatalog().getValue().getValue();
        customers.putCustomer(Customer.builder().id(BUYER_UID).uid(BUYER_UID).name("Maria Santos")
                .createdAt(NOW).creditEnabled(true).creditLimitCentavos(50_000L).build());
        Cart cart = Cart.empty().add(CartLine.refill(CatalogSeedData.ROUND5, CatalogSeedData.PURIFIED, 3));
        Fees fees = Fees.from(StationSettings.defaults());
        orders.recordSale(new SaleBuilder(new PriceCalculator(), new StockCalculator(), early, new Random(1))
                .build(cart, catalog, fees, Payment.utang(customers.getCustomer(BUYER_UID))), r -> { });
        customers.setClock(early);
        customers.lend(new ContainerBuilder(early).lend(customers.getCustomer(BUYER_UID), 3, DEPOSIT),
                r -> { });
        customers.setClock(mid);
        customers.recordPayment(new PaymentBuilder(mid, new Random(2))
                .build(customers.getCustomer(BUYER_UID), 4_000L, PaymentMethod.GCASH), r -> { });
        customers.setClock(late);
        customers.returnGallons(new ContainerBuilder(late).returnGallons(customers.getCustomer(BUYER_UID),
                1, RefundMode.CASH_BACK), r -> { });
        CreditHistoryViewModel viewModel = new CreditHistoryViewModel(auth, customers);
        FragmentBuyerCreditHistoryBinding binding =
                FragmentBuyerCreditHistoryBinding.inflate(LayoutInflater.from(context));
        CreditHistoryScreen.bind(binding, viewModel, startedOwner());
        show(context, binding.getRoot());
        layOut(binding.getRoot(), context);
        File out = PreviewRenderer.render(binding.getRoot(), width(context), height(context),
                surface(context), name);
        assertTrue(out.exists());
    }

    private void renderMobileField(String qualifiers, String name) throws Exception {
        applyQualifiers(qualifiers);
        Activity context = attached();
        FrameLayout frame = new FrameLayout(context);
        int pad = Math.round(16 * context.getResources().getDisplayMetrics().density);
        frame.setPadding(pad, pad, pad, pad);
        LockedFieldView field = new LockedFieldView(context,
                Robolectric.buildAttributeSet().addAttribute(R.attr.fieldInputType, "mobile")
                        .addAttribute(R.attr.label, "Mobile number").build());
        frame.addView(field);
        show(context, frame);
        field.findViewById(R.id.lockedEditButton).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        com.h2ok.prannsss.app.ui.components.PhMobileField input = field.findViewById(R.id.lockedMobileInput);
        input.getEditText().setText("0912 345 6789");
        shadowOf(Looper.getMainLooper()).idle();
        File out = PreviewRenderer.renderFullHeight(frame, width(context), surface(context), name);
        assertTrue(out.exists());
    }

    private static View layOut(View root, Context context) {
        root.measure(View.MeasureSpec.makeMeasureSpec(width(context), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height(context), View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width(context), height(context));
        return root;
    }

    private static void applyQualifiers(String qualifiers) {
        if (!qualifiers.isEmpty()) {
            RuntimeEnvironment.setQualifiers(qualifiers);
        }
    }

    /** An activity whose window shows the view, so progress indicators and icons draw. */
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

    private static int height(Context context) {
        return context.getResources().getDisplayMetrics().heightPixels;
    }

    private static int surface(Context context) {
        return resolve(context, com.google.android.material.R.attr.colorSurface);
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
}
