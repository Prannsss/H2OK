package com.h2ok.prannsss.app.data.firebase;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.h2ok.prannsss.app.core.AppError;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class ErrorMapperTest {

    private static AppError.Kind kind(FirebaseFirestoreException.Code code) {
        return ErrorMapper.map(new FirebaseFirestoreException("m", code)).getKind();
    }

    @Test
    public void firestoreCodes() {
        assertEquals(AppError.Kind.NETWORK, kind(FirebaseFirestoreException.Code.UNAVAILABLE));
        assertEquals(AppError.Kind.NETWORK, kind(FirebaseFirestoreException.Code.DEADLINE_EXCEEDED));
        assertEquals(AppError.Kind.PERMISSION_DENIED, kind(FirebaseFirestoreException.Code.PERMISSION_DENIED));
        assertEquals(AppError.Kind.NOT_SIGNED_IN, kind(FirebaseFirestoreException.Code.UNAUTHENTICATED));
        assertEquals(AppError.Kind.NOT_FOUND, kind(FirebaseFirestoreException.Code.NOT_FOUND));
        assertEquals(AppError.Kind.CANCELLED, kind(FirebaseFirestoreException.Code.CANCELLED));
        assertEquals(AppError.Kind.INVALID_INPUT, kind(FirebaseFirestoreException.Code.INVALID_ARGUMENT));
        assertEquals(AppError.Kind.UNKNOWN, kind(FirebaseFirestoreException.Code.INTERNAL));
    }

    @Test
    public void networkAndAuthExceptions() {
        assertEquals(AppError.Kind.NETWORK, ErrorMapper.map(new FirebaseNetworkException("x")).getKind());
        assertEquals(AppError.Kind.REQUIRES_RECENT_LOGIN,
                ErrorMapper.map(new FirebaseAuthRecentLoginRequiredException("c", "m")).getKind());
    }

    @Test
    public void genericAndNull() {
        Exception e = new IllegalStateException("s");
        AppError mapped = ErrorMapper.map(e);
        assertEquals(AppError.Kind.UNKNOWN, mapped.getKind());
        assertSame(e, mapped.getCause());
        assertEquals(AppError.Kind.INVALID_INPUT,
                ErrorMapper.map(new IllegalArgumentException("i")).getKind());
        assertEquals(AppError.Kind.UNKNOWN, ErrorMapper.map(null).getKind());
    }
}
