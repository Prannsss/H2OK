package com.h2ok.prannsss.app.ui.owner.profile;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.validation.ProfileRules;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.domain.text.NameCase;

import java.util.Objects;

import dagger.hilt.android.lifecycle.HiltViewModel;

import javax.inject.Inject;

/** State and actions for the owner Profile screen: name and mobile can be edited. */
@HiltViewModel
public class OwnerProfileViewModel extends ViewModel {

    private final UserRepository userRepository;
    private final NetworkStatus networkStatus;
    private final String uid;
    private final MediatorLiveData<UiState<UserProfile>> profile = new MediatorLiveData<>();
    private final MutableLiveData<ConsumableEvent<OwnerProfileEvent>> events =
            new MutableLiveData<>();
    private LiveData<Result<UserProfile>> source;

    /**
     * Creates the view model.
     *
     * @param authRepository tells who is signed in
     * @param userRepository the profile store
     * @param networkStatus tells whether a write can complete
     */
    @Inject
    public OwnerProfileViewModel(@NonNull AuthRepository authRepository,
            @NonNull UserRepository userRepository, @NonNull NetworkStatus networkStatus) {
        Objects.requireNonNull(authRepository, "authRepository");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.uid = authRepository.currentUid();
        listen();
    }

    /** Returns the profile being shown, with its loading and error state. */
    @NonNull
    public LiveData<UiState<UserProfile>> getProfile() {
        return profile;
    }

    /** Returns one-time messages. */
    @NonNull
    public LiveData<ConsumableEvent<OwnerProfileEvent>> getEvents() {
        return events;
    }

    /** Listens to the profile again after a failure. */
    public void retry() {
        if (source != null) {
            profile.removeSource(source);
        }
        profile.setValue(UiState.loading(lastData()));
        listen();
    }

    /**
     * Validates and saves a new full name.
     *
     * @param name the typed name, not null
     * @return the problem to show, or null when the save was started
     */
    @Nullable
    public OwnerProfileFieldError saveFullName(@NonNull String name) {
        String cleaned = NameCase.title(Objects.requireNonNull(name, "name"));
        ProfileRules.Problem problem = ProfileRules.checkName(cleaned);
        if (problem != null) {
            return problem == ProfileRules.Problem.TOO_LONG
                    ? OwnerProfileFieldError.NAME_TOO_LONG : OwnerProfileFieldError.NAME_EMPTY;
        }
        if (uid == null) {
            return null;
        }
        if (!networkStatus.isOnline()) {
            return OwnerProfileFieldError.OFFLINE;
        }
        userRepository.updateFullName(uid, cleaned, this::onWriteDone);
        return null;
    }

    /**
     * Validates and saves a new mobile number. Blank is allowed for the owner: it removes a saved
     * number, or changes nothing when there is none.
     *
     * @param mobile the typed number, not null
     * @return the problem to show, or null when the save was started or nothing had to change
     */
    @Nullable
    public OwnerProfileFieldError saveMobile(@NonNull String mobile) {
        boolean blank = Objects.requireNonNull(mobile, "mobile").trim().isEmpty();
        PhoneNumber number = blank ? null : PhoneNumber.parseFlexible(mobile);
        if (!blank && number == null) {
            return OwnerProfileFieldError.MOBILE_INVALID;
        }
        if (uid == null || (blank && !hasSavedMobile())) {
            return null;
        }
        if (!networkStatus.isOnline()) {
            return OwnerProfileFieldError.OFFLINE;
        }
        if (blank) {
            userRepository.clearMobile(uid, this::onWriteDone);
        } else {
            userRepository.updateMobile(uid, number, this::onWriteDone);
        }
        return null;
    }

    private void listen() {
        if (uid == null) {
            profile.setValue(UiState.error(
                    AppError.of(AppError.Kind.NOT_SIGNED_IN, "No signed-in user"), null));
            return;
        }
        if (profile.getValue() == null) {
            profile.setValue(UiState.loading(null));
        }
        source = userRepository.observeProfile(uid);
        profile.addSource(source, result -> {
            if (result.isSuccess()) {
                UserProfile value = result.getValue();
                if (value != null) {
                    profile.setValue(UiState.success(value));
                }
            } else {
                profile.setValue(UiState.error(result.getError(), lastData()));
            }
        });
    }

    private boolean hasSavedMobile() {
        UserProfile current = lastData();
        return current != null && current.getMobile() != null;
    }

    @Nullable
    private UserProfile lastData() {
        UiState<UserProfile> last = profile.getValue();
        return last == null ? null : last.getData();
    }

    private void onWriteDone(@NonNull Result<Void> result) {
        if (result.isSuccess()) {
            events.setValue(new ConsumableEvent<>(OwnerProfileEvent.SAVED));
            return;
        }
        // Put the last saved values back in the fields the person just edited.
        profile.setValue(profile.getValue());
        events.setValue(new ConsumableEvent<>(result.getError().getKind() == AppError.Kind.NETWORK
                ? OwnerProfileEvent.OFFLINE : OwnerProfileEvent.GENERIC_ERROR));
    }
}
