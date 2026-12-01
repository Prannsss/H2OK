package com.h2ok.prannsss.app.data.firebase;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.ExpenseRepository;
import com.h2ok.prannsss.app.domain.model.Expense;
import com.h2ok.prannsss.app.domain.report.ReportRange;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

/**
 * Firestore-backed {@link ExpenseRepository}.
 *
 * <p>Reads: one range on the {@code date} text (yyyy-MM-dd sorts like the days it names), so no
 * composite index is needed; the final order (newest date first, then newest saved first) is set
 * on the phone. Writes are owner edits, so like other owner edits they are acknowledged by
 * {@link LocalWriteAck}: at once when offline (the write is queued and listeners already see it),
 * from the server when online. A create sets all six fields; an edit updates every field except
 * {@code createdAt} (so editing a deleted expense fails with NOT_FOUND when online).
 */
public final class FirestoreExpenseRepository implements ExpenseRepository {

    private static final Comparator<Expense> NEWEST_FIRST = Comparator
            .comparing(Expense::getDate).reversed()
            .thenComparing(Comparator.comparing(Expense::getCreatedAt).reversed())
            .thenComparing(Expense::getId);

    private final FirebaseFirestore db;
    private final NetworkStatus network;
    private final Clock clock;
    private final LocalWriteAck writeAck = new LocalWriteAck(new Handler(Looper.getMainLooper()));

    /**
     * Creates the repository.
     *
     * @param db the Firestore instance
     * @param network tells whether the device is online
     * @param clock gives the saved times
     */
    @Inject
    public FirestoreExpenseRepository(@NonNull FirebaseFirestore db, @NonNull NetworkStatus network,
            @NonNull Clock clock) {
        this.db = Objects.requireNonNull(db, "db");
        this.network = Objects.requireNonNull(network, "network");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @NonNull
    @Override
    public LiveData<Result<List<Expense>>> observeExpenses(@NonNull ReportRange range) {
        Objects.requireNonNull(range, "range");
        Query query = db.collection(FirestorePaths.EXPENSES)
                .whereGreaterThanOrEqualTo(FirestorePaths.EXPENSE_DATE, range.getStartDate().toString())
                .whereLessThanOrEqualTo(FirestorePaths.EXPENSE_DATE, range.getEndDate().toString());
        return Transformations.map(QueryLiveData.of(query, ExpenseMapper::fromMap),
                FirestoreExpenseRepository::sorted);
    }

    private static Result<List<Expense>> sorted(Result<List<Expense>> result) {
        if (!result.isSuccess()) {
            return result;
        }
        List<Expense> list = new ArrayList<>(result.getValue());
        list.sort(NEWEST_FIRST);
        return Result.success(List.copyOf(list));
    }

    @Override
    public void save(@NonNull Expense expense, @NonNull Callback<Expense> callback) {
        Objects.requireNonNull(expense, "expense");
        Objects.requireNonNull(callback, "callback");
        Instant now = clock.instant();
        WriteBatch batch = db.batch();
        Expense saved;
        if (NEW_ID.equals(expense.getId())) {
            DocumentReference ref = db.collection(FirestorePaths.EXPENSES).document();
            saved = expense.toBuilder().id(ref.getId()).createdAt(now).updatedAt(now).build();
            batch.set(ref, ExpenseMapper.toMap(saved));
        } else {
            DocumentReference ref = db.collection(FirestorePaths.EXPENSES).document(expense.getId());
            saved = expense.toBuilder().updatedAt(now).build();
            batch.update(ref, ExpenseMapper.editableMap(saved));
        }
        writeAck.deliver(batch.commit(), network.isOnline(), saved, callback);
    }

    @Override
    public void delete(@NonNull String id, @NonNull Callback<Void> callback) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(callback, "callback");
        WriteBatch batch = db.batch();
        batch.delete(db.collection(FirestorePaths.EXPENSES).document(id));
        writeAck.deliver(batch.commit(), network.isOnline(), null, callback);
    }
}
