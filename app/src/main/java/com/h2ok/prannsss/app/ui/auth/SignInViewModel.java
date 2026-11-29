package com.h2ok.prannsss.app.ui.auth;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.auth.GoogleIdTokenProvider;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/** Runs the Google sign-in and reports where to go next. */
@HiltViewModel
public class SignInViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final GoogleIdTokenProvider tokenProvider;
    private final MutableLiveData<UiState<AuthDestination>> state = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<AuthDestination>> navigation =
            new MutableLiveData<>();

    /**
     * Creates the view model.
     *
     * @param authRepository sign-in backend
     * @param tokenProvider source of Google ID tokens
     */
    @Inject
    public SignInViewModel(@NonNull AuthRepository authRepository,
            @NonNull GoogleIdTokenProvider tokenProvider) {
        this.authRepository = authRepository;
        this.tokenProvider = tokenProvider;
    }

    /**
     * Returns the sign-in state.
     *
     * @return null while idle (including after a cancel), loading, success with the next
     *         destination, or an error
     */
    @NonNull
    public LiveData<UiState<AuthDestination>> getState() {
        return state;
    }

    /**
     * Returns where to go after a successful sign-in, delivered once so a rotation does not
     * launch the next screen again.
     *
     * @return no value until sign-in succeeds
     */
    @NonNull
    public LiveData<ConsumableEvent<AuthDestination>> getNavigation() {
        return navigation;
    }

    /**
     * Starts sign-in. Ignored while one is already running.
     *
     * @param activityContext an activity context for the Google sheet; not stored
     */
    public void signIn(@NonNull Context activityContext) {
        Objects.requireNonNull(activityContext, "activityContext");
        UiState<AuthDestination> current = state.getValue();
        if (current != null && current.isLoading()) {
            return;
        }
        state.setValue(UiState.loading(null));
        tokenProvider.requestIdToken(activityContext, this::onToken);
    }

    private void onToken(@NonNull Result<String> result) {
        if (!result.isSuccess()) {
            onFailure(result.getError());
            return;
        }
        authRepository.signInWithGoogleIdToken(result.getValue(), this::onProfile);
    }

    private void onProfile(@NonNull Result<UserProfile> result) {
        if (result.isSuccess() && result.getValue() != null) {
            AuthDestination destination = AuthGate.forProfile(result.getValue());
            state.setValue(UiState.success(destination));
            navigation.setValue(new ConsumableEvent<>(destination));
        } else if (result.isSuccess()) {
            onFailure(AppError.of(AppError.Kind.UNKNOWN, "Sign-in returned no profile"));
        } else {
            onFailure(result.getError());
        }
    }

    private void onFailure(@NonNull AppError error) {
        if (error.getKind() == AppError.Kind.CANCELLED) {
            state.setValue(null);
        } else {
            state.setValue(UiState.<AuthDestination>error(error, null));
        }
    }
}
