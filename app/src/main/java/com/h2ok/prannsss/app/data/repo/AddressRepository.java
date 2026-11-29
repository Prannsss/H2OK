package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.Address;

import java.util.List;

/** Manages a user's saved addresses. Exactly one address is the default whenever any exist. */
public interface AddressRepository {

    /**
     * Observes the addresses, default first, then by line.
     *
     * @param uid the user id
     * @return live address list
     */
    @NonNull
    LiveData<Result<List<Address>>> observeAddresses(@NonNull String uid);

    /**
     * Creates (id null) or updates an address. The first address, or one saved as default, becomes
     * the only default.
     *
     * @param uid the user id
     * @param address the address
     * @param callback receives the stored address (with id) or an error
     */
    void save(@NonNull String uid, @NonNull Address address, @NonNull Callback<Address> callback);

    /**
     * Deletes an address; if it was the default, the oldest remaining one becomes default.
     *
     * @param uid the user id
     * @param addressId the address id
     * @param callback receives success or an error
     */
    void delete(@NonNull String uid, @NonNull String addressId, @NonNull Callback<Void> callback);

    /**
     * Makes one address the only default.
     *
     * @param uid the user id
     * @param addressId the address id
     * @param callback receives success or an error
     */
    void setDefault(@NonNull String uid, @NonNull String addressId,
            @NonNull Callback<Void> callback);
}
