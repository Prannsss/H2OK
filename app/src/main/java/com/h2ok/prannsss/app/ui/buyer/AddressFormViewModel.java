package com.h2ok.prannsss.app.ui.buyer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.AddressRepository;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.text.TextNormalizer;
import com.h2ok.prannsss.app.ui.common.UiState;

import java.util.Objects;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/** Validates and saves the address in the add/edit sheet. */
@HiltViewModel
public class AddressFormViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final AddressRepository addressRepository;
    private final NetworkStatus networkStatus;
    private final MutableLiveData<AddressFormErrors> errors =
            new MutableLiveData<>(AddressFormErrors.none());
    private final MutableLiveData<UiState<Address>> saveState = new MutableLiveData<>();

    /**
     * Creates the view model.
     *
     * @param authRepository gives the signed-in user id
     * @param addressRepository the address store
     * @param networkStatus tells whether a write can complete
     */
    @Inject
    public AddressFormViewModel(@NonNull AuthRepository authRepository,
            @NonNull AddressRepository addressRepository, @NonNull NetworkStatus networkStatus) {
        this.authRepository = Objects.requireNonNull(authRepository, "authRepository");
        this.addressRepository = Objects.requireNonNull(addressRepository, "addressRepository");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
    }

    /** Returns which fields are currently flagged. */
    @NonNull
    public LiveData<AddressFormErrors> getErrors() {
        return errors;
    }

    /** Returns the save progress; no value until the first save is tried. */
    @NonNull
    public LiveData<UiState<Address>> getSaveState() {
        return saveState;
    }

    /**
     * Cleans the spacing of every field, validates the form and saves it, creating a new address or updating an existing one.
     *
     * @param id the address id when editing, or null when adding
     * @param line the street line
     * @param barangay the barangay
     * @param city the city
     * @param landmark an optional landmark, may be empty
     * @param makeDefault true to make this the default address
     */
    public void save(@Nullable String id, @NonNull String line, @NonNull String barangay,
            @NonNull String city, @NonNull String landmark, boolean makeDefault) {
        String cleanLine = TextNormalizer.singleLine(Objects.requireNonNull(line, "line"));
        String cleanBarangay = TextNormalizer.singleLine(Objects.requireNonNull(barangay, "barangay"));
        String cleanCity = TextNormalizer.singleLine(Objects.requireNonNull(city, "city"));
        String cleanLandmark = TextNormalizer.singleLine(Objects.requireNonNull(landmark, "landmark"));
        AddressFormErrors found = AddressFormErrors.validate(cleanLine, cleanBarangay, cleanCity);
        errors.setValue(found);
        if (found.hasErrors() || isSaving()) {
            return;
        }
        String uid = authRepository.currentUid();
        if (uid == null) {
            saveState.setValue(UiState.error(
                    AppError.of(AppError.Kind.NOT_SIGNED_IN, "No signed-in user"), null));
            return;
        }
        if (!networkStatus.isOnline()) {
            saveState.setValue(UiState.error(AppError.of(AppError.Kind.NETWORK, "Offline"), null));
            return;
        }
        Address address = Address.builder().id(id).line(cleanLine).barangay(cleanBarangay)
                .city(cleanCity).landmark(cleanLandmark).isDefault(makeDefault).build();
        saveState.setValue(UiState.loading(null));
        addressRepository.save(uid, address, result -> {
            if (result.isSuccess()) {
                saveState.setValue(UiState.success(Objects.requireNonNull(result.getValue())));
            } else {
                saveState.setValue(UiState.error(result.getError(), null));
            }
        });
    }

    private boolean isSaving() {
        UiState<Address> current = saveState.getValue();
        return current != null && current.isLoading();
    }
}
