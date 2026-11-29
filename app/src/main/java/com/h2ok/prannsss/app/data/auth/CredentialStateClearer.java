package com.h2ok.prannsss.app.data.auth;

/** Forgets the device-level Google sign-in state (Credential Manager) after sign-out. */
@FunctionalInterface
public interface CredentialStateClearer {

    /** Clears the stored credential state. Failures are logged, never thrown. */
    void clear();
}
