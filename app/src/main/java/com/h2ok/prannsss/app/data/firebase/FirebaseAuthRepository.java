package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.auth.CredentialStateClearer;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import javax.inject.Inject;

/** Firebase Auth + Firestore backed {@link AuthRepository}. */
public final class FirebaseAuthRepository implements AuthRepository {

    private final FirebaseAuth auth;
    private final FirebaseFirestore db;
    private final StationRepository stationRepository;
    private final CredentialStateClearer credentialStateClearer;

    @Inject
    public FirebaseAuthRepository(FirebaseAuth auth, FirebaseFirestore db,
            StationRepository stationRepository, CredentialStateClearer credentialStateClearer) {
        this.auth = auth;
        this.db = db;
        this.stationRepository = stationRepository;
        this.credentialStateClearer = credentialStateClearer;
    }

    @Nullable
    @Override
    public String currentUid() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null ? null : user.getUid();
    }

    @Nullable
    @Override
    public String currentEmail() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null ? null : user.getEmail();
    }

    @Override
    public void signOut() {
        auth.signOut();
        credentialStateClearer.clear();
    }

    @Override
    public void signInWithGoogleIdToken(@NonNull String idToken,
            @NonNull Callback<UserProfile> callback) {
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        auth.signInWithCredential(credential).addOnCompleteListener(task -> {
            FirebaseUser user = task.isSuccessful() ? task.getResult().getUser() : null;
            if (!task.isSuccessful()) {
                TaskResults.fail(callback, task.getException());
            } else if (user == null || user.getEmail() == null) {
                callback.onResult(Result.failure(AppError.of(AppError.Kind.NOT_SIGNED_IN,
                        "Google account has no email")));
            } else {
                loadOrCreateProfile(user, callback);
            }
        });
    }

    private void loadOrCreateProfile(FirebaseUser user, Callback<UserProfile> callback) {
        DocumentReference userRef = db.collection(FirestorePaths.USERS).document(user.getUid());
        userRef.get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                TaskResults.fail(callback, task.getException());
            } else if (task.getResult().exists()) {
                finish(task.getResult(), callback);
            } else {
                createProfile(user, userRef, callback);
            }
        });
    }

    private void createProfile(FirebaseUser user, DocumentReference userRef,
            Callback<UserProfile> callback) {
        String email = user.getEmail().toLowerCase(Locale.ROOT);
        db.collection(FirestorePaths.OWNERS).document(email).get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                TaskResults.fail(callback, task.getException());
                return;
            }
            Role role = task.getResult().exists() ? Role.OWNER : Role.BUYER;
            Map<String, Object> data = new HashMap<>();
            data.put(FirestorePaths.ROLE, role.wireValue());
            data.put(FirestorePaths.FULL_NAME,
                    user.getDisplayName() == null ? "" : user.getDisplayName().trim());
            data.put(FirestorePaths.EMAIL, email);
            data.put(FirestorePaths.ONBOARDING_COMPLETE, role == Role.OWNER);
            data.put(FirestorePaths.CREATED_AT, FieldValue.serverTimestamp());
            data.put(FirestorePaths.UPDATED_AT, FieldValue.serverTimestamp());
            userRef.set(data).addOnCompleteListener(write -> {
                if (!write.isSuccessful()) {
                    TaskResults.fail(callback, write.getException());
                    return;
                }
                userRef.get().addOnCompleteListener(read -> {
                    if (read.isSuccessful()) {
                        finish(read.getResult(), callback);
                    } else {
                        TaskResults.fail(callback, read.getException());
                    }
                });
            });
        });
    }

    private void finish(DocumentSnapshot snap, Callback<UserProfile> callback) {
        UserProfile profile;
        try {
            profile = UserProfileMapper.fromMap(snap.getId(), snap.getData());
        } catch (RuntimeException e) {
            callback.onResult(Result.failure(TaskResults.corrupt(e)));
            return;
        }
        if (profile.getRole() != Role.OWNER) {
            callback.onResult(Result.success(profile));
            return;
        }
        stationRepository.ensureDefaults(result -> {
            if (result.isSuccess()) {
                callback.onResult(Result.success(profile));
            } else {
                callback.onResult(Result.failure(result.getError()));
            }
        });
    }

    @Override
    public void reauthenticateAndDeleteAccount(@NonNull String idToken,
            @NonNull Callback<Void> callback) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            callback.onResult(Result.failure(
                    AppError.of(AppError.Kind.NOT_SIGNED_IN, "Not signed in")));
            return;
        }
        AuthCredential credential = GoogleAuthProvider.getCredential(idToken, null);
        user.reauthenticate(credential).addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                deleteUserData(user, callback);
            } else {
                TaskResults.fail(callback, task.getException());
            }
        });
    }

    private void deleteUserData(FirebaseUser user, Callback<Void> callback) {
        String uid = user.getUid();
        DocumentReference userRef = db.collection(FirestorePaths.USERS).document(uid);
        userRef.collection(FirestorePaths.ADDRESSES).get().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                TaskResults.fail(callback, task.getException());
                return;
            }
            WriteBatch batch = db.batch();
            for (DocumentSnapshot doc : task.getResult().getDocuments()) {
                batch.delete(doc.getReference());
            }
            batch.delete(userRef);
            batch.delete(db.collection(FirestorePaths.CUSTOMERS).document(uid));
            batch.commit().addOnCompleteListener(write -> {
                if (!write.isSuccessful()) {
                    TaskResults.fail(callback, write.getException());
                } else {
                    deleteUser(user, callback);
                }
            });
        });
    }

    private void deleteUser(FirebaseUser user, Callback<Void> callback) {
        user.delete().addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                credentialStateClearer.clear();
                callback.onResult(Result.success(null));
            } else {
                TaskResults.fail(callback, task.getException());
            }
        });
    }
}
