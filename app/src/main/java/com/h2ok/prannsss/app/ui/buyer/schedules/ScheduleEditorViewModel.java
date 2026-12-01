package com.h2ok.prannsss.app.ui.buyer.schedules;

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
import com.h2ok.prannsss.app.data.repo.ScheduleRepository;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.NotOfferedException;
import com.h2ok.prannsss.app.domain.PriceBreakdown;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Customer;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.order.OrderDraft;
import com.h2ok.prannsss.app.domain.order.OrderDraftException;
import com.h2ok.prannsss.app.domain.order.OrderDraftPricer;
import com.h2ok.prannsss.app.domain.order.SlotRules;
import com.h2ok.prannsss.app.domain.schedule.Schedule;
import com.h2ok.prannsss.app.domain.schedule.ScheduleDraft;
import com.h2ok.prannsss.app.domain.schedule.ScheduleDraftError;
import com.h2ok.prannsss.app.domain.schedule.ScheduleDraftException;
import com.h2ok.prannsss.app.ui.buyer.order.DraftIssue;
import com.h2ok.prannsss.app.ui.buyer.order.NewOrderViewModel;
import com.h2ok.prannsss.app.ui.buyer.order.OrderItemRows;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * State and actions of the schedule editor: the items, how it reaches the buyer, the address, time
 * window, weekdays, start date and payment, the price of one delivery, and saving. The screen only
 * draws {@link ScheduleEditorState} and forwards events.
 */
@HiltViewModel
public class ScheduleEditorViewModel extends ViewModel {

    /** Navigation argument: the id of the schedule to edit; missing or null for a new one. */
    public static final String ARG_SCHEDULE_ID = "scheduleId";

    private static final String FALLBACK_CUSTOMER_NAME = "Customer";

    private final ScheduleRepository scheduleRepository;
    private final CatalogRepository catalogRepository;
    private final StationRepository stationRepository;
    private final AuthRepository authRepository;
    private final UserRepository userRepository;
    private final AddressRepository addressRepository;
    private final CustomerRepository customerRepository;
    private final NetworkStatus networkStatus;
    private final OrderDraftPricer pricer;
    private final Clock clock;

    private final MutableLiveData<ScheduleEditorState> state = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<ScheduleEditorMessage>> messages = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<Schedule>> saved = new MutableLiveData<>();

    private final Observer<Result<Catalog>> catalogObserver = this::onCatalog;
    private final Observer<Result<StationSettings>> settingsObserver = this::onSettings;
    private final Observer<Result<UserProfile>> profileObserver = this::onProfile;
    private final Observer<Result<List<Address>>> addressObserver = this::onAddresses;
    private final Observer<Result<Customer>> customerObserver = this::onCustomer;
    private final Observer<Result<List<Schedule>>> scheduleObserver = this::onSchedules;

    private final List<Watch<?>> watches = new ArrayList<>();

    private boolean started;
    @Nullable
    private String scheduleId;
    private String uid;

    private Catalog catalog;
    private StationSettings settings;
    private UserProfile profile;
    private List<Address> addresses = List.of();
    private boolean addressesLoaded;
    @Nullable
    private Customer customer;
    private boolean customerLoaded;
    private boolean baseLoaded;
    @Nullable
    private AppError loadError;

    private ScheduleDraft draft = ScheduleDraft.empty();
    @Nullable
    private ScheduleDraft initialDraft;
    private boolean defaultsApplied;
    private boolean showErrors;
    private boolean saving;
    private boolean done;

    /**
     * Creates the view model. Nothing is read until {@link #start(String)}.
     *
     * @param scheduleRepository the schedule store
     * @param catalogRepository the offered sizes, water types and add-ons
     * @param stationRepository the station's fees and time windows
     * @param authRepository tells who is signed in
     * @param userRepository the buyer's profile
     * @param addressRepository the buyer's saved addresses
     * @param customerRepository the buyer's customer record (utang)
     * @param networkStatus saving needs a connection
     * @param pricer prices the preview
     * @param clock tells what time it is
     */
    @Inject
    public ScheduleEditorViewModel(@NonNull ScheduleRepository scheduleRepository,
            @NonNull CatalogRepository catalogRepository, @NonNull StationRepository stationRepository,
            @NonNull AuthRepository authRepository, @NonNull UserRepository userRepository,
            @NonNull AddressRepository addressRepository, @NonNull CustomerRepository customerRepository,
            @NonNull NetworkStatus networkStatus, @NonNull OrderDraftPricer pricer, @NonNull Clock clock) {
        this.scheduleRepository = Objects.requireNonNull(scheduleRepository, "scheduleRepository");
        this.catalogRepository = Objects.requireNonNull(catalogRepository, "catalogRepository");
        this.stationRepository = Objects.requireNonNull(stationRepository, "stationRepository");
        this.authRepository = Objects.requireNonNull(authRepository, "authRepository");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository");
        this.addressRepository = Objects.requireNonNull(addressRepository, "addressRepository");
        this.customerRepository = Objects.requireNonNull(customerRepository, "customerRepository");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.pricer = Objects.requireNonNull(pricer, "pricer");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Starts loading. Later calls are ignored, so a rotation keeps the draft.
     *
     * @param id the id of the schedule to edit, or null to set up a new one
     */
    public void start(@Nullable String id) {
        if (started) {
            return;
        }
        started = true;
        this.scheduleId = id == null || id.isBlank() || Schedule.NEW_ID.equals(id) ? null : id;
        this.baseLoaded = scheduleId == null;
        bindSources();
    }

    /** Returns the screen state; nothing is emitted before {@link #start(String)}. */
    @NonNull
    public LiveData<ScheduleEditorState> getState() {
        return state;
    }

    /** Returns one-shot notes for a Snackbar. */
    @NonNull
    public LiveData<ConsumableEvent<ScheduleEditorMessage>> getMessages() {
        return messages;
    }

    /** Returns the saved schedule once it was saved, once. */
    @NonNull
    public LiveData<ConsumableEvent<Schedule>> getSaved() {
        return saved;
    }

    /** Returns true while leaving the screen would throw away changes. */
    public boolean isDirty() {
        return !done && initialDraft != null && !draft.equals(initialDraft);
    }

    /** Tries loading again after an error. */
    public void retry() {
        if (!started) {
            return;
        }
        unbindSources();
        loadError = null;
        baseLoaded = scheduleId == null;
        bindSources();
    }

    // ---- Items ----

    /**
     * Sets how many of a container size to deliver. The first size picks a water type.
     *
     * @param sizeId the size id
     * @param quantity 0 to {@link NewOrderViewModel#MAX_PER_LINE}; other values are clamped
     */
    public void setSizeQuantity(@NonNull String sizeId, int quantity) {
        Objects.requireNonNull(sizeId, "sizeId");
        if (!editable() || catalog == null) {
            return;
        }
        int clamped = clamp(quantity);
        String typeId = draft.getWaterTypeId();
        if (clamped > 0 && typeId != null && !catalog.isOffered(sizeId, typeId)) {
            return;
        }
        ScheduleDraft next = draft;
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
        Objects.requireNonNull(typeId, "typeId");
        if (!editable() || catalog == null || catalog.findWaterType(typeId).isEmpty()
                || !OrderItemRows.fitsChosenSizes(catalog, itemsDraft(), typeId)) {
            return;
        }
        draft = draft.withWaterType(typeId);
        publish();
    }

    /**
     * Sets how many of an add-on to deliver.
     *
     * @param addonId the add-on id
     * @param quantity 0 to {@link NewOrderViewModel#MAX_PER_LINE}; other values are clamped
     */
    public void setAddonQuantity(@NonNull String addonId, int quantity) {
        Objects.requireNonNull(addonId, "addonId");
        if (!editable() || catalog == null || catalog.findAddon(addonId).isEmpty()) {
            return;
        }
        draft = draft.withAddonQuantity(addonId, clamp(quantity));
        publish();
    }

    // ---- How, where, when ----

    /**
     * Chooses delivery or fetch and refill. Pickup is not allowed on a schedule.
     *
     * @param fulfilment delivery or fetch and refill
     */
    public void selectFulfilment(@NonNull Fulfilment fulfilment) {
        Objects.requireNonNull(fulfilment, "fulfilment");
        if (!editable() || fulfilment == Fulfilment.PICKUP) {
            return;
        }
        draft = draft.withFulfilment(fulfilment);
        publish();
    }

    /**
     * Chooses the address.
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
     * Chooses the time window.
     *
     * @param slot one of the station's windows
     */
    public void selectSlot(@NonNull DeliverySlot slot) {
        if (!editable()) {
            return;
        }
        draft = draft.withSlot(Objects.requireNonNull(slot, "slot"));
        publish();
    }

    /**
     * Turns a weekday on or off.
     *
     * @param day the weekday
     * @param selected true to deliver on that day
     */
    public void setDay(@NonNull DayOfWeek day, boolean selected) {
        if (!editable()) {
            return;
        }
        draft = draft.withDay(Objects.requireNonNull(day, "day"), selected);
        publish();
    }

    /**
     * Chooses weekly or every other week.
     *
     * @param weeks 1 or 2
     */
    public void setIntervalWeeks(int weeks) {
        if (!editable()) {
            return;
        }
        draft = draft.withIntervalWeeks(weeks);
        publish();
    }

    /**
     * Sets the first day of the schedule.
     *
     * @param date the start date, or null to clear it
     */
    public void setStartDate(@Nullable LocalDate date) {
        if (!editable()) {
            return;
        }
        draft = draft.withStartDate(date);
        publish();
    }

    /**
     * Chooses how to pay. Utang is ignored when the buyer has no credit.
     *
     * @param method the payment method
     */
    public void selectPaymentMethod(@NonNull PaymentMethod method) {
        Objects.requireNonNull(method, "method");
        if (!editable() || (method == PaymentMethod.UTANG && !creditOn())) {
            return;
        }
        draft = draft.withPaymentMethod(method);
        publish();
    }

    // ---- Saving ----

    /**
     * Saves the schedule. When something is wrong the problems are shown and nothing is sent;
     * offline, nothing is sent either.
     */
    public void save() {
        ScheduleEditorState current = state.getValue();
        if (current == null || current.getStatus() != ScheduleEditorState.Status.READY || !editable()) {
            return;
        }
        Instant now = clock.instant();
        LocalDate today = SlotRules.today(now);
        Schedule schedule;
        try {
            schedule = draft.toSchedule(uid, customerId(), customerName(), now, catalog, settings, today);
        } catch (ScheduleDraftException e) {
            showErrors = true;
            publish();
            messages.setValue(new ConsumableEvent<>(ScheduleEditorMessage.CHECK_FIELDS));
            return;
        }
        if (!networkStatus.isOnline()) {
            messages.setValue(new ConsumableEvent<>(ScheduleEditorMessage.NEEDS_INTERNET));
            return;
        }
        saving = true;
        publish();
        scheduleRepository.save(schedule, result -> {
            saving = false;
            if (result.isSuccess()) {
                done = true;
                publish();
                saved.setValue(new ConsumableEvent<>(Objects.requireNonNull(result.getValue(), "schedule")));
            } else {
                AppError error = Objects.requireNonNull(result.getError(), "error");
                publish();
                messages.setValue(new ConsumableEvent<>(error.getKind() == AppError.Kind.NETWORK
                        ? ScheduleEditorMessage.NEEDS_INTERNET : ScheduleEditorMessage.SAVE_FAILED));
            }
        });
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
        if (scheduleId != null) {
            watch(scheduleRepository.observeMySchedules(uid), scheduleObserver);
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
    }

    @Override
    protected void onCleared() {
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
        addressesLoaded = true;
        publish();
    }

    private void onCustomer(Result<Customer> result) {
        customer = result.isSuccess() ? result.getValue() : null;
        customerLoaded = true;
        publish();
    }

    private void onSchedules(Result<List<Schedule>> result) {
        if (baseLoaded) {
            return;
        }
        if (!result.isSuccess()) {
            loadError = result.getError();
            publish();
            return;
        }
        for (Schedule schedule : Objects.requireNonNull(result.getValue(), "schedules")) {
            if (schedule.getId().equals(scheduleId)) {
                draft = ScheduleDraft.fromSchedule(schedule);
                baseLoaded = true;
                clearLoadError();
                publish();
                return;
            }
        }
        loadError = AppError.of(AppError.Kind.NOT_FOUND, "No schedule " + scheduleId);
        publish();
    }

    private void clearLoadError() {
        if (catalog != null && settings != null && profile != null) {
            loadError = null;
        }
    }

    // ---- State ----

    private boolean ready() {
        return catalog != null && settings != null && profile != null && addressesLoaded && customerLoaded
                && baseLoaded;
    }

    private void publish() {
        if (!started) {
            return;
        }
        if (loadError != null) {
            state.setValue(new ScheduleEditorState.Builder().status(ScheduleEditorState.Status.ERROR)
                    .error(loadError).build());
            return;
        }
        if (!ready()) {
            state.setValue(new ScheduleEditorState.Builder().status(ScheduleEditorState.Status.LOADING).build());
            return;
        }
        state.setValue(compute());
    }

    private ScheduleEditorState compute() {
        LocalDate today = SlotRules.today(clock.instant());
        applyDefaults(today);
        dropUtangWithoutCredit();
        OrderDraft items = itemsDraft();
        List<ScheduleDraftError> errors = draft.validate(catalog, settings, today);
        List<Address> choices = new ArrayList<>(addresses);
        Address chosen = draft.getAddress();
        if (chosen != null && !containsLine(choices, chosen)) {
            choices.add(0, chosen);
        }
        return new ScheduleEditorState.Builder()
                .status(ScheduleEditorState.Status.READY)
                .editing(scheduleId != null)
                .draft(draft, today)
                .items(OrderItemRows.sizeRows(catalog, items), OrderItemRows.typeOptions(catalog, items),
                        OrderItemRows.addonRows(catalog, items), issueFor(errors))
                .fees(Fees.from(settings))
                .choices(choices, settings.getSlots(), payOptions())
                .preview(preview(today))
                .errors(errors, showErrors)
                .saving(saving)
                .build();
    }

    /** Fills in the defaults of a new schedule once, then remembers the draft to tell changes. */
    private void applyDefaults(LocalDate today) {
        if (defaultsApplied) {
            return;
        }
        defaultsApplied = true;
        if (scheduleId == null) {
            draft = draft.withStartDate(today);
        }
        if (draft.getAddress() == null && !addresses.isEmpty()) {
            draft = draft.withAddress(defaultAddress());
        }
        dropUtangWithoutCredit();
        initialDraft = draft;
    }

    private void dropUtangWithoutCredit() {
        if (draft.getPaymentMethod() == PaymentMethod.UTANG && !creditOn()) {
            draft = draft.withPaymentMethod(PaymentMethod.CASH);
        }
    }

    @Nullable
    private Long preview(LocalDate today) {
        LocalDate date = draft.getStartDate() == null ? today : draft.getStartDate();
        try {
            PriceBreakdown quote = pricer.quote(draft.toOrderDraft(date), catalog, Fees.from(settings));
            return quote == null ? null : quote.getTotalCentavos();
        } catch (OrderDraftException | NotOfferedException e) {
            return null;
        }
    }

    private List<SchedulePayOption> payOptions() {
        PaymentMethod chosen = draft.getPaymentMethod();
        List<SchedulePayOption> options = new ArrayList<>();
        options.add(new SchedulePayOption(PaymentMethod.CASH, chosen == PaymentMethod.CASH));
        options.add(new SchedulePayOption(PaymentMethod.GCASH, chosen == PaymentMethod.GCASH));
        options.add(new SchedulePayOption(PaymentMethod.MAYA, chosen == PaymentMethod.MAYA));
        if (creditOn()) {
            options.add(new SchedulePayOption(PaymentMethod.UTANG, chosen == PaymentMethod.UTANG));
        }
        return options;
    }

    private boolean creditOn() {
        return customer != null && customer.isCreditEnabled();
    }

    /** The items of the draft as an order draft, for the step 1 rows and the price. */
    private OrderDraft itemsDraft() {
        LocalDate today = SlotRules.today(clock.instant());
        return draft.toOrderDraft(draft.getStartDate() == null ? today : draft.getStartDate());
    }

    private Address defaultAddress() {
        for (Address address : addresses) {
            if (address.isDefault()) {
                return address;
            }
        }
        return addresses.get(0);
    }

    private static boolean containsLine(List<Address> list, Address address) {
        for (Address candidate : list) {
            if (candidate.singleLine().equals(address.singleLine())) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static DraftIssue issueFor(List<ScheduleDraftError> errors) {
        if (errors.contains(ScheduleDraftError.TOO_MANY_LINES)) {
            return DraftIssue.TOO_MANY_LINES;
        }
        if (errors.contains(ScheduleDraftError.MISSING_WATER_TYPE)) {
            return DraftIssue.MISSING_WATER_TYPE;
        }
        if (errors.contains(ScheduleDraftError.ITEM_NOT_OFFERED)) {
            return DraftIssue.NOT_OFFERED;
        }
        return null;
    }

    private String customerId() {
        return customer != null ? customer.getId() : uid;
    }

    private String customerName() {
        if (customer != null && !customer.getName().isBlank()) {
            return customer.getName();
        }
        String name = profile.getFullName().trim();
        return name.isEmpty() ? FALLBACK_CUSTOMER_NAME : name;
    }

    /** The schedule can be changed until it is being saved or has been saved. */
    private boolean editable() {
        return !saving && !done;
    }

    private static int clamp(int quantity) {
        return Math.max(0, Math.min(NewOrderViewModel.MAX_PER_LINE, quantity));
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
