package com.h2ok.prannsss.app.ui.auth;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.domain.text.NameCase;
import com.h2ok.prannsss.app.domain.text.TextNormalizer;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/** Drives the three-step buyer onboarding: validation, step state, the email choice and the final save. */
@HiltViewModel
public class OnboardingViewModel extends ViewModel {

    /** First step: name and mobile. */
    public static final int STEP_ABOUT = 1;
    /** Second step: address and consent. */
    public static final int STEP_ADDRESS = 2;
    /** Third step: stay in the loop (email and notification choices). */
    public static final int STEP_STAY = 3;
    /** How many steps the sign-up meter counts. */
    public static final int STEP_COUNT = 3;

    private final AuthRepository authRepository;
    private final UserRepository userRepository;
    private final NetworkStatus networkStatus;
    private final OnboardingEmailChoice emailChoice;
    private final MutableLiveData<Boolean> emailNotifications = new MutableLiveData<>(Boolean.TRUE);
    private final MutableLiveData<Integer> step = new MutableLiveData<>(STEP_ABOUT);
    private final MutableLiveData<OnboardingErrors> errors =
            new MutableLiveData<>(OnboardingErrors.none());
    private final MutableLiveData<UiState<AuthDestination>> submitState = new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<AppError>> submitErrors =
            new MutableLiveData<>();
    private final MutableLiveData<ConsumableEvent<Boolean>> signedOut = new MutableLiveData<>();
    private final MediatorLiveData<String> suggestedName = new MediatorLiveData<>();

    /**
     * Creates the view model.
     *
     * @param authRepository gives the signed-in uid
     * @param userRepository profile source and onboarding writer
     * @param networkStatus tells whether a write can complete
     */
    public OnboardingViewModel(@NonNull AuthRepository authRepository,
            @NonNull UserRepository userRepository, @NonNull NetworkStatus networkStatus) {
        this(authRepository, userRepository, networkStatus, new OnboardingEmailChoice() {
            @Override
            public void save(boolean enabled) {
                // No email switches in this setup.
            }

            @Override
            public void sync() {
                // Nothing to copy.
            }
        });
    }

    /**
     * Creates the view model.
     *
     * @param authRepository gives the signed-in uid
     * @param userRepository profile source and onboarding writer
     * @param networkStatus tells whether a write can complete
     * @param emailChoice saves the email choice of the last step
     */
    @Inject
    public OnboardingViewModel(@NonNull AuthRepository authRepository,
            @NonNull UserRepository userRepository, @NonNull NetworkStatus networkStatus,
            @NonNull OnboardingEmailChoice emailChoice) {
        this.emailChoice = Objects.requireNonNull(emailChoice, "emailChoice");
        this.authRepository = Objects.requireNonNull(authRepository, "authRepository");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        String uid = authRepository.currentUid();
        if (uid != null) {
            suggestedName.addSource(userRepository.observeProfile(uid), this::onProfile);
        }
    }

    /**
     * Returns the current step.
     *
     * @return {@link #STEP_ABOUT}, {@link #STEP_ADDRESS} or {@link #STEP_STAY}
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
     * Returns one-time save failures, so the screen shows each message once and not again
     * after a rotation.
     *
     * @return no value until a save fails
     */
    @NonNull
    public LiveData<ConsumableEvent<AppError>> getSubmitErrors() {
        return submitErrors;
    }

    /**
     * Emits once after the person chose to use a different account and was signed out.
     *
     * @return no value until sign-out
     */
    @NonNull
    public LiveData<ConsumableEvent<Boolean>> getSignedOut() {
        return signedOut;
    }

    /** Signs out so the person can pick another Google account, and asks to restart routing. */
    public void useDifferentAccount() {
        authRepository.signOut();
        signedOut.setValue(new ConsumableEvent<>(Boolean.TRUE));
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
     * Returns the "Email notifications" switch of the last step.
     *
     * @return true (the default) when the person wants the emails
     */
    @NonNull
    public LiveData<Boolean> getEmailNotifications() {
        return emailNotifications;
    }

    /**
     * Remembers the "Email notifications" switch; it is saved when onboarding is finished.
     *
     * @param enabled true to get both emails
     */
    public void setEmailNotifications(boolean enabled) {
        emailNotifications.setValue(enabled);
    }

    /**
     * Validates step 2 (address and consent) and moves to step 3 when it is fine.
     *
     * @param line the address line
     * @param barangay the barangay
     * @param city the city
     * @param consent whether the privacy box is ticked
     */
    public void continueFromAddress(@NonNull String line, @NonNull String barangay, @NonNull String city,
            boolean consent) {
        OnboardingErrors found = OnboardingValidator.validateAddress(line, barangay, city, consent);
        errors.setValue(found);
        if (found.isEmpty()) {
            step.setValue(STEP_STAY);
        }
    }

    /**
     * Goes back one step.
     *
     * @return true if the step changed, false when already on step 1
     */
    public boolean back() {
        Integer current = step.getValue();
        if (Integer.valueOf(STEP_STAY).equals(current)) {
            step.setValue(STEP_ADDRESS);
            return true;
        }
        if (Integer.valueOf(STEP_ADDRESS).equals(current)) {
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
            if (Integer.valueOf(STEP_STAY).equals(step.getValue())) {
                step.setValue(STEP_ADDRESS);
            }
            return;
        }
        String uid = authRepository.currentUid();
        if (uid == null) {
            fail(AppError.of(AppError.Kind.NOT_SIGNED_IN, "No signed-in user"));
            return;
        }
        if (!networkStatus.isOnline()) {
            fail(AppError.of(AppError.Kind.NETWORK, "Offline"));
            return;
        }
        Address firstAddress = Address.builder()
                .line(TextNormalizer.singleLine(line))
                .barangay(TextNormalizer.singleLine(barangay))
                .city(TextNormalizer.singleLine(city))
                .landmark(TextNormalizer.singleLine(landmark))
                .isDefault(true)
                .build();
        emailChoice.save(!Boolean.FALSE.equals(emailNotifications.getValue()));
        submitState.setValue(UiState.loading(null));
        userRepository.completeOnboarding(uid, NameCase.title(fullName),
                Objects.requireNonNull(PhoneNumber.parseFlexible(mobile), "mobile passed validation"),
                firstAddress, this::onSaved);
    }

    private void onSaved(@NonNull Result<Void> result) {
        if (result.isSuccess()) {
            emailChoice.sync();
            submitState.setValue(UiState.success(AuthDestination.BUYER_HOME));
        } else {
            fail(result.getError());
        }
    }

    private void fail(AppError error) {
        submitState.setValue(UiState.<AuthDestination>error(error, null));
        submitErrors.setValue(new ConsumableEvent<>(error));
    }

    private void onProfile(Result<UserProfile> result) {
        if (result != null && result.isSuccess() && result.getValue() != null
                && !result.getValue().getFullName().trim().isEmpty()) {
            suggestedName.setValue(result.getValue().getFullName());
        }
    }
}
