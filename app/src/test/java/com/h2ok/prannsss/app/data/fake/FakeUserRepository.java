package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** In-memory {@link UserRepository} for ViewModel tests. Writes are applied synchronously. */
public class FakeUserRepository implements UserRepository {

    private final Map<String, MutableLiveData<Result<UserProfile>>> live = new HashMap<>();
    private AppError failure;
    private Address lastOnboardingAddress;

    /** Stores a profile and notifies observers. */
    public void setProfile(@NonNull UserProfile profile) {
        liveFor(profile.getUid()).setValue(Result.success(profile));
    }

    /** Makes every write (and subsequent emissions via {@link #emitError}) fail; null clears. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    /** Pushes an error to observers of a uid. */
    public void emitError(@NonNull String uid, @NonNull AppError error) {
        liveFor(uid).setValue(Result.failure(error));
    }

    @Nullable
    public Address getLastOnboardingAddress() {
        return lastOnboardingAddress;
    }

    private MutableLiveData<Result<UserProfile>> liveFor(String uid) {
        return live.computeIfAbsent(uid, k -> new MutableLiveData<>());
    }

    @NonNull
    @Override
    public LiveData<Result<UserProfile>> observeProfile(@NonNull String uid) {
        return liveFor(uid);
    }

    @Override
    public void completeOnboarding(@NonNull String uid, @NonNull String fullName,
            @NonNull PhoneNumber mobile, @NonNull Address firstAddress,
            @NonNull Callback<Void> callback) {
        update(uid, callback, b -> b.fullName(fullName).mobile(mobile).onboardingComplete(true)
                .privacyConsentAt(Instant.EPOCH));
        if (failure == null) {
            lastOnboardingAddress = firstAddress.withDefault(true);
        }
    }

    @Override
    public void updateFullName(@NonNull String uid, @NonNull String fullName,
            @NonNull Callback<Void> callback) {
        update(uid, callback, b -> b.fullName(fullName));
    }

    @Override
    public void updateMobile(@NonNull String uid, @NonNull PhoneNumber mobile,
            @NonNull Callback<Void> callback) {
        update(uid, callback, b -> b.mobile(mobile));
    }

    @Override
    public void clearMobile(@NonNull String uid, @NonNull Callback<Void> callback) {
        update(uid, callback, b -> b.mobile(null));
    }

    private void update(String uid, Callback<Void> callback,
            java.util.function.Consumer<UserProfile.Builder> change) {
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        Result<UserProfile> current = liveFor(uid).getValue();
        if (current == null || !current.isSuccess()) {
            callback.onResult(Result.failure(
                    AppError.of(AppError.Kind.NOT_FOUND, "Profile not found")));
            return;
        }
        UserProfile.Builder builder = current.getValue().toBuilder();
        change.accept(builder);
        liveFor(uid).setValue(Result.success(builder.build()));
        callback.onResult(Result.success(null));
    }
}
