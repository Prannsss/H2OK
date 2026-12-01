package com.h2ok.prannsss.app.ui.owner.sales;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.domain.text.TextNormalizer;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;

/**
 * State and actions of one sale's receipt: the receipt to show, and voiding the sale. The receipt
 * follows the order live, so it turns into a VOIDED receipt as soon as the void is saved.
 */
@HiltViewModel
public class SaleReceiptViewModel extends ViewModel {

    /** Navigation argument that holds the order id. */
    public static final String ARG_ORDER_ID = "orderId";
    /** Navigation argument that tells the receipt was opened right after a sale. */
    public static final String ARG_FROM_COUNTER = "fromCounter";
    /** Longest accepted void note. */
    public static final int MAX_NOTE_LENGTH = 200;

    private final OrderRepository orders;
    private final String orderId;
    private final boolean fromCounter;
    private final MutableLiveData<Integer> attempt = new MutableLiveData<>(0);
    private final MediatorLiveData<UiState<ReceiptModel>> receipt = new MediatorLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<ConsumableEvent<Boolean>> voidSaved = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<SalesMessage>> messages =
            new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<SalesMessage>> voidFailures =
            new MutableLiveData<>();

    @Nullable
    private Result<Order> latestOrder;
    @Nullable
    private Result<StationSettings> latestStation;
    @Nullable
    private Order currentOrder;

    /**
     * Creates the view model and starts following the order and the station settings.
     *
     * @param state holds the order id and whether the receipt follows a sale at the counter
     * @param orders where the order lives
     * @param station where the station name and phone live
     */
    @Inject
    public SaleReceiptViewModel(@NonNull SavedStateHandle state, @NonNull OrderRepository orders,
            @NonNull StationRepository station) {
        Objects.requireNonNull(state, "state");
        this.orders = Objects.requireNonNull(orders, "orders");
        String id = state.get(ARG_ORDER_ID);
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("The receipt needs the argument " + ARG_ORDER_ID);
        }
        this.orderId = id;
        Boolean counter = state.get(ARG_FROM_COUNTER);
        this.fromCounter = counter != null && counter;
        receipt.setValue(UiState.loading(null));
        LiveData<Result<Order>> orderSource = Transformations.switchMap(attempt,
                ignored -> orders.observeOrder(orderId));
        receipt.addSource(orderSource, result -> {
            latestOrder = result;
            publish();
        });
        receipt.addSource(Objects.requireNonNull(station, "station").observeSettings(), result -> {
            latestStation = result;
            publish();
        });
    }

    /**
     * Returns the receipt state: loading, the receipt, or an error such as NOT_FOUND.
     *
     * @return live state
     */
    @NonNull
    public LiveData<UiState<ReceiptModel>> getReceipt() {
        return receipt;
    }

    /**
     * Tells whether the receipt was opened right after a sale at the counter. Then it offers a new
     * sale; otherwise it offers voiding.
     *
     * @return true when opened from the counter
     */
    public boolean isFromCounter() {
        return fromCounter;
    }

    /**
     * Tells whether a void is being saved.
     *
     * @return live flag
     */
    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /**
     * Fires once when the sale has been voided, so the void sheet can close.
     *
     * @return live event
     */
    @NonNull
    public LiveData<ConsumableEvent<Boolean>> getVoidSaved() {
        return voidSaved;
    }

    /**
     * Messages for the receipt screen, such as "Sale voided".
     *
     * @return live events
     */
    @NonNull
    public LiveData<ConsumableEvent<SalesMessage>> getMessages() {
        return messages;
    }

    /**
     * Messages for the void sheet when saving fails.
     *
     * @return live events
     */
    @NonNull
    public LiveData<ConsumableEvent<SalesMessage>> getVoidFailures() {
        return voidFailures;
    }

    /** Loads the order again after an error. */
    public void retry() {
        receipt.setValue(UiState.loading(null));
        Integer current = attempt.getValue();
        attempt.setValue(current == null ? 1 : current + 1);
    }

    /**
     * Checks a void request without saving it.
     *
     * @param reason the chosen reason, null when none
     * @param note the typed note, may be null
     * @return what is wrong, empty when the request is fine
     */
    @NonNull
    public Set<VoidInputError> validateVoid(@Nullable VoidReason reason, @Nullable String note) {
        Set<VoidInputError> errors = EnumSet.noneOf(VoidInputError.class);
        if (currentOrder == null || currentOrder.getStatus() != OrderStatus.COMPLETED) {
            errors.add(VoidInputError.NOT_VOIDABLE);
        }
        String trimmed = note == null ? "" : TextNormalizer.singleLine(note);
        if (reason == null) {
            errors.add(VoidInputError.REASON_REQUIRED);
        } else if (reason.requiresNote() && trimmed.isEmpty()) {
            errors.add(VoidInputError.NOTE_REQUIRED);
        }
        if (trimmed.length() > MAX_NOTE_LENGTH) {
            errors.add(VoidInputError.NOTE_TOO_LONG);
        }
        return errors;
    }

    /**
     * Voids the sale when the request is valid. The caller asks "Are you sure?" first.
     *
     * @param reason the chosen reason, null when none
     * @param note the typed note, may be null
     * @return what is wrong, empty when the void was started
     */
    @NonNull
    public Set<VoidInputError> voidSale(@Nullable VoidReason reason, @Nullable String note) {
        Set<VoidInputError> errors = validateVoid(reason, note);
        if (!errors.isEmpty() || Boolean.TRUE.equals(saving.getValue())) {
            return errors;
        }
        String trimmed = note == null ? "" : TextNormalizer.singleLine(note);
        saving.setValue(true);
        orders.voidSale(currentOrder, Objects.requireNonNull(reason), trimmed.isEmpty() ? null
                : trimmed, result -> {
                    saving.setValue(false);
                    if (result.isSuccess()) {
                        voidSaved.setValue(new ConsumableEvent<>(true));
                        messages.setValue(new ConsumableEvent<>(SalesMessage.SALE_VOIDED));
                    } else {
                        voidFailures.setValue(new ConsumableEvent<>(SalesMessage.VOID_FAILED));
                    }
                });
        return errors;
    }

    private void publish() {
        Result<Order> result = latestOrder;
        if (result == null) {
            return;
        }
        if (!result.isSuccess()) {
            currentOrder = null;
            receipt.setValue(UiState.error(result.getError(), null));
            return;
        }
        Order order = Objects.requireNonNull(result.getValue());
        currentOrder = order;
        String name = "";
        String phone = "";
        if (latestStation != null && latestStation.isSuccess()) {
            StationSettings settings = Objects.requireNonNull(latestStation.getValue());
            name = settings.getName();
            PhoneNumber number = settings.getPhone();
            phone = number == null ? "" : number.display();
        }
        receipt.setValue(UiState.success(ReceiptModel.from(order, name, phone)));
    }
}
