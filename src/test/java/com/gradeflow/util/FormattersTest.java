package com.gradeflow.util;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FormattersTest {

    @Test
    void twoDecimalPlacesRoundHalfUpForDisplayOnly() {
        assertEquals("89.75", Formatters.twoDecimals(89.75));
        assertEquals("94.00", Formatters.twoDecimals(94));
        assertEquals("89.67", Formatters.twoDecimals(269.0 / 3));
        assertEquals("0.13", Formatters.twoDecimals(0.125));
        assertEquals("71.43%", Formatters.percent(1000.0 / 14));
    }

    @Test
    void compactNumbersDropTrailingZeros() {
        assertEquals("90", Formatters.compactNumber(90));
        assertEquals("32.5", Formatters.compactNumber(32.5));
        assertEquals("0", Formatters.compactNumber(0));
    }

    @Test
    void datesAndRelativeTimes() {
        assertEquals("14 Mar 2008", Formatters.displayDate(LocalDate.of(2008, 3, 14)));
        assertEquals("14/03/2008", Formatters.inputDate(LocalDate.of(2008, 3, 14)));
        Instant now = Instant.parse("2026-06-15T10:00:00Z");
        assertEquals("just now", Formatters.relativeTime(now.minusSeconds(20), now, ZoneOffset.UTC));
        assertEquals("5 min ago", Formatters.relativeTime(now.minusSeconds(300), now, ZoneOffset.UTC));
        assertEquals("3 h ago", Formatters.relativeTime(now.minusSeconds(3 * 3600), now, ZoneOffset.UTC));
        assertEquals("yesterday", Formatters.relativeTime(now.minusSeconds(30 * 3600), now, ZoneOffset.UTC));
        assertEquals("01 Jun 2026", Formatters.relativeTime(Instant.parse("2026-06-01T10:00:00Z"), now, ZoneOffset.UTC));
    }
}
