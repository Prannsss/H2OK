package com.h2ok.prannsss.app.core;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Keeps screens from calling the NavController straight from a click. A second tap that arrives
 * after the first one already moved on throws "navigation action cannot be found from the current
 * destination" on a phone, where fingers beat the fragment transaction; the shared
 * {@code SafeNavigation} helper ignores such a tap instead.
 */
public class SafeNavigationGuardTest {

    private static final Pattern RAW_CALL = Pattern.compile(
            "findNavController\\([^)]*\\)\\s*\\.(navigate|navigateUp|popBackStack)\\(");

    @Test
    public void screensNavigateOnlyThroughSafeNavigation() throws IOException {
        Path root = Paths.get("src/main/java/com/h2ok/prannsss/app/ui");
        assertTrue("run from the app module: " + root.toAbsolutePath(), Files.isDirectory(root));
        List<String> problems = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator) {
                if (file.getFileName().toString().equals("SafeNavigation.java")) {
                    continue;
                }
                String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                if (RAW_CALL.matcher(text).find()) {
                    problems.add(root.relativize(file).toString());
                }
            }
        }
        assertTrue("Use SafeNavigation.navigate / navigateUp / popBackStack instead of calling the "
                + "NavController from a click in:\n" + String.join("\n", problems), problems.isEmpty());
    }
}
