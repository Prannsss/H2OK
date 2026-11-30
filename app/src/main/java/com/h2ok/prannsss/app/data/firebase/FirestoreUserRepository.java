package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import javax.inject.Inject;

/** Firestore-backed {@link UserRepository} for {@code users/{uid}} and {@code customers/{uid}}. */
public final class FirestoreUserRepository implements UserRepository {

    private static final long INITIAL_COUNT = 0L;

    private final FirebaseFirestore db;

    @Inject
    public FirestoreUserRepository(FirebaseFirestore db) {
        this.db = db;
    }

    private DocumentReference userRef(String uid) {
        return db.collection(FirestorePaths.USERS).document(uid);
    }

    private DocumentReference customerRef(String uid) {
        return db.collection(FirestorePaths.CUSTOMERS).document(uid);
    }

    @NonNull
    @Override
    public LiveData<Result<UserProfile>> observeProfile(@NonNull String uid) {
        return new SnapshotLiveData<>(sink -> userRef(uid).addSnapshotListener((snap, error) -> {
            if (error != null) {
                sink.accept(Result.failure(ErrorMapper.map(error)));
            } else if (snap == null) {
                sink.accept(Result.failure(
                        AppError.of(AppError.Kind.NOT_FOUND, "Profile not found")));
            } else {
                sink.accept(UserProfileMapper.toResult(snap.getId(), snap.exists(),
                        snap.getMetadata().isFromCache(), snap.getData()));
            }
        }));
    }

    @Override
    public void completeOnboarding(@NonNull String uid, @NonNull String fullName,
            @NonNull PhoneNumber mobile, @NonNull Address firstAddress,
            @NonNull Callback<Void> callback) {
        db.collection(FirestorePaths.STATION).document(FirestorePaths.SETTINGS_DOC).get()
                .addOnCompleteListener(task -> {
                    long creditLimit = StationSettings.defaults().getDefaultCreditLimitCentavos();
                    if (task.isSuccessful() && task.getResult().exists()) {
                        Long stored = task.getResult().getLong(FirestorePaths.DEFAULT_CREDIT_LIMIT);
                        if (stored != null) {
                            creditLimit = stored;
                        }
                    }
                    commitOnboarding(uid, fullName, mobile, firstAddress, creditLimit, callback);
                });
    }

    private void commitOnboarding(String uid, String fullName, PhoneNumber mobile,
            Address firstAddress, long creditLimit, Callback<Void> callback) {
        WriteBatch batch = db.batch();

        Map<String, Object> user = new HashMap<>();
        user.put(FirestorePaths.FULL_NAME, fullName.trim());
        user.put(FirestorePaths.MOBILE, mobile.e164());
        user.put(FirestorePaths.ONBOARDING_COMPLETE, true);
        user.put(FirestorePaths.PRIVACY_CONSENT_AT, FieldValue.serverTimestamp());
        user.put(FirestorePaths.UPDATED_AT, FieldValue.serverTimestamp());
        batch.update(userRef(uid), user);

        Address address = firstAddress.withDefault(true);
        Map<String, Object> addressData = AddressMapper.toMap(address);
        addressData.put(FirestorePaths.CREATED_AT, FieldValue.serverTimestamp());
        DocumentReference addressRef = userRef(uid).collection(FirestorePaths.ADDRESSES)
                .document();
        batch.set(addressRef, addressData);

        Map<String, Object> customer = new HashMap<>();
        customer.put(FirestorePaths.CUSTOMER_UID, uid);
        customer.put(FirestorePaths.CUSTOMER_NAME, fullName.trim());
        customer.put(FirestorePaths.CUSTOMER_MOBILE, mobile.e164());
        customer.put(FirestorePaths.CUSTOMER_ADDRESS, address.singleLine());
        customer.put(FirestorePaths.CUSTOMER_LANDMARK, address.getLandmark());
        customer.put(FirestorePaths.CREDIT_ENABLED, false);
        customer.put(FirestorePaths.CREDIT_LIMIT, creditLimit);
        customer.put(FirestorePaths.BALANCE, INITIAL_COUNT);
        customer.put(FirestorePaths.GALLONS_HELD, INITIAL_COUNT);
        customer.put(FirestorePaths.TOTAL_SPENT, INITIAL_COUNT);
        customer.put(FirestorePaths.ORDER_COUNT, INITIAL_COUNT);
        customer.put(FirestorePaths.CREATED_AT, FieldValue.serverTimestamp());
        batch.set(customerRef(uid), customer);

        TaskResults.deliverVoid(batch.commit(), callback);
    }

    @Override
    public void updateFullName(@NonNull String uid, @NonNull String fullName,
            @NonNull Callback<Void> callback) {
        String name = fullName.trim();
        commitProfileChange(uid, callback,
                batch -> batch.update(userRef(uid), FirestorePaths.FULL_NAME, name,
                        FirestorePaths.UPDATED_AT, FieldValue.serverTimestamp()),
                batch -> batch.update(customerRef(uid), FirestorePaths.CUSTOMER_NAME, name));
    }

    @Override
    public void updateMobile(@NonNull String uid, @NonNull PhoneNumber mobile,
            @NonNull Callback<Void> callback) {
        commitProfileChange(uid, callback,
                batch -> batch.update(userRef(uid), FirestorePaths.MOBILE, mobile.e164(),
                        FirestorePaths.UPDATED_AT, FieldValue.serverTimestamp()),
                batch -> batch.update(customerRef(uid), FirestorePaths.CUSTOMER_MOBILE,
                        mobile.e164()));
    }

    @Override
    public void clearMobile(@NonNull String uid, @NonNull Callback<Void> callback) {
        WriteBatch batch = db.batch();
        batch.update(userRef(uid), FirestorePaths.MOBILE, FieldValue.delete(),
                FirestorePaths.UPDATED_AT, FieldValue.serverTimestamp());
        TaskResults.deliverVoid(batch.commit(), callback);
    }

    /**
     * Applies a change to the user document and, only when the person has a customer record (a
     * buyer), to that record in the same batch. An owner has no customer record, and updating a
     * missing document would fail the whole batch.
     */
    private void commitProfileChange(String uid, Callback<Void> callback,
            Consumer<WriteBatch> userChange, Consumer<WriteBatch> customerChange) {
        customerRef(uid).get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                TaskResults.fail(callback, task.getException());
                return;
            }
            WriteBatch batch = db.batch();
            userChange.accept(batch);
            if (task.getResult().exists()) {
                customerChange.accept(batch);
            }
            TaskResults.deliverVoid(batch.commit(), callback);
        });
    }
}
