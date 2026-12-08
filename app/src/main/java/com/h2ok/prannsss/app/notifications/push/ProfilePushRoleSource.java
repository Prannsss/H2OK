package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.UserRepository;
import com.h2ok.prannsss.app.domain.model.Role;
import com.h2ok.prannsss.app.domain.model.UserProfile;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/** {@link PushRoleSource} that reads the role from the user's profile (the first answer decides). */
@Singleton
public final class ProfilePushRoleSource implements PushRoleSource {

    private final UserRepository users;

    /**
     * Creates the source.
     *
     * @param users the profile store, required
     */
    @Inject
    public ProfilePushRoleSource(@NonNull UserRepository users) {
        this.users = Objects.requireNonNull(users, "users");
    }

    @MainThread
    @Override
    public void resolve(@NonNull String uid, @NonNull Callback<Role> callback) {
        Objects.requireNonNull(uid, "uid");
        Objects.requireNonNull(callback, "callback");
        LiveData<Result<UserProfile>> source = users.observeProfile(uid);
        source.observeForever(new Observer<Result<UserProfile>>() {
            @Override
            public void onChanged(Result<UserProfile> result) {
                if (result == null) {
                    return;
                }
                source.removeObserver(this);
                if (result.isSuccess() && result.getValue() != null) {
                    callback.onResult(Result.success(result.getValue().getRole()));
                } else if (!result.isSuccess()) {
                    callback.onResult(Result.failure(result.getError()));
                } else {
                    callback.onResult(Result.failure(
                            AppError.of(AppError.Kind.NOT_FOUND, "No profile")));
                }
            }
        });
    }
}
