package com.h2ok.prannsss.app.notifications;

import static com.h2ok.prannsss.app.notifications.LowStockFixtures.item;
import static org.junit.Assert.assertEquals;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.h2ok.prannsss.app.domain.model.InventoryItem;
import com.h2ok.prannsss.app.domain.model.Quantity;
import com.h2ok.prannsss.app.domain.model.QuantityUnit;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ResourceLowStockTextsTest {

    private final Context context = ApplicationProvider.getApplicationContext();
    private final ResourceLowStockTexts texts = new ResourceLowStockTexts(context);

    @Test
    public void oneItemNamesItAndGivesTheNumbers() {
        List<InventoryItem> items = List.of(item("caps", "Caps", 12, 50));

        assertEquals("Low stock: Caps", texts.title(items));
        assertEquals("12 pcs left, reorder at 50 pcs", texts.body(items));
    }

    @Test
    public void severalItemsGetACountAndOneLineEach() {
        InventoryItem water = InventoryItem.of("water", "Water", QuantityUnit.LITERS, Quantity.parse("1250.5"),
                Quantity.ofUnits(2000), null);
        List<InventoryItem> items = List.of(item("caps", "Caps", 12, 50), water);

        assertEquals("Low stock: 2 items", texts.title(items));
        assertEquals("Caps — 12 pcs left, reorder at 50 pcs\nWater — 1,250.5 L left, reorder at 2,000 L",
                texts.body(items));
    }

    @Test(expected = IllegalArgumentException.class)
    public void anEmptyListIsRejected() {
        texts.title(List.of());
    }
}
