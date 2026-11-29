package com.h2ok.prannsss.app.ui.auth;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import javax.inject.Inject;

/** Drives the two-step buyer onboarding: validation, step state and the final save. */
@HiltViewModel
public class OnboardingViewModel extends ViewModel {

    /** First step: name and mobile. */
    public static final int STEP_ABOUT = 1;
    /** Second step: address and consent. */
    public static final int STEP_ADDRESS = 2;

    private final AuthRepository authRepository;
    private final UserRepository userRepository;
    private final MutableLiveData<Integer> step = new MutableLiveData<>(STEP_ABOUT);
    private final MutableLiveData<OnboardingErrors> errors =
            new MutableLiveData<>(OnboardingErrors.none());
    private final MutableLiveData<UiState<AuthDestination>> submitState = new MutableLiveData<>();
    private final MediatorLiveData<String> suggestedName = new MediatorLiveData<>();

    /**
     * Creates the view model.
     *
     * @param authRepository gives the signed-in uid
     * @param userRepository profile source and onboarding writer
     */
    @Inject
    public OnboardingViewModel(@NonNull AuthRepository authRepository,
            @NonNull UserRepository userRepository) {
        this.authRepository = authRepository;
        this.userRepository = userRepository;
        String uid = authRepository.currentUid();
        if (uid != null) {
            suggestedName.addSource(userRepository.observeProfile(uid), this::onProfile);
        }
    }

    /**
     * Returns the current step.
     *
     * @return {@link #STEP_ABOUT} or {@link #STEP_ADDRESS}
     */
    @NonNull
    public LiveData<Integer> getStep() {
        return step;
    }

    /**
     * Returns the inline validation problems.
     *
     * @return the latest errors, never null
     */
    @NonNull
    public LiveData<OnboardingErrors> getErrors() {
        return errors;
    }

    /**
     * Returns the save state.
     *
     * @return null until submitted, then loading, success (buyer home) or an error
     */
    @NonNull
    public LiveData<UiState<AuthDestination>> getSubmitState() {
        return submitState;
    }

    /**
     * Returns the name from the Google account, to prefill the name field.
     *
     * @return the name once the profile loads; blank names are not emitted
     */
    @NonNull
    public LiveData<String> getSuggestedName() {
        return suggestedName;
    }

    /**
     * Validates step 1 and moves to step 2 when it is fine.
     *
     * @param fullName the typed name
     * @param mobile the typed mobile number
     */
    public void continueFromAbout(@NonNull String fullName, @NonNull String mobile) {
        OnboardingErrors found = OnboardingValidator.validateAbout(fullName, mobile);
        errors.setValue(found);
        if (found.isEmpty()) {
            step.setValue(STEP_ADDRESS);
        }
    }

    /**
     * Goes back from step 2 to step 1.
     *
     * @return true if the step changed, false when already on step 1
     */
    public boolean back() {
        if (Integer.valueOf(STEP_ADDRESS).equals(step.getValue())) {
            errors.setValue(OnboardingErrors.none());
            step.setValue(STEP_ABOUT);
            return true;
        }
        return false;
    }

    /**
     * Validates everything and saves. Ignored while a save is running. When step 1 turns out
     * invalid the form returns to step 1.
     *
     * @param fullName the typed name
     * @param mobile the typed mobile number
     * @param line the address line
     * @param barangay the barangay
     * @param city the city
     * @param landmark the optional landmark, may be blank
     * @param consent whether the privacy box is ticked
     */
    public void submit(@NonNull String fullName, @NonNull String mobile, @NonNull String line,
            @NonNull String barangay, @NonNull String city, @NonNull String landmark,
            boolean consent) {
        UiState<AuthDestination> current = submitState.getValue();
        if (current != null && current.isLoading()) {
            return;
        }
        OnboardingErrors about = OnboardingValidator.validateAbout(fullName, mobile);
        OnboardingErrors address = OnboardingValidator.validateAddress(line, barangay, city, consent);
        if (!about.isEmpty()) {
            errors.setValue(about);
            step.setValue(STEP_ABOUT);
            return;
        }
        errors.setValue(address);
        if (!address.isEmpty()) {
            return;
        }
        String uid = authRepository.currentUid();
        if (uid == null) {
            submitState.setValue(UiState.<AuthDestination>error(
                    AppError.of(AppError.Kind.NOT_SIGNED_IN, "No signed-in user"), null));
            return;
        }
        Address firstAddress = Address.builder()
                .line(line.trim())
                .barangay(barangay.trim())
                .city(city.trim())
                .landmark(landmark.trim())
                .isDefault(true)
                .build();
        submitState.setValue(UiState.loading(null));
        userRepository.completeOnboarding(uid, fullName.trim(), PhoneNumber.parse(mobile),
                firstAddress, this::onSaved);
    }

    private void onSaved(@NonNull Result<Void> result) {
        if (result.isSuccess()) {
            submitState.setValue(UiState.success(AuthDestination.BUYER_HOME));
        } else {
            submitState.setValue(UiState.<AuthDestination>error(result.getError(), null));
        }
    }

    private void onProfile(Result<UserProfile> result) {
        if (result != null && result.isSuccess() && result.getValue() != null
                && !result.getValue().getFullName().trim().isEmpty()) {
            suggestedName.setValue(result.getValue().getFullName());
        }
    }
}
