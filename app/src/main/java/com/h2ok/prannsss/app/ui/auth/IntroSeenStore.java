package com.h2ok.prannsss.app.ui.auth;

/** Remembers whether the first-run intro carousel was shown. */
public interface IntroSeenStore {

    /**
     * Tells whether the intro was already shown.
     *
     * @return true once {@link #markIntroSeen()} was called
     */
    boolean isIntroSeen();

    /** Records that the intro was shown. */
    void markIntroSeen();
}
