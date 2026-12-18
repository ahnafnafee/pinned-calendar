package dev.ahnafnafee.pinnedcalendar.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.ahnafnafee.pinnedcalendar.data.calendar.CalendarFile
import org.json.JSONArray
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    val settings: Flow<AppSettings> = dataStore.data.map { it.toAppSettings() }
    val pinEnabled: Flow<Boolean> = dataStore.data.map { it[PIN] ?: true }

    suspend fun snapshot(): AppSettings = settings.first()
    suspend fun isPinEnabled(): Boolean = pinEnabled.first()

    suspend fun setPinEnabled(value: Boolean) = update { it[PIN] = value }
    suspend fun setNotificationPriority(p: NotificationPriority) = update { it[NOTIF_PRIORITY] = p.name }
    suspend fun setDoubleSwipeDismiss(value: Boolean) = update { it[DOUBLE_SWIPE] = value }

    /** Epoch-millis of the last pin dismissal (0 = none). Drives the double-swipe-to-remove gesture. */
    suspend fun lastDismissAt(): Long = dataStore.data.map { it[LAST_DISMISS] ?: 0L }.first()
    suspend fun setLastDismissAt(value: Long) = update { it[LAST_DISMISS] = value }
    suspend fun setWindowMode(mode: WindowMode) = update { it[WINDOW] = mode.name }
    suspend fun setGroupByDay(value: Boolean) = update { it[GROUP] = value }
    suspend fun setHideCompleted(value: Boolean) = update { it[HIDE_DONE] = value }
    suspend fun setMaxItems(value: Int) = update { it[MAX] = value }
    suspend fun setCollapsedItems(value: Int) = update { it[COLLAPSED_ITEMS] = value.coerceIn(1, 6) }
    suspend fun setShowNotificationHeader(value: Boolean) = update { it[SHOW_NOTIFICATION_HEADER] = value }
    suspend fun setShowTodayHeader(value: Boolean) =
        update { it[SHOW_TODAY_HEADER] = value }
    suspend fun setNotificationRowPadding(value: Int) =
        update { it[NOTIFICATION_ROW_PADDING] = value.coerceIn(0, 12) }
    /** Writes the density triple in one transaction so observers never see a partial preset. */
    suspend fun setNotificationDensity(paddingDp: Int, textSizeSp: Int, heightDp: Int) = update {
        it[NOTIFICATION_ROW_PADDING] = paddingDp.coerceIn(0, 12)
        it[NOTIFICATION_ROW_TEXT_SIZE] = textSizeSp.coerceIn(11, 18)
        it[NOTIFICATION_ROW_HEIGHT] = heightDp.coerceIn(12, 32)
    }
    suspend fun setNotificationRowTextSize(value: Int) =
        update { it[NOTIFICATION_ROW_TEXT_SIZE] = value.coerceIn(11, 18) }
    suspend fun setNotificationRowHeight(value: Int) =
        update { it[NOTIFICATION_ROW_HEIGHT] = value.coerceIn(12, 32) }
    suspend fun setNotificationTimeColumnWidth(value: Int) =
        update { it[NOTIFICATION_TIME_COLUMN_WIDTH] = value.coerceIn(32, 64) }
    suspend fun setNotificationContentPadding(value: Boolean) =
        update { it[NOTIFICATION_CONTENT_PADDING] = value }
    suspend fun setTodoReminders(value: Boolean) = update { it[TODO_REMINDERS] = value }
    suspend fun setUse24HourClock(value: Boolean) = update { it[CLOCK_24H] = value }
    suspend fun setThemeMode(mode: ThemeMode) = update { it[THEME] = mode.name }
    suspend fun setMaterialYou(value: Boolean) = update { it[MATERIAL_YOU] = value }
    suspend fun setAmoled(value: Boolean) = update { it[AMOLED] = value }
    suspend fun setSeedColor(argb: Int) = update { it[SEED] = argb }
    suspend fun setPalette(p: AppPalette) = update { it[PALETTE] = p.name }
    suspend fun setFont(f: AppFont) = update { it[FONT] = f.name }

    suspend fun setCalendarSelection(knownIds: Set<String>, selectedIds: Set<String>) = update {
        val selected = selectedIds.intersect(knownIds)
        it.remove(ONLY_CALENDAR)
        if (selected.size == 1 && selected != knownIds) {
            it[INCLUDED] = selected
        } else {
            it.remove(INCLUDED)
            it[EXCLUDED] = if (selected == knownIds) emptySet() else {
                ((it[EXCLUDED] ?: emptySet()) - knownIds) + (knownIds - selected)
            }
        }
    }

    suspend fun addCalendarFile(file: CalendarFile) = update {
        val files = it.calendarFiles()
        if (files.any { saved -> saved.folder == file.folder && saved.name == file.name }) return@update
        it.writeCalendarFiles(files + file)
        it.includedCalendars()?.let { included -> it[INCLUDED] = included + file.sourceId }
        it.remove(ONLY_CALENDAR)
    }

    suspend fun removeCalendarFile(file: CalendarFile) = update {
        it.writeCalendarFiles(it.calendarFiles().filterNot { saved -> saved.sourceId == file.sourceId })
        it.includedCalendars()?.let { included ->
            val remaining = included - file.sourceId
            if (remaining.isEmpty()) it.remove(INCLUDED) else it[INCLUDED] = remaining
        }
        it.remove(ONLY_CALENDAR)
        it[EXCLUDED] = (it[EXCLUDED] ?: emptySet()) - file.sourceId
    }

    private fun MutablePreferences.writeCalendarFiles(files: List<CalendarFile>) {
        this[CALENDAR_FILES] = JSONArray().apply {
            for (file in files) put(JSONArray(listOf(file.folder, file.name, file.cacheId, file.sourceId)))
        }.toString()
        remove(CALENDAR_FILE_FOLDER)
        remove(CALENDAR_FILE_NAME)
        remove(CALENDAR_FILE_CACHE)
    }

    private fun Preferences.includedCalendars(): Set<String>? =
        this[INCLUDED] ?: this[ONLY_CALENDAR]?.let(::setOf)

    private fun Preferences.calendarFiles(): List<CalendarFile> {
        val stored = this[CALENDAR_FILES]
        if (stored != null) {
            val files = JSONArray(stored)
            return List(files.length()) { index ->
                val entry = files.getJSONArray(index)
                CalendarFile(entry.getString(0), entry.getString(1), entry.getString(2), entry.getString(3))
            }
        }
        val folder = this[CALENDAR_FILE_FOLDER] ?: return emptyList()
        val name = this[CALENDAR_FILE_NAME] ?: return emptyList()
        val cacheId = this[CALENDAR_FILE_CACHE] ?: return emptyList()
        return listOf(CalendarFile(folder, name, cacheId, sourceId = "calendar_file"))
    }

    fun displaySettings(s: AppSettings) =
        DisplaySettings(s.maxItems, s.hideCompletedTasks, s.groupByDay, s.windowMode)

    private suspend fun update(block: (MutablePreferences) -> Unit) = dataStore.edit(block)

    private fun Preferences.toAppSettings() = AppSettings(
        pinEnabled = this[PIN] ?: true,
        notificationPriority = this[NOTIF_PRIORITY].toEnum(NotificationPriority.TOP) { NotificationPriority.valueOf(it) },
        doubleSwipeDismiss = this[DOUBLE_SWIPE] ?: false,
        windowMode = this[WINDOW].toEnum(WindowMode.THIS_WEEK) { WindowMode.valueOf(it) },
        excludedCalendarIds = this[EXCLUDED] ?: emptySet(),
        includedCalendarIds = includedCalendars(),
        calendarFiles = calendarFiles(),
        groupByDay = this[GROUP] ?: true,
        hideCompletedTasks = this[HIDE_DONE] ?: true,
        maxItems = this[MAX] ?: 6,
        collapsedItems = (this[COLLAPSED_ITEMS] ?: 1).coerceIn(1, 6),
        showNotificationHeader = this[SHOW_NOTIFICATION_HEADER] ?: true,
        showTodayHeader = this[SHOW_TODAY_HEADER] ?: true,
        notificationRowPaddingDp = (this[NOTIFICATION_ROW_PADDING] ?: 5).coerceIn(0, 12),
        notificationRowTextSizeSp = (this[NOTIFICATION_ROW_TEXT_SIZE] ?: 14).coerceIn(11, 18),
        notificationRowHeightDp = (this[NOTIFICATION_ROW_HEIGHT] ?: 22).coerceIn(12, 32),
        notificationTimeColumnWidthDp = (this[NOTIFICATION_TIME_COLUMN_WIDTH] ?: 64).coerceIn(32, 64),
        notificationContentPadding = this[NOTIFICATION_CONTENT_PADDING] ?: true,
        todoReminders = this[TODO_REMINDERS] ?: true,
        use24HourClock = this[CLOCK_24H] ?: false,
        themeMode = this[THEME].toEnum(ThemeMode.DARK) { ThemeMode.valueOf(it) },
        materialYou = this[MATERIAL_YOU] ?: false,
        amoled = this[AMOLED] ?: false,
        seedColorArgb = this[SEED] ?: 0xFFE07F2C.toInt(),
        palette = this[PALETTE].toEnum(AppPalette.TONAL_SPOT) { AppPalette.valueOf(it) },
        font = this[FONT].toEnum(AppFont.GOOGLE_SANS) { AppFont.valueOf(it) },
    )

    private inline fun <T> String?.toEnum(default: T, parse: (String) -> T): T =
        this?.let { runCatching { parse(it) }.getOrNull() } ?: default

    private companion object {
        val PIN = booleanPreferencesKey("pin_enabled")
        val NOTIF_PRIORITY = stringPreferencesKey("notif_priority")
        val DOUBLE_SWIPE = booleanPreferencesKey("double_swipe_dismiss")
        val LAST_DISMISS = longPreferencesKey("last_dismiss_at")
        val WINDOW = stringPreferencesKey("window_mode")
        val EXCLUDED = stringSetPreferencesKey("excluded_cal_ids")
        val INCLUDED = stringSetPreferencesKey("included_cal_ids")
        val ONLY_CALENDAR = stringPreferencesKey("only_calendar_id")
        val CALENDAR_FILES = stringPreferencesKey("calendar_files")
        val CALENDAR_FILE_FOLDER = stringPreferencesKey("calendar_file_folder")
        val CALENDAR_FILE_NAME = stringPreferencesKey("calendar_file_name")
        val CALENDAR_FILE_CACHE = stringPreferencesKey("calendar_file_cache")
        val GROUP = booleanPreferencesKey("group_by_day")
        val HIDE_DONE = booleanPreferencesKey("hide_completed")
        val MAX = intPreferencesKey("max_items")
        val COLLAPSED_ITEMS = intPreferencesKey("collapsed_items")
        val SHOW_NOTIFICATION_HEADER = booleanPreferencesKey("show_notification_header")
        val SHOW_TODAY_HEADER = booleanPreferencesKey("show_today_notification_header")
        val NOTIFICATION_ROW_PADDING = intPreferencesKey("notification_row_padding")
        val NOTIFICATION_ROW_TEXT_SIZE = intPreferencesKey("notification_row_text_size")
        val NOTIFICATION_ROW_HEIGHT = intPreferencesKey("notification_row_height")
        val NOTIFICATION_TIME_COLUMN_WIDTH = intPreferencesKey("notification_time_column_width")
        val NOTIFICATION_CONTENT_PADDING = booleanPreferencesKey("notification_content_padding")
        val TODO_REMINDERS = booleanPreferencesKey("todo_reminders")
        val CLOCK_24H = booleanPreferencesKey("clock_24h")
        val THEME = stringPreferencesKey("theme_mode")
        val MATERIAL_YOU = booleanPreferencesKey("material_you")
        val AMOLED = booleanPreferencesKey("amoled")
        val SEED = intPreferencesKey("seed_color")
        val PALETTE = stringPreferencesKey("palette")
        val FONT = stringPreferencesKey("font")
    }
}
