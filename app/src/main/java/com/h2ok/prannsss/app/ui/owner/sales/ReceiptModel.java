package com.h2ok.prannsss.app.ui.owner.sales;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.VoidReason;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Everything a receipt shows, ready to draw: the station, the order number, the lines, how it was
 * paid and whether it was voided. Immutable; made from an {@link Order} by {@link #from}.
 */
public final class ReceiptModel {

    private final String orderId;
    private final String stationName;
    private final String stationPhone;
    private final String numberText;
    private final boolean numberPending;
    private final Instant createdAt;
    private final List<ReceiptLineModel> lines;
    private final long subtotalCentavos;
    private final long totalCentavos;
    private final long depositCentavos;
    private final int borrowedGallons;
    private final PaymentMethod paymentMethod;
    private final Long cashReceivedCentavos;
    private final Long changeCentavos;
    private final String paymentRef;
    private final boolean demoPayment;
    private final String customerName;
    private final boolean voided;
    private final VoidReason voidReason;
    private final String voidNote;
    private final boolean voidable;

    private ReceiptModel(Order order, String stationName, String stationPhone) {
        this.orderId = order.getId();
        this.stationName = stationName;
        this.stationPhone = stationPhone;
        this.numberText = order.getNumber().getValue();
        this.numberPending = order.isNumberPending();
        this.createdAt = order.getCreatedAt();
        List<ReceiptLineModel> copy = new ArrayList<>();
        for (OrderLine line : order.getLines()) {
            copy.add(ReceiptLineModel.from(line));
        }
        this.lines = List.copyOf(copy);
        this.subtotalCentavos = order.getSubtotalCentavos();
        this.totalCentavos = order.getTotalCentavos();
        this.depositCentavos = order.getDepositCentavos();
        this.borrowedGallons = order.getBorrowedGallons();
        this.paymentMethod = order.getPaymentMethod();
        this.cashReceivedCentavos = order.getCashReceivedCentavos();
        this.changeCentavos = order.getChangeCentavos();
        this.paymentRef = order.getPaymentRef();
        this.demoPayment = order.isDemoPayment();
        this.customerName = order.getCustomerName();
        this.voided = order.getStatus() == OrderStatus.VOIDED;
        this.voidReason = order.getVoidReason();
        this.voidNote = order.getVoidNote();
        this.voidable = order.getStatus() == OrderStatus.COMPLETED;
    }

    /**
     * Makes the receipt of an order.
     *
     * @param order the order
     * @param stationName the station name printed on top, may be empty
     * @param stationPhone the station phone as shown, may be empty
     * @return the receipt
     */
    @NonNull
    public static ReceiptModel from(@NonNull Order order, @NonNull String stationName,
            @NonNull String stationPhone) {
        return new ReceiptModel(Objects.requireNonNull(order, "order"),
                Objects.requireNonNull(stationName, "stationName"),
                Objects.requireNonNull(stationPhone, "stationPhone"));
    }

    /**
     * Returns the order id.
     *
     * @return the id
     */
    @NonNull
    public String getOrderId() {
        return orderId;
    }

    /**
     * Returns the station name.
     *
     * @return the name, may be empty
     */
    @NonNull
    public String getStationName() {
        return stationName;
    }

    /**
     * Returns the station phone as shown.
     *
     * @return the phone, may be empty
     */
    @NonNull
    public String getStationPhone() {
        return stationPhone;
    }

    /**
     * Returns the order number text, such as {@code WR-0042} or a pending {@code OFF-} number.
     *
     * @return the number
     */
    @NonNull
    public String getNumberText() {
        return numberText;
    }

    /**
     * Tells whether the order is still waiting for its real number.
     *
     * @return true while the number is pending
     */
    public boolean isNumberPending() {
        return numberPending;
    }

    /**
     * Returns when the sale was made.
     *
     * @return the moment
     */
    @NonNull
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns the receipt lines.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<ReceiptLineModel> getLines() {
        return lines;
    }

    /**
     * Returns the subtotal.
     *
     * @return centavos
     */
    public long getSubtotalCentavos() {
        return subtotalCentavos;
    }

    /**
     * Returns the deposit charged for borrowed station gallons.
     *
     * @return centavos, zero when no gallons were borrowed
     */
    public long getDepositCentavos() {
        return depositCentavos;
    }

    /**
     * Returns the station gallons lent with this sale.
     *
     * @return gallons, zero when none
     */
    public int getBorrowedGallons() {
        return borrowedGallons;
    }

    /**
     * Returns the total.
     *
     * @return centavos
     */
    public long getTotalCentavos() {
        return totalCentavos;
    }

    /**
     * Returns how the sale was paid.
     *
     * @return the method
     */
    @NonNull
    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    /**
     * Returns the cash the customer handed over.
     *
     * @return centavos, or null when the sale was not paid in cash
     */
    @Nullable
    public Long getCashReceivedCentavos() {
        return cashReceivedCentavos;
    }

    /**
     * Returns the change given back.
     *
     * @return centavos, or null when the sale was not paid in cash
     */
    @Nullable
    public Long getChangeCentavos() {
        return changeCentavos;
    }

    /**
     * Returns the payment reference of an e-wallet sale.
     *
     * @return the reference, or null
     */
    @Nullable
    public String getPaymentRef() {
        return paymentRef;
    }

    /**
     * Tells whether the payment was a demo e-wallet payment.
     *
     * @return true for demo GCash and Maya
     */
    public boolean isDemoPayment() {
        return demoPayment;
    }

    /**
     * Returns the customer of an utang sale.
     *
     * @return the name, or null
     */
    @Nullable
    public String getCustomerName() {
        return customerName;
    }

    /**
     * Tells whether the sale was voided.
     *
     * @return true when voided
     */
    public boolean isVoided() {
        return voided;
    }

    /**
     * Returns why the sale was voided.
     *
     * @return the reason, or null when not voided
     */
    @Nullable
    public VoidReason getVoidReason() {
        return voidReason;
    }

    /**
     * Returns the note written when voiding.
     *
     * @return the note, or null
     */
    @Nullable
    public String getVoidNote() {
        return voidNote;
    }

    /**
     * Tells whether the sale can still be voided: only completed sales can.
     *
     * @return true for a completed sale
     */
    public boolean isVoidable() {
        return voidable;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ReceiptModel)) {
            return false;
        }
        ReceiptModel other = (ReceiptModel) o;
        return numberPending == other.numberPending && subtotalCentavos == other.subtotalCentavos
                && totalCentavos == other.totalCentavos && depositCentavos == other.depositCentavos
                && borrowedGallons == other.borrowedGallons && demoPayment == other.demoPayment
                && voided == other.voided && voidable == other.voidable
                && orderId.equals(other.orderId) && stationName.equals(other.stationName)
                && stationPhone.equals(other.stationPhone) && numberText.equals(other.numberText)
                && createdAt.equals(other.createdAt) && lines.equals(other.lines)
                && paymentMethod == other.paymentMethod
                && Objects.equals(cashReceivedCentavos, other.cashReceivedCentavos)
                && Objects.equals(changeCentavos, other.changeCentavos)
                && Objects.equals(paymentRef, other.paymentRef)
                && Objects.equals(customerName, other.customerName)
                && voidReason == other.voidReason && Objects.equals(voidNote, other.voidNote);
    }

    @Override
    public int hashCode() {
        return Objects.hash(orderId, stationName, stationPhone, numberText, numberPending,
                createdAt, lines, subtotalCentavos, totalCentavos, depositCentavos, borrowedGallons, paymentMethod,
                cashReceivedCentavos, changeCentavos, paymentRef, demoPayment, customerName,
                voided, voidReason, voidNote, voidable);
    }

    @NonNull
    @Override
    public String toString() {
        return "ReceiptModel{" + numberText + ", total=" + totalCentavos + ", "
                + paymentMethod + (voided ? ", VOIDED" : "") + '}';
    }
}
