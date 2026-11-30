package com.h2ok.prannsss.app.ui.owner.sales;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import androidx.annotation.NonNull;
import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.model.VoidReason;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

public class TodaySalesViewModelTest {

    private static final Instant NOW = SalesFixtures.SALE_TIME;
    private static final long SALE = 6_500L;

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeOrderRepository orders;
    private UiState<TodaySales> latest;
    private final Observer<UiState<TodaySales>> observer = state -> latest = state;

    @Before
    public void setUp() {
        orders = new FakeOrderRepository(Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private TodaySalesViewModel open(Clock clock) {
        TodaySalesViewModel viewModel = new TodaySalesViewModel(orders, clock);
        viewModel.getState().observeForever(observer);
        return viewModel;
    }

    private TodaySales data() {
        assertNotNull(latest);
        assertEquals(UiState.Status.SUCCESS, latest.getStatus());
        return latest.getData();
    }

    @Test
    public void emptyDayShowsZeroAndNoRows() {
        open(Clock.fixed(NOW, ZoneOffset.UTC));

        assertEquals(0L, data().getSummary().getTotalCentavos());
        assertEquals(0, data().getSummary().getCount());
        assertTrue(data().getRows().isEmpty());
    }

    @Test
    public void totalAndSplitLeaveOutVoidedSales() {
        orders.putOrder(SalesFixtures.cashSale("a", 1, NOW.minusSeconds(600)));
        orders.putOrder(SalesFixtures.gcashSale("b", 2, NOW.minusSeconds(500)));
        orders.putOrder(SalesFixtures.voided(
                SalesFixtures.cashSale("c", 3, NOW.minusSeconds(400)), VoidReason.WRONG_ITEM, null));
        orders.putOrder(SalesFixtures.pendingSale("d", NOW.minusSeconds(300)));

        open(Clock.fixed(NOW, ZoneOffset.UTC));

        TodaySales sales = data();
        assertEquals(3 * SALE, sales.getSummary().getTotalCentavos());
        assertEquals(3, sales.getSummary().getCount());
        assertEquals(2 * SALE, sales.getSummary().getTotalCentavos(PaymentMethod.CASH));
        assertEquals(SALE, sales.getSummary().getTotalCentavos(PaymentMethod.GCASH));
        assertEquals(4, sales.getRows().size());
    }

    @Test
    public void rowsAreNewestFirstAndFlagVoidedAndPending() {
        orders.putOrder(SalesFixtures.cashSale("a", 1, NOW.minusSeconds(600)));
        orders.putOrder(SalesFixtures.voided(
                SalesFixtures.cashSale("c", 3, NOW.minusSeconds(400)), VoidReason.WRONG_ITEM, null));
        orders.putOrder(SalesFixtures.pendingSale("d", NOW.minusSeconds(300)));

        open(Clock.fixed(NOW, ZoneOffset.UTC));

        assertEquals("d", data().getRows().get(0).getOrderId());
        assertTrue(data().getRows().get(0).isNumberPending());
        assertTrue(data().getRows().get(1).isVoided());
        assertFalse(data().getRows().get(2).isVoided());
        assertEquals("2× Round 5-gal · Purified, 1× Cap", data().getRows().get(2).getItemSummary());
    }

    @Test
    public void dayIsWorkedOutInManilaTime() {
        // 2026-11-30 17:00 UTC is already 1 Dec 01:00 in Manila: yesterday's sales are gone.
        Instant lateUtc = Instant.parse("2026-11-30T17:00:00Z");
        FakeOrderRepository late = new FakeOrderRepository(Clock.fixed(lateUtc, ZoneOffset.UTC));
        late.putOrder(SalesFixtures.cashSale("a", 1, NOW));
        orders = late;

        open(Clock.fixed(lateUtc, ZoneOffset.UTC));

        assertTrue(data().getRows().isEmpty());
        assertEquals(ZoneId.of("Asia/Manila"), SalesFormats.ZONE);
    }

    @Test
    public void errorStateComesFromTheRepository() {
        orders = new FakeOrderRepository(Clock.fixed(NOW, ZoneOffset.UTC)) {
            @NonNull
            @Override
            public LiveData<Result<List<Order>>> observeTodaySales(@NonNull ZoneId zone) {
                return new MutableLiveData<>(Result.failure(
                        AppError.of(AppError.Kind.NETWORK, "offline")));
            }
        };

        open(Clock.fixed(NOW, ZoneOffset.UTC));

        assertEquals(UiState.Status.ERROR, latest.getStatus());
        assertEquals(AppError.Kind.NETWORK, latest.getError().getKind());
    }

    @Test
    public void midnightStartsAFreshListOnResume() {
        MutableClock clock = new MutableClock(NOW);
        orders = new FakeOrderRepository(clock);
        orders.putOrder(SalesFixtures.cashSale("a", 1, NOW));
        TodaySalesViewModel viewModel = open(clock);
        assertEquals(1, data().getRows().size());

        clock.set(Instant.parse("2026-12-01T01:00:00Z"));
        viewModel.onResume();

        assertTrue(data().getRows().isEmpty());
    }

    @Test
    public void resumeOnTheSameDayKeepsTheList() {
        TodaySalesViewModel viewModel = open(Clock.fixed(NOW, ZoneOffset.UTC));
        orders.putOrder(SalesFixtures.cashSale("a", 1, NOW));

        viewModel.onResume();

        assertEquals(1, data().getRows().size());
    }

    /** A clock the test can move forward. */
    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void set(Instant value) {
            this.now = value;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new Clock() {
                @Override
                public ZoneId getZone() {
                    return zone;
                }

                @Override
                public Clock withZone(ZoneId other) {
                    return MutableClock.this.withZone(other);
                }

                @Override
                public Instant instant() {
                    return MutableClock.this.instant();
                }
            };
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
