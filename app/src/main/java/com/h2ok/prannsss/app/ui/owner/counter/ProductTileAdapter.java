package com.h2ok.prannsss.app.ui.owner.counter;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.databinding.ItemCounterTileBinding;
import com.h2ok.prannsss.app.ui.components.ProductTileView;

import java.util.List;
import java.util.Objects;

/** The product grid of the counter: one {@link ProductTileView} per offered product. */
public class ProductTileAdapter extends RecyclerView.Adapter<ProductTileAdapter.TileHolder> {

    /** What the owner can do with a tile. */
    public interface Listener {
        /**
         * The tile was tapped: add one to the cart.
         *
         * @param tile the product
         */
        void onAdd(@NonNull CounterTile tile);

        /**
         * "Take one off" was chosen on a tile in the cart.
         *
         * @param tile the product
         */
        void onRemoveOne(@NonNull CounterTile tile);

        /**
         * "Remove from the cart" was chosen on a tile in the cart.
         *
         * @param tile the product
         */
        void onRemoveAll(@NonNull CounterTile tile);
    }

    private final Listener listener;
    private List<CounterTile> tiles = List.of();
    private CartSummary cart = CartSummary.empty();

    /**
     * Creates the adapter.
     *
     * @param listener receives the owner's actions
     */
    public ProductTileAdapter(@NonNull Listener listener) {
        this.listener = Objects.requireNonNull(listener, "listener");
    }

    /**
     * Shows the products with the counts of the current cart.
     *
     * @param newTiles the products
     * @param summary the cart, for the count badges
     */
    public void submit(@NonNull List<CounterTile> newTiles, @NonNull CartSummary summary) {
        List<CounterTile> oldTiles = tiles;
        CartSummary oldCart = cart;
        List<CounterTile> copy = List.copyOf(newTiles);
        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return oldTiles.size();
            }

            @Override
            public int getNewListSize() {
                return copy.size();
            }

            @Override
            public boolean areItemsTheSame(int oldPosition, int newPosition) {
                return oldTiles.get(oldPosition).getRefId().equals(copy.get(newPosition).getRefId());
            }

            @Override
            public boolean areContentsTheSame(int oldPosition, int newPosition) {
                CounterTile oldTile = oldTiles.get(oldPosition);
                CounterTile newTile = copy.get(newPosition);
                return oldTile.equals(newTile)
                        && oldCart.countOf(oldTile.getRefId()) == summary.countOf(newTile.getRefId());
            }
        });
        tiles = copy;
        cart = Objects.requireNonNull(summary, "summary");
        diff.dispatchUpdatesTo(this);
    }

    @Override
    public int getItemCount() {
        return tiles.size();
    }

    @NonNull
    @Override
    public TileHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new TileHolder(ItemCounterTileBinding.inflate(LayoutInflater.from(parent.getContext()),
                parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull TileHolder holder, int position) {
        CounterTile tile = tiles.get(position);
        ProductTileView view = holder.binding.counterTile;
        view.setProduct(tile.getTitle(), tile.getSubtitle(), tile.getPriceCentavos());
        view.setCount(cart.countOf(tile.getRefId()));
        view.setOnTileTapListener(v -> listener.onAdd(tile));
        view.setOnTileLongPressListener(v -> showMenu(v, tile));
    }

    private void showMenu(ProductTileView view, CounterTile tile) {
        if (view.getCount() == 0) {
            return;
        }
        PopupMenu menu = new PopupMenu(view.getContext(), view);
        menu.getMenu().add(0, R.id.counterTileRemoveOne, 0, R.string.counter_tile_remove_one);
        menu.getMenu().add(0, R.id.counterTileRemoveAll, 1, R.string.counter_tile_remove_all);
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.counterTileRemoveOne) {
                listener.onRemoveOne(tile);
            } else {
                listener.onRemoveAll(tile);
            }
            return true;
        });
        menu.show();
    }

    /** Holds one tile. */
    static final class TileHolder extends RecyclerView.ViewHolder {
        private final ItemCounterTileBinding binding;

        TileHolder(ItemCounterTileBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
