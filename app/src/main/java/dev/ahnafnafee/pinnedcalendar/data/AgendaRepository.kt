package dev.ahnafnafee.pinnedcalendar.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import dev.ahnafnafee.pinnedcalendar.data.calendar.CalendarEventsDataSource
import dev.ahnafnafee.pinnedcalendar.data.calendar.CalendarFile
import dev.ahnafnafee.pinnedcalendar.data.calendar.CalendarFileRepository
import dev.ahnafnafee.pinnedcalendar.data.todo.TodoRepository
import dev.ahnafnafee.pinnedcalendar.domain.WindowCalculator
import dev.ahnafnafee.pinnedcalendar.domain.model.AgendaItem
import dev.ahnafnafee.pinnedcalendar.domain.model.ItemKind
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * Single source of agenda items: device calendar events (Calendar Provider, minus
 * excluded calendars) plus local in-app to-dos, within the window. Fully local.
 */
class AgendaRepository(
    private val context: Context,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val todoRepo: TodoRepository = TodoRepository(context.applicationContext.settingsDataStore),
) {
    private val events = CalendarEventsDataSource(context, zone)
    private val windows = WindowCalculator(clock, zone)

    suspend fun agenda(
        mode: WindowMode,
        excludedCalendarIds: Set<String>,
        includedCalendarIds: Set<String>? = null,
        calendarFiles: List<CalendarFile> = emptyList(),
    ): List<AgendaItem> {
        val (start, end) = windows.window(mode)
        val today = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
        val items = mutableListOf<AgendaItem>()

        val calendarItems = if (hasCalendarPermission()) {
            events.eventsInWindow(start, end, excludedCalendarIds, includedCalendarIds)
        } else emptyList()

        val fileRepository = CalendarFileRepository(context, zone)
        val fileItems = calendarFiles.filter { file ->
            includedCalendarIds?.contains(file.sourceId) ?: (file.sourceId !in excludedCalendarIds)
        }.flatMap { file ->
            fileRepository.events(file, Instant.ofEpochMilli(start), Instant.ofEpochMilli(end))
                .map { it.copy(id = "${file.sourceId}_${it.id}") }
        }

        val allEvents = calendarItems + fileItems
        items += if (mode == WindowMode.TODAY) allEvents.map { it.copy(displayDate = today) } else allEvents

        // Local to-dos within the window. Undated ones are excluded; a still-open task whose due
        // date has already passed carries forward to today (keeping its time of day) instead of
        // dropping out, so manual tasks persist until completed or deleted. Completed past tasks fall off.
        val todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        todoRepo.snapshot().forEach { t ->
            val due = t.dueMillis ?: return@forEach
            if (due >= end) return@forEach // due beyond the window — not yet relevant
            val start = when {
                due >= todayStart -> Instant.ofEpochMilli(due) // today or later in window — keep its slot
                t.completed -> return@forEach                  // overdue and done — drop it
                else -> Instant.ofEpochMilli(due).atZone(zone) // overdue and open — re-anchor to today
                    .toLocalTime().atDate(today).atZone(zone).toInstant()
            }
            items += AgendaItem(
                id = "todo_${t.id}",
                kind = ItemKind.TASK,
                title = t.title,
                start = start,
                allDay = false,
                // A prioritized task carries its flag color into the pin; unflagged stays neutral.
                colorHex = t.priority.colorHex,
                completed = t.completed,
            )
        }

        return items.sortedBy { it.start }
    }

    fun hasCalendarPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
}
