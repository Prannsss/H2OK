package com.h2ok.prannsss.app.ui.owner.reports;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import androidx.core.content.FileProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;

/** The exported file is written to the cache folder and shared through the manifest's FileProvider. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ReportExportFilesTest {

    private Context context;
    private CacheCsvExporter exporter;

    @Before
    public void setUp() throws ReflectiveOperationException {
        clearFileProviderCache();
        context = RuntimeEnvironment.getApplication();
        exporter = new CacheCsvExporter(context);
    }

    @After
    public void tearDown() throws ReflectiveOperationException {
        clearFileProviderCache();
    }

    /**
     * FileProvider keeps the folders it resolved in a static map, but every Robolectric test has its own
     * cache folder; without clearing, the first test in the JVM that shares a file decides for all.
     */
    private static void clearFileProviderCache() throws ReflectiveOperationException {
        Field cache = FileProvider.class.getDeclaredField("sCache");
        cache.setAccessible(true);
        ((Map<?, ?>) cache.get(null)).clear();
    }

    @Test
    public void theFileIsWrittenAsUtf8InTheReportsFolder() throws IOException {
        String text = "﻿Summary\r\nSales,₱ 1\r\n";

        File file = exporter.export("H2OK-report-2026-12.csv", text);

        assertEquals(new File(context.getCacheDir(), "reports"), file.getParentFile());
        assertEquals("H2OK-report-2026-12.csv", file.getName());
        assertArrayEquals(text.getBytes(StandardCharsets.UTF_8), Files.readAllBytes(file.toPath()));
    }

    @Test
    public void anOlderFileOfTheSameNameIsReplaced() throws IOException {
        exporter.export("H2OK-report-2026-12.csv", "old old old old");

        File file = exporter.export("H2OK-report-2026-12.csv", "new");

        assertEquals("new", new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
    }

    @Test
    public void aFileNameWithAFolderIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> exporter.export("../escape.csv", "x"));
    }

    @Test
    public void theShareIntentSendsTheCsvThroughTheFileProvider() throws IOException {
        File file = exporter.export("H2OK-report-2026-12.csv", "Summary\r\n");

        Intent chooser = ReportShare.chooser(context, file, "H2OK report", "Export report");

        assertEquals(Intent.ACTION_CHOOSER, chooser.getAction());
        Intent send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
        assertNotNull(send);
        assertEquals(Intent.ACTION_SEND, send.getAction());
        assertEquals("text/csv", send.getType());
        Uri uri = send.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class);
        assertNotNull(uri);
        assertEquals(context.getPackageName() + ".fileprovider", uri.getAuthority());
        assertTrue(uri.getPath().contains("reports"));
        assertTrue((send.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0);
        assertEquals("Export report", chooser.getStringExtra(Intent.EXTRA_TITLE));
    }

    @Test
    public void aFileOutsideTheSharedFolderCannotBeShared() throws IOException {
        File outside = new File(context.getFilesDir(), "private.csv");
        Files.write(outside.toPath(), new byte[] {1});

        assertThrows(IllegalArgumentException.class,
                () -> ReportShare.chooser(context, outside, "H2OK report", "Export report"));
    }
}
