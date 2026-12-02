package com.h2ok.prannsss.app.domain.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class CsvWriterTest {

    @Test
    public void startsWithAUtf8ByteOrderMark() {
        String text = new CsvWriter().row("a").toString();
        assertEquals('\uFEFF', text.charAt(0));
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        assertEquals((byte) 0xEF, bytes[0]);
        assertEquals((byte) 0xBB, bytes[1]);
        assertEquals((byte) 0xBF, bytes[2]);
    }

    @Test
    public void emptyWriterHoldsOnlyTheMark() {
        assertEquals("\uFEFF", new CsvWriter().toString());
    }

    @Test
    public void rowsEndWithCrLfAndFieldsAreCommaSeparated() {
        String text = new CsvWriter().row("a", "b", "c").row("1", "2", "3").toString();
        assertEquals("\uFEFFa,b,c\r\n1,2,3\r\n", text);
    }

    @Test
    public void aBlankRowIsAnEmptyLine() {
        assertEquals("\uFEFFa\r\n\r\nb\r\n", new CsvWriter().row("a").blankRow().row("b").toString());
    }

    @Test
    public void fieldsWithACommaAreQuoted() {
        assertEquals("\"Fuel, delivery\"", CsvWriter.escape("Fuel, delivery"));
    }

    @Test
    public void quotesAreDoubledInsideAQuotedField() {
        assertEquals("\"say \"\"hi\"\"\"", CsvWriter.escape("say \"hi\""));
    }

    @Test
    public void fieldsWithLineBreaksAreQuotedWhateverTheBreak() {
        assertEquals("\"a\nb\"", CsvWriter.escape("a\nb"));
        assertEquals("\"a\rb\"", CsvWriter.escape("a\rb"));
        assertEquals("\"a\r\nb\"", CsvWriter.escape("a\r\nb"));
    }

    @Test
    public void plainTextPesoSignsAndAccentsAreNotQuoted() {
        assertEquals("Total ₱", CsvWriter.escape("Total ₱"));
        assertEquals("Niño", CsvWriter.escape("Niño"));
        assertEquals("a b", CsvWriter.escape("a b"));
    }

    @Test
    public void nullAndEmptyFieldsAreWrittenEmpty() {
        assertEquals("", CsvWriter.escape(null));
        assertEquals("", CsvWriter.escape(""));
        assertEquals("\uFEFFa,,c\r\n", new CsvWriter().row(Arrays.asList("a", null, "c")).toString());
    }

    @Test
    public void aNullVarargsFieldIsWrittenEmpty() {
        assertEquals("﻿a,,c\r\n", new CsvWriter().row("a", null, "c").toString());
    }

    @Test
    public void aRowWithSpecialCharactersKeepsColumnsAligned() {
        String text = new CsvWriter().row("x,y", "q\"r", "line1\nline2", "₱").toString();
        assertEquals("\uFEFF\"x,y\",\"q\"\"r\",\"line1\nline2\",₱\r\n", text);
    }

    @Test
    public void amountsAreDecimalsWithTwoPlacesAndNoSymbols() {
        assertEquals("0.00", CsvWriter.amount(0L));
        assertEquals("0.05", CsvWriter.amount(5L));
        assertEquals("0.50", CsvWriter.amount(50L));
        assertEquals("1.00", CsvWriter.amount(100L));
        assertEquals("1250.00", CsvWriter.amount(125_000L));
        assertEquals("1234567.89", CsvWriter.amount(123_456_789L));
        assertEquals("-12.50", CsvWriter.amount(-1_250L));
        assertEquals("-0.05", CsvWriter.amount(-5L));
        assertTrue(!CsvWriter.amount(99_999_999_999L).contains(","));
    }
}
