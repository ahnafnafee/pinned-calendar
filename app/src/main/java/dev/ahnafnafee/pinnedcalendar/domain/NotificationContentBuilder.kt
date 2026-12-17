package dev.ahnafnafee.pinnedcalendar.domain

import dev.ahnafnafee.pinnedcalendar.data.DisplaySettings
import dev.ahnafnafee.pinnedcalendar.domain.model.AgendaItem
import dev.ahnafnafee.pinnedcalendar.domain.model.DaySection
import dev.ahnafnafee.pinnedcalendar.domain.model.NotificationContent

class NotificationContentBuilder(private val bucketer: DayBucketer) {

    fun build(items: List<AgendaItem>, settings: DisplaySettings): NotificationContent {
        val filtered = items
            .filter { it.start != null }
            .filter { !(settings.hideCompletedTasks && it.completed) }

        if (filtered.isEmpty()) {
            return NotificationContent(0, "", null, emptyList(), 0, isEmpty = true, windowMode = settings.windowMode)
        }

        val next = filtered.minBy { requireNotNull(it.start) }
        val sections = bucketer.bucket(filtered, settings.groupByDay)

        val capped = capSections(sections, settings.maxItems)
        val shown = capped.sumOf { it.rows.size }

        return NotificationContent(
            headerCount = filtered.size,
            collapsedLine = bucketer.collapsedLine(next),
            collapsedColorHex = next.colorHex,
            sections = capped,
            moreCount = (filtered.size - shown).coerceAtLeast(0),
            isEmpty = false,
            windowMode = settings.windowMode,
        )
    }

    private fun capSections(sections: List<DaySection>, maxItems: Int): List<DaySection> {
        if (maxItems <= 0) return emptyList()
        val out = ArrayList<DaySection>()
        var remaining = maxItems
        for (section in sections) {
            if (remaining <= 0) break
            val take = section.rows.take(remaining)
            if (take.isNotEmpty()) {
                out.add(section.copy(rows = take))
                remaining -= take.size
            }
        }
        return out
    }
}
