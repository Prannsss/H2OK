package com.h2ok.prannsss.app.ui.auth;

import java.util.Objects;
import com.h2ok.prannsss.app.notifications.push.PushSignOutStep;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import javax.inject.Inject;

/** Decides where the app opens: the auth gate behind the splash screen. */
@HiltViewModel
public class LauncherViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final UserRepository userRepository;
    private final IntroSeenStore introSeenStore;
    private final PushSignOutStep pushSignOut;
    private final MediatorLiveData<UiState<AuthDestination>> state = new MediatorLiveData<>();
    @Nullable private LiveData<Result<UserProfile>> profileSource;

    /**
     * Creates the view model and starts deciding.
     *
     * @param authRepository sign-in state
     * @param userRepository profile source
     * @param introSeenStore first-run flag
     * @param pushSignOut removes this phone's push registration before signing out
     */
    @Inject
    public LauncherViewModel(@NonNull AuthRepository authRepository,
            @NonNull UserRepository userRepository, @NonNull IntroSeenStore introSeenStore,
            @NonNull PushSignOutStep pushSignOut) {
        this.pushSignOut = Objects.requireNonNull(pushSignOut, "pushSignOut");
        this.authRepository = authRepository;
        this.userRepository = userRepository;
        this.introSeenStore = introSeenStore;
        decide();
    }

    /**
     * Returns the routing decision.
     *
     * @return loading while deciding, then success with the destination or an error
     */
    @NonNull
    public LiveData<UiState<AuthDestination>> getState() {
        return state;
    }

    /**
     * Tells whether the splash screen should stay up.
     *
     * @return true until a decision or an error is available
     */
    public boolean isDeciding() {
        UiState<AuthDestination> current = state.getValue();
        return current == null || current.isLoading();
    }

    /** Tries again after an error. */
    public void retry() {
        decide();
    }

    /** Signs out (used from the error screen) and routes to sign-in. */
    public void signOut() {
        pushSignOut.beforeSignOut(() -> {
            authRepository.signOut();
            decide();
        });
    }

    private void decide() {
        clearSource();
        state.setValue(UiState.loading(null));
        String uid = authRepository.currentUid();
        if (uid == null) {
            state.setValue(UiState.success(
                    AuthGate.forSignedOut(introSeenStore.isIntroSeen())));
            return;
        }
        profileSource = userRepository.observeProfile(uid);
        state.addSource(profileSource, this::onProfile);
    }

    private void onProfile(@Nullable Result<UserProfile> result) {
        if (result == null) {
            return;
        }
        if (result.isSuccess() && result.getValue() != null) {
            state.setValue(UiState.success(AuthGate.forProfile(result.getValue())));
        } else if (!result.isSuccess()
                && result.getError().getKind() == AppError.Kind.NOT_FOUND) {
            // Signed in, but the profile was never created: start over from sign-in.
            authRepository.signOut();
            clearSource();
            state.setValue(UiState.success(
                    AuthGate.forSignedOut(introSeenStore.isIntroSeen())));
        } else if (!result.isSuccess()) {
            state.setValue(UiState.error(result.getError(), null));
        }
    }

    private void clearSource() {
        if (profileSource != null) {
            state.removeSource(profileSource);
            profileSource = null;
        }
    }
}
