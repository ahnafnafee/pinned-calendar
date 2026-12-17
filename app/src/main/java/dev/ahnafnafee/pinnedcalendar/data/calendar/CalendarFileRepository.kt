package dev.ahnafnafee.pinnedcalendar.data.calendar

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import dev.ahnafnafee.pinnedcalendar.R
import dev.ahnafnafee.pinnedcalendar.domain.model.AgendaItem
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

data class CalendarFile(val folder: String, val name: String, val cacheId: String = UUID.randomUUID().toString()) {
    companion object {
        const val SOURCE_ID = "calendar_file"
    }
}

/** Resolves a document by name on every read so replacing it keeps the feed connected. */
internal class CalendarFileRepository(
    private val context: Context,
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    private val resolver get() = context.contentResolver

    fun fileNames(folder: Uri): List<String> =
        documents(folder).map { it.first }.distinct().sorted()

    fun canOpen(folder: Uri, name: String): Boolean = runCatching {
        val now = Instant.now()
        parser().read(readDocument(folder, name).decodeToString(), now, now.plusSeconds(86400))
    }.isSuccess

    fun events(
        source: CalendarFile,
        from: Instant,
        until: Instant,
    ): List<AgendaItem> = synchronized(cacheLock) {
        val parser = parser()
        val cache = cache(source)
        val folder = Uri.parse(source.folder)
        if (resolver.persistedUriPermissions.none { it.uri == folder && it.isReadPermission }) {
            cache.delete()
            return@synchronized emptyList()
        }
        val newest = runCatching { readDocument(folder, source.name) }.getOrNull()
        val previous = runCatching { cache.readBytes() }.getOrNull()
        val parsed = newest?.let { bytes ->
            runCatching { parser.read(bytes.decodeToString(), from, until) }.getOrNull()
        }
        if (parsed != null) {
            if (!newest.contentEquals(previous)) {
                runCatching {
                    val temporary = File.createTempFile("calendar-file-", ".tmp", context.cacheDir)
                    try {
                        temporary.writeBytes(newest)
                        Files.move(
                            temporary.toPath(), cache.toPath(),
                            StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING,
                        )
                    } finally {
                        temporary.delete()
                    }
                }
            }
            parsed
        } else {
            previous?.let { runCatching { parser.read(it.decodeToString(), from, until) }.getOrNull() }.orEmpty()
        }
    }

    fun clear(source: CalendarFile) = synchronized(cacheLock) { cache(source).delete() }

    private fun cache(source: CalendarFile): File {
        val id = UUID.fromString(source.cacheId).toString()
        return File(context.cacheDir, "calendar-file-$id.ics")
    }

    private fun parser() = IcsAgenda(zone, context.getString(R.string.calendar_event_untitled))

    private fun readDocument(folder: Uri, name: String): ByteArray {
        val (_, id) = documents(folder).single { it.first == name }
        val document = DocumentsContract.buildDocumentUriUsingTree(folder, id)
        val bytes = requireNotNull(resolver.openInputStream(document)).use { it.readNBytesCompat(MAX_BYTES + 1) }
        require(bytes.size <= MAX_BYTES)
        return bytes
    }

    private fun documents(folder: Uri): List<Pair<String, String>> {
        val parentId = DocumentsContract.getTreeDocumentId(folder)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(folder, parentId)
        val columns = arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE)
        return buildList {
            resolver.query(children, columns, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(0) ?: continue
                    if (cursor.getString(2) != Document.MIME_TYPE_DIR && name.endsWith(".ics", ignoreCase = true)) {
                        add(name to cursor.getString(1))
                    }
                }
            }
        }
    }

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (output.size() < limit) {
            val read = read(buffer, 0, minOf(buffer.size, limit - output.size()))
            if (read < 0) break
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private companion object {
        const val MAX_BYTES = 5 * 1024 * 1024
        val cacheLock = Any()
    }
}
