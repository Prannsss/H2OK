package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;

/**
 * Turns a {@link StatusNotice} into the words the buyer reads. The domain has no Android resources, so
 * the real implementation ({@code data.notify.ResourceNoticeTexts}) reads {@code strings_notice.xml};
 * tests use a plain-English one.
 */
public interface NoticeTexts {

    /**
     * Returns the headline.
     *
     * @param notice the notice, required
     * @return the title, never blank
     */
    @NonNull
    String title(@NonNull StatusNotice notice);

    /**
     * Returns the detail line.
     *
     * @param notice the notice, required
     * @return the body, may be empty
     */
    @NonNull
    String body(@NonNull StatusNotice notice);
}
