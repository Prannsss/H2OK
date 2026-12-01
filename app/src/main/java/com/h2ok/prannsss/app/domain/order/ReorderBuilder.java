package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.LineKind;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderLine;
import com.h2ok.prannsss.app.domain.model.RefillPrice;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Rebuilds a past order as a new {@link OrderDraft} for "Reorder last". Only quantities are copied,
 * so pricing the draft with {@link OrderDraftPricer} gives today's prices. Items that are no longer
 * offered are dropped and reported. Stateless.
 *
 * <p>Copied: containers per size, the water type, add-ons, fulfilment, the address, borrowed gallons
 * (reduced to the 5-gallon containers that remain) and the payment method. Not copied: the time slot.
 */
public final class ReorderBuilder {

    /** Creates a builder. */
    public ReorderBuilder() {
        // stateless
    }

    /**
     * Rebuilds the order.
     *
     * @param past the earlier order, required
     * @param catalog today's catalog, required
     * @return the draft and the dropped items
     */
    @NonNull
    public ReorderResult build(@NonNull Order past, @NonNull Catalog catalog) {
        Objects.requireNonNull(past, "past");
        Objects.requireNonNull(catalog, "catalog");
        OrderDraft draft = OrderDraft.empty();
        List<ReorderResult.DroppedItem> dropped = new ArrayList<>();
        String typeId = null;
        for (OrderLine line : past.getLines()) {
            if (line.getKind() == LineKind.REFILL) {
                Optional<RefillPrice> price = findPrice(catalog, line.getRefId());
                if (price.isEmpty()) {
                    dropped.add(new ReorderResult.DroppedItem(line.getName(), line.getQty(),
                            ReorderResult.Reason.NOT_OFFERED));
                } else if (typeId != null && !typeId.equals(price.get().getWaterTypeId())) {
                    dropped.add(new ReorderResult.DroppedItem(line.getName(), line.getQty(),
                            ReorderResult.Reason.DIFFERENT_WATER_TYPE));
                } else {
                    typeId = price.get().getWaterTypeId();
                    draft = draft.withSizeQuantity(price.get().getSizeId(),
                            draft.getSizeQuantity(price.get().getSizeId()) + line.getQty());
                }
            } else {
                Optional<AddonProduct> addon = catalog.findAddon(line.getRefId()).filter(AddonProduct::isActive);
                if (addon.isPresent()) {
                    draft = draft.withAddonQuantity(line.getRefId(),
                            draft.getAddonQuantity(line.getRefId()) + line.getQty());
                } else {
                    dropped.add(new ReorderResult.DroppedItem(line.getName(), line.getQty(),
                            ReorderResult.Reason.NOT_OFFERED));
                }
            }
        }
        draft = draft.withWaterType(typeId).withFulfilment(past.getFulfilment())
                .withAddress(past.getDeliveryAddress()).withPaymentMethod(past.getPaymentMethod());
        int borrowed = Math.min(past.getBorrowedGallons(), OrderDraftPricer.gallonContainerCount(draft, catalog));
        return new ReorderResult(draft.withBorrowedGallons(borrowed), dropped);
    }

    private static Optional<RefillPrice> findPrice(Catalog catalog, String refId) {
        for (RefillPrice price : catalog.allPrices()) {
            if (price.getId().equals(refId)) {
                return catalog.findPrice(price.getSizeId(), price.getWaterTypeId());
            }
        }
        return Optional.empty();
    }
}
