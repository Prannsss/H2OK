package com.h2ok.prannsss.app.ui.owner.catalog;

import android.content.Context;
import android.text.InputType;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.LifecycleOwner;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.tabs.TabLayoutMediator;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.FragmentCatalogBinding;
import com.h2ok.prannsss.app.databinding.ViewCatalogFeesPageBinding;
import com.h2ok.prannsss.app.databinding.ViewCatalogPricesPageBinding;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.StationSettings;
import com.h2ok.prannsss.app.ui.common.ErrorMessages;
import com.h2ok.prannsss.app.ui.common.UiState;
import com.h2ok.prannsss.app.ui.components.ConfirmDialog;

import java.util.Objects;

/**
 * Renders the catalog and fee view models into the Catalog &amp; prices layout and forwards the
 * owner's actions to them. The fragment supplies a {@link Host} for what needs a window (edit
 * sheets, Snackbar).
 */
public final class CatalogScreen {

    /** What the screen needs from the window it lives in. */
    public interface Host {
        /**
         * Shows a short message, for example in a Snackbar.
         *
         * @param messageRes the message
         */
        void showMessage(@StringRes int messageRes);

        /**
         * Opens the container size edit sheet.
         *
         * @param sizeId the size to edit, or null to add one
         */
        void editSize(@Nullable String sizeId);

        /**
         * Opens the water type edit sheet.
         *
         * @param typeId the water type to edit, or null to add one
         */
        void editWaterType(@Nullable String typeId);

        /**
         * Opens the add-on edit sheet.
         *
         * @param addonId the add-on to edit, or null to add one
         */
        void editAddon(@Nullable String addonId);

        /**
         * Opens the price sheet of one grid cell.
         *
         * @param sizeId the size of the row
         * @param typeId the water type of the column
         */
        void editPrice(@NonNull String sizeId, @NonNull String typeId);
    }

    private final FragmentCatalogBinding binding;
    private final CatalogViewModel viewModel;
    private final FeesViewModel feesViewModel;
    private final Host host;
    private final Context context;
    private final CatalogListPage sizesPage = new CatalogListPage(R.string.catalog_empty_containers);
    private final CatalogListPage waterPage = new CatalogListPage(R.string.catalog_empty_water);
    private final CatalogListPage addonsPage = new CatalogListPage(R.string.catalog_empty_addons);
    @Nullable
    private ViewCatalogPricesPageBinding pricesPage;
    @Nullable
    private ViewCatalogFeesPageBinding feesPage;
    @Nullable
    private Catalog latestCatalog;
    @Nullable
    private StationSettings latestFees;

    private CatalogScreen(FragmentCatalogBinding binding, CatalogViewModel viewModel,
            FeesViewModel feesViewModel, Host host) {
        this.binding = binding;
        this.viewModel = viewModel;
        this.feesViewModel = feesViewModel;
        this.host = host;
        this.context = binding.getRoot().getContext();
    }

    /**
     * Connects a layout to its view models for as long as the lifecycle lives.
     *
     * @param binding the inflated layout
     * @param viewModel the catalog state holder
     * @param feesViewModel the fees state holder
     * @param owner the lifecycle that limits the observers
     * @param host the window helper
     */
    public static void bind(@NonNull FragmentCatalogBinding binding,
            @NonNull CatalogViewModel viewModel, @NonNull FeesViewModel feesViewModel,
            @NonNull LifecycleOwner owner, @NonNull Host host) {
        new CatalogScreen(Objects.requireNonNull(binding, "binding"),
                Objects.requireNonNull(viewModel, "viewModel"),
                Objects.requireNonNull(feesViewModel, "feesViewModel"),
                Objects.requireNonNull(host, "host")).setUp(Objects.requireNonNull(owner, "owner"));
    }

    private void setUp(LifecycleOwner owner) {
        wireLists();
        binding.catalogPager.setOffscreenPageLimit(CatalogTab.values().length - 1);
        binding.catalogPager.setAdapter(new CatalogPagerAdapter(this::onPageCreated));
        new TabLayoutMediator(binding.catalogTabs, binding.catalogPager,
                (tab, position) -> tab.setText(CatalogTab.values()[position].getTitleRes())).attach();
        binding.catalogPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                renderFab(CatalogTab.values()[position]);
            }
        });
        renderFab(CatalogTab.CONTAINERS);
        binding.catalogFab.setOnClickListener(v -> addForCurrentTab());
        binding.catalogRetry.setOnClickListener(v -> viewModel.retry());

        viewModel.getState().observe(owner, this::renderCatalog);
        viewModel.getSaving().observe(owner, saving -> renderProgress());
        viewModel.getMessages().observe(owner, event -> {
            CatalogMessage message = event.consume();
            if (message != null) {
                host.showMessage(messageText(message));
                if (message != CatalogMessage.SAVED) {
                    refreshLists();
                }
            }
        });
        feesViewModel.getState().observe(owner, this::renderFees);
        feesViewModel.getMessages().observe(owner, event -> {
            CatalogMessage message = event.consume();
            if (message != null) {
                host.showMessage(messageText(message));
            }
        });
    }

    private void wireLists() {
        sizesPage.getAdapter().setOnRowClickListener(row -> host.editSize(row.getId()));
        sizesPage.getAdapter().setOnActiveChangedListener(
                (row, active) -> confirmTurnOff(row, active, R.string.confirm_catalog_size_message,
                        () -> viewModel.setSizeActive(row.getId(), active)));
        sizesPage.getAdapter().setOnOrderChangedListener(viewModel::reorderSizes);
        waterPage.getAdapter().setOnRowClickListener(row -> host.editWaterType(row.getId()));
        waterPage.getAdapter().setOnActiveChangedListener(
                (row, active) -> confirmTurnOff(row, active, R.string.confirm_catalog_water_message,
                        () -> viewModel.setWaterTypeActive(row.getId(), active)));
        waterPage.getAdapter().setOnOrderChangedListener(viewModel::reorderWaterTypes);
        addonsPage.getAdapter().setOnRowClickListener(row -> host.editAddon(row.getId()));
        addonsPage.getAdapter().setOnActiveChangedListener(
                (row, active) -> confirmTurnOff(row, active, R.string.confirm_catalog_addon_message,
                        () -> viewModel.setAddonActive(row.getId(), active)));
        addonsPage.getAdapter().setOnOrderChangedListener(viewModel::reorderAddons);
    }

    private void onPageCreated(CatalogTab tab, View page) {
        switch (tab) {
            case CONTAINERS:
                sizesPage.attach(page);
                break;
            case WATER:
                waterPage.attach(page);
                break;
            case ADDONS:
                addonsPage.attach(page);
                break;
            case PRICES:
                pricesPage = ViewCatalogPricesPageBinding.bind(page);
                pricesPage.catalogPriceGrid.setOnCellClickListener(host::editPrice);
                renderPrices();
                break;
            case FEES:
            default:
                feesPage = ViewCatalogFeesPageBinding.bind(page);
                setUpFeeFields(feesPage);
                renderFeeValues();
                break;
        }
    }

    private void setUpFeeFields(ViewCatalogFeesPageBinding page) {
        int decimal = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
        page.catalogFeeDelivery.setInputType(decimal);
        page.catalogFeeFetch.setInputType(decimal);
        page.catalogFeeDeposit.setInputType(decimal);
        page.catalogFeeDelivery.setOnSaveListener((view, value) -> {
            FieldError error = feesViewModel.submit(FeeKind.DELIVERY, value);
            view.setError(error == null ? null : feeError(error));
            view.post(this::renderFeeValues);
            return error == null;
        });
        page.catalogFeeFetch.setOnSaveListener((view, value) -> {
            FieldError error = feesViewModel.submit(FeeKind.FETCH, value);
            view.setError(error == null ? null : feeError(error));
            view.post(this::renderFeeValues);
            return error == null;
        });
        page.catalogFeeDeposit.setOnSaveListener((view, value) -> {
            FieldError error = feesViewModel.submit(FeeKind.DEPOSIT, value);
            view.setError(error == null ? null : feeError(error));
            view.post(this::renderFeeValues);
            return error == null;
        });
    }

    private void renderCatalog(UiState<Catalog> state) {
        boolean hasData = state.getStatus() == UiState.Status.SUCCESS && state.getData() != null;
        boolean failed = state.getStatus() == UiState.Status.ERROR;
        binding.catalogPager.setVisibility(failed ? View.GONE : View.VISIBLE);
        binding.catalogError.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (failed) {
            AppError error = Objects.requireNonNull(state.getError(), "error");
            binding.catalogErrorText.setText(ErrorMessages.messageFor(error));
            binding.catalogFab.setVisibility(View.GONE);
        } else {
            renderFab(currentTab());
        }
        renderProgress();
        if (hasData) {
            latestCatalog = state.getData();
            sizesPage.submit(CatalogRow.forSizes(latestCatalog, context.getResources()));
            waterPage.submit(CatalogRow.forWaterTypes(latestCatalog));
            addonsPage.submit(CatalogRow.forAddons(latestCatalog));
            renderPrices();
        }
    }

    private void renderProgress() {
        UiState<Catalog> state = viewModel.getState().getValue();
        boolean loading = state != null && state.isLoading();
        boolean saving = Boolean.TRUE.equals(viewModel.getSaving().getValue());
        binding.catalogProgress.setVisibility(loading || saving ? View.VISIBLE : View.INVISIBLE);
    }

    private void renderPrices() {
        if (pricesPage == null || latestCatalog == null) {
            return;
        }
        pricesPage.catalogPriceGrid.setCatalog(latestCatalog);
        boolean empty = latestCatalog.allSizes().isEmpty() || latestCatalog.allWaterTypes().isEmpty();
        pricesPage.catalogPricesEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void renderFees(UiState<StationSettings> state) {
        if (state.getStatus() == UiState.Status.SUCCESS && state.getData() != null) {
            latestFees = state.getData();
            renderFeeValues();
        }
    }

    private void renderFeeValues() {
        if (feesPage == null || latestFees == null) {
            return;
        }
        if (!feesPage.catalogFeeDelivery.isEditing()) {
            feesPage.catalogFeeDelivery.setValue(PesoFormatter.format(latestFees.getDeliveryFeeCentavos()));
        }
        if (!feesPage.catalogFeeFetch.isEditing()) {
            feesPage.catalogFeeFetch.setValue(PesoFormatter.format(latestFees.getFetchFeeCentavos()));
        }
        if (!feesPage.catalogFeeDeposit.isEditing()) {
            feesPage.catalogFeeDeposit.setValue(PesoFormatter.format(latestFees.getDepositCentavos()));
        }
    }

    private void renderFab(CatalogTab tab) {
        UiState<Catalog> state = viewModel.getState().getValue();
        boolean failed = state != null && state.getStatus() == UiState.Status.ERROR;
        if (tab.hasAdd() && !failed) {
            binding.catalogFab.setText(tab.getAddRes());
            binding.catalogFab.extend();
            binding.catalogFab.setVisibility(View.VISIBLE);
        } else {
            binding.catalogFab.setVisibility(View.GONE);
        }
    }

    private CatalogTab currentTab() {
        return CatalogTab.values()[binding.catalogPager.getCurrentItem()];
    }

    private void addForCurrentTab() {
        switch (currentTab()) {
            case CONTAINERS:
                host.editSize(null);
                break;
            case WATER:
                host.editWaterType(null);
                break;
            case ADDONS:
                host.editAddon(null);
                break;
            case PRICES:
            case FEES:
            default:
                break;
        }
    }

    /**
     * Turning an item on needs no question; turning it off asks first and, when the owner
     * cancels, puts the switch back where it was.
     */
    private void confirmTurnOff(CatalogRow row, boolean active, @StringRes int message,
            Runnable apply) {
        if (active) {
            apply.run();
            return;
        }
        ConfirmDialog.with(context)
                .action(R.string.confirm_action_turn_off, row.getTitle())
                .message(message, row.getTitle())
                .confirmLabel(R.string.confirm_turn_off)
                .destructive(true)
                .onConfirm(apply::run)
                .onCancel(this::refreshLists)
                .show();
    }

    private void refreshLists() {
        sizesPage.refresh();
        waterPage.refresh();
        addonsPage.refresh();
    }

    private String feeError(FieldError error) {
        return context.getString(error == FieldError.EMPTY
                ? R.string.catalog_fee_error_empty : R.string.catalog_fee_error_invalid);
    }

    /**
     * Returns the text of a catalog message.
     *
     * @param message the message
     * @return a string resource id
     */
    @StringRes
    public static int messageText(@NonNull CatalogMessage message) {
        switch (message) {
            case SAVED:
                return R.string.catalog_saved;
            case ERROR_NEEDS_INTERNET:
                return ErrorMessages.messageFor(AppError.Kind.NETWORK);
            case ERROR_GENERIC:
            default:
                return ErrorMessages.messageFor(AppError.Kind.UNKNOWN);
        }
    }
}
