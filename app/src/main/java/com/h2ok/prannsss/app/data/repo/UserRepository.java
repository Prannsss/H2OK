package com.h2ok.prannsss.app.data.repo;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.UserProfile;

/** Reads and writes the signed-in user's profile. */
public interface UserRepository {

    /**
     * Observes a profile; the listener is active only while the LiveData has active observers.
     *
     * @param uid the user id, not null
     * @return live profile updates
     */
    @NonNull
    LiveData<Result<UserProfile>> observeProfile(@NonNull String uid);

    /**
     * Finishes buyer onboarding in one batched write: profile, first address and customer record.
     *
     * @param uid the user id
     * @param fullName the confirmed name
     * @param mobile the mobile number
     * @param firstAddress the first address; stored as the default
     * @param callback receives success or an error
     */
    void completeOnboarding(@NonNull String uid, @NonNull String fullName,
            @NonNull PhoneNumber mobile, @NonNull Address firstAddress,
            @NonNull Callback<Void> callback);

    /**
     * Changes the name, mirroring it to the customer record in the same batch.
     *
     * @param uid the user id
     * @param fullName the new name
     * @param callback receives success or an error
     */
    void updateFullName(@NonNull String uid, @NonNull String fullName,
            @NonNull Callback<Void> callback);

    /**
     * Changes the mobile number, mirroring it to the customer record in the same batch.
     *
     * @param uid the user id
     * @param mobile the new number
     * @param callback receives success or an error
     */
    void updateMobile(@NonNull String uid, @NonNull PhoneNumber mobile,
            @NonNull Callback<Void> callback);

    /**
     * Removes the mobile number (it is optional for the owner).
     *
     * @param uid the user id
     * @param callback receives success or an error
     */
    void clearMobile(@NonNull String uid, @NonNull Callback<Void> callback);
}
