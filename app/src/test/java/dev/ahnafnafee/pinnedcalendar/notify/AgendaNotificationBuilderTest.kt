package dev.ahnafnafee.pinnedcalendar.notify

import android.app.Notification
import android.app.NotificationManager
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.getSystemService
import dev.ahnafnafee.pinnedcalendar.R
import dev.ahnafnafee.pinnedcalendar.data.NotificationPriority
import dev.ahnafnafee.pinnedcalendar.data.DisplaySettings
import dev.ahnafnafee.pinnedcalendar.data.WindowMode
import dev.ahnafnafee.pinnedcalendar.domain.DayBucketer
import dev.ahnafnafee.pinnedcalendar.domain.NotificationContentBuilder
import dev.ahnafnafee.pinnedcalendar.domain.model.AgendaItem
import dev.ahnafnafee.pinnedcalendar.domain.model.ItemKind
import dev.ahnafnafee.pinnedcalendar.domain.model.DaySection
import dev.ahnafnafee.pinnedcalendar.domain.model.NotificationContent
import dev.ahnafnafee.pinnedcalendar.domain.model.NotificationRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class AgendaNotificationBuilderTest {

    private val ctx = RuntimeEnvironment.getApplication()
    private val mgr = ctx.getSystemService<NotificationManager>()!!

    @Test fun future_date_reaches_compact_and_expanded_views_and_rolls_over_at_local_midnight() {
        val zone = ZoneId.of("America/New_York")
        val event = AgendaItem("1", ItemKind.EVENT, "Pizza con Concordia", Instant.parse("2026-12-12T23:00:00Z"))
        val later = event.copy(id = "2", title = "Later", start = event.start!!.plusSeconds(3600))
        val midnight = Instant.parse("2026-12-12T05:00:00Z")
        for (grouped in listOf(true, false)) {
            for (today in listOf(false, true)) {
                val clock = Clock.fixed(if (today) midnight else midnight.minusSeconds(1), zone)
                val content = NotificationContentBuilder(DayBucketer(clock, zone, true, Locale.US))
                    .build(listOf(event, later), DisplaySettings(groupByDay = grouped))
                fun build(rows: Int) = AgendaNotificationBuilder(ctx).build(
                    content, NotificationPriority.NORMAL, collapsedItems = rows, showTodayHeader = false,
                )
                val single = build(1)
                val view = single.contentView.apply(ctx, FrameLayout(ctx))
                val prefix = if (today) "" else "Sat 12 · "
                assertEquals("${prefix}18:00 Pizza con Concordia", view.findViewById<TextView>(R.id.collapsed_line).text)
                for (rows in listOf(build(2).contentView, single.bigContentView)) {
                    val rendered = rows.apply(ctx, FrameLayout(ctx))
                    assertEquals("18:00", rendered.findViewById<TextView>(R.id.row_time).text)
                    val title = if (grouped) event.title else prefix + event.title
                    assertEquals(title, rendered.findViewById<TextView>(R.id.row_title).text)
                    val header = rendered.findViewById<TextView>(R.id.day_header)
                    if (grouped && !today) assertEquals("TOMORROW · SAT 12", header.text) else assertNull(header)
                }
            }
        }
    }

    private fun sampleContent() = NotificationContent(
        headerCount = 2,
        collapsedLine = "9:00 Standup",
        collapsedColorHex = "#039BE5",
        sections = listOf(
            DaySection(
                "TODAY · MON 1", true,
                listOf(
                    NotificationRow("9:00", "Standup", "#039BE5", false, false),
                    NotificationRow("17:00", "Pay rent", null, true, false),
                ),
            ),
        ),
        moreCount = 0,
        isEmpty = false,
    )

    @Test fun today_window_uses_today_copy_in_the_pin() {
        val today = sampleContent().copy(windowMode = WindowMode.TODAY)
        val builder = AgendaNotificationBuilder(ctx)
        val expanded = builder.build(today, NotificationPriority.NORMAL)
            .bigContentView.apply(ctx, FrameLayout(ctx))
        assertEquals("Today · 2", expanded.findViewById<TextView>(R.id.expanded_title).text.toString())

        val empty = NotificationContent(0, "", null, emptyList(), 0, true, WindowMode.TODAY)
        val compact = builder.build(empty, NotificationPriority.NORMAL)
            .contentView.apply(ctx, FrameLayout(ctx))
        assertEquals(
            "Nothing scheduled today",
            compact.findViewById<TextView>(R.id.collapsed_line).text.toString(),
        )
    }

    @Test fun builds_an_ongoing_notification_on_the_priority_channel() {
        ChannelManager.ensureChannel(ctx, NotificationPriority.TOP)
        val channelId = ChannelManager.channelId(NotificationPriority.TOP)
        val n = AgendaNotificationBuilder(ctx).build(sampleContent(), NotificationPriority.TOP)
        assertEquals(channelId, n.channelId)
        assertTrue("expected FLAG_ONGOING_EVENT", (n.flags and Notification.FLAG_ONGOING_EVENT) != 0)
        assertNotNull("expected a delete intent for self-heal", n.deleteIntent)
        assertNotNull("expected a content intent that opens the app", n.contentIntent)
    }

    @Test fun empty_content_builds_a_collapsed_only_notification() {
        val channelId = ChannelManager.channelId(NotificationPriority.NORMAL)
        ChannelManager.ensureChannel(ctx, NotificationPriority.NORMAL)
        val empty = NotificationContent(0, "", null, emptyList(), 0, isEmpty = true)
        val n = AgendaNotificationBuilder(ctx).build(empty, NotificationPriority.NORMAL)
        assertEquals(channelId, n.channelId)
        assertNull("an empty agenda has nothing to expand into", n.bigContentView)
        val single = n.contentView.apply(ctx, FrameLayout(ctx))
        assertEquals(
            "Nothing scheduled this week",
            single.findViewById<TextView>(R.id.collapsed_line).text.toString(),
        )
        assertEquals(View.INVISIBLE, single.findViewById<View>(R.id.collapsed_dot).visibility)
        assertEquals("", single.findViewById<TextView>(R.id.collapsed_more).text.toString())

        // The multi-row layout renders its own empty-state row instead of an empty container.
        val multi = AgendaNotificationBuilder(ctx).build(empty, NotificationPriority.NORMAL, collapsedItems = 3)
        assertNull(multi.bigContentView)
        val rows = multi.contentView.apply(ctx, FrameLayout(ctx))
        assertEquals(
            "Nothing scheduled this week",
            rows.findViewById<TextView>(R.id.row_title).text.toString(),
        )
        assertEquals(View.GONE, rows.findViewById<View>(R.id.row_time).visibility)
        assertEquals(View.GONE, rows.findViewById<View>(R.id.row_bar).visibility)
    }

    @Test fun a_prioritized_task_bar_uses_its_flag_color_and_a_plain_task_stays_neutral() {
        ChannelManager.ensureChannel(ctx, NotificationPriority.NORMAL)
        fun contentOf(vararg rows: NotificationRow) = NotificationContent(
            headerCount = rows.size,
            collapsedLine = "x",
            collapsedColorHex = null,
            sections = listOf(DaySection("", false, rows.toList())),
            moreCount = 0,
            isEmpty = false,
        )
        fun firstBarColor(content: NotificationContent): Int {
            val n = AgendaNotificationBuilder(ctx).build(content, NotificationPriority.NORMAL, collapsedItems = 2)
            val view = n.contentView.apply(ctx, FrameLayout(ctx))
            return (view.findViewById<ImageView>(R.id.row_bar).background as ColorDrawable).color
        }

        val flagged = NotificationRow("9:00", "Flagged", "#EA4335", isTask = true, completed = false)
        val plain = NotificationRow("10:00", "Plain", null, isTask = true, completed = false)
        assertEquals(0xFFEA4335.toInt(), firstBarColor(contentOf(flagged, plain)))
        assertEquals(0xFF80868B.toInt(), firstBarColor(contentOf(plain, flagged)))
    }

    @Test fun omits_expanded_layout_when_all_rows_fit_in_compact_view() {
        ChannelManager.ensureChannel(ctx, NotificationPriority.NORMAL)
        val n = AgendaNotificationBuilder(ctx).build(
            sampleContent(),
            NotificationPriority.NORMAL,
            collapsedItems = 2,
        )
        assertNull(n.bigContentView)
    }

    @Test fun includes_expanded_layout_when_compact_view_hides_rows() {
        ChannelManager.ensureChannel(ctx, NotificationPriority.NORMAL)
        val n = AgendaNotificationBuilder(ctx).build(
            sampleContent(),
            NotificationPriority.NORMAL,
            collapsedItems = 1,
        )
        assertNotNull(n.bigContentView)
    }

    @Test fun expanded_layout_leaves_room_for_overflow_and_counts_rows_it_omits() {
        val sample = sampleContent()
        val sections = List(3) { day ->
            sample.sections.single().copy(header = "Day ${day + 1}", isToday = day == 0)
        }
        val content = sample.copy(headerCount = 7, sections = sections, moreCount = 1)
        val notification = AgendaNotificationBuilder(ctx).build(
            content,
            NotificationPriority.NORMAL,
            rowPaddingDp = 12,
            rowHeightDp = 32,
        )
        val expanded = notification.bigContentView.apply(ctx, FrameLayout(ctx))
        val rows = expanded.findViewById<LinearLayout>(R.id.expanded_container)
        val shownRows = (0 until rows.childCount).count { rows.getChildAt(it).id == R.id.row_root }
        assertTrue(shownRows in 1..5)
        assertEquals(R.id.row_root, rows.getChildAt(rows.childCount - 1).id)

        val more = expanded.findViewById<TextView>(R.id.expanded_more)
        assertEquals(View.VISIBLE, more.visibility)
        assertEquals("+${content.headerCount - shownRows} more this week", more.text.toString())
    }

    @Suppress("DEPRECATION") // legacy Notification.priority is the field this lever populates
    @Test fun every_build_stamps_a_fresh_ranking_timestamp_with_mapped_priority() {
        ChannelManager.ensureChannel(ctx, NotificationPriority.TOP)
        val before = System.currentTimeMillis()
        val top = AgendaNotificationBuilder(ctx).build(sampleContent(), NotificationPriority.TOP)
        val after = System.currentTimeMillis()
        assertEquals(Notification.PRIORITY_MAX, top.priority)
        // The shade breaks importance ties by ranking time, and the OS refreshes that only from
        // an app-provided, NON-future 'when' (future values are ignored and updates inherit the
        // old time). A fresh stamp on every build keeps the pin newest in its tier.
        assertTrue("'when' must be a fresh, non-future timestamp", top.`when` in before..after)

        ChannelManager.ensureChannel(ctx, NotificationPriority.NORMAL)
        val normal = AgendaNotificationBuilder(ctx).build(sampleContent(), NotificationPriority.NORMAL)
        assertEquals(Notification.PRIORITY_DEFAULT, normal.priority)
        assertTrue("'when' is stamped for every priority", normal.`when` >= before)
    }

    @Test fun pin_is_silent_so_it_never_heads_up() {
        // Every fresh post (first pin, self-heal, app update) must slide into the shade without
        // peeking on screen. Compat's setSilent contract: alerts are deferred to a group summary
        // that never exists.
        ChannelManager.ensureChannel(ctx, NotificationPriority.TOP)
        val n = AgendaNotificationBuilder(ctx).build(sampleContent(), NotificationPriority.TOP)
        assertEquals("silent", n.group)
        assertEquals(Notification.GROUP_ALERT_SUMMARY, n.groupAlertBehavior)
    }

    @Test fun each_priority_maps_to_its_importance() {
        ChannelManager.ensureChannel(ctx, NotificationPriority.TOP)
        assertEquals(
            NotificationManager.IMPORTANCE_HIGH,
            mgr.getNotificationChannel(ChannelManager.channelId(NotificationPriority.TOP)).importance,
        )

        ChannelManager.ensureChannel(ctx, NotificationPriority.SILENT)
        assertEquals(
            NotificationManager.IMPORTANCE_LOW,
            mgr.getNotificationChannel(ChannelManager.channelId(NotificationPriority.SILENT)).importance,
        )
    }

    @Test fun switching_priority_retires_the_previous_channel() {
        ChannelManager.ensureChannel(ctx, NotificationPriority.TOP)
        assertNotNull(mgr.getNotificationChannel(ChannelManager.channelId(NotificationPriority.TOP)))

        ChannelManager.ensureChannel(ctx, NotificationPriority.NORMAL)
        assertNull(
            "the unselected TOP channel should be removed",
            mgr.getNotificationChannel(ChannelManager.channelId(NotificationPriority.TOP)),
        )
        assertNotNull(mgr.getNotificationChannel(ChannelManager.channelId(NotificationPriority.NORMAL)))
    }
}
