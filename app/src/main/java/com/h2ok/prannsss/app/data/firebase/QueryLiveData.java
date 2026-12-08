package com.h2ok.prannsss.app.data.firebase;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Query;
import com.h2ok.prannsss.app.core.Result;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Builds LiveData lists from Firestore queries, listening only while observed. A snapshot is
 * turned into model objects on a background thread and the list is delivered on the main thread,
 * so a long list never blocks a frame. Results arrive in order and a stale one is dropped.
 */
final class QueryLiveData {

    /** Converts one document; may throw {@link RuntimeException} when the data is invalid. */
    @FunctionalInterface
    interface Converter<T> {
        T convert(String id, Map<String, Object> data);
    }

    /** One thread, so snapshots are converted in the order they arrive. Created on first use. */
    private static final ExecutorService CONVERTER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "snapshot-converter");
        thread.setDaemon(true);
        return thread;
    });

    private QueryLiveData() {
    }

    /**
     * Observes a query as a list. A document that cannot be converted fails the whole result.
     *
     * @param query the query to listen to
     * @param converter converts each document
     * @param <T> the item type
     * @return live list results
     */
    @NonNull
    static <T> SnapshotLiveData<List<T>> of(@NonNull Query query, @NonNull Converter<T> converter) {
        Executor main = new Handler(Looper.getMainLooper())::post;
        OrderedDelivery delivery = new OrderedDelivery(CONVERTER, main);
        return new SnapshotLiveData<>(sink -> query.addSnapshotListener((snap, error) -> {
            if (error != null) {
                Result<List<T>> failure = Result.failure(ErrorMapper.map(error));
                delivery.submit(() -> failure, sink::accept);
                return;
            }
            if (snap == null) {
                delivery.submit(() -> Result.success(List.<T>of()), sink::accept);
                return;
            }
            // The snapshot is immutable, so reading and converting it off the main thread is safe.
            delivery.submit(() -> convert(snap.getDocuments(), converter), sink::accept);
        }), delivery::dropPending);
    }

    /**
     * Converts documents to a result list; a document that cannot be converted fails the result.
     */
    @NonNull
    static <T> Result<List<T>> convert(@NonNull List<? extends DocumentSnapshot> documents,
            @NonNull Converter<T> converter) {
        try {
            List<T> out = new ArrayList<>(documents.size());
            for (DocumentSnapshot doc : documents) {
                Map<String, Object> data = doc.getData();
                if (data != null) {
                    out.add(converter.convert(doc.getId(), data));
                }
            }
            return Result.success(List.copyOf(out));
        } catch (RuntimeException e) {
            return Result.failure(TaskResults.corrupt(e));
        }
    }
}
