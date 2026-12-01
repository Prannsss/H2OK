package com.h2ok.prannsss.app.ui.owner.customers;

import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.CLOCK;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.NOW;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.walkIn;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.withLimit100;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.domain.customer.CreditStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.customer.PaymentBuilder;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.Random;

public class UtangLedgerViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeCustomerRepository customers;
    private UtangLedgerViewModel viewModel;

    @Before
    public void setUp() {
        customers = new FakeCustomerRepository(CLOCK);
        customers.putCustomer(withLimit100("small", 7_900L));
        customers.putCustomer(withLimit100("near", 8_000L));
        customers.putCustomer(withLimit100("limit", 10_000L));
        customers.putCustomer(walkIn("none", "Nothing Owed", 0L));
        viewModel = new UtangLedgerViewModel(customers, CLOCK);
    }

    @Test
    public void listsOnlyCustomersWhoOweLargestBalanceFirstWithTheirChips() {
        CustomersContent content = viewModel.getContent().getValue().getData();

        assertEquals(3, content.getRows().size());
        assertEquals("limit", content.getRows().get(0).getId());
        assertEquals(CreditStatus.LIMIT, content.getRows().get(0).getStatus());
        assertEquals(CreditStatus.NEAR, content.getRows().get(1).getStatus());
        assertEquals(CreditStatus.OK, content.getRows().get(2).getStatus());
    }

    @Test
    public void totalAndCountCoverEveryoneWhoOwes() {
        CustomersContent content = viewModel.getContent().getValue().getData();

        assertEquals(25_900L, content.getTotalUtangCentavos());
        assertEquals(3, content.getOwingCount());
    }

    @Test
    public void aCustomerWhoPaysInFullLeavesTheLedger() {
        com.h2ok.prannsss.app.domain.customer.CustomerChange change = new PaymentBuilder(CLOCK, new Random(1))
                .build(customers.getCustomer("limit"), 10_000L, PaymentMethod.CASH);
        customers.recordPayment(change, result -> { });

        CustomersContent content = viewModel.getContent().getValue().getData();

        assertEquals(2, content.getRows().size());
        assertEquals(15_900L, content.getTotalUtangCentavos());
        assertTrue(content.getRows().stream().noneMatch(r -> r.getId().equals("limit")));
    }

    @Test
    public void closingUtangKeepsTheCustomerOutOfTheLedger() {
        customers.putCustomer(walkIn("paid", "Paid Up", 0L));
        customers.closeUtang("paid", result -> { });

        assertEquals(CreditStatus.CLOSED, CreditStatus.of(customers.getCustomer("paid")));
        assertTrue(viewModel.getContent().getValue().getData().getRows().stream()
                .noneMatch(r -> r.getId().equals("paid")));
        assertEquals(NOW, viewModel.now());
    }
}
