package com.h2ok.prannsss.app.data.fake;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.auth.GoogleIdTokenProvider;

/** Test double: returns a fixed token or error synchronously. */
public class FakeGoogleIdTokenProvider implements GoogleIdTokenProvider {

    private String token = "token";
    private AppError error;
    private int calls;

    /** Makes the next requests fail with the error; null clears it. */
    public void setError(@Nullable AppError error) {
        this.error = error;
    }

    public int getCalls() {
        return calls;
    }

    @Override
    public void requestIdToken(@NonNull Context activityContext,
            @NonNull Callback<String> callback) {
        calls++;
        callback.onResult(error == null ? Result.success(token) : Result.failure(error));
    }
}
