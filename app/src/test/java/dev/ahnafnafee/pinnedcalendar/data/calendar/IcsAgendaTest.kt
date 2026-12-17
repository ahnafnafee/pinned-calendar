package dev.ahnafnafee.pinnedcalendar.data.calendar

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class IcsAgendaTest {
    private val agenda = IcsAgenda(ZoneId.of("America/New_York"), "Untitled")
    private val from = Instant.parse("2026-12-17T05:00:00Z")
    private val until = Instant.parse("2026-12-20T05:00:00Z")

    @Test fun reads_local_all_day_events_and_recurring_exceptions() {
        val events = agenda.read(
            """
            BEGIN:VCALENDAR
            VERSION:2.0
            PRODID:-//Test calendar//EN
            BEGIN:VEVENT
            UID:today
            DTSTART;VALUE=DATE:20261217
            SUMMARY:All day
            END:VEVENT
            BEGIN:VEVENT
            UID:overlap
            DTSTART:20261217T030000Z
            DTEND:20261217T060000Z
            SUMMARY:Overnight
            END:VEVENT
            BEGIN:VEVENT
            UID:series
            DTSTART:20261217T130000Z
            DURATION:PT45M
            RRULE:FREQ=DAILY;COUNT=4
            EXDATE:20261218T130000Z
            SUMMARY:Meeting
            END:VEVENT
            BEGIN:VEVENT
            UID:series
            RECURRENCE-ID:20261219T130000Z
            DTSTART:20261219T170000Z
            SUMMARY:Moved meeting
            END:VEVENT
            END:VCALENDAR
            """.trimIndent(),
            from,
            until,
        )

        assertEquals(
            listOf("Overnight", "All day", "Meeting", "Moved meeting"),
            events.sortedBy { it.start }.map { it.title },
        )
        assertEquals(from, events.single { it.allDay }.start)
        assertEquals(Instant.parse("2026-12-19T17:00:00Z"), events.last().start)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejects_incomplete_replacement() {
        agenda.read("BEGIN:VCALENDAR\nVERSION:2.0\nBEGIN:VEVENT", from, until)
    }
}
