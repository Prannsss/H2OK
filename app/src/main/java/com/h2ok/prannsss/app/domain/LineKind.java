package com.h2ok.prannsss.app.domain;

/** Whether a cart line is a water refill or an add-on product. */
public enum LineKind {

    /** A refill of a container size with a water type. */
    REFILL,
    /** An add-on product such as a cap. */
    ADDON
}
