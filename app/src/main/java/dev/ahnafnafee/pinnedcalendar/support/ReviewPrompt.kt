package dev.ahnafnafee.pinnedcalendar.support

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.google.android.play.core.review.ReviewManagerFactory
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** What the review prompt remembers between launches. */
data class ReviewState(
    val firstSeenAt: Long = 0L,
    val completionsSinceAsk: Int = 0,
    val lastAskedAt: Long = 0L,
    val timesAsked: Int = 0,
)

internal val DAYS_BEFORE_FIRST_ASK = TimeUnit.DAYS.toMillis(7)
internal val DAYS_BETWEEN_ASKS = TimeUnit.DAYS.toMillis(90)
internal const val COMPLETIONS_BEFORE_ASK = 5
internal const val MAX_ASKS = 3

/**
 * Asks once the user has had real use from the app: a week since the first launch, or five
 * checked-off to-dos since the last ask, whichever comes first. The limits stay strict either
 * way: 90 days between asks and three asks ever. Play also caps how often its review sheet
 * appears, so a request may show nothing.
 */
internal fun shouldAskForReview(s: ReviewState, now: Long): Boolean {
    val earned = (s.firstSeenAt > 0 && now - s.firstSeenAt >= DAYS_BEFORE_FIRST_ASK) ||
        s.completionsSinceAsk >= COMPLETIONS_BEFORE_ASK
    val allowed = s.timesAsked < MAX_ASKS && (s.lastAskedAt == 0L || now - s.lastAskedAt >= DAYS_BETWEEN_ASKS)
    return earned && allowed
}

class ReviewPrompt(private val store: DataStore<Preferences>) {

    suspend fun state(): ReviewState = store.data.first().let {
        ReviewState(it[FIRST_SEEN] ?: 0L, it[COMPLETIONS] ?: 0, it[LAST_ASKED] ?: 0L, it[TIMES_ASKED] ?: 0)
    }

    suspend fun markSeen(now: Long = System.currentTimeMillis()) {
        store.edit { if ((it[FIRST_SEEN] ?: 0L) == 0L) it[FIRST_SEEN] = now }
    }

    /** Call when the user checks off a to-do; asks for a review once the moment has been earned. */
    suspend fun onCompleted(activity: Activity, fromPlay: Boolean, now: Long = System.currentTimeMillis()) {
        store.edit { it[COMPLETIONS] = (it[COMPLETIONS] ?: 0) + 1 }
        if (!fromPlay || !shouldAskForReview(state(), now)) return
        store.edit {
            it[COMPLETIONS] = 0
            it[LAST_ASKED] = now
            it[TIMES_ASKED] = (it[TIMES_ASKED] ?: 0) + 1
        }
        runCatching {
            val manager = ReviewManagerFactory.create(activity)
            manager.launchReview(activity, manager.requestReview())
        }
    }

    private companion object {
        val FIRST_SEEN = longPreferencesKey("review_first_seen_at")
        val COMPLETIONS = intPreferencesKey("review_completions_since_ask")
        val LAST_ASKED = longPreferencesKey("review_last_asked_at")
        val TIMES_ASKED = intPreferencesKey("review_times_asked")
    }
}

/** Opens the Play listing so anyone can rate the app on their own; the web page if Play is missing. */
fun openPlayListing(context: Context) {
    val id = context.packageName.removeSuffix(".debug")
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, "market://details?id=$id".toUri())) }
        .onFailure {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, "https://play.google.com/store/apps/details?id=$id".toUri()))
            }
        }
}
