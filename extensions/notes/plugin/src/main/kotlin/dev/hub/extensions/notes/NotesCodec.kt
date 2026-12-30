package dev.hub.extensions.notes

import java.io.File
import java.util.Base64

/** One saved note. Titles and bodies are trimmed to the limits in [NotesCodec] before saving. */
data class Note(
    val id: Long,
    val title: String,
    val body: String,
    val updatedAt: Long = 0L,
) {
    /** The title shown in the list; a blank title falls back to the first line of the body. */
    val displayTitle: String
        get() = NotesCodec.fallbackTitle(title, body)

    /** First 120 characters of the body on one line, for the list card. */
    val preview: String
        get() = body.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .take(120)
}

/** The plain-text file format: one note per line, text fields Base64 so any character is safe. */
object NotesCodec {
    const val MAX_NOTES = 500
    const val MAX_TITLE = 120
    const val MAX_BODY = 20_000
    private const val SEP = "|"

    fun fallbackTitle(title: String, body: String = ""): String {
        val cleanTitle = title.trim()
        if (cleanTitle.isNotEmpty()) return cleanTitle.take(60)
        val firstLine = body.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
        return firstLine?.take(60) ?: "Untitled"
    }

    fun cleanTitle(title: String): String = title.trim().take(MAX_TITLE)

    fun cleanBody(body: String): String = body.take(MAX_BODY)

    fun encode(notes: List<Note>): String = notes.joinToString("\n") { note ->
        listOf(
            note.id.toString(),
            base64(note.title),
            base64(note.body),
            note.updatedAt.toString(),
        ).joinToString(SEP)
    }

    /** Reads the saved file. Broken lines are skipped, so one bad line never loses the rest. */
    fun decode(text: String): List<Note> {
        if (text.isBlank()) return emptyList()
        return text.lineSequence().mapNotNull { line -> decodeLine(line) }.take(MAX_NOTES).toList()
    }

    private fun decodeLine(line: String): Note? {
        val parts = line.split(SEP)
        if (parts.size != 4) return null
        val id = parts[0].toLongOrNull() ?: return null
        val title = runCatching { unbase64(parts[1]) }.getOrNull() ?: return null
        val body = runCatching { unbase64(parts[2]) }.getOrNull() ?: return null
        val updatedAt = parts[3].toLongOrNull() ?: 0L
        return Note(
            id = id,
            title = cleanTitle(title),
            body = cleanBody(body),
            updatedAt = updatedAt,
        )
    }

    private fun base64(value: String): String =
        Base64.getEncoder().encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun unbase64(value: String): String =
        String(Base64.getDecoder().decode(value), Charsets.UTF_8)
}

/** Result of creating or updating a note: the new sorted list and the saved note. */
data class NoteEditResult(val notes: List<Note>, val note: Note)

/** Pure editing rules: ids, ordering (newest first), limits, title clean-up. */
object NotesEditor {

    fun nextId(notes: List<Note>): Long = (notes.maxOfOrNull { it.id } ?: 0L) + 1L

    private fun sorted(notes: List<Note>): List<Note> =
        notes.sortedWith(compareByDescending<Note> { it.updatedAt }.thenByDescending { it.id })

    fun create(notes: List<Note>, title: String, body: String, now: Long): NoteEditResult {
        val note = Note(
            id = nextId(notes),
            title = NotesCodec.cleanTitle(title),
            body = NotesCodec.cleanBody(body),
            updatedAt = now,
        )
        val next = sorted(listOf(note) + notes).take(NotesCodec.MAX_NOTES)
        return NoteEditResult(next, note)
    }

    /** Returns null when [id] no longer exists (for example after a delete). */
    fun update(notes: List<Note>, id: Long, title: String, body: String, now: Long): NoteEditResult? {
        val existing = notes.firstOrNull { it.id == id } ?: return null
        val updated = existing.copy(
            title = NotesCodec.cleanTitle(title),
            body = NotesCodec.cleanBody(body),
            updatedAt = now,
        )
        val next = sorted(notes.map { if (it.id == id) updated else it })
        return NoteEditResult(next, updated)
    }

    fun delete(notes: List<Note>, id: Long): List<Note> = notes.filterNot { it.id == id }
}

/**
 * Saves the notes in Hub's private storage (`ctx.filesDir`), so no storage permission is needed.
 * Writes go to a temp file first so a crash mid-write cannot empty the saved notes.
 */
class NotesStorage(private val file: File) {

    fun load(): List<Note> = try {
        if (file.isFile) NotesCodec.decode(file.readText()) else emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    fun save(notes: List<Note>): Boolean = try {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(NotesCodec.encode(notes))
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
        true
    } catch (_: Exception) {
        false
    }
}
