package com.h2ok.prannsss.app.ui.owner.orders;

import androidx.annotation.NonNull;

/** Something that can show an {@link OrderNotice}, such as the fragment that hosts a sheet. */
@FunctionalInterface
public interface OrderNoticeHost {

    /**
     * Shows a message, for example in a Snackbar.
     *
     * @param notice what happened
     */
    void showNotice(@NonNull OrderNotice notice);
}
