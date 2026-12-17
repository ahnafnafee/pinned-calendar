package dev.ahnafnafee.pinnedcalendar.domain.model

import java.time.Instant
import java.time.LocalDate

enum class ItemKind { EVENT, TASK }

data class AgendaItem(
    val id: String,
    val kind: ItemKind,
    val title: String,
    val start: Instant?,            // null = undated task (excluded from the week view)
    val allDay: Boolean = false,
    val colorHex: String? = null,   // calendar color for events, priority flag color for tasks; null = neutral
    val completed: Boolean = false,
    val deepLink: String? = null,
    val displayDate: LocalDate? = null, // day under which to group a carry-in event
)
