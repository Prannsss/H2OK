package com.h2ok.prannsss.app.data.fake;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.domain.model.UserProfile;

/** In-memory {@link AuthRepository} for ViewModel tests. Callbacks run synchronously. */
public class FakeAuthRepository implements AuthRepository {

    private String uid;
    private String email;
    private UserProfile profileToReturn;
    private AppError failure;
    private int signOutCount;
    private int deleteCount;
    private String lastIdToken;
    private String lastReauthToken;

    /** Pretends a user is already signed in. */
    public void setSignedIn(@Nullable String uid, @Nullable String email) {
        this.uid = uid;
        this.email = email;
    }

    /** Sets the profile a successful sign-in returns (and signs that user in). */
    public void setProfileToReturn(@Nullable UserProfile profile) {
        this.profileToReturn = profile;
    }

    /** Makes the next sign-in and delete-account calls fail with the error; null clears it. */
    public void setFailure(@Nullable AppError error) {
        this.failure = error;
    }

    public int getSignOutCount() {
        return signOutCount;
    }

    public int getDeleteCount() {
        return deleteCount;
    }

    @Nullable
    public String getLastReauthToken() {
        return lastReauthToken;
    }

    @Nullable
    public String getLastIdToken() {
        return lastIdToken;
    }

    @Nullable
    @Override
    public String currentUid() {
        return uid;
    }

    @Nullable
    @Override
    public String currentEmail() {
        return email;
    }

    @Override
    public void signInWithGoogleIdToken(@NonNull String idToken,
            @NonNull Callback<UserProfile> callback) {
        lastIdToken = idToken;
        if (failure != null) {
            callback.onResult(Result.failure(failure));
        } else if (profileToReturn == null) {
            callback.onResult(Result.failure(
                    AppError.of(AppError.Kind.UNKNOWN, "No profile configured")));
        } else {
            uid = profileToReturn.getUid();
            email = profileToReturn.getEmail();
            callback.onResult(Result.success(profileToReturn));
        }
    }

    @Override
    public void signOut() {
        signOutCount++;
        uid = null;
        email = null;
    }

    @Override
    public void reauthenticateAndDeleteAccount(@NonNull String idToken,
            @NonNull Callback<Void> callback) {
        lastReauthToken = idToken;
        if (failure != null) {
            callback.onResult(Result.failure(failure));
            return;
        }
        deleteCount++;
        uid = null;
        email = null;
        callback.onResult(Result.success(null));
    }
}
