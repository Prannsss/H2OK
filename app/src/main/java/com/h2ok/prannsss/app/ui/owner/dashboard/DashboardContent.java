package com.h2ok.prannsss.app.ui.owner.dashboard;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.order.Greeting;
import com.h2ok.prannsss.app.domain.report.DashboardSummary;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * What the Dashboard shows: the day's summary, the greeting, and which sources could not be read.
 * Numbers of a failed source are left out by the screen, the rest stays. Immutable.
 */
public final class DashboardContent {

    /** The first hour the chart shows when the day has no sales before it. */
    public static final int DEFAULT_FIRST_HOUR = 6;
    /** The last hour the chart shows when the day has no sales after it. */
    public static final int DEFAULT_LAST_HOUR = 21;
    private static final int LAST_HOUR_OF_DAY = 23;

    private final DashboardSummary summary;
    private final Greeting.Period period;
    private final String firstName;
    private final Set<DashboardSource> failed;
    private final int currentHour;

    /**
     * Creates the content.
     *
     * @param summary the worked-out day, required
     * @param period the part of the day for the greeting, required
     * @param firstName the owner's first name, empty when unknown, required
     * @param failed the sources that could not be read, required
     * @param currentHour the Manila hour of the day, 0 to 23
     */
    public DashboardContent(@NonNull DashboardSummary summary, @NonNull Greeting.Period period,
            @NonNull String firstName, @NonNull Collection<DashboardSource> failed, int currentHour) {
        this.summary = Objects.requireNonNull(summary, "summary");
        this.period = Objects.requireNonNull(period, "period");
        this.firstName = Objects.requireNonNull(firstName, "firstName");
        Set<DashboardSource> copy = EnumSet.noneOf(DashboardSource.class);
        copy.addAll(Objects.requireNonNull(failed, "failed"));
        this.failed = Collections.unmodifiableSet(copy);
        this.currentHour = currentHour;
    }

    /**
     * Returns the worked-out day.
     *
     * @return the summary
     */
    @NonNull
    public DashboardSummary getSummary() {
        return summary;
    }

    /**
     * Returns the part of the day for the greeting.
     *
     * @return the period
     */
    @NonNull
    public Greeting.Period getPeriod() {
        return period;
    }

    /**
     * Returns the owner's first name.
     *
     * @return the name, empty when unknown
     */
    @NonNull
    public String getFirstName() {
        return firstName;
    }

    /**
     * Returns the Manila hour of the day, to highlight in the chart.
     *
     * @return 0 to 23
     */
    public int getCurrentHour() {
        return currentHour;
    }

    /**
     * Returns the sources that could not be read.
     *
     * @return an unmodifiable set, empty when all loaded
     */
    @NonNull
    public Set<DashboardSource> getFailed() {
        return failed;
    }

    /**
     * Tells if a source loaded.
     *
     * @param source the source, required
     * @return true when it could be read
     */
    public boolean isAvailable(@NonNull DashboardSource source) {
        return !failed.contains(Objects.requireNonNull(source, "source"));
    }

    /**
     * Returns the first hour the chart shows: 6 AM, or earlier when there are sales before it.
     *
     * @return 0 to 23
     */
    public int getChartFirstHour() {
        List<Long> totals = summary.getHourlyTotals();
        for (int hour = 0; hour < DEFAULT_FIRST_HOUR; hour++) {
            if (totals.get(hour) > 0L) {
                return hour;
            }
        }
        return DEFAULT_FIRST_HOUR;
    }

    /**
     * Returns the last hour the chart shows: 9 PM, or later when there are sales after it.
     *
     * @return 0 to 23
     */
    public int getChartLastHour() {
        List<Long> totals = summary.getHourlyTotals();
        for (int hour = LAST_HOUR_OF_DAY; hour > DEFAULT_LAST_HOUR; hour--) {
            if (totals.get(hour) > 0L) {
                return hour;
            }
        }
        return DEFAULT_LAST_HOUR;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof DashboardContent)) {
            return false;
        }
        DashboardContent other = (DashboardContent) o;
        return summary.equals(other.summary) && period == other.period && firstName.equals(other.firstName)
                && failed.equals(other.failed) && currentHour == other.currentHour;
    }

    @Override
    public int hashCode() {
        return Objects.hash(summary, period, firstName, failed, currentHour);
    }

    @NonNull
    @Override
    public String toString() {
        return "DashboardContent{" + summary + ", " + period + ", " + firstName + ", failed=" + failed + '}';
    }
}
