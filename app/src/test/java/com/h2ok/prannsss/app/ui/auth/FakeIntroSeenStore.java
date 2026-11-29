package com.h2ok.prannsss.app.ui.auth;

/** Test double for {@link IntroSeenStore}. */
class FakeIntroSeenStore implements IntroSeenStore {

    private boolean seen;

    FakeIntroSeenStore(boolean seen) {
        this.seen = seen;
    }

    @Override
    public boolean isIntroSeen() {
        return seen;
    }

    @Override
    public void markIntroSeen() {
        seen = true;
    }
}
