package com.h2ok.prannsss.app.ui.owner.counter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;
import com.h2ok.prannsss.app.data.net.NetworkStatus;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.domain.Cart;
import com.h2ok.prannsss.app.domain.CartLine;
import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.domain.model.WaterType;
import com.h2ok.prannsss.app.ui.common.ConsumableEvent;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.common.ScreenVisibility;
import com.h2ok.prannsss.app.ui.common.PausableSource;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.inject.Inject;

/**
 * State and actions of the Counter screen: the product tiles built from the live catalog and the
 * cart being filled. Paying is the job of {@link PaymentViewModel}.
 */
@HiltViewModel
public class CounterViewModel extends ViewModel implements ScreenVisibility {

    /** The most units of one product the cart accepts. */
    public static final int MAX_PER_LINE = 99;

    private final CatalogRepository catalogRepository;
    private final NetworkStatus networkStatus;
    private final LiveData<Result<Catalog>> catalogSource;
    private final LiveData<Result<StationSettings>> settingsSource;
    private final MutableLiveData<UiState<List<CounterTile>>> tiles =
            new MutableLiveData<>(UiState.loading(null));
    private final MutableLiveData<CartSummary> summary = new MutableLiveData<>(CartSummary.empty());
    private final MutableLiveData<ConsumableEvent<CounterMessage>> messages = new MutableLiveData<>();
    private final PausableSource<Result<Catalog>> catalogSubscription =
            new PausableSource<>(this::onCatalog);
    private final PausableSource<Result<StationSettings>> settingsSubscription =
            new PausableSource<>(this::onSettings);
    private final Map<String, CounterTile> tilesById = new LinkedHashMap<>();

    private Cart cart = Cart.empty();
    @Nullable
    private Catalog catalog;
    private Fees fees = Fees.from(StationSettings.defaults());
    private boolean seedTried;
    private boolean seeding;
    @Nullable
    private AppError seedError;

    /**
     * Creates the view model and starts watching the catalog and the station fees.
     *
     * @param catalogRepository the catalog store, also used to create the starter catalog
     * @param stationRepository the station settings, for the fees
     * @param networkStatus tells whether the starter catalog can be created now
     */
    @Inject
    public CounterViewModel(@NonNull CatalogRepository catalogRepository,
            @NonNull StationRepository stationRepository, @NonNull NetworkStatus networkStatus) {
        this.catalogRepository = Objects.requireNonNull(catalogRepository, "catalogRepository");
        this.networkStatus = Objects.requireNonNull(networkStatus, "networkStatus");
        this.catalogSource = catalogRepository.observeCatalog();
        this.settingsSource = Objects.requireNonNull(stationRepository, "stationRepository")
                .observeSettings();
        settingsSubscription.attach(settingsSource);
        catalogSubscription.attach(catalogSource);
    }

    @Override
    protected void onCleared() {
        catalogSubscription.detach();
        settingsSubscription.detach();
    }

    @Override
    public void onScreenShown() {
        settingsSubscription.resume();
        catalogSubscription.resume();
    }

    @Override
    public void onScreenHidden() {
        catalogSubscription.pause();
        settingsSubscription.pause();
    }

    /** Returns the product tiles: loading, failed, or the offered products (maybe none). */
    @NonNull
    public LiveData<UiState<List<CounterTile>>> getTiles() {
        return tiles;
    }

    /** Returns the cart with its lines, item count and total. */
    @NonNull
    public LiveData<CartSummary> getCart() {
        return summary;
    }

    /** Returns one-shot notes for a Snackbar. */
    @NonNull
    public LiveData<ConsumableEvent<CounterMessage>> getMessages() {
        return messages;
    }

    /** Tries the catalog again after an error. */
    public void retry() {
        seedError = null;
        seedTried = false;
        Result<Catalog> latest = catalogSource.getValue();
        if (latest != null) {
            onCatalog(latest);
        }
    }

    /**
     * Adds one unit of a product to the cart. Products that are not on the counter and lines
     * already at {@link #MAX_PER_LINE} are ignored; a new product when the cart already holds
     * {@link Cart#MAX_LINES} products is refused with {@link CounterMessage#CART_FULL}.
     *
     * @param line the product, any count
     */
    public void add(@NonNull CartLine line) {
        Objects.requireNonNull(line, "line");
        if (!tilesById.containsKey(line.getRefId()) || cart.countOf(line) >= MAX_PER_LINE) {
            return;
        }
        if (!cart.canAdd(line)) {
            messages.setValue(new ConsumableEvent<>(CounterMessage.CART_FULL));
            return;
        }
        cart = cart.add(oneOf(line));
        publishCart();
    }

    /**
     * Takes one unit of a product off the cart; the line goes away at zero.
     *
     * @param line the product, any count
     */
    public void decrement(@NonNull CartLine line) {
        cart = cart.decrement(Objects.requireNonNull(line, "line"));
        publishCart();
    }

    /**
     * Removes a product from the cart whatever its count.
     *
     * @param line the product, any count
     */
    public void remove(@NonNull CartLine line) {
        cart = cart.remove(Objects.requireNonNull(line, "line"));
        publishCart();
    }

    /** Empties the cart. */
    public void clear() {
        cart = Cart.empty();
        publishCart();
    }

    /**
     * Freezes the cart for payment.
     *
     * @return the cart, catalog, fees and total, or null when the cart is empty or the catalog is
     *         not loaded
     */
    @Nullable
    public SaleContext saleContext() {
        CartSummary current = summaryOrEmpty();
        if (cart.isEmpty() || catalog == null) {
            return null;
        }
        return new SaleContext(cart, catalog, fees, current.getTotalCentavos());
    }

    private void onSettings(Result<StationSettings> result) {
        fees = result.isSuccess()
                ? Fees.from(Objects.requireNonNull(result.getValue(), "settings"))
                : Fees.from(StationSettings.defaults());
    }

    private void onCatalog(Result<Catalog> result) {
        if (!result.isSuccess()) {
            tiles.setValue(UiState.error(result.getError(), null));
            return;
        }
        Catalog loaded = Objects.requireNonNull(result.getValue(), "catalog");
        catalog = loaded;
        rebuildTiles(loaded);
        pruneCart();
        if (tilesById.isEmpty() && !seedTried && networkStatus.isOnline()) {
            seedTried = true;
            seeding = true;
            publishTiles();
            catalogRepository.ensureSeeded(seeded -> {
                seeding = false;
                seedError = seeded.isSuccess() ? null : seeded.getError();
                publishTiles();
            });
            return;
        }
        publishTiles();
    }

    private void rebuildTiles(Catalog source) {
        tilesById.clear();
        for (ContainerSize size : source.activeSizes()) {
            for (WaterType type : source.activeWaterTypes()) {
                RefillPrice price = source.findPrice(size.getId(), type.getId()).orElse(null);
                if (price != null) {
                    CounterTile tile = new CounterTile(
                            CartLine.refill(size.getId(), type.getId(), 1), size.getShortName(),
                            type.getName(), price.getPriceCentavos());
                    tilesById.put(tile.getRefId(), tile);
                }
            }
        }
        for (AddonProduct addon : source.activeAddons()) {
            CounterTile tile = new CounterTile(CartLine.addon(addon.getId(), 1), addon.getName(),
                    null, addon.getPriceCentavos());
            tilesById.put(tile.getRefId(), tile);
        }
    }

    private void publishTiles() {
        if (tilesById.isEmpty() && seeding) {
            tiles.setValue(UiState.loading(null));
        } else if (tilesById.isEmpty() && seedError != null) {
            tiles.setValue(UiState.error(seedError, null));
        } else {
            tiles.setValue(UiState.success(List.copyOf(tilesById.values())));
        }
    }

    private void pruneCart() {
        boolean removed = false;
        for (CartLine line : cart.lines()) {
            if (!tilesById.containsKey(line.getRefId())) {
                cart = cart.remove(line);
                removed = true;
            }
        }
        if (removed) {
            messages.setValue(new ConsumableEvent<>(CounterMessage.ITEMS_NO_LONGER_OFFERED));
        }
        publishCart();
    }

    private void publishCart() {
        List<CartEntry> entries = new ArrayList<>();
        for (CartLine line : cart.lines()) {
            CounterTile tile = tilesById.get(line.getRefId());
            if (tile != null) {
                entries.add(new CartEntry(line, tile.getFullName(), tile.getPriceCentavos()));
            }
        }
        summary.setValue(entries.isEmpty() ? CartSummary.empty() : new CartSummary(entries));
    }

    @NonNull
    private CartSummary summaryOrEmpty() {
        CartSummary value = summary.getValue();
        return value == null ? CartSummary.empty() : value;
    }

    private static CartLine oneOf(CartLine line) {
        return line.getCount() == 1 ? line : line.getKind() == LineKind.REFILL
                ? CartLine.refill(line.getSizeId(), line.getWaterTypeId(), 1)
                : CartLine.addon(line.getAddonId(), 1);
    }
}
