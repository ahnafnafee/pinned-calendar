package dev.ahnafnafee.pinnedcalendar.domain

import dev.ahnafnafee.pinnedcalendar.data.WindowMode
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class WindowCalculatorTest {
    private val zone = ZoneId.of("America/New_York")
    private val clock = Clock.fixed(Instant.parse("2026-06-01T12:00:00Z"), zone)

    @Test fun today_spans_local_midnights_even_when_the_clock_changes() {
        val duringToday = Clock.fixed(Instant.parse("2026-03-08T16:00:00Z"), zone)
        val (start, end) = WindowCalculator(duringToday, zone).window(WindowMode.TODAY)

        assertEquals(Instant.parse("2026-03-08T05:00:00Z").toEpochMilli(), start)
        assertEquals(Instant.parse("2026-03-09T04:00:00Z").toEpochMilli(), end)

        val atNextMidnight = Clock.fixed(Instant.ofEpochMilli(end), zone)
        val (nextStart, _) = WindowCalculator(atNextMidnight, zone).window(WindowMode.TODAY)
        assertEquals(end, nextStart)
    }

    @Test fun rolling_window_starts_now_and_ends_n_days_out_at_local_midnight() {
        val (start, end) = WindowCalculator(clock, zone).rolling(7)
        assertEquals(Instant.parse("2026-06-01T12:00:00Z").toEpochMilli(), start)
        // today in NY is 2026-06-01; +7 days -> 2026-06-08 local midnight.
        val expectedEnd = LocalDate.of(2026, 6, 8).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(expectedEnd, end)
    }
}
