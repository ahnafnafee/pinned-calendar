package dev.ahnafnafee.pinnedcalendar.data.calendar

import android.content.ContentProvider
import android.content.ContentValues
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CalendarContract.Instances
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowContentResolver
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class CalendarEventsDataSourceTest {
    private data class Event(
        val title: String,
        val begin: String,
        val end: String,
        val allDay: Boolean,
        val calendarId: Long = 1,
    )

    // Emulate the provider's raw UTC overlap query, including instances touching either endpoint.
    private fun read(
        zone: String,
        from: String,
        until: String,
        vararg events: Event,
        excludedCalendarIds: Set<String> = emptySet(),
        includedCalendarIds: Set<String>? = null,
    ): List<String> {
        val provider = object : ContentProvider() {
            override fun onCreate() = true
            override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                               selectionArgs: Array<out String>?, sortOrder: String?): MatrixCursor {
                val (lo, hi) = uri.pathSegments.takeLast(2).map(String::toLong)
                val cursor = MatrixCursor(requireNotNull(projection))
                for ((index, event) in events.withIndex()) {
                    val begin = Instant.parse(event.begin).toEpochMilli()
                    val end = Instant.parse(event.end).toEpochMilli()
                    if (begin <= hi && end >= lo) cursor.newRow()
                        .add(Instances.EVENT_ID, index.toLong()).add(Instances.CALENDAR_ID, event.calendarId)
                        .add(Instances.TITLE, event.title).add(Instances.BEGIN, begin).add(Instances.END, end)
                        .add(Instances.ALL_DAY, if (event.allDay) 1 else 0).add(Instances.CALENDAR_COLOR, 0)
                }
                return cursor
            }
            override fun getType(uri: Uri): String? = null
            override fun insert(uri: Uri, values: ContentValues?): Uri? = null
            override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
            override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
        }
        ShadowContentResolver.registerProviderInternal("com.android.calendar", provider)
        return CalendarEventsDataSource(RuntimeEnvironment.getApplication(), ZoneId.of(zone))
            .eventsInWindow(
                Instant.parse(from).toEpochMilli(),
                Instant.parse(until).toEpochMilli(),
                excludedCalendarIds,
                includedCalendarIds,
            )
            .map { it.title }
    }

    @Test fun single_selection_includes_only_the_chosen_calendar_even_if_previously_excluded() {
        val begin = "2026-12-13T09:00:00Z"
        val end = "2026-12-13T10:00:00Z"
        val result = read(
            "UTC", "2026-12-13T00:00:00Z", "2026-12-14T00:00:00Z",
            Event("Personal", begin, end, false, calendarId = 1),
            Event("Work", begin, end, false, calendarId = 2),
            Event("New calendar", begin, end, false, calendarId = 3),
            excludedCalendarIds = setOf("2"),
            includedCalendarIds = setOf("2"),
        )
        assertEquals(listOf("Work"), result)
    }

    @Test fun western_zone_keeps_todays_all_day_event_until_local_midnight() {
        val result = read("America/New_York", "2026-12-13T02:00:00Z", "2026-12-13T05:00:00Z",
            Event("Saturday", "2026-12-12T00:00:00Z", "2026-12-13T00:00:00Z", true),
            Event("Sunday", "2026-12-13T00:00:00Z", "2026-12-14T00:00:00Z", true),
            Event("Ongoing", "2026-12-13T01:00:00Z", "2026-12-13T03:00:00Z", false),
            Event("Ends at start", "2026-12-13T01:00:00Z", "2026-12-13T02:00:00Z", false),
            Event("Point at start", "2026-12-13T02:00:00Z", "2026-12-13T02:00:00Z", false),
            Event("Starts at end", "2026-12-13T05:00:00Z", "2026-12-13T06:00:00Z", false),
        )
        assertEquals(listOf("Saturday", "Ongoing", "Point at start"), result)
    }

    @Test fun eastern_zone_excludes_yesterday_and_includes_a_local_all_day_event_before_utc_midnight() {
        val result = read("Asia/Tokyo", "2026-12-12T15:00:00Z", "2026-12-12T16:00:00Z",
            Event("Saturday", "2026-12-12T00:00:00Z", "2026-12-13T00:00:00Z", true),
            Event("Sunday", "2026-12-13T00:00:00Z", "2026-12-14T00:00:00Z", true),
        )
        assertEquals(listOf("Sunday"), result)
    }
}
