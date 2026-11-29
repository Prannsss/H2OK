package com.h2ok.prannsss.app.ui.owner;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/** Actions of the Settings tab. */
@HiltViewModel
public class SettingsViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final MutableLiveData<ConsumableEvent<Boolean>> signedOut = new MutableLiveData<>();

    /**
     * Creates the view model.
     *
     * @param authRepository the sign-in store
     */
    @Inject
    public SettingsViewModel(@NonNull AuthRepository authRepository) {
        this.authRepository = Objects.requireNonNull(authRepository, "authRepository");
    }

    /** Emits once after the owner has been signed out. */
    @NonNull
    public LiveData<ConsumableEvent<Boolean>> getSignedOut() {
        return signedOut;
    }

    /** Signs the owner out and tells the screen to return to the launcher. */
    public void signOut() {
        authRepository.signOut();
        signedOut.setValue(new ConsumableEvent<>(Boolean.TRUE));
    }
}
