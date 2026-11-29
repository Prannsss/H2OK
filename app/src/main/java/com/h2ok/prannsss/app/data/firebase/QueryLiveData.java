package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Query;
import com.h2ok.prannsss.app.core.Result;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Builds LiveData lists from Firestore queries, listening only while observed. */
final class QueryLiveData {

    /** Converts one document; may throw {@link RuntimeException} when the data is invalid. */
    @FunctionalInterface
    interface Converter<T> {
        T convert(String id, Map<String, Object> data);
    }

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
        return new SnapshotLiveData<>(sink -> query.addSnapshotListener((snap, error) -> {
            if (error != null) {
                sink.accept(Result.failure(ErrorMapper.map(error)));
                return;
            }
            if (snap == null) {
                sink.accept(Result.success(List.of()));
                return;
            }
            try {
                List<T> out = new ArrayList<>();
                for (DocumentSnapshot doc : snap.getDocuments()) {
                    Map<String, Object> data = doc.getData();
                    if (data != null) {
                        out.add(converter.convert(doc.getId(), data));
                    }
                }
                sink.accept(Result.success(List.copyOf(out)));
            } catch (RuntimeException e) {
                sink.accept(Result.failure(TaskResults.corrupt(e)));
            }
        }));
    }
}
