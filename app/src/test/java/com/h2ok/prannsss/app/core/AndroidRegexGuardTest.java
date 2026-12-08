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
import java.util.stream.Stream;

/**
 * Guards against regular-expression features that work in JVM unit tests but crash on a phone:
 * Android's regex engine (ICU) rejects them when the pattern is compiled. The Stage 7 crash came
 * from {@code (?U)} in a text cleaner, which every JVM test accepted.
 */
public class AndroidRegexGuardTest {

    /** Source text that compiles on the JVM but throws PatternSyntaxException on Android. */
    private static final String[] FORBIDDEN = {
        "(?U)",
        "UNICODE_CHARACTER_CLASS",
        // Android's regex engine throws for the flag itself.
        "CANON_EQ",
        // ICU has no java* property names: \\p{javaLowerCase}, \\p{javaLetter} ... fail to compile.
        "\\\\p{java",
        "\\\\P{java",
        // Java's \\p{IsAlphabetic} and \\p{InGreek} spellings differ from ICU's; use a loop or Character.
        "\\\\p{Is",
        "\\\\P{Is",
        "\\\\p{In",
        "\\\\P{In",
        // Escapes Java accepts but ICU on phones reads differently or rejects.
        "\\\\h",
        "\\\\H",
        "\\\\v",
        "\\\\R",
        "\\\\X",
        // Lookbehind: ICU needs a bounded length and Java's rules differ.
        "(?<=",
        "(?<!",
        // Java's class intersection [a-z&&[^aeiou]] is [[a-z]&[^aeiou]] in ICU.
        "&&[",
    };

    @Test
    public void mainSourcesUseNoRegexFeaturesAndroidRejects() throws IOException {
        Path root = Paths.get("src/main/java");
        assertTrue("run from the app module: " + root.toAbsolutePath(), Files.isDirectory(root));
        List<String> problems = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator) {
                List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
                for (int i = 0; i < lines.size(); i++) {
                    for (String token : FORBIDDEN) {
                        if (lines.get(i).contains(token)) {
                            problems.add(root.relativize(file) + ":" + (i + 1) + " uses " + token);
                        }
                    }
                }
            }
        }
        assertTrue("Regex features Android can't compile:\n" + String.join("\n", problems),
                problems.isEmpty());
    }
}
