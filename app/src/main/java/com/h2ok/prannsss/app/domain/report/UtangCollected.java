package com.h2ok.prannsss.app.domain.report;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.CreditEntry;
import com.h2ok.prannsss.app.domain.model.CreditEntryType;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The utang money collected in a {@link ReportRange}: the sum of PAYMENT ledger entries made with
 * money (CASH, GCASH or MAYA) whose time is inside the range. A PAYMENT without a method (a container
 * deposit refund taken off the balance) is not money received and is left out. Immutable.
 */
public final class UtangCollected {

    private final long totalCentavos;
    private final int count;
    private final Map<PaymentMethod, long[]> byMethod;

    private UtangCollected(long totalCentavos, int count, Map<PaymentMethod, long[]> byMethod) {
        this.totalCentavos = totalCentavos;
        this.count = count;
        this.byMethod = byMethod;
    }

    /**
     * Adds up the payments of a range.
     *
     * @param entries any credit ledger entries, required
     * @param range the period, required
     * @return the result
     */
    @NonNull
    public static UtangCollected of(@NonNull List<CreditEntry> entries, @NonNull ReportRange range) {
        Objects.requireNonNull(entries, "entries");
        Objects.requireNonNull(range, "range");
        Map<PaymentMethod, long[]> byMethod = new EnumMap<>(PaymentMethod.class);
        for (PaymentMethod m : PaymentMethod.values()) {
            byMethod.put(m, new long[2]);
        }
        long total = 0L;
        int count = 0;
        for (CreditEntry entry : entries) {
            if (entry.getType() != CreditEntryType.PAYMENT || entry.getPaymentMethod() == null
                    || !range.contains(entry.getAt())) {
                continue;
            }
            long paid = Math.negateExact(entry.getAmountCentavos());
            total = Math.addExact(total, paid);
            count++;
            long[] sum = byMethod.get(entry.getPaymentMethod());
            sum[0]++;
            sum[1] = Math.addExact(sum[1], paid);
        }
        return new UtangCollected(total, count, byMethod);
    }

    /**
     * Returns the money collected.
     *
     * @return centavos
     */
    public long getTotalCentavos() {
        return totalCentavos;
    }

    /**
     * Returns how many payments were made.
     *
     * @return the count
     */
    public int getCount() {
        return count;
    }

    /**
     * Returns the money collected with one method.
     *
     * @param method the method, required
     * @return centavos, zero when unused
     */
    public long getTotalCentavos(@NonNull PaymentMethod method) {
        return byMethod.get(Objects.requireNonNull(method, "method"))[1];
    }

    /**
     * Returns how many payments used one method.
     *
     * @param method the method, required
     * @return the count
     */
    public int getCount(@NonNull PaymentMethod method) {
        return (int) byMethod.get(Objects.requireNonNull(method, "method"))[0];
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof UtangCollected)) {
            return false;
        }
        UtangCollected other = (UtangCollected) o;
        if (totalCentavos != other.totalCentavos || count != other.count) {
            return false;
        }
        for (PaymentMethod m : PaymentMethod.values()) {
            if (getTotalCentavos(m) != other.getTotalCentavos(m) || getCount(m) != other.getCount(m)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        return Objects.hash(totalCentavos, count);
    }

    @NonNull
    @Override
    public String toString() {
        return "UtangCollected{total=" + totalCentavos + ", count=" + count + '}';
    }
}
