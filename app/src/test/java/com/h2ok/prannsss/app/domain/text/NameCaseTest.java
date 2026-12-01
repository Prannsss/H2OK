package com.h2ok.prannsss.app.domain.text;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class NameCaseTest {

    @Test
    public void titleCasesWordsAndCleansSpacing() {
        assertEquals("Maria Dela Cruz", NameCase.title("  maria   dela  cruz "));
    }

    @Test
    public void lowersTheRestOfEachWord() {
        assertEquals("Juan Dela Cruz", NameCase.title("JUAN dELA cRUZ"));
    }

    @Test
    public void hyphenStartsANewPart() {
        assertEquals("Dela Cruz-Santos", NameCase.title("dela cruz-santos"));
        assertEquals("Ana-Marie Reyes", NameCase.title("ANA-MARIE reyes"));
    }

    @Test
    public void apostropheStartsANewPart() {
        assertEquals("O'Neil", NameCase.title("o'neil"));
        assertEquals("D'Angelo Santos", NameCase.title("d'ANGELO santos"));
        assertEquals("O’Brien", NameCase.title("o’brien"));
    }

    @Test
    public void possessiveSStaysLowerCase() {
        assertEquals("Maria's Store", NameCase.title("MARIA'S store"));
    }

    @Test
    public void handlesUnicodeLetters() {
        assertEquals("Peña", NameCase.title("PEÑA"));
        assertEquals("Niño Muñoz", NameCase.title("niño muñoz"));
    }

    @Test
    public void lineBreaksBecomeASpace() {
        assertEquals("Maria Santos", NameCase.title("maria\nsantos"));
    }

    @Test
    public void blankGivesEmpty() {
        assertEquals("", NameCase.title("   "));
    }

    @Test
    public void leavesDigitsAndPunctuationAlone() {
        assertEquals("Ana Jr. 2nd", NameCase.title("ana jr. 2ND"));
    }

    @Test
    public void sameNameInDifferentSpacingAndCaseGivesTheSameResult() {
        assertEquals(NameCase.title("MARIA  dela cruz"), NameCase.title(" maria dela   CRUZ "));
    }

    @Test
    public void nullIsRejected() {
        assertThrows(NullPointerException.class, () -> NameCase.title(null));
    }
}
