package com.h2ok.prannsss.app.ui.owner.counter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.domain.CartLine;
import com.h2ok.prannsss.app.domain.PriceCalculator;
import com.h2ok.prannsss.app.domain.SaleBuilder;
import com.h2ok.prannsss.app.domain.StockCalculator;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.ContainerEntryType;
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
import java.util.Random;

/** Borrowing station gallons in the payment sheet: needs a customer, the deposit and the saved lend. */
public class PaymentBorrowTest {

    private static final Instant NOW = Instant.parse("2026-11-30T09:30:00Z");
    private static final long DEPOSIT = 15_000L;
    private static final CartLine ROUND_PURIFIED =
            CartLine.refill(CatalogSeedData.ROUND5, CatalogSeedData.PURIFIED, 1);
    private static final CartLine CAP = CartLine.addon(CatalogSeedData.ADDON_CAP, 1);

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeOrderRepository orders;
    private FakeCustomerRepository customers;
    private CounterViewModel counter;
    private SaleBuilder builder;
    private PaymentViewModel viewModel;

    @Before
    public void setUp() {
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        counter = new CounterViewModel(catalog, new FakeStationRepository(), new FakeNetworkStatus());
        orders = new FakeOrderRepository(Clock.fixed(NOW, ZoneOffset.UTC));
        customers = new FakeCustomerRepository();
        orders.link(new FakeInventoryRepository(), customers);
        builder = new SaleBuilder(new PriceCalculator(), new StockCalculator(),
                Clock.fixed(NOW, ZoneOffset.UTC), new Random(42));
        viewModel = new PaymentViewModel(orders, builder);
        // 2 round purified + 1 cap = 65 pesos, 2 containers refilled.
        counter.add(ROUND_PURIFIED);
        counter.add(ROUND_PURIFIED);
        counter.add(CAP);
        viewModel.start(counter.saleContext());
        customers.putCustomer(customer("c1", true, 50_000L, 0L));
    }

    private PaymentState state() {
        return viewModel.getState().getValue();
    }

    private static Customer customer(String id, boolean credit, long limit, long balance) {
        return Customer.of(id, "Maria Santos", null, credit, limit, balance, 0L, 0, NOW);
    }

    @Test
    public void borrowingNeedsACustomerSoNothingIsBorrowedYet() {
        boolean applied = viewModel.setBorrowedGallons(1);

        assertFalse(applied);
        assertEquals(0, state().getBorrowedGallons());
        assertEquals(6_500L, state().getTotalCentavos());
    }

    @Test
    public void choosingTheCustomerAfterwardsAppliesTheWantedGallons() {
        viewModel.setBorrowedGallons(2);

        viewModel.selectCustomer(customers.getCustomer("c1"));

        assertEquals(2, state().getBorrowedGallons());
        assertEquals("c1", state().getCustomer().getId());
    }

    @Test
    public void withACustomerTheGallonsAreAppliedAtOnce() {
        viewModel.selectCustomer(customers.getCustomer("c1"));

        assertTrue(viewModel.setBorrowedGallons(1));

        assertEquals(1, state().getBorrowedGallons());
    }

    @Test
    public void depositIsAddedToTheTotalPerGallon() {
        viewModel.selectCustomer(customers.getCustomer("c1"));

        viewModel.setBorrowedGallons(2);

        PaymentState state = state();
        assertEquals(DEPOSIT, state.getDepositPerGallonCentavos());
        assertEquals(2 * DEPOSIT, state.getDepositCentavos());
        assertEquals(6_500L, state.getSaleTotalCentavos());
        assertEquals(6_500L + 2 * DEPOSIT, state.getTotalCentavos());
    }

    @Test
    public void changeIsWorkedOutFromTheNewTotal() {
        viewModel.selectCustomer(customers.getCustomer("c1"));
        viewModel.setBorrowedGallons(1);
        viewModel.setCashAmount(30_000L);

        assertEquals(21_500L, state().getTotalCentavos());
        assertTrue(state().isCashEnough());
        assertEquals(8_500L, state().getChangeCentavos());
    }

    @Test
    public void cashThatCoversOnlyTheWaterIsShortOnceGallonsAreBorrowed() {
        viewModel.selectCustomer(customers.getCustomer("c1"));
        viewModel.setCashAmount(10_000L);
        assertTrue(state().canCharge());

        viewModel.setBorrowedGallons(1);

        assertFalse(state().canCharge());
        assertEquals(11_500L, state().getShortfallCentavos());
    }

    @Test
    public void youCannotBorrowMoreGallonsThanContainersRefilled() {
        viewModel.selectCustomer(customers.getCustomer("c1"));

        viewModel.setBorrowedGallons(5);

        assertEquals(2, state().getMaxBorrowedGallons());
        assertEquals(2, state().getBorrowedGallons());
    }

    @Test
    public void aCartWithOnlyAddOnsCannotBorrowAnything() {
        CounterViewModel addOnOnly = new CounterViewModel(counterCatalog(), new FakeStationRepository(),
                new FakeNetworkStatus());
        addOnOnly.add(CAP);
        PaymentViewModel vm = new PaymentViewModel(orders, builder);
        vm.start(addOnOnly.saleContext());
        vm.selectCustomer(customers.getCustomer("c1"));

        vm.setBorrowedGallons(1);

        assertEquals(0, vm.getState().getValue().getMaxBorrowedGallons());
        assertEquals(0, vm.getState().getValue().getBorrowedGallons());
    }

    @Test
    public void loweringToZeroKeepsTheCustomerButDropsTheDeposit() {
        viewModel.selectCustomer(customers.getCustomer("c1"));
        viewModel.setBorrowedGallons(2);

        viewModel.setBorrowedGallons(0);

        assertEquals(6_500L, state().getTotalCentavos());
        assertEquals("c1", state().getCustomer().getId());
    }

    @Test
    public void cashSaleWithBorrowedGallonsLendsThemToTheCustomer() {
        viewModel.selectCustomer(customers.getCustomer("c1"));
        viewModel.setBorrowedGallons(2);
        viewModel.setCashAmount(40_000L);

        viewModel.charge();

        Order saved = viewModel.getCompleted().getValue().peek();
        assertEquals(PaymentMethod.CASH, saved.getPaymentMethod());
        assertEquals(PaymentStatus.PAID, saved.getPaymentStatus());
        assertEquals("c1", saved.getCustomerId());
        assertEquals(2, saved.getBorrowedGallons());
        assertEquals(2 * DEPOSIT, saved.getDepositCentavos());
        assertEquals(6_500L + 2 * DEPOSIT, saved.getTotalCentavos());
        assertEquals(Long.valueOf(3_500L), saved.getChangeCentavos());
        assertEquals(1, orders.getSavedContainerEntries().size());
        ContainerEntry lend = orders.getSavedContainerEntries().get(0);
        assertEquals(ContainerEntryType.LEND, lend.getType());
        assertEquals(2, lend.getQty());
        assertEquals(2, customers.getCustomer("c1").getGallonsHeld());
        assertEquals(2 * DEPOSIT, customers.getCustomer("c1").getDepositHeldCentavos());
    }

    @Test
    public void gcashSaleCanBorrowToo() {
        viewModel.selectMethod(PaymentMethod.GCASH);
        viewModel.selectCustomer(customers.getCustomer("c1"));
        viewModel.setBorrowedGallons(1);
        assertTrue(state().canCharge());

        viewModel.charge();

        Order saved = viewModel.getCompleted().getValue().peek();
        assertEquals(PaymentMethod.GCASH, saved.getPaymentMethod());
        assertEquals(1, saved.getBorrowedGallons());
        assertEquals(1, customers.getCustomer("c1").getGallonsHeld());
    }

    @Test
    public void utangSaleCountsTheDepositAgainstTheLimit() {
        customers.putCustomer(customer("c2", true, 20_000L, 0L));
        viewModel.selectMethod(PaymentMethod.UTANG);
        viewModel.selectCustomer(customers.getCustomer("c2"));
        assertTrue(state().canCharge());

        viewModel.setBorrowedGallons(1);

        // 65 + 150 = 215 pesos is over the 200 peso limit.
        assertFalse(state().canCharge());
        assertEquals(21_500L, state().getCreditCheck().getWouldBeBalanceCentavos());
    }

    @Test
    public void utangSaleWithBorrowedGallonsChargesTheTotalWithTheDeposit() {
        viewModel.selectMethod(PaymentMethod.UTANG);
        viewModel.selectCustomer(customers.getCustomer("c1"));
        viewModel.setBorrowedGallons(1);

        viewModel.charge();

        Order saved = viewModel.getCompleted().getValue().peek();
        assertEquals(21_500L, saved.getTotalCentavos());
        assertEquals(PaymentStatus.ON_CREDIT, saved.getPaymentStatus());
        assertEquals(21_500L, customers.getCustomer("c1").getBalanceCentavos());
        assertEquals(1, customers.getCustomer("c1").getGallonsHeld());
    }

    @Test
    public void aSaleWithoutBorrowingSavesNoLend() {
        viewModel.selectCustomer(customers.getCustomer("c1"));
        viewModel.setCashAmount(10_000L);

        viewModel.charge();

        assertNull(viewModel.getCompleted().getValue().peek().getCustomerId());
        assertTrue(orders.getSavedContainerEntries().isEmpty());
    }

    @Test
    public void borrowingMakesTheSheetDirty() {
        assertFalse(viewModel.isDirty());

        viewModel.setBorrowedGallons(1);
        viewModel.selectCustomer(customers.getCustomer("c1"));

        assertTrue(viewModel.isDirty());
    }

    @Test
    public void cashAmountFromTheFieldSetsTheCash() {
        viewModel.setCashAmount(10_000L);

        assertEquals(Long.valueOf(10_000L), state().getCashCentavos());

        viewModel.setCashAmount(null);

        assertNull(state().getCashCentavos());
    }

    private FakeCatalogRepository counterCatalog() {
        FakeCatalogRepository catalog = new FakeCatalogRepository();
        catalog.ensureSeeded(result -> { });
        return catalog;
    }
}
