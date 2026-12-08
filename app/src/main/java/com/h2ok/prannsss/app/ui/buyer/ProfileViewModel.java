package com.h2ok.prannsss.app.ui.buyer;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.auth.GoogleIdTokenProvider;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.AddressRepository;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.text.NameCase;
import com.h2ok.prannsss.app.notifications.push.PushSignOutStep;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.List;
import java.util.Objects;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/** State and actions for the buyer Profile screen. */
@HiltViewModel
public class ProfileViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final UserRepository userRepository;
    private final AddressRepository addressRepository;
    private final GoogleIdTokenProvider tokenProvider;
    private final NetworkStatus networkStatus;
    private final PushSignOutStep pushSignOut;
    private final String uid;
    private final UiStateSource<UserProfile> profileSource;
    private final UiStateSource<List<Address>> addressSource;
    private final MutableLiveData<ConsumableEvent<ProfileEvent>> events = new MutableLiveData<>();
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);

    /**
     * Creates the view model.
     *
     * @param authRepository sign-in state and account lifecycle
     * @param userRepository the profile store
     * @param addressRepository the address store
     * @param tokenProvider source of a fresh Google ID token for re-authentication
     * @param networkStatus tells whether a write can complete
     * @param pushSignOut removes the push registration before signing out
     */
    @Inject
    public ProfileViewModel(@NonNull AuthRepository authRepository,
            @NonNull UserRepository userRepository, @NonNull AddressRepository addressRepository,
            @NonNull GoogleIdTokenProvider tokenProvider, @NonNull NetworkStatus networkStatus,
            @NonNull PushSignOutStep pushSignOut) {
        this.pushSignOut = Objects.requireNonNull(pushSignOut, "pushSignOut");
        this.authRepository = Objects.requireNonNull(authRepository, "authRepository");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository");
        this.addressRepository = Objects.requireNonNull(addressRepository, "addressRepository");
        this.tokenProvider = Objects.requireNonNull(tokenProvider, "tokenProvider");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.uid = authRepository.currentUid();
        this.profileSource = new UiStateSource<>(() -> uid == null
                ? signedOut() : userRepository.observeProfile(uid));
        this.addressSource = new UiStateSource<>(() -> uid == null
                ? signedOut() : addressRepository.observeAddresses(uid));
    }

    private static <T> LiveData<Result<T>> signedOut() {
        MutableLiveData<Result<T>> data = new MutableLiveData<>();
        data.setValue(Result.failure(
                AppError.of(AppError.Kind.NOT_SIGNED_IN, "No signed-in user")));
        return data;
    }

    /** Returns the profile being shown. */
    @NonNull
    public LiveData<UiState<UserProfile>> getProfileState() {
        return profileSource.getState();
    }

    /** Returns the saved addresses, default first. */
    @NonNull
    public LiveData<UiState<List<Address>>> getAddressesState() {
        return addressSource.getState();
    }

    /** Returns one-time messages and navigation requests. */
    @NonNull
    public LiveData<ConsumableEvent<ProfileEvent>> getEvents() {
        return events;
    }

    /** Returns true while an account action (sign out, delete) is running. */
    @NonNull
    public LiveData<Boolean> getBusy() {
        return busy;
    }

    /** Listens to the profile and addresses again after a failure. */
    public void retry() {
        profileSource.reload();
        addressSource.reload();
    }

    /**
     * Cleans the spacing, puts the name in Title Case, validates it and saves it.
     *
     * @param name the typed name, not null
     * @return the problem to show under the field, or null when the save was started
     */
    @Nullable
    public ProfileFieldError saveFullName(@NonNull String name) {
        String cleanName = NameCase.title(Objects.requireNonNull(name, "name"));
        ProfileFieldError problem = ProfileValidator.checkName(cleanName);
        if (problem != null || uid == null) {
            return problem;
        }
        if (rejectWhenOffline(true)) {
            return null;
        }
        userRepository.updateFullName(uid, cleanName, result -> onWriteDone(result, true));
        return null;
    }

    /**
     * Validates and saves a new mobile number.
     *
     * @param mobile the typed number, not null
     * @return the problem to show under the field, or null when the save was started
     */
    @Nullable
    public ProfileFieldError saveMobile(@NonNull String mobile) {
        ProfileFieldError problem = ProfileValidator.checkMobile(mobile);
        if (problem != null || uid == null) {
            return problem;
        }
        if (rejectWhenOffline(true)) {
            return null;
        }
        PhoneNumber number = Objects.requireNonNull(PhoneNumber.parseFlexible(mobile.trim()),
                "mobile passed validation");
        userRepository.updateMobile(uid, number,
                result -> onWriteDone(result, true));
        return null;
    }

    /**
     * Deletes one saved address.
     *
     * @param addressId the address id, not null
     */
    public void deleteAddress(@NonNull String addressId) {
        Objects.requireNonNull(addressId, "addressId");
        if (uid != null && !rejectWhenOffline(false)) {
            addressRepository.delete(uid, addressId, result -> onWriteDone(result, false));
        }
    }

    /**
     * Makes one address the only default.
     *
     * @param addressId the address id, not null
     */
    public void setDefaultAddress(@NonNull String addressId) {
        Objects.requireNonNull(addressId, "addressId");
        if (uid != null && !rejectWhenOffline(false)) {
            addressRepository.setDefault(uid, addressId, result -> onWriteDone(result, false));
        }
    }

    /** Signs out and asks the screen to restart routing. */
    public void signOut() {
        pushSignOut.beforeSignOut(() -> {
            authRepository.signOut();
            events.setValue(new ConsumableEvent<>(ProfileEvent.SIGNED_OUT));
        });
    }

    /**
     * Asks for a fresh Google sign-in, then deletes the account and its data and asks the screen
     * to restart routing. Nothing is deleted when the person cancels the sign-in.
     *
     * @param activityContext an activity context to host the Google sheet; not stored
     */
    public void deleteAccount(@NonNull Context activityContext) {
        Objects.requireNonNull(activityContext, "activityContext");
        if (Boolean.TRUE.equals(busy.getValue()) || rejectWhenOffline(false)) {
            return;
        }
        busy.setValue(true);
        tokenProvider.requestIdToken(activityContext, this::onReauthToken);
    }

    private void onReauthToken(Result<String> result) {
        if (result.isSuccess()) {
            String idToken = Objects.requireNonNull(result.getValue(), "idToken");
            // The device registration must go while still signed in; rules only let the owner delete it.
            pushSignOut.beforeSignOut(() ->
                    authRepository.reauthenticateAndDeleteAccount(idToken, this::onDeleteDone));
            return;
        }
        busy.setValue(false);
        if (result.getError().getKind() != AppError.Kind.CANCELLED) {
            events.setValue(new ConsumableEvent<>(toEvent(result.getError())));
        }
    }

    private void onDeleteDone(Result<Void> result) {
        busy.setValue(false);
        if (result.isSuccess()) {
            events.setValue(new ConsumableEvent<>(ProfileEvent.ACCOUNT_DELETED));
        } else {
            events.setValue(new ConsumableEvent<>(toEvent(result.getError())));
        }
    }

    /** Reports offline right away instead of starting a write that would never complete. */
    private boolean rejectWhenOffline(boolean profileWrite) {
        if (networkStatus.isOnline()) {
            return false;
        }
        if (profileWrite) {
            profileSource.republish();
        }
        events.setValue(new ConsumableEvent<>(ProfileEvent.OFFLINE));
        return true;
    }

    private void onWriteDone(Result<?> result, boolean profileWrite) {
        if (result.isSuccess()) {
            return;
        }
        if (profileWrite) {
            // Put the last saved value back in the field the person just edited.
            profileSource.republish();
        }
        events.setValue(new ConsumableEvent<>(toEvent(result.getError())));
    }

    private static ProfileEvent toEvent(AppError error) {
        return error.getKind() == AppError.Kind.NETWORK
                ? ProfileEvent.OFFLINE : ProfileEvent.GENERIC_ERROR;
    }
}
