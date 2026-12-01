package com.h2ok.prannsss.app.ui.owner.catalog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeNetworkStatus;
import com.h2ok.prannsss.app.data.firebase.CatalogSeedData;
import com.h2ok.prannsss.app.domain.model.AddonProduct;
import com.h2ok.prannsss.app.domain.model.Catalog;
import com.h2ok.prannsss.app.domain.model.ContainerSize;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.RefillPrice;
import com.h2ok.prannsss.app.ui.common.UiState;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class CatalogViewModelTest {

    @Rule
    public InstantTaskExecutorRule rule = new InstantTaskExecutorRule();

    private FakeCatalogRepository repository;
    private FakeNetworkStatus network;

    @Before
    public void setUp() {
        repository = new FakeCatalogRepository();
        network = new FakeNetworkStatus();
    }

    private CatalogViewModel viewModel() {
        return new CatalogViewModel(repository, network);
    }

    private Catalog catalog(CatalogViewModel vm) {
        UiState<Catalog> state = vm.getState().getValue();
        assertEquals(UiState.Status.SUCCESS, state.getStatus());
        return state.getData();
    }

    private static java.util.Optional<RefillPrice> stored(Catalog catalog, String sizeId, String typeId) {
        return catalog.allPrices().stream()
                .filter(p -> p.getId().equals(RefillPrice.idFor(sizeId, typeId))).findFirst();
    }

    private CatalogMessage lastMessage(CatalogViewModel vm) {
        return vm.getMessages().getValue().peek();
    }

    @Test
    public void seedsOnceAndShowsTheSeededCatalog() {
        CatalogViewModel vm = viewModel();

        assertEquals(1, repository.getSeedCount());
        Catalog catalog = catalog(vm);
        assertEquals(4, catalog.allSizes().size());
        assertEquals(3, catalog.allWaterTypes().size());
        assertEquals(2, catalog.allAddons().size());

        new CatalogViewModel(repository, network);
        assertEquals("a second open does not seed again", 1, repository.getSeedCount());
    }

    @Test
    public void listsAreInSortOrder() {
        CatalogViewModel vm = viewModel();

        List<String> sizeIds = new ArrayList<>();
        catalog(vm).allSizes().forEach(s -> sizeIds.add(s.getId()));
        assertEquals(List.of("round5", "slim5", "jug4", "jug10"), sizeIds);
    }

    @Test
    public void offlineWithNothingCachedShowsNeedsInternet() {
        network.setOnline(false);

        CatalogViewModel vm = viewModel();

        assertEquals(0, repository.getSeedCount());
        UiState<Catalog> state = vm.getState().getValue();
        assertEquals(UiState.Status.ERROR, state.getStatus());
        assertEquals(AppError.Kind.NETWORK, state.getError().getKind());
    }

    @Test
    public void retryAfterComingOnlineSeedsAndLoads() {
        network.setOnline(false);
        CatalogViewModel vm = viewModel();

        network.setOnline(true);
        vm.retry();

        assertEquals(1, repository.getSeedCount());
        assertEquals(4, catalog(vm).allSizes().size());
    }

    @Test
    public void offlineWithCachedCatalogStillShowsIt() {
        viewModel();
        network.setOnline(false);

        CatalogViewModel vm = viewModel();

        assertEquals(UiState.Status.SUCCESS, vm.getState().getValue().getStatus());
    }

    @Test
    public void togglingActiveSavesWithoutDeleting() {
        CatalogViewModel vm = viewModel();

        vm.setSizeActive("jug4", false);

        Catalog catalog = catalog(vm);
        assertEquals(4, catalog.allSizes().size());
        assertFalse(catalog.findSize("jug4").get().isActive());
        assertEquals(CatalogMessage.SAVED, lastMessage(vm));

        vm.setWaterTypeActive("mineral", false);
        vm.setAddonActive("cap", false);
        assertFalse(catalog(vm).findWaterType("mineral").get().isActive());
        assertFalse(catalog(vm).findAddon("cap").get().isActive());
        vm.setAddonActive("cap", true);
        assertTrue(catalog(vm).findAddon("cap").get().isActive());
    }

    @Test
    public void reorderingPassesTheNewOrderToTheRepository() {
        CatalogViewModel vm = viewModel();

        vm.reorderSizes(List.of("jug10", "jug4", "slim5", "round5"));
        vm.reorderWaterTypes(List.of("alkaline", "mineral", "purified"));
        vm.reorderAddons(List.of("cap", "newContainer5"));

        Catalog catalog = catalog(vm);
        assertEquals("jug10", catalog.allSizes().get(0).getId());
        assertEquals("round5", catalog.allSizes().get(3).getId());
        assertEquals("alkaline", catalog.allWaterTypes().get(0).getId());
        assertEquals("cap", catalog.allAddons().get(0).getId());
    }

    @Test
    public void createsASizeAtTheEnd() {
        CatalogViewModel vm = viewModel();

        FormErrors errors = vm.saveSize(null, "Mini 2-gal", "Mini", "7.5");

        assertTrue(errors.isValid());
        Catalog catalog = catalog(vm);
        assertEquals(5, catalog.allSizes().size());
        ContainerSize created = catalog.allSizes().get(4);
        assertEquals("Mini 2-gal", created.getName());
        assertEquals("Mini", created.getShortName());
        assertEquals(Quantity.ofMilli(7_500L), created.getLiters());
        assertTrue(created.isActive());
        assertEquals(CatalogMessage.SAVED, vm.getSheetResults().getValue().peek());
    }

    @Test
    public void editsASizeKeepingItsOrderAndState() {
        CatalogViewModel vm = viewModel();
        vm.setSizeActive("slim5", false);

        FormErrors errors = vm.saveSize("slim5", "Slim 5 gallons", "Slim 5", "18.9");

        assertTrue(errors.isValid());
        ContainerSize edited = catalog(vm).findSize("slim5").get();
        assertEquals("Slim 5 gallons", edited.getName());
        assertEquals(1, edited.getSortOrder());
        assertFalse(edited.isActive());
        assertEquals("slim5", edited.getIcon());
    }

    @Test
    public void invalidSizeWritesNothing() {
        CatalogViewModel vm = viewModel();
        Catalog before = catalog(vm);

        assertEquals(FieldError.EMPTY, vm.saveSize(null, " ", "Mini", "7").getName());
        assertEquals(FieldError.TOO_MANY_DECIMALS,
                vm.saveSize(null, "Mini", "Mini", "1.2345").getAmount());
        assertEquals(FieldError.NOT_POSITIVE, vm.saveSize(null, "Mini", "Mini", "0").getAmount());
        assertEquals(FieldError.INVALID_NUMBER, vm.saveSize(null, "Mini", "Mini", "x").getAmount());

        assertEquals(before, catalog(vm));
        assertNull(vm.getSheetResults().getValue());
    }

    @Test
    public void createsAndRenamesWaterTypes() {
        CatalogViewModel vm = viewModel();

        assertTrue(vm.saveWaterType(null, "Distilled").isValid());
        assertEquals(4, catalog(vm).allWaterTypes().size());
        assertEquals("Distilled", catalog(vm).allWaterTypes().get(3).getName());

        assertTrue(vm.saveWaterType("purified", "Purified RO").isValid());
        assertEquals("Purified RO", catalog(vm).findWaterType("purified").get().getName());
        assertEquals(FieldError.EMPTY, vm.saveWaterType(null, "").getName());
    }

    @Test
    public void addonPriceIsParsedToCentavos() {
        CatalogViewModel vm = viewModel();

        assertTrue(vm.saveAddon(null, "Seal", "200").isValid());
        assertTrue(vm.saveAddon(null, "Filter", "200.50").isValid());

        List<AddonProduct> addons = catalog(vm).allAddons();
        assertEquals(20_000L, addons.get(2).getPriceCentavos());
        assertEquals(20_050L, addons.get(3).getPriceCentavos());
    }

    @Test
    public void badAddonPricesAreRejected() {
        CatalogViewModel vm = viewModel();

        assertEquals(FieldError.INVALID_NUMBER, vm.saveAddon(null, "Seal", "abc").getAmount());
        assertEquals(FieldError.INVALID_NUMBER, vm.saveAddon(null, "Seal", "-1").getAmount());
        assertEquals(FieldError.EMPTY, vm.saveAddon(null, "Seal", "").getAmount());
        assertEquals(2, catalog(vm).allAddons().size());
    }

    @Test
    public void editingAnAddonKeepsItsRecipe() {
        CatalogViewModel vm = viewModel();
        AddonProduct before = catalog(vm).findAddon("cap").get();

        vm.saveAddon("cap", "Bottle cap", "6");

        AddonProduct after = catalog(vm).findAddon("cap").get();
        assertEquals("Bottle cap", after.getName());
        assertEquals(600L, after.getPriceCentavos());
        assertEquals(before.getRecipe(), after.getRecipe());
    }

    @Test
    public void editsAnExistingPrice() {
        CatalogViewModel vm = viewModel();

        assertTrue(vm.savePrice("slim5", "purified", "32", true).isValid());

        RefillPrice price = catalog(vm).findPrice("slim5", "purified").get();
        assertEquals(3_200L, price.getPriceCentavos());
        assertTrue(price.isActive());
        assertFalse("the recipe stays", price.getRecipe().isEmpty());
    }

    @Test
    public void createsAPriceForAPairWithoutOne() {
        CatalogViewModel vm = viewModel();
        assertFalse(stored(catalog(vm), "jug4", "mineral").isPresent());

        assertTrue(vm.savePrice("jug4", "mineral", "12.50", true).isValid());

        RefillPrice price = catalog(vm).findPrice("jug4", "mineral").get();
        assertEquals(1_250L, price.getPriceCentavos());
        assertTrue(price.isActive());
        assertTrue(price.getRecipe().isEmpty());
    }

    @Test
    public void notOfferedKeepsThePriceButTurnsItOff() {
        CatalogViewModel vm = viewModel();

        assertTrue(vm.savePrice("round5", "alkaline", "", false).isValid());

        RefillPrice price = stored(catalog(vm), "round5", "alkaline").get();
        assertFalse(price.isActive());
        assertEquals(4_000L, price.getPriceCentavos());
        assertFalse(catalog(vm).isOffered("round5", "alkaline"));
    }

    @Test
    public void offeringAgainKeepsTheRecipe() {
        CatalogViewModel vm = viewModel();
        vm.savePrice("round5", "alkaline", "", false);

        vm.savePrice("round5", "alkaline", "45", true);

        RefillPrice price = catalog(vm).findPrice("round5", "alkaline").get();
        assertEquals(4_500L, price.getPriceCentavos());
        assertFalse(price.getRecipe().isEmpty());
    }

    @Test
    public void notOfferedForAPairWithoutAPriceWritesNothing() {
        CatalogViewModel vm = viewModel();

        assertTrue(vm.savePrice("jug10", "alkaline", "", false).isValid());

        assertFalse(stored(catalog(vm), "jug10", "alkaline").isPresent());
        assertEquals(CatalogMessage.SAVED, vm.getSheetResults().getValue().peek());
    }

    @Test
    public void offeredPriceNeedsAValidAmount() {
        CatalogViewModel vm = viewModel();

        assertEquals(FieldError.EMPTY, vm.savePrice("jug4", "mineral", "", true).getAmount());
        assertEquals(FieldError.INVALID_NUMBER,
                vm.savePrice("jug4", "mineral", "-5", true).getAmount());
        assertFalse(stored(catalog(vm), "jug4", "mineral").isPresent());
    }

    @Test
    public void offlineBlocksEveryWrite() {
        CatalogViewModel vm = viewModel();
        Catalog before = catalog(vm);
        network.setOnline(false);

        vm.setSizeActive("jug4", false);
        assertEquals(CatalogMessage.ERROR_NEEDS_INTERNET, lastMessage(vm));
        vm.reorderSizes(List.of("jug10", "jug4", "slim5", "round5"));
        vm.saveSize(null, "Mini", "Mini", "7");
        assertEquals(CatalogMessage.ERROR_NEEDS_INTERNET, vm.getSheetResults().getValue().peek());
        vm.saveAddon(null, "Seal", "5");
        vm.savePrice("jug4", "mineral", "12", true);

        assertEquals(before, catalog(vm));
        assertFalse(vm.getSaving().getValue());
    }

    @Test
    public void aFailedWriteShowsTheErrorAndStopsSaving() {
        CatalogViewModel vm = viewModel();
        repository.setFailure(AppError.of(AppError.Kind.PERMISSION_DENIED, "no"));

        vm.setSizeActive("jug4", false);

        assertEquals(CatalogMessage.ERROR_GENERIC, lastMessage(vm));
        assertFalse(vm.getSaving().getValue());
        assertNotNull(catalog(vm).findSize("jug4").get());
        assertTrue(catalog(vm).findSize("jug4").get().isActive());
    }

    @Test
    public void aNetworkFailureIsReportedAsNeedsInternet() {
        CatalogViewModel vm = viewModel();
        repository.setFailure(AppError.of(AppError.Kind.NETWORK, "offline"));

        vm.saveWaterType(null, "Distilled");

        assertEquals(CatalogMessage.ERROR_NEEDS_INTERNET, vm.getSheetResults().getValue().peek());
    }

    @Test
    public void seedConstantsMatchTheSeededCatalog() {
        CatalogViewModel vm = viewModel();

        assertTrue(catalog(vm).findSize(CatalogSeedData.ROUND5).isPresent());
        assertTrue(catalog(vm).findAddon(CatalogSeedData.ADDON_CAP).isPresent());
    }

    @Test
    public void namesAreSavedWithCleanSpacing() {
        CatalogViewModel vm = viewModel();

        assertTrue(vm.saveSize(null, "  Mini   2-gal ", " Mini\n 2 ", "7.5").isValid());
        assertTrue(vm.saveWaterType(null, "  Mineral   plus ").isValid());
        assertTrue(vm.saveAddon(null, "  Faucet   tap ", "50").isValid());

        Catalog catalog = catalog(vm);
        ContainerSize size = catalog.allSizes().get(4);
        assertEquals("Mini 2-gal", size.getName());
        assertEquals("Mini 2", size.getShortName());
        assertEquals("Mineral plus", catalog.allWaterTypes().get(3).getName());
        assertEquals("Faucet tap", catalog.allAddons().get(2).getName());
    }

    @Test
    public void aNameOfOnlySpacesIsEmpty() {
        CatalogViewModel vm = viewModel();

        assertEquals(FieldError.EMPTY, vm.saveWaterType(null, "  \n ").getName());
    }

    @Test
    public void pricesWithCommasAndPesoSignAreParsed() {
        CatalogViewModel vm = viewModel();

        assertTrue(vm.saveAddon(null, "Pump", "1,250.50").isValid());
        assertTrue(vm.saveAddon(null, "Dispenser", "\u20b12,500.00").isValid());
        assertTrue(vm.savePrice("slim5", "purified", "1,032.5", true).isValid());

        Catalog catalog = catalog(vm);
        assertEquals(125_050L, catalog.allAddons().get(2).getPriceCentavos());
        assertEquals(250_000L, catalog.allAddons().get(3).getPriceCentavos());
        assertEquals(103_250L, catalog.findPrice("slim5", "purified").get().getPriceCentavos());
    }
}
