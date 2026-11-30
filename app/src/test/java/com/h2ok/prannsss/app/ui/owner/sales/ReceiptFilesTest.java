package com.h2ok.prannsss.app.ui.owner.sales;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;

public class ReceiptFilesTest {

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void fileNameKeepsLettersDigitsAndDashes() {
        assertEquals("receipt-WR-0042.png", ReceiptFiles.fileName("WR-0042"));
        assertEquals("receipt-OFF-K7M2QX.png", ReceiptFiles.fileName("OFF-K7M2QX"));
    }

    @Test
    public void fileNameReplacesUnsafeCharacters() {
        assertEquals("receipt-___x_y.png", ReceiptFiles.fileName("../x/y"));
    }

    @Test
    public void createsTheFolderOnDemand() throws IOException {
        File dir = new File(temp.getRoot(), "receipts");
        ReceiptFiles files = new ReceiptFiles(dir, 3);

        File file = files.fileFor("WR-0001");

        assertTrue(dir.isDirectory());
        assertEquals(dir, file.getParentFile());
    }

    @Test
    public void pruneKeepsTheNewestFiles() throws IOException {
        File dir = temp.newFolder("receipts");
        ReceiptFiles files = new ReceiptFiles(dir, 2);
        File oldest = touch(dir, "WR-0001", 1_000L);
        File middle = touch(dir, "WR-0002", 2_000L);
        File newest = touch(dir, "WR-0003", 3_000L);

        int deleted = files.prune();

        assertEquals(1, deleted);
        assertFalse(oldest.exists());
        assertTrue(middle.exists());
        assertTrue(newest.exists());
    }

    @Test
    public void pruneLeavesOtherFilesAndSmallFoldersAlone() throws IOException {
        File dir = temp.newFolder("receipts");
        ReceiptFiles files = new ReceiptFiles(dir, 2);
        File other = new File(dir, "notes.txt");
        assertTrue(other.createNewFile());
        touch(dir, "WR-0001", 1_000L);

        assertEquals(0, files.prune());
        assertTrue(other.exists());
    }

    @Test
    public void pruneOnAMissingFolderDoesNothing() {
        ReceiptFiles files = new ReceiptFiles(new File(temp.getRoot(), "missing"), 2);

        assertEquals(0, files.prune());
    }

    @Test
    public void keepMustBePositive() {
        assertThrows(IllegalArgumentException.class,
                () -> new ReceiptFiles(temp.getRoot(), 0));
    }

    private static File touch(File dir, String number, long modified) throws IOException {
        File file = new File(dir, ReceiptFiles.fileName(number));
        assertTrue(file.createNewFile());
        assertTrue(file.setLastModified(modified));
        return file;
    }
}
