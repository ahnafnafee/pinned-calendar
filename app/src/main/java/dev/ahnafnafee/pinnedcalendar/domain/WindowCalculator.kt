package dev.ahnafnafee.pinnedcalendar.domain

import dev.ahnafnafee.pinnedcalendar.data.WindowMode
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale

/** Computes the half-open epoch-millis window for the agenda. */
class WindowCalculator(
    private val clock: Clock,
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    /** Window for a settings [WindowMode]. */
    fun window(mode: WindowMode): Pair<Long, Long> {
        val now = clock.instant()
        val today = now.atZone(zone).toLocalDate()
        val start = if (mode == WindowMode.TODAY) startOfDay(today) else now.toEpochMilli()
        val end = when (mode) {
            WindowMode.THIS_WEEK -> endOfCurrentWeekExclusive(today)
            else -> startOfDay(today.plusDays(mode.days))
        }
        return start to end
    }

    /** [now, start-of-day(today + days)) — `days` full calendar days starting today. */
    fun rolling(days: Long): Pair<Long, Long> {
        val now = clock.instant()
        return now.toEpochMilli() to startOfDay(now.atZone(zone).toLocalDate().plusDays(days))
    }

    private fun startOfDay(date: LocalDate): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()

    private fun endOfCurrentWeekExclusive(today: LocalDate): Long {
        val lastDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek.plus(6)
        var d = today
        while (d.dayOfWeek != lastDayOfWeek) d = d.plusDays(1)
        return startOfDay(d.plusDays(1)) // start of day after the week's last day
    }
}
