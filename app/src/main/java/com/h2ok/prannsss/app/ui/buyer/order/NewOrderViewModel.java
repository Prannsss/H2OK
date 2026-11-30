package com.h2ok.prannsss.app.ui.buyer.order;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.AddressRepository;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.CreditCheck;
import com.h2ok.prannsss.app.domain.CreditRefusedException;
import com.h2ok.prannsss.app.domain.NotOfferedException;
import com.h2ok.prannsss.app.domain.PriceBreakdown;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.order.OrderDraft;
import com.h2ok.prannsss.app.domain.order.OrderDraftException;
import com.h2ok.prannsss.app.domain.order.OrderDraftPricer;
import com.h2ok.prannsss.app.domain.order.OrderPlacementBuilder;
import com.h2ok.prannsss.app.domain.order.ReorderBuilder;
import com.h2ok.prannsss.app.domain.order.ReorderResult;
import com.h2ok.prannsss.app.domain.order.SlotOption;
import com.h2ok.prannsss.app.domain.order.SlotRules;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * State and actions of the new-order screen: the three steps (what, how, pay), the draft being
 * built, the running price and placing the order. Buyer ordering needs a connection, so placing
 * is refused while offline. The screen only draws {@link NewOrderState} and forwards events.
 */
@HiltViewModel
public class NewOrderViewModel extends ViewModel {

    /** The most of one product an order accepts. */
    public static final int MAX_PER_LINE = 99;

    private static final String FALLBACK_CUSTOMER_NAME = "Customer";

    private final CatalogRepository catalogRepository;
    private final StationRepository stationRepository;
    private final AuthRepository authRepository;
    private final UserRepository userRepository;
    private final AddressRepository addressRepository;
    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;
    private final NetworkStatus networkStatus;
    private final OrderDraftPricer pricer;
    private final OrderPlacementBuilder placementBuilder;
    private final ReorderBuilder reorderBuilder;
    private final Clock clock;

    private final MutableLiveData<NewOrderState> state = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<NewOrderMessage>> messages = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<Order>> placed = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<DemoPayRequest>> demoRequests = new MutableLiveData<>();

    private final Observer<Result<Catalog>> catalogObserver = this::onCatalog;
    private final Observer<Result<StationSettings>> settingsObserver = this::onSettings;
    private final Observer<Result<UserProfile>> profileObserver = this::onProfile;
    private final Observer<Result<List<Address>>> addressObserver = this::onAddresses;
    private final Observer<Result<Customer>> customerObserver = this::onCustomer;
    private final Observer<Result<Order>> reorderObserver = this::onReorderSource;
    private final NetworkStatus.OnlineListener onlineListener = this::onOnlineChanged;

    private final List<Watch<?>> watches = new ArrayList<>();
    private LiveData<Result<Order>> reorderSource;

    private boolean started;
    private String uid;
    @Nullable
    private String reorderOrderId;
    private boolean reorderApplied;
    @Nullable
    private Order reorderOrder;

    private Catalog catalog;
    private StationSettings settings;
    private UserProfile profile;
    private List<Address> addresses = List.of();
    @Nullable
    private Customer customer;
    @Nullable
    private AppError loadError;

    private OrderStep step = OrderStep.WHAT;
    private OrderDraft draft = OrderDraft.empty();
    @Nullable
    private LocalDate selectedDate;
    private List<ReorderResult.DroppedItem> dropped = List.of();
    private boolean online;
    private boolean placing;
    private boolean done;

    /**
     * Creates the view model. Nothing is read until {@link #start(String)}.
     *
     * @param catalogRepository the offered sizes, water types and add-ons
     * @param stationRepository the station's fees, hours and slots
     * @param authRepository tells who is signed in
     * @param userRepository the buyer's profile
     * @param addressRepository the buyer's saved addresses
     * @param customerRepository the buyer's customer record (utang)
     * @param orderRepository places the order and loads the order to reorder
     * @param networkStatus buyer ordering needs a connection
     * @param pricer prices a draft
     * @param placementBuilder turns a finished draft into the order to save
     * @param reorderBuilder rebuilds a past order at today's prices
     * @param clock tells what time it is
     */
    @Inject
    public NewOrderViewModel(@NonNull CatalogRepository catalogRepository,
            @NonNull StationRepository stationRepository, @NonNull AuthRepository authRepository,
            @NonNull UserRepository userRepository, @NonNull AddressRepository addressRepository,
            @NonNull CustomerRepository customerRepository, @NonNull OrderRepository orderRepository,
            @NonNull NetworkStatus networkStatus, @NonNull OrderDraftPricer pricer,
            @NonNull OrderPlacementBuilder placementBuilder, @NonNull ReorderBuilder reorderBuilder,
            @NonNull Clock clock) {
        this.catalogRepository = Objects.requireNonNull(catalogRepository, "catalogRepository");
        this.stationRepository = Objects.requireNonNull(stationRepository, "stationRepository");
        this.authRepository = Objects.requireNonNull(authRepository, "authRepository");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository");
        this.addressRepository = Objects.requireNonNull(addressRepository, "addressRepository");
        this.customerRepository = Objects.requireNonNull(customerRepository, "customerRepository");
        this.orderRepository = Objects.requireNonNull(orderRepository, "orderRepository");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.pricer = Objects.requireNonNull(pricer, "pricer");
        this.placementBuilder = Objects.requireNonNull(placementBuilder, "placementBuilder");
        this.reorderBuilder = Objects.requireNonNull(reorderBuilder, "reorderBuilder");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.online = networkStatus.isOnline();
        networkStatus.addOnlineListener(onlineListener);
    }

    /**
     * Starts loading. Later calls are ignored, so a rotation keeps the draft.
     *
     * @param reorderOrderId the id of a past order to rebuild at today's prices, or null for a new one
     */
    public void start(@Nullable String reorderOrderId) {
        if (started) {
            return;
        }
        started = true;
        this.reorderOrderId = reorderOrderId;
        bindSources();
    }

    /** Returns the screen state; nothing is emitted before {@link #start(String)}. */
    @NonNull
    public LiveData<NewOrderState> getState() {
        return state;
    }

    /** Returns one-shot notes for a Snackbar. */
    @NonNull
    public LiveData<ConsumableEvent<NewOrderMessage>> getMessages() {
        return messages;
    }

    /** Returns the saved order once it was placed, once. */
    @NonNull
    public LiveData<ConsumableEvent<Order>> getPlaced() {
        return placed;
    }

    /** Returns one-shot requests to open the demo pay sheet. */
    @NonNull
    public LiveData<ConsumableEvent<DemoPayRequest>> getDemoPayRequests() {
        return demoRequests;
    }

    /** Returns true while leaving the screen would throw away items the buyer chose. */
    public boolean isDirty() {
        return !done && !draft.isEmpty();
    }

    /** Tries loading again after an error. */
    public void retry() {
        if (!started) {
            return;
        }
        unbindSources();
        loadError = null;
        bindSources();
    }

    // ---- Step 1: what ----

    /**
     * Sets how many of a container size the buyer wants. The first size picks a water type.
     *
     * @param sizeId the size id
     * @param quantity 0 to {@link #MAX_PER_LINE}; other values are clamped
     */
    public void setSizeQuantity(@NonNull String sizeId, int quantity) {
        if (!editable()) {
            return;
        }
        Objects.requireNonNull(sizeId, "sizeId");
        if (catalog == null) {
            return;
        }
        int clamped = clamp(quantity);
        String typeId = draft.getWaterTypeId();
        if (clamped > 0 && typeId != null && !catalog.isOffered(sizeId, typeId)) {
            return;
        }
        OrderDraft next = draft;
        if (clamped > 0 && typeId == null) {
            String first = OrderItemRows.firstTypeFor(catalog, sizeId);
            if (first == null) {
                return;
            }
            next = next.withWaterType(first);
        }
        draft = next.withSizeQuantity(sizeId, clamped);
        publish();
    }

    /**
     * Chooses the water type. Ignored when a chosen size is not offered in it.
     *
     * @param typeId the water type id
     */
    public void selectWaterType(@NonNull String typeId) {
        if (!editable()) {
            return;
        }
        Objects.requireNonNull(typeId, "typeId");
        if (catalog == null || !OrderItemRows.fitsChosenSizes(catalog, draft, typeId)
                || catalog.findWaterType(typeId).isEmpty()) {
            return;
        }
        draft = draft.withWaterType(typeId);
        publish();
    }

    /**
     * Sets how many of an add-on the buyer wants.
     *
     * @param addonId the add-on id
     * @param quantity 0 to {@link #MAX_PER_LINE}; other values are clamped
     */
    public void setAddonQuantity(@NonNull String addonId, int quantity) {
        if (!editable()) {
            return;
        }
        Objects.requireNonNull(addonId, "addonId");
        if (catalog == null || catalog.findAddon(addonId).isEmpty()) {
            return;
        }
        draft = draft.withAddonQuantity(addonId, clamp(quantity));
        publish();
    }

    // ---- Step 2: how ----

    /**
     * Chooses pickup, delivery or fetch and refill.
     *
     * @param fulfilment how the order reaches the buyer
     */
    public void selectFulfilment(@NonNull Fulfilment fulfilment) {
        if (!editable()) {
            return;
        }
        draft = draft.withFulfilment(Objects.requireNonNull(fulfilment, "fulfilment"));
        publish();
    }

    /**
     * Chooses the delivery address.
     *
     * @param address one of the buyer's saved addresses
     */
    public void selectAddress(@NonNull Address address) {
        if (!editable()) {
            return;
        }
        draft = draft.withAddress(Objects.requireNonNull(address, "address"));
        publish();
    }

    /**
     * Shows the slots of a date; a chosen slot on another date is cleared.
     *
     * @param date a date that has slots left
     */
    public void selectDate(@NonNull LocalDate date) {
        if (!editable()) {
            return;
        }
        Objects.requireNonNull(date, "date");
        selectedDate = date;
        SlotOption slot = draft.getSlot();
        if (slot != null && !slot.getDate().equals(date)) {
            draft = draft.withSlot(null);
        }
        publish();
    }

    /**
     * Chooses a time slot. Ignored when it can no longer be booked.
     *
     * @param slot the slot with its date
     */
    public void selectSlot(@NonNull SlotOption slot) {
        if (!editable()) {
            return;
        }
        Objects.requireNonNull(slot, "slot");
        if (settings == null || SlotRules.availability(settings, slot, clock.instant())
                != SlotRules.Availability.AVAILABLE) {
            return;
        }
        selectedDate = slot.getDate();
        draft = draft.withSlot(slot);
        publish();
    }

    /**
     * Sets how many station gallons to borrow, limited to the gallon containers in the order.
     *
     * @param gallons zero or more
     */
    public void setBorrowedGallons(int gallons) {
        if (!editable()) {
            return;
        }
        if (catalog == null) {
            return;
        }
        int max = OrderDraftPricer.gallonContainerCount(draft, catalog);
        draft = draft.withBorrowedGallons(Math.max(0, Math.min(max, gallons)));
        publish();
    }

    // ---- Step 3: pay ----

    /**
     * Chooses how to pay. Utang is ignored when it is not allowed for this order.
     *
     * @param method the payment method
     */
    public void selectPaymentMethod(@NonNull PaymentMethod method) {
        if (!editable()) {
            return;
        }
        Objects.requireNonNull(method, "method");
        if (method == PaymentMethod.UTANG && !utangAllowed(totalOrZero(currentQuote()))) {
            return;
        }
        draft = draft.withPaymentMethod(method);
        publish();
    }

    // ---- Steps ----

    /** Goes to the next step when the current one is complete. */
    public void next() {
        if (!editable()) {
            return;
        }
        NewOrderState current = state.getValue();
        if (current == null || current.getStatus() != NewOrderState.Status.READY || !current.canNext()) {
            return;
        }
        if (step == OrderStep.WHAT) {
            step = OrderStep.HOW;
        } else if (step == OrderStep.HOW) {
            step = OrderStep.PAY;
        }
        publish();
    }

    /**
     * Goes back one step.
     *
     * @return false when already on the first step, so the screen should be left
     */
    public boolean back() {
        if (!editable()) {
            return true;
        }
        if (step == OrderStep.WHAT) {
            return false;
        }
        step = step == OrderStep.PAY ? OrderStep.HOW : OrderStep.WHAT;
        publish();
        return true;
    }

    /** Hides the note about items a reorder left out. */
    public void dismissReorderNote() {
        dropped = List.of();
        publish();
    }

    // ---- Placing ----

    /**
     * Places the order after the buyer confirmed. GCash and Maya first ask the screen to open the
     * demo pay sheet; {@link #onDemoPaid()} then continues. Offline, nothing is sent.
     */
    public void confirmPlace() {
        NewOrderState current = state.getValue();
        if (current == null || !current.canPlace()) {
            return;
        }
        if (!networkStatus.isOnline()) {
            online = false;
            publish();
            messages.setValue(new ConsumableEvent<>(NewOrderMessage.NEEDS_INTERNET));
            return;
        }
        PaymentMethod method = draft.getPaymentMethod();
        if (method.isDemo()) {
            PriceBreakdown quote = Objects.requireNonNull(current.getQuote(), "quote");
            demoRequests.setValue(new ConsumableEvent<>(new DemoPayRequest(method, quote.getTotalCentavos())));
        } else {
            submit();
        }
    }

    /** Continues placing the order once the demo pay sheet reported success. */
    public void onDemoPaid() {
        NewOrderState current = state.getValue();
        if (current == null || !current.canPlace()) {
            return;
        }
        submit();
    }

    private void submit() {
        if (catalog == null || settings == null || profile == null) {
            return;
        }
        OrderDraft toPlace = draft.getFulfilment() == Fulfilment.PICKUP ? draft.withSlot(null) : draft;
        Order order;
        try {
            order = placementBuilder.build(toPlace, catalog, settings, customerOrPlaceholder(), profile);
        } catch (OrderDraftException e) {
            handleBuildFailure(e);
            return;
        } catch (CreditRefusedException e) {
            messages.setValue(new ConsumableEvent<>(NewOrderMessage.CREDIT_REFUSED));
            publish();
            return;
        } catch (NotOfferedException e) {
            messages.setValue(new ConsumableEvent<>(NewOrderMessage.ORDER_CHANGED));
            step = OrderStep.WHAT;
            publish();
            return;
        }
        placing = true;
        publish();
        orderRepository.placeOrder(order, result -> {
            placing = false;
            if (result.isSuccess()) {
                done = true;
                publish();
                placed.setValue(new ConsumableEvent<>(Objects.requireNonNull(result.getValue(), "order")));
            } else {
                AppError error = Objects.requireNonNull(result.getError(), "error");
                NewOrderMessage message = error.getKind() == AppError.Kind.NETWORK
                        ? NewOrderMessage.NEEDS_INTERNET : NewOrderMessage.PLACE_FAILED;
                publish();
                messages.setValue(new ConsumableEvent<>(message));
            }
        });
    }

    private void handleBuildFailure(OrderDraftException e) {
        switch (e.getReason()) {
            case SLOT_UNAVAILABLE:
            case MISSING_SLOT:
                draft = draft.withSlot(null);
                step = OrderStep.HOW;
                messages.setValue(new ConsumableEvent<>(NewOrderMessage.SLOT_TAKEN));
                break;
            case MISSING_ADDRESS:
                step = OrderStep.HOW;
                messages.setValue(new ConsumableEvent<>(NewOrderMessage.ORDER_CHANGED));
                break;
            default:
                step = OrderStep.WHAT;
                messages.setValue(new ConsumableEvent<>(NewOrderMessage.ORDER_CHANGED));
                break;
        }
        publish();
    }

    // ---- Sources ----

    private void bindSources() {
        uid = authRepository.currentUid();
        if (uid == null) {
            loadError = AppError.of(AppError.Kind.NOT_SIGNED_IN, "Not signed in");
            publish();
            return;
        }
        watch(catalogRepository.observeCatalog(), catalogObserver);
        watch(stationRepository.observeSettings(), settingsObserver);
        watch(userRepository.observeProfile(uid), profileObserver);
        watch(addressRepository.observeAddresses(uid), addressObserver);
        watch(customerRepository.observeCustomer(uid), customerObserver);
        if (reorderOrderId != null && !reorderApplied) {
            reorderSource = orderRepository.observeOrder(reorderOrderId);
            reorderSource.observeForever(reorderObserver);
        }
        publish();
    }

    private <T> void watch(LiveData<T> source, Observer<T> observer) {
        Watch<T> watch = new Watch<>(source, observer);
        watches.add(watch);
        watch.start();
    }

    private void unbindSources() {
        for (Watch<?> watch : watches) {
            watch.stop();
        }
        watches.clear();
        if (reorderSource != null) {
            reorderSource.removeObserver(reorderObserver);
            reorderSource = null;
        }
    }

    @Override
    protected void onCleared() {
        networkStatus.removeOnlineListener(onlineListener);
        unbindSources();
    }

    private void onCatalog(Result<Catalog> result) {
        if (result.isSuccess()) {
            catalog = Objects.requireNonNull(result.getValue(), "catalog");
            clearLoadError();
        } else {
            loadError = result.getError();
        }
        publish();
    }

    private void onSettings(Result<StationSettings> result) {
        if (result.isSuccess()) {
            settings = Objects.requireNonNull(result.getValue(), "settings");
            clearLoadError();
        } else {
            loadError = result.getError();
        }
        publish();
    }

    private void onProfile(Result<UserProfile> result) {
        if (result.isSuccess()) {
            profile = Objects.requireNonNull(result.getValue(), "profile");
            clearLoadError();
        } else {
            loadError = result.getError();
        }
        publish();
    }

    private void onAddresses(Result<List<Address>> result) {
        addresses = result.isSuccess() ? List.copyOf(Objects.requireNonNull(result.getValue(), "addresses"))
                : List.of();
        publish();
    }

    private void onCustomer(Result<Customer> result) {
        customer = result.isSuccess() ? result.getValue() : null;
        publish();
    }

    private void onReorderSource(Result<Order> result) {
        if (reorderApplied) {
            return;
        }
        if (result.isSuccess() && result.getValue() != null) {
            reorderOrder = result.getValue();
        } else {
            reorderApplied = true;
            messages.setValue(new ConsumableEvent<>(NewOrderMessage.REORDER_UNAVAILABLE));
        }
        publish();
    }

    private void onOnlineChanged(boolean value) {
        online = value;
        publish();
    }

    private void clearLoadError() {
        if (catalog != null && settings != null && profile != null) {
            loadError = null;
        }
    }

    // ---- State ----

    private void publish() {
        if (!started) {
            return;
        }
        if (loadError != null) {
            state.setValue(new NewOrderState.Builder().status(NewOrderState.Status.ERROR)
                    .error(loadError).online(online).build());
            return;
        }
        if (catalog == null || settings == null || profile == null) {
            state.setValue(new NewOrderState.Builder().status(NewOrderState.Status.LOADING)
                    .online(online).build());
            return;
        }
        applyReorderIfReady();
        state.setValue(compute());
    }

    private void applyReorderIfReady() {
        if (reorderOrder == null || reorderApplied) {
            return;
        }
        reorderApplied = true;
        ReorderResult result = reorderBuilder.build(reorderOrder, catalog);
        dropped = result.getDropped();
        draft = result.getDraft();
        reorderOrder = null;
        if (!result.hasItems()) {
            step = OrderStep.WHAT;
            return;
        }
        boolean needsSlot = draft.getFulfilment() != Fulfilment.PICKUP;
        step = needsSlot ? OrderStep.HOW : OrderStep.PAY;
    }

    private NewOrderState compute() {
        Instant now = clock.instant();
        Fees fees = Fees.from(settings);
        LocalDate today = SlotRules.today(now);

        if (draft.getAddress() == null && !addresses.isEmpty()) {
            draft = draft.withAddress(defaultAddress());
        }
        int maxBorrow = OrderDraftPricer.gallonContainerCount(draft, catalog);
        if (draft.getBorrowedGallons() > maxBorrow) {
            draft = draft.withBorrowedGallons(maxBorrow);
        }

        PriceBreakdown quote = null;
        DraftIssue issue = null;
        try {
            quote = pricer.quote(draft, catalog, fees);
        } catch (OrderDraftException e) {
            issue = issueFor(e.getReason());
        } catch (NotOfferedException e) {
            issue = DraftIssue.NOT_OFFERED;
        }

        List<LocalDate> dates = SlotRules.datesWithSlots(settings, now);
        LocalDate shownDate = chooseDate(dates);
        List<SlotOption> slots = shownDate == null ? List.of() : SlotRules.offeredSlots(settings, shownDate, now);
        SlotOption slot = draft.getSlot();
        if (slot != null && SlotRules.availability(settings, slot, now) != SlotRules.Availability.AVAILABLE) {
            draft = draft.withSlot(null);
            slot = null;
        }

        long total = totalOrZero(quote);
        if (draft.getPaymentMethod() == PaymentMethod.UTANG && !utangAllowed(total)) {
            draft = draft.withPaymentMethod(PaymentMethod.CASH);
        }
        List<OrderPayOption> payOptions = payOptions(total);

        if (step != OrderStep.WHAT && quote == null) {
            step = OrderStep.WHAT;
        }
        boolean howComplete = quote != null && howComplete(slot);
        if (step == OrderStep.PAY && !howComplete) {
            step = OrderStep.HOW;
        }
        boolean canNext = step == OrderStep.WHAT ? quote != null
                : step == OrderStep.HOW && howComplete;
        boolean canPlace = step == OrderStep.PAY && howComplete && online && !placing && !done;

        return new NewOrderState.Builder()
                .status(NewOrderState.Status.READY)
                .step(step)
                .draft(draft)
                .online(online)
                .placing(placing)
                .items(OrderItemRows.sizeRows(catalog, draft), OrderItemRows.typeOptions(catalog, draft),
                        OrderItemRows.addonRows(catalog, draft))
                .quote(quote, issue)
                .fees(fees)
                .addresses(addresses, draft.getAddress())
                .slots(today, dates, shownDate, slots, slot)
                .maxBorrow(maxBorrow)
                .payOptions(payOptions)
                .actions(canNext, canPlace)
                .dropped(dropped)
                .build();
    }

    private boolean howComplete(@Nullable SlotOption slot) {
        if (draft.getFulfilment() == Fulfilment.PICKUP) {
            return true;
        }
        return draft.getAddress() != null && slot != null;
    }

    @Nullable
    private LocalDate chooseDate(List<LocalDate> dates) {
        SlotOption slot = draft.getSlot();
        if (slot != null) {
            selectedDate = slot.getDate();
        }
        if (selectedDate == null || !dates.contains(selectedDate)) {
            selectedDate = dates.isEmpty() ? null : dates.get(0);
        }
        return selectedDate;
    }

    private Address defaultAddress() {
        for (Address address : addresses) {
            if (address.isDefault()) {
                return address;
            }
        }
        return addresses.get(0);
    }

    private List<OrderPayOption> payOptions(long total) {
        PaymentMethod chosen = draft.getPaymentMethod();
        List<OrderPayOption> options = new ArrayList<>();
        options.add(new OrderPayOption(PaymentMethod.CASH, chosen == PaymentMethod.CASH, true, 0L, 0L));
        options.add(new OrderPayOption(PaymentMethod.GCASH, chosen == PaymentMethod.GCASH, true, 0L, 0L));
        options.add(new OrderPayOption(PaymentMethod.MAYA, chosen == PaymentMethod.MAYA, true, 0L, 0L));
        Customer buyer = customer;
        if (buyer != null && buyer.isCreditEnabled()) {
            CreditCheck check = CreditCheck.evaluate(buyer, total);
            options.add(new OrderPayOption(PaymentMethod.UTANG, chosen == PaymentMethod.UTANG,
                    check.isAllowed(), check.getOverLimitByCentavos(), buyer.availableCredit()));
        }
        return options;
    }

    private boolean utangAllowed(long total) {
        Customer buyer = customer;
        return buyer != null && CreditCheck.evaluate(buyer, total).isAllowed();
    }

    @Nullable
    private PriceBreakdown currentQuote() {
        NewOrderState current = state.getValue();
        return current == null ? null : current.getQuote();
    }

    private static long totalOrZero(@Nullable PriceBreakdown quote) {
        return quote == null ? 0L : quote.getTotalCentavos();
    }

    private Customer customerOrPlaceholder() {
        Customer existing = customer;
        if (existing != null) {
            return existing;
        }
        String name = profile.getFullName().trim().isEmpty() ? FALLBACK_CUSTOMER_NAME : profile.getFullName();
        return Customer.of(profile.getUid(), name, profile.getMobile(), false, 0L, 0L, 0L, 0, clock.instant());
    }

    @Nullable
    private static DraftIssue issueFor(OrderDraftException.Reason reason) {
        switch (reason) {
            case TOO_MANY_LINES:
                return DraftIssue.TOO_MANY_LINES;
            case MISSING_WATER_TYPE:
                return DraftIssue.MISSING_WATER_TYPE;
            default:
                return null;
        }
    }

    /** The order can be changed until it is being sent or has been sent. */
    private boolean editable() {
        return !placing && !done;
    }

    private static int clamp(int quantity) {
        return Math.max(0, Math.min(MAX_PER_LINE, quantity));
    }

    /** A source and the observer attached to it, so both can be detached together. */
    private static final class Watch<T> {
        private final LiveData<T> source;
        private final Observer<T> observer;

        Watch(LiveData<T> source, Observer<T> observer) {
            this.source = source;
            this.observer = observer;
        }

        void start() {
            source.observeForever(observer);
        }

        void stop() {
            source.removeObserver(observer);
        }
    }
}
