package dev.ahnafnafee.pinnedcalendar

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import dev.ahnafnafee.pinnedcalendar.work.AgendaScheduler

class App : Application() {
    private var observingCalendar = false

    private val calendarObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            // Calendar data changed — refresh the pin now (while the process is alive);
            // the periodic worker covers changes that happen when it isn't.
            AgendaScheduler.refreshNow(this@App)
        }
    }

    override fun onCreate() {
        super.onCreate()
        // The notification channel is created by the post path (NotificationPoster) using the
        // user's chosen priority; refreshNow() below triggers that immediately.
        AgendaScheduler.schedulePeriodic(this)
        AgendaScheduler.refreshNow(this)
        // Durable: refreshes after the process is killed, when the calendar changes (see worker).
        AgendaScheduler.observeCalendarChanges(this)
        observeCalendarWhileRunning()
    }

    // First launch creates the application before the runtime permission prompt is answered.
    fun observeCalendarWhileRunning() {
        if (observingCalendar ||
            checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED
        ) return

        observingCalendar = runCatching {
            contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, calendarObserver)
        }.isSuccess
    }
}
