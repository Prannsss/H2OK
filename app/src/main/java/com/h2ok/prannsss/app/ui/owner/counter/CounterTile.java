package com.h2ok.prannsss.app.ui.owner.counter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.CartLine;

import java.util.Objects;

/** One product the owner can tap on the counter: a refill (size and water type) or an add-on. */
public final class CounterTile {

    private static final String NAME_SEPARATOR = " · ";

    private final CartLine line;
    private final String title;
    private final String subtitle;
    private final long priceCentavos;

    /**
     * Creates a tile.
     *
     * @param line the cart line one tap adds (count 1)
     * @param title the main name, for example the container size
     * @param subtitle a second line such as the water type, or null
     * @param priceCentavos the price of one, zero or more
     */
    public CounterTile(@NonNull CartLine line, @NonNull String title, @Nullable String subtitle,
            long priceCentavos) {
        if (priceCentavos < 0) {
            throw new IllegalArgumentException("price must be >= 0: " + priceCentavos);
        }
        this.line = Objects.requireNonNull(line, "line");
        this.title = Objects.requireNonNull(title, "title");
        this.subtitle = subtitle;
        this.priceCentavos = priceCentavos;
    }

    /** Returns the cart line one tap adds. */
    @NonNull
    public CartLine getLine() {
        return line;
    }

    /** Returns the id that identifies the product in the cart. */
    @NonNull
    public String getRefId() {
        return line.getRefId();
    }

    /** Returns the main name. */
    @NonNull
    public String getTitle() {
        return title;
    }

    /** Returns the second line, or null. */
    @Nullable
    public String getSubtitle() {
        return subtitle;
    }

    /** Returns the price of one in centavos. */
    public long getPriceCentavos() {
        return priceCentavos;
    }

    /** Returns the name used on cart lines, such as "Round 5-gal · Purified". */
    @NonNull
    public String getFullName() {
        return subtitle == null ? title : title + NAME_SEPARATOR + subtitle;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CounterTile)) {
            return false;
        }
        CounterTile other = (CounterTile) o;
        return priceCentavos == other.priceCentavos && line.equals(other.line)
                && title.equals(other.title) && Objects.equals(subtitle, other.subtitle);
    }

    @Override
    public int hashCode() {
        return Objects.hash(line, title, subtitle, priceCentavos);
    }

    @NonNull
    @Override
    public String toString() {
        return "CounterTile{" + getFullName() + " " + priceCentavos + '}';
    }
}
