package com.h2ok.prannsss.app.ui.buyer.credit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.domain.Cart;
import com.h2ok.prannsss.app.domain.CartLine;
import com.h2ok.prannsss.app.domain.Payment;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.SaleBuilder;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.customer.ContainerBuilder;
import com.h2ok.prannsss.app.domain.customer.PaymentBuilder;
import com.h2ok.prannsss.app.domain.customer.RefundMode;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;

/** The buyer's read-only history: utang and gallons rows, newest first, and the summary. */
public class CreditHistoryViewModelTest {

    private static final String UID = "buyer1";
    private static final Instant T1 = Instant.parse("2026-11-28T09:00:00Z");
    private static final Instant T2 = Instant.parse("2026-11-29T09:00:00Z");
    private static final Instant T3 = Instant.parse("2026-11-30T09:00:00Z");
    private static final long DEPOSIT = 15_000L;

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeAuthRepository auth;
    private FakeCustomerRepository customers;
    private FakeOrderRepository orders;
    private CreditHistoryViewModel viewModel;
    private Catalog catalog;

    @Before
    public void setUp() {
        auth = new FakeAuthRepository();
        auth.setSignedIn(UID, "maria@example.com");
        customers = new FakeCustomerRepository(at(T1));
        orders = new FakeOrderRepository(at(T1));
        orders.link(new FakeInventoryRepository(), customers);
        FakeCatalogRepository catalogRepository = new FakeCatalogRepository();
        catalogRepository.ensureSeeded(result -> { });
        catalog = catalogRepository.observeCatalog().getValue().getValue();
        customers.putCustomer(Customer.builder().id(UID).uid(UID).name("Maria Santos").createdAt(T1)
                .creditEnabled(true).creditLimitCentavos(100_000L).build());
        viewModel = new CreditHistoryViewModel(auth, customers);
        viewModel.getSummary().observeForever(summary -> { });
        viewModel.getUtang().observeForever(state -> { });
        viewModel.getGallons().observeForever(state -> { });
    }

    private static Clock at(Instant instant) {
        return Clock.fixed(instant, ZoneOffset.UTC);
    }

    private Customer buyer() {
        return customers.getCustomer(UID);
    }

    private void utangSale(Instant when) {
        SaleBuilder builder = new SaleBuilder(new PriceCalculator(), new StockCalculator(), at(when),
                new Random(1));
        Cart cart = Cart.empty().add(CartLine.refill(CatalogSeedData.ROUND5, CatalogSeedData.PURIFIED, 1));
        orders.recordSale(builder.build(cart, catalog, Fees.from(StationSettings.defaults()),
                Payment.utang(buyer())), result -> { });
    }

    private void payment(Instant when, long amount) {
        customers.setClock(at(when));
        customers.recordPayment(new PaymentBuilder(at(when), new Random(2))
                .build(buyer(), amount, PaymentMethod.GCASH), result -> { });
    }

    private void lend(Instant when, int qty) {
        customers.setClock(at(when));
        customers.lend(new ContainerBuilder(at(when)).lend(buyer(), qty, DEPOSIT), result -> { });
    }

    private void giveBack(Instant when, int qty) {
        customers.setClock(at(when));
        customers.returnGallons(new ContainerBuilder(at(when)).returnGallons(buyer(), qty,
                RefundMode.CASH_BACK), result -> { });
    }

    private List<HistoryRow> utang() {
        return viewModel.getUtang().getValue().getData();
    }

    private List<HistoryRow> gallons() {
        return viewModel.getGallons().getValue().getData();
    }

    @Test
    public void utangHistoryIsNewestFirstWithChargeThenPayment() {
        utangSale(T1);
        payment(T2, 1_500L);

        assertEquals(2, utang().size());
        assertEquals(HistoryRow.Kind.PAYMENT, utang().get(0).getKind());
        assertEquals(-1_500L, utang().get(0).getAmountCentavos());
        assertEquals(PaymentMethod.GCASH, utang().get(0).getMethod());
        assertEquals(HistoryRow.Kind.CHARGE, utang().get(1).getKind());
        assertEquals(3_000L, utang().get(1).getAmountCentavos());
    }

    @Test
    public void gallonsHistoryShowsBorrowedAndReturned() {
        lend(T1, 3);
        giveBack(T3, 1);

        assertEquals(2, gallons().size());
        HistoryRow returned = gallons().get(0);
        assertEquals(HistoryRow.Kind.RETURNED, returned.getKind());
        assertEquals(1, returned.getGallons());
        assertEquals(DEPOSIT, returned.getAmountCentavos());
        HistoryRow borrowed = gallons().get(1);
        assertEquals(HistoryRow.Kind.BORROWED, borrowed.getKind());
        assertEquals(3, borrowed.getGallons());
        assertEquals(3 * DEPOSIT, borrowed.getAmountCentavos());
    }

    @Test
    public void summaryFollowsTheLedgers() {
        lend(T1, 2);
        utangSale(T2);

        BuyerCreditSummary summary = viewModel.getSummary().getValue();
        assertEquals(2, summary.getGallonsHeld());
        assertEquals(2 * DEPOSIT, summary.getDepositHeldCentavos());
        assertEquals(3_000L, summary.getOwedCentavos());
    }

    @Test
    public void emptyLedgersGiveEmptyListsNotErrors() {
        assertEquals(UiState.Status.SUCCESS, viewModel.getUtang().getValue().getStatus());
        assertTrue(utang().isEmpty());
        assertTrue(gallons().isEmpty());
    }

    @Test
    public void aBuyerOnlyEverSeesTheirOwnLedger() {
        customers.putCustomer(Customer.builder().id("other").uid("other").name("Pedro").createdAt(T1)
                .creditEnabled(true).creditLimitCentavos(100_000L).build());
        customers.setClock(at(T2));
        customers.lend(new ContainerBuilder(at(T2)).lend(customers.getCustomer("other"), 4, DEPOSIT),
                result -> { });

        assertTrue(gallons().isEmpty());
    }

    @Test
    public void aSignedOutBuyerGetsANotSignedInError() {
        CreditHistoryViewModel signedOut = new CreditHistoryViewModel(new FakeAuthRepository(), customers);

        assertEquals(AppError.Kind.NOT_SIGNED_IN, signedOut.getUtang().getValue().getError().getKind());
        assertEquals(AppError.Kind.NOT_SIGNED_IN, signedOut.getGallons().getValue().getError().getKind());
        assertNull(signedOut.getSummary().getValue());
    }
}
