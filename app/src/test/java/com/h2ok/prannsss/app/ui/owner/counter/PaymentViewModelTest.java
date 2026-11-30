package com.h2ok.prannsss.app.ui.owner.counter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.domain.CartLine;
import com.h2ok.prannsss.app.domain.CreditCheck;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.SaleBuilder;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.PaymentStatus;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;

public class PaymentViewModelTest {

    private static final Instant NOW = Instant.parse("2026-11-30T09:30:00Z");
    private static final CartLine ROUND_PURIFIED =
            CartLine.refill(CatalogSeedData.ROUND5, CatalogSeedData.PURIFIED, 1);
    private static final CartLine CAP = CartLine.addon(CatalogSeedData.ADDON_CAP, 1);

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeOrderRepository orders;
    private FakeCustomerRepository customers;
    private FakeInventoryRepository inventory;
    private CounterViewModel counter;
    private PaymentViewModel viewModel;

    @Before
    public void setUp() {
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        counter = new CounterViewModel(catalog, new FakeStationRepository(), new FakeNetworkStatus());
        orders = new FakeOrderRepository(Clock.fixed(NOW, ZoneOffset.UTC));
        customers = new FakeCustomerRepository();
        inventory = new FakeInventoryRepository();
        orders.link(inventory, customers);
        SaleBuilder builder = new SaleBuilder(new PriceCalculator(), new StockCalculator(),
                Clock.fixed(NOW, ZoneOffset.UTC), new Random(42));
        viewModel = new PaymentViewModel(orders, builder);
        // The section 3.4 walk-in: 2 round purified + 1 cap = 65 pesos.
        counter.add(ROUND_PURIFIED);
        counter.add(ROUND_PURIFIED);
        counter.add(CAP);
        viewModel.start(counter.saleContext());
    }

    private PaymentState state() {
        return viewModel.getState().getValue();
    }

    private static Customer customer(String id, boolean credit, long limit, long balance) {
        return Customer.of(id, "Maria Santos", null, credit, limit, balance, 0L, 0, NOW);
    }

    @Test
    public void startsOnCashWithTheTotalAndExactFirst() {
        PaymentState state = state();

        assertEquals(PaymentMethod.CASH, state.getMethod());
        assertEquals(6_500L, state.getTotalCentavos());
        assertEquals(List.of(6_500L, 10_000L, 20_000L, 50_000L, 100_000L), state.getQuickAmounts());
        assertFalse(state.canCharge());
        assertNull(state.getCashCentavos());
    }

    @Test
    public void cash100Gives35ChangeAndAllowsCharging() {
        viewModel.setCashText("100");

        PaymentState state = state();
        assertEquals(Long.valueOf(10_000L), state.getCashCentavos());
        assertTrue(state.isCashEnough());
        assertEquals(3_500L, state.getChangeCentavos());
        assertTrue(state.canCharge());
    }

    @Test
    public void notEnoughCashShowsTheShortfallAndBlocksCharging() {
        viewModel.setCashText("50");

        PaymentState state = state();
        assertFalse(state.isCashEnough());
        assertEquals(1_500L, state.getShortfallCentavos());
        assertFalse(state.canCharge());
        viewModel.charge();
        assertTrue(orders.getSavedMovements().isEmpty());
    }

    @Test
    public void typedTextThatIsNotAnAmountIsNotUsable() {
        viewModel.setCashText("abc");

        assertNull(state().getCashCentavos());
        assertFalse(state().canCharge());
    }

    @Test
    public void exactChipFillsTheTotalWithNoChange() {
        viewModel.selectQuickAmount(state().getQuickAmounts().get(0));

        PaymentState state = state();
        assertEquals("65", state.getCashText());
        assertEquals(0L, state.getChangeCentavos());
        assertTrue(state.canCharge());
    }

    @Test
    public void aBillChipFillsThatAmount() {
        viewModel.selectQuickAmount(20_000L);

        assertEquals("200", state().getCashText());
        assertEquals(13_500L, state().getChangeCentavos());
    }

    @Test
    public void cashChargeSavesTheSaleAndCompletes() {
        viewModel.setCashText("100");

        viewModel.charge();

        Order saved = viewModel.getCompleted().getValue().peek();
        assertEquals(6_500L, saved.getTotalCentavos());
        assertEquals(Long.valueOf(10_000L), saved.getCashReceivedCentavos());
        assertEquals(Long.valueOf(3_500L), saved.getChangeCentavos());
        assertEquals(PaymentStatus.PAID, saved.getPaymentStatus());
        assertNotNull(orders.getOrder(saved.getId()));
        assertFalse(orders.getSavedMovements().isEmpty());
        assertFalse(viewModel.getCharging().getValue());
    }

    @Test
    public void gcashSaleKeepsADemoReference() {
        viewModel.selectMethod(PaymentMethod.GCASH);
        assertTrue(state().canCharge());

        viewModel.charge();

        Order saved = viewModel.getCompleted().getValue().peek();
        assertEquals(PaymentMethod.GCASH, saved.getPaymentMethod());
        assertTrue(saved.isDemoPayment());
        assertTrue(saved.getPaymentRef().startsWith("GC-DEMO-"));
        assertEquals(PaymentStatus.PAID, saved.getPaymentStatus());
    }

    @Test
    public void mayaSaleKeepsADemoReference() {
        viewModel.selectMethod(PaymentMethod.MAYA);

        viewModel.charge();

        Order saved = viewModel.getCompleted().getValue().peek();
        assertTrue(saved.getPaymentRef().startsWith("MY-DEMO-"));
    }

    @Test
    public void utangIsBlockedUntilACustomerIsChosen() {
        viewModel.selectMethod(PaymentMethod.UTANG);

        assertFalse(state().canCharge());
        assertNull(state().getCustomer());
    }

    @Test
    public void utangWithinTheLimitChargesTheCustomer() {
        customers.putCustomer(customer("c1", true, 50_000L, 10_000L));
        viewModel.selectMethod(PaymentMethod.UTANG);
        viewModel.selectCustomer(customers.getCustomer("c1"));

        PaymentState state = state();
        assertEquals(CreditCheck.Outcome.OK, state.getCreditCheck().getOutcome());
        assertEquals(16_500L, state.getCreditCheck().getWouldBeBalanceCentavos());
        assertTrue(state.canCharge());

        viewModel.charge();

        Order saved = viewModel.getCompleted().getValue().peek();
        assertEquals(PaymentStatus.ON_CREDIT, saved.getPaymentStatus());
        assertEquals("c1", saved.getCustomerId());
        assertEquals(1, orders.getSavedCreditEntries().size());
        assertEquals(16_500L, customers.getCustomer("c1").getBalanceCentavos());
    }

    @Test
    public void utangOverTheLimitIsBlocked() {
        customers.putCustomer(customer("c1", true, 50_000L, 45_000L));
        viewModel.selectMethod(PaymentMethod.UTANG);
        viewModel.selectCustomer(customers.getCustomer("c1"));

        PaymentState state = state();
        assertEquals(CreditCheck.Outcome.OVER_LIMIT, state.getCreditCheck().getOutcome());
        assertEquals(1_500L, state.getCreditCheck().getOverLimitByCentavos());
        assertFalse(state.canCharge());
        viewModel.charge();
        assertNull(viewModel.getCompleted().getValue());
        assertTrue(orders.getSavedCreditEntries().isEmpty());
    }

    @Test
    public void utangForACustomerWithCreditOffIsBlocked() {
        customers.putCustomer(customer("c1", false, 50_000L, 0L));
        viewModel.selectMethod(PaymentMethod.UTANG);
        viewModel.selectCustomer(customers.getCustomer("c1"));

        assertEquals(CreditCheck.Outcome.CREDIT_OFF, state().getCreditCheck().getOutcome());
        assertFalse(state().canCharge());
    }

    @Test
    public void aFailedSaveReportsAMessageAndKeepsTheSheetOpen() {
        viewModel.setCashText("100");
        orders.setFailure(AppError.of(AppError.Kind.UNKNOWN, "boom"));

        viewModel.charge();

        assertEquals(SaleMessage.SAVE_FAILED, viewModel.getFailures().getValue().peek());
        assertNull(viewModel.getCompleted().getValue());
        assertFalse(viewModel.getCharging().getValue());
        assertTrue(state().canCharge());
    }

    @Test
    public void anOfflineSaleStillSucceedsWithATemporaryNumber() {
        orders.setOffline(true);
        viewModel.setCashText("100");

        viewModel.charge();

        Order saved = viewModel.getCompleted().getValue().peek();
        assertTrue(saved.isNumberPending());
        assertTrue(saved.getNumber().getValue().startsWith("OFF-"));
    }

    @Test
    public void anOnlineSaleGetsARealNumber() {
        viewModel.setCashText("100");

        viewModel.charge();

        assertEquals("WR-0001", viewModel.getCompleted().getValue().peek().getNumber().getValue());
    }

    @Test
    public void startingAgainKeepsWhatWasTyped() {
        viewModel.setCashText("100");

        viewModel.start(counter.saleContext());

        assertEquals("100", state().getCashText());
    }

    @Test
    public void dirtyOnlyAfterTheOwnerChangesSomething() {
        assertFalse(viewModel.isDirty());

        viewModel.setCashText("100");
        assertTrue(viewModel.isDirty());

        viewModel.setCashText("");
        assertFalse(viewModel.isDirty());
        viewModel.selectMethod(PaymentMethod.GCASH);
        assertTrue(viewModel.isDirty());
    }
}
