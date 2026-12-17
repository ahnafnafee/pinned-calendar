package dev.ahnafnafee.pinnedcalendar.data.calendar

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.MatrixCursor
import android.net.Uri
import android.provider.DocumentsContract
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowContentResolver
import java.io.File
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class CalendarFileRepositoryTest {
    @Test fun follows_the_file_name_across_replacement_and_retains_the_last_good_copy() {
        val context = RuntimeEnvironment.getApplication()
        val folder = Uri.parse("content://file.test/tree/shared")
        context.contentResolver.takePersistableUriPermission(folder, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val file = File.createTempFile("calendar-file", ".ics", context.cacheDir)
        var id = "original"
        var visible = true
        val provider = object : ContentProvider() {
            override fun onCreate() = true
            override fun query(
                uri: Uri,
                projection: Array<out String>?,
                selection: String?,
                selectionArgs: Array<out String>?,
                sortOrder: String?,
            ) = MatrixCursor(requireNotNull(projection)).apply {
                if (visible) addRow(arrayOf("agenda.ics", id, "text/calendar"))
            }
            override fun getType(uri: Uri): String? = null
            override fun insert(uri: Uri, values: ContentValues?): Uri? = null
            override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
            override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
        }
        ShadowContentResolver.registerProviderInternal("file.test", provider)
        val resolver = shadowOf(context.contentResolver)
        for (fileId in listOf("original", "replacement")) {
            val document = DocumentsContract.buildDocumentUriUsingTree(folder, fileId)
            resolver.registerInputStreamSupplier(document) { file.inputStream() }
        }
        val repo = CalendarFileRepository(context, ZoneOffset.UTC)
        val selection = CalendarFile(folder.toString(), "agenda.ics")
        fun titles() = repo.events(
            selection,
            Instant.parse("2026-12-17T00:00:00Z"),
            Instant.parse("2026-12-18T00:00:00Z"),
        ).map { it.title }

        fun write(title: String) = file.writeText(
            """
            BEGIN:VCALENDAR
            VERSION:2.0
            PRODID:-//Calendar file test//EN
            BEGIN:VEVENT
            UID:event
            DTSTART:20261217T140000Z
            SUMMARY:$title
            END:VEVENT
            END:VCALENDAR
            """.trimIndent(),
        )

        try {
            write("Original")
            assertEquals(listOf("agenda.ics"), repo.fileNames(folder))
            assertEquals(true, repo.canOpen(folder, "agenda.ics"))
            assertEquals(folder, context.contentResolver.persistedUriPermissions.single().uri)
            assertEquals(listOf("Original"), titles())

            id = "replacement"
            write("Replacement")
            assertEquals(listOf("Replacement"), titles())

            file.writeText("BEGIN:VCALENDAR")
            assertEquals(listOf("Replacement"), titles())
            visible = false
            assertEquals(listOf("Replacement"), titles())

            context.contentResolver.releasePersistableUriPermission(folder, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            assertEquals(emptyList<String>(), titles())
        } finally {
            repo.clear(selection)
            file.delete()
        }
    }
}
