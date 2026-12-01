package com.h2ok.prannsss.app.ui.owner.orders;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.domain.order.OrderTransitions;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.domain.text.TextNormalizer;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

import javax.inject.Inject;

/**
 * State and actions of the small forms that work on one order: decline with a reason, void with a
 * reason, and the rider note (before sending the order out, or edited later). Each action checks
 * the form first and returns what is wrong; the sheet asks "Are you sure?" before it calls the
 * saving method.
 */
@HiltViewModel
public class OrderFormViewModel extends ViewModel {

    /** Navigation and fragment argument that holds the order id. */
    public static final String ARG_ORDER_ID = "orderId";
    /** Longest accepted decline or void note. */
    public static final int MAX_NOTE_LENGTH = 200;

    private final OwnerOrderActions actions;
    private final MediatorLiveData<UiState<Order>> order = new MediatorLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<ConsumableEvent<OrderNotice>> outcomes = new MutableLiveData<>();

    @Nullable
    private Order current;

    /**
     * Creates the view model and starts following the order.
     *
     * @param handle holds the order id
     * @param orders where the order lives
     * @param actions the owner's order actions
     */
    @Inject
    public OrderFormViewModel(@NonNull SavedStateHandle handle, @NonNull OrderRepository orders,
            @NonNull OwnerOrderActions actions) {
        Objects.requireNonNull(handle, "handle");
        this.actions = Objects.requireNonNull(actions, "actions");
        String id = handle.get(ARG_ORDER_ID);
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("The form needs the argument " + ARG_ORDER_ID);
        }
        order.setValue(UiState.loading(null));
        order.addSource(Objects.requireNonNull(orders, "orders").observeOrder(id), this::onOrder);
    }

    /**
     * Returns the order the form works on.
     *
     * @return live state
     */
    @NonNull
    public LiveData<UiState<Order>> getOrder() {
        return order;
    }

    /**
     * Tells whether a change is being saved.
     *
     * @return live flag
     */
    @NonNull
    public LiveData<Boolean> getSaving() {
        return saving;
    }

    /**
     * Returns the outcome of a save, once: the success message or why it failed.
     *
     * @return live events
     */
    @NonNull
    public LiveData<ConsumableEvent<OrderNotice>> getOutcomes() {
        return outcomes;
    }

    /**
     * Checks a decline without saving it.
     *
     * @param reason the chosen reason, null when none
     * @param note the typed note, may be null
     * @return what is wrong, empty when the decline is fine
     */
    @NonNull
    public Set<FormError> validateDecline(@Nullable DeclineReason reason, @Nullable String note) {
        Set<FormError> errors = reasonErrors(reason != null, reason != null && reason.requiresNote(),
                note, MAX_NOTE_LENGTH);
        if (current == null || !OrderTransitions.canMove(current, Role.OWNER, OrderStatus.DECLINED)) {
            errors.add(FormError.NOT_ALLOWED);
        }
        return errors;
    }

    /**
     * Declines the order when the form is valid. The sheet asks "Are you sure?" first.
     *
     * @param reason the chosen reason, null when none
     * @param note the typed note, may be null
     * @return what is wrong, empty when the decline was started
     */
    @NonNull
    public Set<FormError> decline(@Nullable DeclineReason reason, @Nullable String note) {
        Set<FormError> errors = validateDecline(reason, note);
        Order target = current;
        if (!errors.isEmpty() || target == null || isSaving()) {
            return errors;
        }
        save(sink -> actions.decline(target, Objects.requireNonNull(reason), trimmedOrNull(note), sink));
        return errors;
    }

    /**
     * Checks a void without saving it.
     *
     * @param reason the chosen reason, null when none
     * @param note the typed note, may be null
     * @return what is wrong, empty when the void is fine
     */
    @NonNull
    public Set<FormError> validateVoid(@Nullable VoidReason reason, @Nullable String note) {
        Set<FormError> errors = reasonErrors(reason != null, reason != null && reason.requiresNote(),
                note, MAX_NOTE_LENGTH);
        if (current == null || !OrderTransitions.canMove(current, Role.OWNER, OrderStatus.VOIDED)) {
            errors.add(FormError.NOT_ALLOWED);
        }
        return errors;
    }

    /**
     * Voids the completed order when the form is valid. The sheet asks "Are you sure?" first.
     *
     * @param reason the chosen reason, null when none
     * @param note the typed note, may be null
     * @return what is wrong, empty when the void was started
     */
    @NonNull
    public Set<FormError> voidOrder(@Nullable VoidReason reason, @Nullable String note) {
        Set<FormError> errors = validateVoid(reason, note);
        Order target = current;
        if (!errors.isEmpty() || target == null || isSaving()) {
            return errors;
        }
        save(sink -> actions.voidOrder(target, Objects.requireNonNull(reason), trimmedOrNull(note), sink));
        return errors;
    }

    /**
     * Saves the rider note of an order that is not out yet or is out for delivery. A blank note
     * clears it.
     *
     * @param note the typed note, may be null
     * @return what is wrong, empty when the save was started
     */
    @NonNull
    public Set<FormError> saveRiderNote(@Nullable String note) {
        Set<FormError> errors = noteErrors(note);
        Order target = current;
        if (target == null || !OrderTransitions.canEditRiderNote(target)) {
            errors.add(FormError.NOT_ALLOWED);
        }
        if (!errors.isEmpty() || target == null || isSaving()) {
            return errors;
        }
        String text = note == null ? "" : TextNormalizer.singleLine(note);
        save(sink -> actions.setRiderNote(target, text, sink));
        return errors;
    }

    /**
     * Sends a PREPARING delivery order out, with an optional rider note the buyer sees. A null or
     * blank note is the same as "Skip".
     *
     * @param note the typed note, may be null
     * @return what is wrong, empty when the step was started
     */
    @NonNull
    public Set<FormError> sendOut(@Nullable String note) {
        Set<FormError> errors = noteErrors(note);
        Order target = current;
        if (target == null
                || !OrderTransitions.canMove(target, Role.OWNER, OrderStatus.OUT_FOR_DELIVERY)) {
            errors.add(FormError.NOT_ALLOWED);
        }
        if (!errors.isEmpty() || target == null || isSaving()) {
            return errors;
        }
        save(sink -> actions.advance(target, OrderStatus.OUT_FOR_DELIVERY, trimmedOrNull(note), sink));
        return errors;
    }

    private void onOrder(Result<Order> result) {
        if (result.isSuccess()) {
            current = Objects.requireNonNull(result.getValue());
            order.setValue(UiState.success(current));
        } else {
            current = null;
            order.setValue(UiState.error(result.getError(), null));
        }
    }

    private boolean isSaving() {
        return Boolean.TRUE.equals(saving.getValue());
    }

    private void save(Consumer<Consumer<OrderNotice>> start) {
        saving.setValue(true);
        start.accept(notice -> {
            saving.setValue(false);
            outcomes.setValue(new ConsumableEvent<>(notice));
        });
    }

    private static Set<FormError> noteErrors(@Nullable String note) {
        Set<FormError> errors = EnumSet.noneOf(FormError.class);
        if (note != null && TextNormalizer.singleLine(note).length() > Order.MAX_RIDER_NOTE_LENGTH) {
            errors.add(FormError.NOTE_TOO_LONG);
        }
        return errors;
    }

    private static Set<FormError> reasonErrors(boolean hasReason, boolean noteRequired,
            @Nullable String note, int maxLength) {
        Set<FormError> errors = EnumSet.noneOf(FormError.class);
        String trimmed = note == null ? "" : TextNormalizer.singleLine(note);
        if (!hasReason) {
            errors.add(FormError.REASON_REQUIRED);
        } else if (noteRequired && trimmed.isEmpty()) {
            errors.add(FormError.NOTE_REQUIRED);
        }
        if (trimmed.length() > maxLength) {
            errors.add(FormError.NOTE_TOO_LONG);
        }
        return errors;
    }

    @Nullable
    private static String trimmedOrNull(@Nullable String note) {
        String trimmed = note == null ? "" : TextNormalizer.singleLine(note);
        return trimmed.isEmpty() ? null : trimmed;
    }
}
