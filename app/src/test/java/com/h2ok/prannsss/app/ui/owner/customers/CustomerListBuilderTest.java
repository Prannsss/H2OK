package com.h2ok.prannsss.app.ui.owner.customers;

import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.buyer;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.holding;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.walkIn;
import static com.h2ok.prannsss.app.ui.owner.customers.CustomerScreenFixtures.withLimit100;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.h2ok.prannsss.app.domain.customer.CreditStatus;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class CustomerListBuilderTest {

    private List<Customer> all;

    @Before
    public void setUp() {
        all = new ArrayList<>();
        all.add(walkIn("a", "Ana Reyes", 0L).toBuilder().mobile(PhoneNumber.parse("0917 111 2222")).build());
        all.add(walkIn("b", "Ben Cruz", 30_000L).toBuilder()
                .mobile(PhoneNumber.parse("0918 333 4444")).build());
        all.add(holding(walkIn("c", "Cora Dela Cruz", 0L).toBuilder()
                .mobile(PhoneNumber.parse("0919 555 6666")).build(), 2, 30_000L));
        all.add(buyer("d", "Dino Lim", 12_000L).toBuilder().mobile(PhoneNumber.parse("0920 777 8888")).build());
    }

    private static List<String> ids(CustomersContent content) {
        List<String> ids = new ArrayList<>();
        for (CustomerRow row : content.getRows()) {
            ids.add(row.getId());
        }
        return ids;
    }

    @Test
    public void allFilterListsEveryVisibleCustomer() {
        CustomersContent content = CustomerListBuilder.customers(all, "", CustomerFilter.ALL);

        assertEquals(List.of("a", "b", "c", "d"), ids(content));
    }

    @Test
    public void linkedWalkInsAreHiddenButLinkedBuyerStays() {
        all.add(walkIn("e", "Eva Tan", 5_000L).toBuilder().linkedInto("d").build());

        CustomersContent content = CustomerListBuilder.customers(all, "", CustomerFilter.ALL);

        assertFalse(ids(content).contains("e"));
        assertTrue(ids(content).contains("d"));
    }

    @Test
    public void searchesByNameIgnoringCaseAndExtraSpaces() {
        assertEquals(List.of("c"), ids(CustomerListBuilder.customers(all, "  dela   CRUZ ", CustomerFilter.ALL)));
        assertEquals(List.of("b", "c"), ids(CustomerListBuilder.customers(all, "cruz", CustomerFilter.ALL)));
    }

    @Test
    public void searchesByMobileInAnyWritingOfTheNumber() {
        assertEquals(List.of("b"), ids(CustomerListBuilder.customers(all, "0918 333", CustomerFilter.ALL)));
        assertEquals(List.of("b"), ids(CustomerListBuilder.customers(all, "+63 918 333 4444", CustomerFilter.ALL)));
        assertEquals(List.of("d"), ids(CustomerListBuilder.customers(all, "777 8888", CustomerFilter.ALL)));
    }

    @Test
    public void owesUtangFilterKeepsOnlyBalancesAboveZero() {
        assertEquals(List.of("b", "d"), ids(CustomerListBuilder.customers(all, "", CustomerFilter.OWES_UTANG)));
    }

    @Test
    public void holdsGallonsFilterKeepsOnlyCustomersWithGallons() {
        assertEquals(List.of("c"), ids(CustomerListBuilder.customers(all, "", CustomerFilter.HOLDS_GALLONS)));
    }

    @Test
    public void appBuyersFilterKeepsOnlyCustomersWithAnAccount() {
        assertEquals(List.of("d"), ids(CustomerListBuilder.customers(all, null, CustomerFilter.APP_BUYERS)));
    }

    @Test
    public void searchAndFilterWorkTogether() {
        assertEquals(List.of("b"), ids(CustomerListBuilder.customers(all, "cruz", CustomerFilter.OWES_UTANG)));
    }

    @Test
    public void totalUtangCoversEveryVisibleCustomerNotOnlyTheListedOnes() {
        CustomersContent narrowed = CustomerListBuilder.customers(all, "ana", CustomerFilter.ALL);

        assertEquals(42_000L, narrowed.getTotalUtangCentavos());
        assertEquals(2, narrowed.getOwingCount());
    }

    @Test
    public void totalUtangIgnoresLinkedWalkIns() {
        all.add(walkIn("e", "Eva Tan", 5_000L).toBuilder().linkedInto("d").build());

        assertEquals(42_000L, CustomerListBuilder.totalOwed(all));
        assertEquals(2, CustomerListBuilder.owingCount(all));
    }

    @Test
    public void chipIsOkAt79PercentNearAt80AndLimitAt100() {
        List<Customer> limits = List.of(withLimit100("p", 7_900L), withLimit100("q", 8_000L),
                withLimit100("r", 10_000L));

        CustomersContent content = CustomerListBuilder.customers(limits, "", CustomerFilter.ALL);

        assertEquals(CreditStatus.OK, content.getRows().get(0).getStatus());
        assertEquals(CreditStatus.NEAR, content.getRows().get(1).getStatus());
        assertEquals(CreditStatus.LIMIT, content.getRows().get(2).getStatus());
        assertEquals(0, CustomerTexts.statusLabel(CreditStatus.OK));
        assertNotEquals(0, CustomerTexts.statusLabel(CreditStatus.NEAR));
        assertNotEquals(0, CustomerTexts.statusLabel(CreditStatus.LIMIT));
        assertNotEquals(0, CustomerTexts.statusLabel(CreditStatus.CLOSED));
    }

    @Test
    public void matchingWalkInAndBuyerBothShowSamePersonDot() {
        List<Customer> people = List.of(walkIn("w", "maria  dela cruz", 12_000L),
                buyer("x", "Maria Dela Cruz", 0L), walkIn("y", "Someone Else", 0L));

        CustomersContent content = CustomerListBuilder.customers(people, "", CustomerFilter.ALL);

        assertTrue(content.getRows().get(0).isSamePersonCandidate());
        assertTrue(content.getRows().get(1).isSamePersonCandidate());
        assertFalse(content.getRows().get(2).isSamePersonCandidate());
    }

    @Test
    public void utangLedgerListsOnlyOwingCustomersLargestFirst() {
        all.add(walkIn("e", "Eva Tan", 45_000L));
        all.add(walkIn("f", "Fred Lao", 1_000L).toBuilder().linkedInto("d").build());

        CustomersContent ledger = CustomerListBuilder.utangLedger(all);

        assertEquals(List.of("e", "b", "d"), ids(ledger));
        assertEquals(87_000L, ledger.getTotalUtangCentavos());
        assertEquals(3, ledger.getOwingCount());
    }

    @Test
    public void rowsKeepOrderOfTheSourceList() {
        CustomersContent content = CustomerListBuilder.customers(all, "", CustomerFilter.ALL);

        assertEquals("a", content.getRows().get(0).getId());
        assertEquals(4, content.getRows().size());
    }
}
