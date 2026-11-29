package com.h2ok.prannsss.app.ui.owner;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.owner.inventory.LowStockCounter;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/** State and actions of the Settings tab. */
@HiltViewModel
public class SettingsViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final LowStockCounter lowStockCounter;
    private final MutableLiveData<ConsumableEvent<Boolean>> signedOut = new MutableLiveData<>();

    /**
     * Creates the view model.
     *
     * @param authRepository the sign-in store
     * @param lowStockCounter counts the inventory items under their reorder level
     */
    @Inject
    public SettingsViewModel(@NonNull AuthRepository authRepository,
            @NonNull LowStockCounter lowStockCounter) {
        this.authRepository = Objects.requireNonNull(authRepository, "authRepository");
        this.lowStockCounter = Objects.requireNonNull(lowStockCounter, "lowStockCounter");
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
        authRepository.signOut();
        signedOut.setValue(new ConsumableEvent<>(Boolean.TRUE));
    }
}
