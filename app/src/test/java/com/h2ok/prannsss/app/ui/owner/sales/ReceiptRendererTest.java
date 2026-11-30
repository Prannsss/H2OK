package com.h2ok.prannsss.app.ui.owner.sales;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;

import com.h2ok.prannsss.app.domain.model.VoidReason;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w360dp-h800dp-xxhdpi")
public class ReceiptRendererTest {

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    private Context context;
    private ReceiptRenderer renderer;
    private File folder;

    @Before
    public void setUp() throws IOException {
        context = RuntimeEnvironment.getApplication();
        folder = temp.newFolder("receipts");
        renderer = new ReceiptRenderer(context, new ReceiptFiles(folder, 3));
    }

    private static ReceiptModel cashReceipt(int sequence) {
        return ReceiptModel.from(SalesFixtures.cashSale("o" + sequence, sequence,
                SalesFixtures.SALE_TIME), "H2OK", "0995 395 2134");
    }

    @Test
    public void rendersABitmapAtTheFixedWidth() {
        Bitmap bitmap = renderer.render(cashReceipt(42));

        assertEquals(ReceiptRenderer.WIDTH_DP * ReceiptRenderer.DENSITY_DPI / 160,
                bitmap.getWidth());
        assertTrue(bitmap.getHeight() > bitmap.getWidth() / 2);
    }

    @Test
    public void paperIsWhiteWithDarkText() {
        Bitmap bitmap = renderer.render(cashReceipt(42));

        assertEquals(Color.WHITE, bitmap.getPixel(2, 2));
        boolean hasDarkInk = false;
        for (int y = 0; y < bitmap.getHeight() && !hasDarkInk; y += 2) {
            for (int x = 0; x < bitmap.getWidth(); x += 2) {
                int pixel = bitmap.getPixel(x, y);
                if (Color.red(pixel) < 80 && Color.green(pixel) < 80 && Color.blue(pixel) < 80) {
                    hasDarkInk = true;
                    break;
                }
            }
        }
        assertTrue("the receipt should have dark text on white paper", hasDarkInk);
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-night-xxhdpi")
    public void paperStaysWhiteInTheDarkTheme() {
        Bitmap bitmap = renderer.render(cashReceipt(42));

        assertEquals(Color.WHITE, bitmap.getPixel(2, 2));
    }

    @Test
    public void voidedReceiptIsTallerThanTheSameSaleCompleted() {
        ReceiptModel completed = cashReceipt(42);
        ReceiptModel voided = ReceiptModel.from(SalesFixtures.voided(
                SalesFixtures.cashSale("o42", 42, SalesFixtures.SALE_TIME), VoidReason.WRONG_ITEM,
                null), "H2OK", "0995 395 2134");

        assertTrue(renderer.render(voided).getHeight() > renderer.render(completed).getHeight());
    }

    @Test
    public void writesANonEmptyPngIntoTheReceiptsFolder() throws IOException {
        File file = renderer.renderToFile(cashReceipt(42));

        assertEquals(folder, file.getParentFile());
        assertEquals("receipt-WR-0042.png", file.getName());
        assertTrue(file.length() > 0);
        byte[] head = Arrays.copyOf(Files.readAllBytes(file.toPath()), PNG_SIGNATURE.length);
        assertArrayEquals(PNG_SIGNATURE, head);
    }

    @Test
    public void keepsOnlyTheNewestFewImages() throws IOException {
        for (int i = 1; i <= 6; i++) {
            File file = renderer.renderToFile(cashReceipt(i));
            assertTrue(file.setLastModified(1_000L * i));
        }

        String[] names = folder.list();
        assertNotNull(names);
        assertTrue("at most 3 images are kept but there were " + names.length, names.length <= 3);
    }

    @Test
    public void shareIntentSendsThePngThroughTheFileProvider() throws IOException {
        File file = renderer.renderToFile(cashReceipt(42));
        File shared = new File(context.getCacheDir(), "receipts");
        assertTrue(shared.isDirectory() || shared.mkdirs());
        File inShared = new File(shared, file.getName());
        Files.copy(file.toPath(), inShared.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);

        Intent chooser = ReceiptShare.chooser(context, inShared, "Receipt WR-0042", "Share receipt");

        assertEquals(Intent.ACTION_CHOOSER, chooser.getAction());
        Intent send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
        assertNotNull(send);
        assertEquals(Intent.ACTION_SEND, send.getAction());
        assertEquals("image/png", send.getType());
        Uri uri = send.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class);
        assertNotNull(uri);
        assertEquals(context.getPackageName() + ".fileprovider", uri.getAuthority());
        assertTrue((send.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0);
    }
}
