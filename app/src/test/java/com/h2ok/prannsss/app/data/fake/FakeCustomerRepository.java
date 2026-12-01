package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.domain.customer.CloseUtang;
import com.h2ok.prannsss.app.domain.customer.CustomerChange;
import com.h2ok.prannsss.app.domain.customer.CustomerChangeException;
import com.h2ok.prannsss.app.domain.customer.LinkChange;
import com.h2ok.prannsss.app.domain.model.ContainerEntry;
import com.h2ok.prannsss.app.domain.model.ContainerEntryType;
import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Order;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * In-memory {@link CustomerRepository}. Besides the customers it keeps the utang and gallon ledgers
 * per customer, and follows the same rules as the real writes: a balance changes only together with
 * ledger entries of the same total, a payment cannot take the balance below 0, gallons held never go
 * below 0, utang closes only at 0 and a link moves everything with matching entries. When a
 * {@link FakeOrderRepository} is linked ({@code orders.link(inventory, customers)}), sales, voids and
 * completed app orders also reach the ledgers, and {@link #observeCustomerOrders} reads its orders.
 */
public class FakeCustomerRepository implements CustomerRepository {

    private final Map<String, Customer> customers = new TreeMap<>();
    private final MutableLiveData<Result<List<Customer>>> listLive = new MutableLiveData<>();
    private final Map<String, MutableLiveData<Result<Customer>>> singleLive = new HashMap<>();
    private final Map<String, List<CreditEntry>> creditLedger = new HashMap<>();
    private final Map<String, List<ContainerEntry>> containerLedger = new HashMap<>();
    private final Map<String, MutableLiveData<Result<List<CreditEntry>>>> creditLive = new HashMap<>();
    private final Map<String, MutableLiveData<Result<List<ContainerEntry>>>> containerLive = new HashMap<>();
    private final Map<String, MutableLiveData<Result<List<Order>>>> ordersLive = new HashMap<>();
    private final List<PaymentRange> paymentRanges = new ArrayList<>();
    private Clock clock;
    private Supplier<List<Order>> ordersSource = List::of;
    private AppError failure;
    private int idCounter;

    /** Creates an empty fake that uses the system clock. */
    public FakeCustomerRepository() {
        this(Clock.systemUTC());
    }

    /**
     * Creates an empty fake.
     *
     * @param clock supplies the time of closing and owing-since
     */
    public FakeCustomerRepository(@NonNull Clock clock) {
        this.clock = clock;
        publish();
    }

    /** Replaces the clock used for owing-since and closing. */
    public void setClock(@NonNull Clock value) {
        this.clock = value;
    }

    /** Puts a customer directly, for test setup. */
    public void putCustomer(@NonNull Customer customer) {
        customers.put(customer.getId(), customer);
        publish();
    }

    /** Returns the stored customer, or null. */
    @Nullable
    public Customer getCustomer(@NonNull String id) {
        return customers.get(id);
    }

    /** Makes every write fail with the error; null clears. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    /** Returns the saved utang ledger entries of a customer, oldest first. */
    @NonNull
    public List<CreditEntry> getCreditEntries(@NonNull String customerId) {
        return List.copyOf(creditLedger.getOrDefault(customerId, List.of()));
    }

    /** Returns the saved gallon ledger entries of a customer, oldest first. */
    @NonNull
    public List<ContainerEntry> getContainerEntries(@NonNull String customerId) {
        return List.copyOf(containerLedger.getOrDefault(customerId, List.of()));
    }

    /** Lets {@link #observeCustomerOrders} read the orders of a {@link FakeOrderRepository}. */
    void linkOrders(@NonNull Supplier<List<Order>> source) {
        this.ordersSource = source;
        publishOrders();
    }

    /** Tells the fake that the linked orders changed. */
    void ordersChanged() {
        publishOrders();
    }

    /**
     * Applies the customer effects of a sale, as the real batched write does: the balance moves by
     * {@code balanceDelta} (owing-since and closing follow {@link Customer#withBalanceChange}), and
     * total spent and order count move by their deltas.
     */
    public void applySale(@NonNull String customerId, long balanceDelta, long spentDelta, int orderDelta) {
        Customer c = customers.get(customerId);
        if (c == null) {
            return;
        }
        Customer moved = balanceDelta == 0L ? c : c.withBalanceChange(balanceDelta, clock.instant());
        customers.put(customerId, moved.toBuilder()
                .totalSpentCentavos(c.getTotalSpentCentavos() + spentDelta)
                .orderCount(c.getOrderCount() + orderDelta).build());
        publish();
    }

    /** Stores a credit entry in the ledger only (the balance is moved by {@link #applySale}). */
    void recordCreditEntry(@NonNull CreditEntry entry) {
        creditLedger.computeIfAbsent(entry.getCustomerId(), k -> new ArrayList<>()).add(entry);
        publishLedgers();
    }

    /** Stores a container entry in the ledger and moves the customer's gallons and deposit. */
    void recordContainerEntry(@NonNull ContainerEntry entry) {
        containerLedger.computeIfAbsent(entry.getCustomerId(), k -> new ArrayList<>()).add(entry);
        Customer c = customers.get(entry.getCustomerId());
        if (c != null) {
            customers.put(c.getId(), moveGallons(c, entry));
        }
        publish();
    }

    @NonNull
    @Override
    public LiveData<Result<List<Customer>>> observeCustomers() {
        return listLive;
    }

    @NonNull
    @Override
    public LiveData<Result<Customer>> observeCustomer(@NonNull String id) {
        MutableLiveData<Result<Customer>> live = singleLive.computeIfAbsent(id, k -> new MutableLiveData<>());
        publishOne(id);
        return live;
    }

    @Override
    public void create(@NonNull Customer customer, @NonNull Callback<Customer> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        if (!NEW_ID.equals(customer.getId())) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                    "A new customer must have id " + NEW_ID)));
            return;
        }
        Customer saved = customer.toBuilder().id("cust" + (++idCounter)).balanceCentavos(0L)
                .totalSpentCentavos(0L).orderCount(0).gallonsHeld(0).depositHeldCentavos(0L)
                .owingSince(null).utangClosedAt(null).linkedInto(null).build();
        customers.put(saved.getId(), saved);
        publish();
        callback.onResult(Result.success(saved));
    }

    @Override
    public void update(@NonNull Customer customer, @NonNull Callback<Customer> callback) {
        Customer stored = find(customer.getId(), callback);
        if (stored == null) {
            return;
        }
        Customer saved = stored.toBuilder().name(customer.getName()).mobile(customer.getMobile())
                .address(customer.getAddress()).landmark(customer.getLandmark())
                .creditEnabled(customer.isCreditEnabled())
                .creditLimitCentavos(customer.getCreditLimitCentavos()).build();
        customers.put(saved.getId(), saved);
        publish();
        callback.onResult(Result.success(saved));
    }

    @Override
    public void recordPayment(@NonNull CustomerChange change, @NonNull Callback<Customer> callback) {
        write(change, CreditEntryType.PAYMENT, null, callback);
    }

    @Override
    public void adjust(@NonNull CustomerChange change, @NonNull Callback<Customer> callback) {
        write(change, CreditEntryType.ADJUST, null, callback);
    }

    @Override
    public void lend(@NonNull CustomerChange change, @NonNull Callback<Customer> callback) {
        write(change, null, ContainerEntryType.LEND, callback);
    }

    @Override
    public void returnGallons(@NonNull CustomerChange change, @NonNull Callback<Customer> callback) {
        write(change, CreditEntryType.PAYMENT, ContainerEntryType.RETURN, callback);
    }

    @Override
    public void closeUtang(@NonNull String id, @NonNull Callback<Customer> callback) {
        Customer stored = find(id, callback);
        if (stored == null) {
            return;
        }
        Customer closed;
        try {
            closed = new CloseUtang(clock).build(stored).getAfter();
        } catch (CustomerChangeException e) {
            callback.onResult(Result.failure(new AppError(AppError.Kind.INVALID_INPUT, e.getMessage(), e)));
            return;
        }
        customers.put(id, closed);
        publish();
        callback.onResult(Result.success(closed));
    }

    @Override
    public void link(@NonNull LinkChange change, @NonNull Callback<Void> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        CustomerChange walkIn = change.getWalkIn();
        CustomerChange buyer = change.getBuyer();
        Customer storedWalkIn = customers.get(walkIn.getCustomerId());
        Customer storedBuyer = customers.get(buyer.getCustomerId());
        if (storedWalkIn == null || storedBuyer == null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "Customer not found")));
            return;
        }
        if (storedWalkIn.isLinked() || storedBuyer.isLinked()) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT, "Already linked")));
            return;
        }
        String problemWalkIn = check(walkIn, storedWalkIn);
        String problemBuyer = check(buyer, storedBuyer);
        if (problemWalkIn != null || problemBuyer != null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT,
                    problemWalkIn != null ? problemWalkIn : problemBuyer)));
            return;
        }
        apply(walkIn, storedWalkIn);
        apply(buyer, storedBuyer);
        Customer movedWalkIn = customers.get(walkIn.getCustomerId());
        customers.put(movedWalkIn.getId(), movedWalkIn.toBuilder().linkedInto(buyer.getCustomerId()).build());
        publish();
        callback.onResult(Result.success(null));
    }

    @NonNull
    @Override
    public LiveData<Result<List<CreditEntry>>> observeLedger(@NonNull String customerId) {
        MutableLiveData<Result<List<CreditEntry>>> live = creditLive.computeIfAbsent(customerId,
                k -> new MutableLiveData<>());
        publishLedgers();
        return live;
    }

    @NonNull
    @Override
    public LiveData<Result<List<ContainerEntry>>> observeContainerLedger(@NonNull String customerId) {
        MutableLiveData<Result<List<ContainerEntry>>> live = containerLive.computeIfAbsent(customerId,
                k -> new MutableLiveData<>());
        publishLedgers();
        return live;
    }

    @NonNull
    @Override
    public LiveData<Result<List<Order>>> observeCustomerOrders(@NonNull String customerId) {
        MutableLiveData<Result<List<Order>>> live = ordersLive.computeIfAbsent(customerId,
                k -> new MutableLiveData<>());
        publishOrders();
        return live;
    }

    private void write(CustomerChange change, CreditEntryType creditType, ContainerEntryType containerType,
            Callback<Customer> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        Customer stored = customers.get(change.getCustomerId());
        if (stored == null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND,
                    "No customer " + change.getCustomerId())));
            return;
        }
        String problem = check(change, stored);
        for (CreditEntry e : change.getCreditEntries()) {
            if (creditType != null && e.getType() != creditType) {
                problem = "Unexpected credit entry " + e.getType();
            }
        }
        for (ContainerEntry e : change.getContainerEntries()) {
            if (containerType != null && e.getType() != containerType) {
                problem = "Unexpected container entry " + e.getType();
            }
        }
        if (problem != null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.INVALID_INPUT, problem)));
            return;
        }
        apply(change, stored);
        publish();
        callback.onResult(Result.success(customers.get(change.getCustomerId())));
    }

    /** The rules of the real write: entries match the deltas, nothing goes below zero. */
    private static String check(CustomerChange change, Customer stored) {
        long entriesTotal = 0L;
        for (CreditEntry e : change.getCreditEntries()) {
            entriesTotal += e.getAmountCentavos();
        }
        if (entriesTotal != change.getBalanceDeltaCentavos()) {
            return "The balance changed by " + change.getBalanceDeltaCentavos()
                    + " but the ledger entries add up to " + entriesTotal;
        }
        int gallons = 0;
        long deposit = 0L;
        for (ContainerEntry e : change.getContainerEntries()) {
            gallons += e.getGallonsDelta();
            deposit += e.getType() == ContainerEntryType.LEND ? e.getDepositCentavos() : -e.getDepositCentavos();
        }
        if (gallons != change.getGallonsDelta() || deposit != change.getDepositDeltaCentavos()) {
            return "The gallons or deposit changed without matching container entries";
        }
        if (stored.getBalanceCentavos() + entriesTotal < 0) {
            return "The balance cannot go below zero";
        }
        if (stored.getGallonsHeld() + gallons < 0) {
            return "The customer does not hold that many gallons";
        }
        if (stored.getDepositHeldCentavos() + deposit < 0) {
            return "The deposit cannot go below zero";
        }
        return null;
    }

    private void apply(CustomerChange change, Customer stored) {
        Customer c = stored;
        if (change.getBalanceDeltaCentavos() != 0L) {
            c = c.withBalanceChange(change.getBalanceDeltaCentavos(), clock.instant());
        }
        c = c.toBuilder().gallonsHeld(c.getGallonsHeld() + change.getGallonsDelta())
                .depositHeldCentavos(c.getDepositHeldCentavos() + change.getDepositDeltaCentavos()).build();
        customers.put(c.getId(), c);
        for (CreditEntry e : change.getCreditEntries()) {
            creditLedger.computeIfAbsent(c.getId(), k -> new ArrayList<>())
                    .add(e.withId("credit" + (++idCounter)));
        }
        for (ContainerEntry e : change.getContainerEntries()) {
            containerLedger.computeIfAbsent(c.getId(), k -> new ArrayList<>())
                    .add(e.withId("container" + (++idCounter)));
        }
    }

    private static Customer moveGallons(Customer c, ContainerEntry entry) {
        int gallons = Math.max(0, c.getGallonsHeld() + entry.getGallonsDelta());
        long deposit = entry.getType() == ContainerEntryType.LEND
                ? c.getDepositHeldCentavos() + entry.getDepositCentavos()
                : Math.max(0L, c.getDepositHeldCentavos() - entry.getDepositCentavos());
        return c.toBuilder().gallonsHeld(gallons).depositHeldCentavos(deposit).build();
    }

    @Nullable
    private Customer find(String id, Callback<Customer> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return null;
        }
        Customer stored = customers.get(id);
        if (stored == null) {
            callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "No customer " + id)));
        }
        return stored;
    }

    private void publish() {
        List<Customer> list = new ArrayList<>(customers.values());
        list.sort(Comparator.comparing(c -> c.getName().toLowerCase(Locale.ROOT)));
        listLive.setValue(Result.success(List.copyOf(list)));
        for (String id : new ArrayList<>(singleLive.keySet())) {
            publishOne(id);
        }
        publishLedgers();
        publishOrders();
    }

    private void publishOne(String id) {
        MutableLiveData<Result<Customer>> live = singleLive.get(id);
        if (live == null) {
            return;
        }
        Customer c = customers.get(id);
        live.setValue(c == null
                ? Result.failure(AppError.of(AppError.Kind.NOT_FOUND, "No customer " + id))
                : Result.success(c));
    }

    /** A live list of utang payments for a time range. */
    private static final class PaymentRange {
        private final Instant start;
        private final Instant end;
        private final MutableLiveData<Result<List<CreditEntry>>> live = new MutableLiveData<>();

        PaymentRange(Instant start, Instant end) {
            this.start = start;
            this.end = end;
        }
    }

    @NonNull
    @Override
    public LiveData<Result<List<CreditEntry>>> observeCreditPaymentsBetween(@NonNull Instant start,
            @NonNull Instant end) {
        PaymentRange range = new PaymentRange(start, end);
        paymentRanges.add(range);
        publishLedgers();
        return range.live;
    }

    private void publishLedgers() {
        for (PaymentRange r : paymentRanges) {
            List<CreditEntry> list = new ArrayList<>();
            for (List<CreditEntry> entries : creditLedger.values()) {
                for (CreditEntry entry : entries) {
                    if (entry.getType() == CreditEntryType.PAYMENT && !entry.getAt().isBefore(r.start)
                            && entry.getAt().isBefore(r.end)) {
                        list.add(entry);
                    }
                }
            }
            list.sort(Comparator.comparing(CreditEntry::getAt).reversed().thenComparing(CreditEntry::getId));
            r.live.setValue(Result.success(List.copyOf(list)));
        }
        for (Map.Entry<String, MutableLiveData<Result<List<CreditEntry>>>> e : creditLive.entrySet()) {
            List<CreditEntry> list = new ArrayList<>(creditLedger.getOrDefault(e.getKey(), List.of()));
            Collections.reverse(list);
            list.sort(Comparator.comparing(CreditEntry::getAt).reversed());
            e.getValue().setValue(Result.success(List.copyOf(list)));
        }
        for (Map.Entry<String, MutableLiveData<Result<List<ContainerEntry>>>> e : containerLive.entrySet()) {
            List<ContainerEntry> list = new ArrayList<>(containerLedger.getOrDefault(e.getKey(), List.of()));
            Collections.reverse(list);
            list.sort(Comparator.comparing(ContainerEntry::getAt).reversed());
            e.getValue().setValue(Result.success(List.copyOf(list)));
        }
    }

    private void publishOrders() {
        if (ordersLive.isEmpty()) {
            return;
        }
        List<Order> all = ordersSource.get();
        for (Map.Entry<String, MutableLiveData<Result<List<Order>>>> e : ordersLive.entrySet()) {
            String id = e.getKey();
            Set<String> customerIds = new HashSet<>();
            customerIds.add(id);
            for (Customer c : customers.values()) {
                if (id.equals(c.getLinkedInto())) {
                    customerIds.add(c.getId());
                }
            }
            Customer self = customers.get(id);
            String uid = self != null && self.getUid() != null ? self.getUid() : id;
            List<Order> list = new ArrayList<>();
            for (Order o : all) {
                if (customerIds.contains(o.getCustomerId()) || uid.equals(o.getBuyerUid())) {
                    list.add(o);
                }
            }
            list.sort(Comparator.comparing(Order::getCreatedAt).reversed());
            e.getValue().setValue(Result.success(List.copyOf(list)));
        }
    }
}
