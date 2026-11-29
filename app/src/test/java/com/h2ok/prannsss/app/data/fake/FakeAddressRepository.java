package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AddressRepository;
import com.h2ok.prannsss.app.domain.model.Address;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** In-memory {@link AddressRepository} applying the same default rules as the real one. */
public class FakeAddressRepository implements AddressRepository {

    private final Map<String, LinkedHashMap<String, Address>> byUser = new LinkedHashMap<>();
    private final Map<String, MutableLiveData<Result<List<Address>>>> live = new LinkedHashMap<>();
    private AppError failure;
    private int nextId = 1;

    /** Makes every write fail with the error; null clears. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    private LinkedHashMap<String, Address> store(String uid) {
        return byUser.computeIfAbsent(uid, k -> new LinkedHashMap<>());
    }

    private void publish(String uid) {
        List<Address> list = new ArrayList<>(store(uid).values());
        list.sort(Comparator.comparing(Address::isDefault).reversed()
                .thenComparing(a -> a.getLine().toLowerCase()));
        liveFor(uid).setValue(Result.success(List.copyOf(list)));
    }

    private MutableLiveData<Result<List<Address>>> liveFor(String uid) {
        return live.computeIfAbsent(uid, k -> {
            MutableLiveData<Result<List<Address>>> data = new MutableLiveData<>();
            return data;
        });
    }

    @NonNull
    @Override
    public LiveData<Result<List<Address>>> observeAddresses(@NonNull String uid) {
        MutableLiveData<Result<List<Address>>> data = liveFor(uid);
        if (data.getValue() == null) {
            publish(uid);
        }
        return data;
    }

    @Override
    public void save(@NonNull String uid, @NonNull Address address,
            @NonNull Callback<Address> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        Map<String, Address> map = store(uid);
        String id = address.getId() != null ? address.getId() : "addr" + nextId++;
        boolean otherDefault = false;
        for (Address other : map.values()) {
            otherDefault |= !other.getId().equals(id) && other.isDefault();
        }
        boolean makeDefault = address.isDefault() || !otherDefault;
        if (makeDefault) {
            map.replaceAll((k, v) -> v.withDefault(false));
        }
        Address stored = address.toBuilder().id(id).isDefault(makeDefault).build();
        map.put(id, stored);
        publish(uid);
        callback.onResult(Result.success(stored));
    }

    @Override
    public void delete(@NonNull String uid, @NonNull String addressId,
            @NonNull Callback<Void> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        Map<String, Address> map = store(uid);
        Address removed = map.remove(addressId);
        if (removed != null && removed.isDefault() && !map.isEmpty()) {
            // LinkedHashMap keeps insertion order, so the first entry is the oldest.
            String oldest = map.keySet().iterator().next();
            map.put(oldest, map.get(oldest).withDefault(true));
        }
        publish(uid);
        callback.onResult(Result.success(null));
    }

    @Override
    public void setDefault(@NonNull String uid, @NonNull String addressId,
            @NonNull Callback<Void> callback) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        Map<String, Address> map = store(uid);
        if (!map.containsKey(addressId)) {
            callback.onResult(Result.failure(
                    AppError.of(AppError.Kind.NOT_FOUND, "Address not found")));
            return;
        }
        map.replaceAll((k, v) -> v.withDefault(k.equals(addressId)));
        publish(uid);
        callback.onResult(Result.success(null));
    }
}
