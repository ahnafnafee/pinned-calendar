package dev.ahnafnafee.pinnedcalendar.notify

import android.content.Context
import androidx.core.content.ContextCompat
import dev.ahnafnafee.pinnedcalendar.R

object AccentResolver {
    fun accentColor(context: Context): Int = ContextCompat.getColor(context, R.color.notif_accent)
}
