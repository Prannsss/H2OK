package com.h2ok.prannsss.app.ui.auth;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.R;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.List;

import javax.inject.Inject;

/** Holds the intro carousel's slides and remembers that it was shown. */
@HiltViewModel
public class IntroViewModel extends ViewModel {

    private static final List<IntroSlide> SLIDES = List.of(
            new IntroSlide(R.drawable.onboarding_order, R.string.auth_intro_order_title,
                    R.string.auth_intro_order_body),
            new IntroSlide(R.drawable.onboarding_track, R.string.auth_intro_track_title,
                    R.string.auth_intro_track_body),
            new IntroSlide(R.drawable.onboarding_schedule, R.string.auth_intro_schedule_title,
                    R.string.auth_intro_schedule_body));

    private final IntroSeenStore introSeenStore;

    /**
     * Creates the view model.
     *
     * @param introSeenStore first-run flag
     */
    @Inject
    public IntroViewModel(@NonNull IntroSeenStore introSeenStore) {
        this.introSeenStore = introSeenStore;
    }

    /**
     * Returns the slides in display order.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<IntroSlide> getSlides() {
        return SLIDES;
    }

    /**
     * Tells whether a page is the last one.
     *
     * @param page zero-based page index
     * @return true for the final slide
     */
    public boolean isLastPage(int page) {
        return page >= SLIDES.size() - 1;
    }

    /** Records that the intro was shown so it is skipped next time. */
    public void markSeen() {
        introSeenStore.markIntroSeen();
    }
}
