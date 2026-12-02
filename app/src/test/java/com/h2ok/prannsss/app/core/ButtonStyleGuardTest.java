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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Motion guard on the layouts: every segmented group uses {@code Widget.H2OK.SegmentedGroup} (the
 * Expressive connected look) and every button uses a {@code Widget.H2OK.Button*} style (the
 * Expressive press morph), so a plain or legacy style cannot slip in.
 */
public class ButtonStyleGuardTest {

    private static final Pattern TAG = Pattern.compile("<([\\w.]+)\\b([^>]*)>", Pattern.DOTALL);
    private static final Pattern STYLE = Pattern.compile("style=\"@style/([\\w.]+)\"");
    private static final String GROUP_VIEW = "com.h2ok.prannsss.app.ui.components.SegmentedGroupView";
    private static final String CHOICE_VIEW = "com.h2ok.prannsss.app.ui.components.ChoiceGroupView";
    private static final String MATERIAL_BUTTON = "com.google.android.material.button.MaterialButton";

    private static List<String> scan() throws IOException {
        Path root = Paths.get("src/main/res");
        assertTrue("run from the app module: " + root.toAbsolutePath(), Files.isDirectory(root));
        List<String> problems = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".xml")
                    && p.getParent().getFileName().toString().startsWith("layout"))::iterator) {
                String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                Matcher tag = TAG.matcher(text);
                while (tag.find()) {
                    String name = tag.group(1);
                    Matcher style = STYLE.matcher(tag.group(2));
                    String used = style.find() ? style.group(1) : "";
                    String where = root.relativize(file) + " <" + name + ">";
                    if (name.endsWith("MaterialButtonToggleGroup")) {
                        problems.add(where + " must be a SegmentedGroupView");
                    } else if ((name.equals(GROUP_VIEW) || name.equals(CHOICE_VIEW))
                            && !used.equals("Widget.H2OK.SegmentedGroup")) {
                        problems.add(where + " style is '" + used + "'");
                    } else if (name.equals(MATERIAL_BUTTON)
                            && !used.startsWith("Widget.H2OK.Button")) {
                        problems.add(where + " style is '" + used + "'");
                    }
                }
            }
        }
        return problems;
    }

    @Test
    public void segmentedGroupsAndButtonsUseTheExpressiveStyles() throws IOException {
        List<String> problems = scan();
        assertTrue("Layouts that skip the Expressive styles:\n" + String.join("\n", problems),
                problems.isEmpty());
    }
}
