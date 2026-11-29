package com.h2ok.prannsss.app.ui.auth;

import android.text.TextWatcher;

/** A {@link TextWatcher} with empty before/on-change callbacks, so subclasses override one. */
abstract class SimpleTextWatcher implements TextWatcher {

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        // Not needed.
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
        // Not needed.
    }
}
