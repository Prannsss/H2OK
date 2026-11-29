package com.h2ok.prannsss.app.ui.auth;

import android.content.Context;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;

/** Test double: returns a fixed token or error synchronously. */
class FakeGoogleIdTokenProvider implements GoogleIdTokenProvider {

    private String token = "token";
    private AppError error;
    private int calls;

    void setError(AppError error) {
        this.error = error;
    }

    int getCalls() {
        return calls;
    }

    @Override
    public void requestIdToken(@NonNull Context activityContext,
            @NonNull Callback<String> callback) {
        calls++;
        callback.onResult(error == null ? Result.success(token) : Result.failure(error));
    }
}
