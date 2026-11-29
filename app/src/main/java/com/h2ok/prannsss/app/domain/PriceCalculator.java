package com.h2ok.prannsss.app.domain;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.Fees;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.domain.model.WaterType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Prices a cart against a catalog snapshot. Stateless; every call returns a new snapshot. */
public final class PriceCalculator {

    private static final String NAME_SEPARATOR = " · ";

    /** Creates a calculator. */
    public PriceCalculator() {
        // stateless
    }

    /**
     * Prices a cart.
     *
     * @param catalog the catalog snapshot, required
     * @param fees the fees and deposit, required
     * @param cart the cart lines, required, not empty
     * @param fulfilment how the order is fulfilled, required
     * @param borrowedGallons gallons borrowed from the station, 0 to the container count
     * @return the breakdown
     * @throws IllegalArgumentException if the cart is empty or borrowed gallons is out of range
     * @throws NotOfferedException if a line is not currently offered
     * @throws ArithmeticException on overflow
     */
    @NonNull
    public PriceBreakdown price(@NonNull Catalog catalog, @NonNull Fees fees, @NonNull List<CartLine> cart,
            @NonNull Fulfilment fulfilment, int borrowedGallons) {
        Objects.requireNonNull(catalog, "catalog");
        Objects.requireNonNull(fees, "fees");
        Objects.requireNonNull(cart, "cart");
        Objects.requireNonNull(fulfilment, "fulfilment");
        if (cart.isEmpty()) {
            throw new IllegalArgumentException("cart must not be empty");
        }

        Map<String, CartLine> merged = merge(cart);
        List<PricedLine> lines = new ArrayList<>();
        long subtotal = 0L;
        int containers = 0;
        for (CartLine line : merged.values()) {
            PricedLine priced = priceLine(catalog, line);
            lines.add(priced);
            subtotal = Math.addExact(subtotal, priced.getLineTotalCentavos());
            containers = Math.addExact(containers, priced.getContainerCount());
        }
        if (borrowedGallons < 0 || borrowedGallons > containers) {
            throw new IllegalArgumentException(
                    "borrowedGallons must be 0.." + containers + ": " + borrowedGallons);
        }

        long delivery = fulfilment == Fulfilment.DELIVERY
                ? Math.multiplyExact(fees.getDeliveryPerContainerCentavos(), (long) containers) : 0L;
        long fetch = fulfilment == Fulfilment.FETCH_REFILL
                ? Math.multiplyExact(fees.getFetchPerContainerCentavos(), (long) containers) : 0L;
        long deposit = Math.multiplyExact(fees.getDepositPerGallonCentavos(), (long) borrowedGallons);
        long total = Math.addExact(Math.addExact(subtotal, delivery), Math.addExact(fetch, deposit));
        return new PriceBreakdown(lines, subtotal, delivery, fetch, deposit, total, containers,
                borrowedGallons, fulfilment);
    }

    private static Map<String, CartLine> merge(List<CartLine> cart) {
        Map<String, CartLine> merged = new LinkedHashMap<>();
        for (CartLine line : cart) {
            Objects.requireNonNull(line, "cart line");
            merged.merge(line.getRefId(), line, (a, b) -> a.getKind() == LineKind.REFILL
                    ? CartLine.refill(a.getSizeId(), a.getWaterTypeId(), Math.addExact(a.getCount(), b.getCount()))
                    : CartLine.addon(a.getAddonId(), Math.addExact(a.getCount(), b.getCount())));
        }
        return merged;
    }

    private static PricedLine priceLine(Catalog catalog, CartLine line) {
        if (line.getKind() == LineKind.REFILL) {
            RefillPrice price = catalog.findPrice(line.getSizeId(), line.getWaterTypeId())
                    .orElseThrow(() -> new NotOfferedException(line.getRefId(), "Refill is not offered"));
            String sizeName = catalog.findSize(line.getSizeId()).map(ContainerSize::getShortName)
                    .orElse(line.getSizeId());
            String typeName = catalog.findWaterType(line.getWaterTypeId()).map(WaterType::getName)
                    .orElse(line.getWaterTypeId());
            return new PricedLine(LineKind.REFILL, price.getId(), sizeName + NAME_SEPARATOR + typeName,
                    price.getPriceCentavos(), line.getCount(),
                    Math.multiplyExact(price.getPriceCentavos(), (long) line.getCount()), line.getCount());
        }
        AddonProduct addon = catalog.findAddon(line.getAddonId()).filter(AddonProduct::isActive)
                .orElseThrow(() -> new NotOfferedException(line.getRefId(), "Add-on is not offered"));
        return new PricedLine(LineKind.ADDON, addon.getId(), addon.getName(), addon.getPriceCentavos(),
                line.getCount(), Math.multiplyExact(addon.getPriceCentavos(), (long) line.getCount()), 0);
    }
}
