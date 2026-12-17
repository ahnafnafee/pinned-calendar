package dev.ahnafnafee.pinnedcalendar.data.calendar

import biweekly.io.text.ICalReader
import dev.ahnafnafee.pinnedcalendar.domain.model.AgendaItem
import dev.ahnafnafee.pinnedcalendar.domain.model.ItemKind
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import java.util.TimeZone

/** Converts iCalendar events into occurrences inside the same window used for device calendars. */
internal class IcsAgenda(
    private val zone: ZoneId,
    private val untitled: String,
) {
    fun read(text: String, from: Instant, until: Instant): List<AgendaItem> {
        val input = text.trim().removePrefix("\uFEFF")
        require(input.startsWith("BEGIN:VCALENDAR", ignoreCase = true) &&
            input.endsWith("END:VCALENDAR", ignoreCase = true))
        val calendars = ICalReader(input).use { it.readAll() }
        require(calendars.isNotEmpty())
        return buildList {
            calendars.forEachIndexed { calendarIndex, calendar ->
                val overrides = calendar.events.mapNotNull { event ->
                    val uid = event.uid?.value ?: return@mapNotNull null
                    val date = event.recurrenceId?.value ?: return@mapNotNull null
                    uid to date.time
                }.toSet()
                calendar.events.forEachIndexed eventLoop@{ index, event ->
                    if (event.status?.value.equals("CANCELLED", ignoreCase = true)) return@eventLoop
                    val dateStart = event.dateStart ?: return@eventLoop
                    val original = dateStart.value ?: return@eventLoop
                    val allDay = !original.hasTime()
                    val parserZone = if (allDay) ZoneId.systemDefault() else zone
                    val uid = event.uid?.value
                    val override = event.recurrenceId?.value
                    val duration = event.dateEnd?.value?.let { Duration.ofMillis(it.time - original.time) }
                        ?: event.duration?.value?.let { Duration.ofMillis(it.toMillis()) }
                        ?: if (allDay) Duration.ofDays(1) else Duration.ZERO
                    if (duration.isNegative) return@eventLoop
                    val durationDays = if (allDay && event.dateEnd?.value != null) {
                        java.time.temporal.ChronoUnit.DAYS.between(
                            original.toInstant().atZone(parserZone).toLocalDate(),
                            event.dateEnd.value.toInstant().atZone(parserZone).toLocalDate(),
                        )
                    } else duration.toDays()
                    val recurrenceZone = calendar.timezoneInfo.getTimezone(dateStart)?.timeZone
                        ?: if (calendar.timezoneInfo.isFloating(dateStart)) TimeZone.getDefault()
                        else TimeZone.getTimeZone("UTC")
                    val occurrences = if (override != null) sequenceOf<Date>(original) else sequence {
                        val dates = event.getDateIterator(recurrenceZone)
                        val earliest = from.minus(duration).minusSeconds(if (allDay) 172800 else 0)
                        dates.advanceTo(Date.from(earliest))
                        while (dates.hasNext()) yield(dates.next())
                    }
                    occurrences.take(MAX_OCCURRENCES_PER_EVENT).forEach occurrenceLoop@{ occurrence ->
                        val localDate = occurrence.toInstant().atZone(parserZone).toLocalDate()
                        val start = if (allDay) localDate.atStartOfDay(zone).toInstant() else occurrence.toInstant()
                        if (start >= until) return@eventLoop
                        if (uid != null && override == null && (uid to occurrence.time) in overrides) return@occurrenceLoop
                        val end = if (allDay) localDate.plusDays(durationDays).atStartOfDay(zone).toInstant()
                        else start.plus(duration)
                        if (start < from && end <= from) return@occurrenceLoop
                        add(
                            AgendaItem(
                                id = "ics_${calendarIndex}_${uid ?: index}_${override?.time ?: occurrence.time}",
                                kind = ItemKind.EVENT,
                                title = event.summary?.value?.takeIf(String::isNotBlank) ?: untitled,
                                start = start,
                                allDay = allDay,
                            ),
                        )
                        if (size >= MAX_ITEMS) return@buildList
                    }
                }
            }
        }
    }

    private companion object {
        const val MAX_OCCURRENCES_PER_EVENT = 1000
        const val MAX_ITEMS = 5000
    }
}
