package dev.ahnafnafee.pinnedcalendar.domain.model

import dev.ahnafnafee.pinnedcalendar.data.WindowMode

data class NotificationRow(
    val time: String,           // "9:00", "All day", or ""
    val title: String,
    val colorHex: String?,      // calendar color for events, priority flag color for tasks; null = neutral
    val isTask: Boolean,
    val completed: Boolean,
    val deepLink: String? = null, // e.g. content://com.android.calendar/events/<id>
)

data class DaySection(
    val header: String,         // "TODAY · MON 2" or "" when ungrouped
    val isToday: Boolean,
    val rows: List<NotificationRow>,
)

data class NotificationContent(
    val headerCount: Int,       // total items in window
    val collapsedLine: String,  // next item, e.g. "9:00 Team standup"
    val collapsedColorHex: String?,
    val sections: List<DaySection>,
    val moreCount: Int,         // items beyond the cap
    val isEmpty: Boolean,
    val windowMode: WindowMode = WindowMode.THIS_WEEK,
)
