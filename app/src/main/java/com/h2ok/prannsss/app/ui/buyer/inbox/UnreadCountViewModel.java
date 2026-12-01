package com.h2ok.prannsss.app.ui.buyer.inbox;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.NotificationRepository;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/** The number of unread notifications of the signed-in buyer, for the bell badge. */
@HiltViewModel
public class UnreadCountViewModel extends ViewModel {

    private final MediatorLiveData<Integer> unread = new MediatorLiveData<>();

    /**
     * Creates the view model and starts following the count. A failure or a signed-out user leaves it at 0.
     *
     * @param auth tells who is signed in
     * @param notifications the inbox store
     */
    @Inject
    public UnreadCountViewModel(@NonNull AuthRepository auth, @NonNull NotificationRepository notifications) {
        Objects.requireNonNull(auth, "auth");
        Objects.requireNonNull(notifications, "notifications");
        unread.setValue(0);
        String uid = auth.currentUid();
        if (uid != null) {
            unread.addSource(notifications.observeUnreadCount(uid), this::onResult);
        }
    }

    /**
     * Returns the unread count.
     *
     * @return live count, never null
     */
    @NonNull
    public LiveData<Integer> getUnreadCount() {
        return unread;
    }

    private void onResult(@Nullable Result<Integer> result) {
        Integer value = result != null && result.isSuccess() ? result.getValue() : null;
        unread.setValue(value == null ? 0 : value);
    }
}
