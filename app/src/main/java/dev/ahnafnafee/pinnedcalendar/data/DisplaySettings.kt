package dev.ahnafnafee.pinnedcalendar.data

data class DisplaySettings(
    val maxItems: Int = 6,
    val hideCompletedTasks: Boolean = true,
    val groupByDay: Boolean = true,
    val windowMode: WindowMode = WindowMode.THIS_WEEK,
)
