package com.h2ok.prannsss.app.di;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.PersistentCacheSettings;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/** Provides the Firebase singletons. */
@Module
@InstallIn(SingletonComponent.class)
public final class FirebaseModule {

    private FirebaseModule() {
    }

    /** Provides the Firebase Auth instance. */
    @Provides
    @Singleton
    static FirebaseAuth provideAuth() {
        return FirebaseAuth.getInstance();
    }

    /** Provides Firestore with the persistent offline cache enabled. */
    @Provides
    @Singleton
    static FirebaseFirestore provideFirestore() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.setFirestoreSettings(new FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                .build());
        return db;
    }
}
