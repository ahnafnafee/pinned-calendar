package dev.ahnafnafee.pinnedcalendar.localization

import android.app.LocaleConfig
import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.annotation.RequiresApi
import java.util.Locale

/**
 * The app's own language, through Android's per-app language setting (Android 13+). The system
 * stores the choice and applies it to every part of the app, notifications included, and the same
 * choice shows in the system's App languages page. Older Android versions follow the system language.
 */
object AppLanguage {

    /** The languages the app ships, from res/xml/locales_config.xml. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun available(context: Context): List<Locale> {
        val list = LocaleConfig(context).supportedLocales ?: return emptyList()
        return (0 until list.size()).map { list[it] }
    }

    /** The chosen language, or null when the app follows the system. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun current(context: Context): Locale? =
        context.getSystemService(LocaleManager::class.java).applicationLocales.takeIf { !it.isEmpty }?.get(0)

    /** Null goes back to the system language. The system recreates the activity to apply it. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun set(context: Context, locale: Locale?) {
        context.getSystemService(LocaleManager::class.java).applicationLocales =
            locale?.let { LocaleList(it) } ?: LocaleList.getEmptyLocaleList()
    }

    /** A region-less option ("en") also matches a regional choice made elsewhere ("en-US"). */
    fun isSelected(option: Locale?, current: Locale?): Boolean = when {
        option == null || current == null -> option == current
        option == current -> true
        else -> option.country.isEmpty() && option.language == current.language
    }

    /** A language's own name, written in that language: "Deutsch", "日本語". */
    fun nativeName(locale: Locale): String =
        locale.getDisplayName(locale).replaceFirstChar { it.titlecase(locale) }
}
