package com.h2ok.prannsss.app.previews;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.ui.motion.AnimatorScale;

import org.junit.rules.ExternalResource;

/**
 * Runs a preview test with system animations off ("Remove animations"), so meters, charts and
 * counted numbers are drawn in their end state instead of at the first frame of their motion.
 * Add it to every preview test class as {@code @Rule public final NoMotionRule noMotion = ...}.
 */
public final class NoMotionRule extends ExternalResource {

    @Override
    protected void before() {
        Context context = ApplicationProvider.getApplicationContext();
        AnimatorScale.set(context, 0f);
    }

    @Override
    protected void after() {
        AnimatorScale.reset();
    }
}
