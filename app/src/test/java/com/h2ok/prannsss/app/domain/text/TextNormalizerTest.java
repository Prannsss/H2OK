package com.h2ok.prannsss.app.domain.text;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class TextNormalizerTest {

    @Test
    public void singleLineTrimsAndCollapsesSpaces() {
        assertEquals("Maria Dela Cruz", TextNormalizer.singleLine("  Maria   Dela  Cruz "));
    }

    @Test
    public void singleLineTurnsTabsAndLineBreaksIntoOneSpace() {
        assertEquals("12 Mabini St Poblacion", TextNormalizer.singleLine("12\tMabini St\r\n\nPoblacion\n"));
    }

    @Test
    public void singleLineTreatsNoBreakSpaceAsSpace() {
        assertEquals("a b", TextNormalizer.singleLine("a  b"));
    }

    @Test
    public void singleLineOfBlankIsEmpty() {
        assertEquals("", TextNormalizer.singleLine(" \t\n "));
        assertEquals("", TextNormalizer.singleLine(""));
    }

    @Test
    public void singleLineKeepsTextWithoutExtraSpacingUnchanged() {
        assertEquals("Near the church, 2nd gate", TextNormalizer.singleLine("Near the church, 2nd gate"));
    }

    @Test
    public void multiLineCleansEachLineAndKeepsLineBreaks() {
        assertEquals("first line\nsecond line", TextNormalizer.multiLine("  first   line  \r\n  second   line "));
    }

    @Test
    public void multiLineDropsBlankLinesAtStartAndEnd() {
        assertEquals("a\nb", TextNormalizer.multiLine("\n  \n a \nb\n \n\n"));
    }

    @Test
    public void multiLineKeepsABlankLineInTheMiddle() {
        assertEquals("a\n\nb", TextNormalizer.multiLine("a\n   \nb"));
    }

    @Test
    public void multiLineOfBlankIsEmpty() {
        assertEquals("", TextNormalizer.multiLine(" \n \n"));
    }

    @Test
    public void nullIsRejected() {
        assertThrows(NullPointerException.class, () -> TextNormalizer.singleLine(null));
        assertThrows(NullPointerException.class, () -> TextNormalizer.multiLine(null));
    }
}
