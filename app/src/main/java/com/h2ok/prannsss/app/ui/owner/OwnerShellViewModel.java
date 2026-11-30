package com.h2ok.prannsss.app.ui.owner;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.h2ok.prannsss.app.ui.owner.inventory.LowStockCounter;

import dagger.hilt.android.lifecycle.HiltViewModel;

import java.util.Objects;

import javax.inject.Inject;

/** State of the owner shell: the low-stock count shown as a badge on the Settings tab. */
@HiltViewModel
public class OwnerShellViewModel extends ViewModel {

    private final LowStockCounter lowStockCounter;

    /**
     * Creates the view model.
     *
     * @param lowStockCounter counts the inventory items under their reorder level
     */
    @Inject
    public OwnerShellViewModel(@NonNull LowStockCounter lowStockCounter) {
        this.lowStockCounter = Objects.requireNonNull(lowStockCounter, "lowStockCounter");
    }

    /** The live number of low inventory items; zero hides the badge. */
    @NonNull
    public LiveData<Integer> getLowStockCount() {
        return lowStockCounter.getLowCount();
    }
}
