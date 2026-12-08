package com.h2ok.prannsss.app.ui.owner;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.notifications.push.PushSignOutStep;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.ProfileSummary;
import com.h2ok.prannsss.app.ui.owner.inventory.LowStockCounter;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/** State and actions of the Settings tab. */
@HiltViewModel
public class SettingsViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final LowStockCounter lowStockCounter;
    private final PushSignOutStep pushSignOut;
    private final MutableLiveData<ConsumableEvent<Boolean>> signedOut = new MutableLiveData<>();
    private final MediatorLiveData<ProfileSummary> profile = new MediatorLiveData<>();

    /**
     * Creates the view model.
     *
     * @param authRepository the sign-in store
     * @param userRepository the profile store, for the profile card
     * @param lowStockCounter counts the inventory items under their reorder level
     * @param pushSignOut removes the push registration before signing out
     */
    @Inject
    public SettingsViewModel(@NonNull AuthRepository authRepository,
            @NonNull UserRepository userRepository, @NonNull LowStockCounter lowStockCounter,
            @NonNull PushSignOutStep pushSignOut) {
        this.pushSignOut = Objects.requireNonNull(pushSignOut, "pushSignOut");
        this.authRepository = Objects.requireNonNull(authRepository, "authRepository");
        this.lowStockCounter = Objects.requireNonNull(lowStockCounter, "lowStockCounter");
        Objects.requireNonNull(userRepository, "userRepository");
        String signInEmail = authRepository.currentEmail();
        profile.setValue(ProfileSummary.ofEmail(signInEmail));
        String uid = authRepository.currentUid();
        if (uid != null) {
            profile.addSource(userRepository.observeProfile(uid),
                    result -> profile.setValue(summaryOf(result, signInEmail)));
        }
    }

    /**
     * The owner's name, email and initial for the profile card. It starts with the sign-in email
     * and keeps showing it when the profile cannot be read.
     */
    @NonNull
    public LiveData<ProfileSummary> getProfile() {
        return profile;
    }

    private static ProfileSummary summaryOf(Result<UserProfile> result,
            String signInEmail) {
        UserProfile loaded = result.isSuccess() ? result.getValue() : null;
        if (loaded == null) {
            return ProfileSummary.ofEmail(signInEmail);
        }
        return new ProfileSummary(loaded.initial(), loaded.getFullName(), loaded.getEmail());
    }

    /** The live number of inventory items that are low, for the Inventory row. */
    @NonNull
    public LiveData<Integer> getLowStockCount() {
        return lowStockCounter.getLowCount();
    }

    /** Emits once after the owner has been signed out. */
    @NonNull
    public LiveData<ConsumableEvent<Boolean>> getSignedOut() {
        return signedOut;
    }

    /** Signs the owner out and tells the screen to return to the launcher. */
    public void signOut() {
        pushSignOut.beforeSignOut(() -> {
            authRepository.signOut();
            signedOut.setValue(new ConsumableEvent<>(Boolean.TRUE));
        });
    }
}
