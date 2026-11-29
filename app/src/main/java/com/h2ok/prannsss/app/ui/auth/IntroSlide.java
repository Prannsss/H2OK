package com.h2ok.prannsss.app.ui.auth;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

/** One immutable page of the intro carousel. */
public final class IntroSlide {

    @DrawableRes private final int imageRes;
    @StringRes private final int titleRes;
    @StringRes private final int bodyRes;

    /**
     * Creates a slide.
     *
     * @param imageRes the illustration
     * @param titleRes the title string
     * @param bodyRes the body string
     */
    public IntroSlide(@DrawableRes int imageRes, @StringRes int titleRes, @StringRes int bodyRes) {
        this.imageRes = imageRes;
        this.titleRes = titleRes;
        this.bodyRes = bodyRes;
    }

    @DrawableRes
    public int getImageRes() {
        return imageRes;
    }

    @StringRes
    public int getTitleRes() {
        return titleRes;
    }

    @StringRes
    public int getBodyRes() {
        return bodyRes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof IntroSlide)) {
            return false;
        }
        IntroSlide other = (IntroSlide) o;
        return imageRes == other.imageRes && titleRes == other.titleRes
                && bodyRes == other.bodyRes;
    }

    @Override
    public int hashCode() {
        return 31 * (31 * imageRes + titleRes) + bodyRes;
    }

    @NonNull
    @Override
    public String toString() {
        return "IntroSlide{" + imageRes + ", " + titleRes + ", " + bodyRes + '}';
    }
}
