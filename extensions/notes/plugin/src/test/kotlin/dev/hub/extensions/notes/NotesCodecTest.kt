package dev.hub.extensions.notes

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotesCodecTest {

    @Test
    fun `encode and decode round trip any text including newlines and emoji`() {
        val notes = listOf(
            Note(1L, "Shopping", "Milk\nEggs | bread", 1000L),
            Note(2L, "", "First line\nsecond line", 2000L),
            Note(3L, "Сон", "😴 note with | pipe and\nnewline", 3000L),
        )
        val decoded = NotesCodec.decode(NotesCodec.encode(notes))
        assertEquals(notes, decoded)
    }

    @Test
    fun `decode skips broken lines and keeps the rest`() {
        val good = NotesCodec.encode(listOf(Note(1L, "Keep", "Body", 5L)))
        val broken = "not a line\n1|badbase64!!!|body|5\nx|eA==|eQ==|1"
        val decoded = NotesCodec.decode("$good\n$broken")
        assertEquals(listOf(Note(1L, "Keep", "Body", 5L)), decoded)
        assertTrue(NotesCodec.decode("").isEmpty())
        assertTrue(NotesCodec.decode("   ").isEmpty())
    }

    @Test
    fun `title and body limits are applied`() {
        val note = Note(1L, "t".repeat(300), "b".repeat(30_000), 1L)
        val decoded = NotesCodec.decode(NotesCodec.encode(listOf(note))).single()
        assertEquals(NotesCodec.MAX_TITLE, decoded.title.length)
        assertEquals(NotesCodec.MAX_BODY, decoded.body.length)
        assertEquals(NotesCodec.MAX_TITLE, NotesCodec.cleanTitle("  ${"x".repeat(300)}  ").length)
        assertEquals(NotesCodec.MAX_BODY, NotesCodec.cleanBody("y".repeat(30_000)).length)
    }

    @Test
    fun `a blank title falls back to the first body line or Untitled`() {
        val note = Note(1L, "", "\n  First real line  \nSecond", 0L)
        assertEquals("First real line", note.displayTitle)
        assertEquals("First real line Second", note.preview)
        assertEquals("Untitled", Note(2L, "   ", "   \n  ", 0L).displayTitle)
        assertEquals("A title", NotesCodec.fallbackTitle("A title", "body"))
    }

    @Test
    fun `preview is one line and capped at 120 characters`() {
        val preview = Note(1L, "t", "a".repeat(200), 0L).preview
        assertEquals(120, preview.length)
        assertEquals("one two", Note(1L, "t", " one \n two ", 0L).preview)
    }

    @Test
    fun `create gives a new id and puts the newest note first`() {
        val first = NotesEditor.create(emptyList(), "  First  ", "body", now = 10L)
        assertEquals(1L, first.note.id)
        assertEquals("First", first.note.title)
        val second = NotesEditor.create(first.notes, "Second", "body", now = 20L)
        assertEquals(2L, second.note.id)
        assertEquals(listOf("Second", "First"), second.notes.map { it.title })
        assertEquals(3L, NotesEditor.nextId(second.notes))
    }

    @Test
    fun `update edits a note and moves it to the top`() {
        val a = NotesEditor.create(emptyList(), "A", "one", now = 10L).notes
        val b = NotesEditor.create(a, "B", "two", now = 20L).notes
        val updated = NotesEditor.update(b, id = 1L, title = "A2", body = "changed", now = 30L)
        assertNotNull(updated)
        assertEquals("A2", updated!!.note.title)
        assertEquals("changed", updated.note.body)
        assertEquals(listOf(1L, 2L), updated.notes.map { it.id })
        assertNull(NotesEditor.update(b, id = 99L, title = "x", body = "y", now = 40L))
    }

    @Test
    fun `delete removes only the requested note`() {
        val notes = NotesEditor.create(NotesEditor.create(emptyList(), "A", "a", 1L).notes, "B", "b", 2L).notes
        assertEquals(listOf(1L), NotesEditor.delete(notes, 2L).map { it.id })
        assertEquals(notes, NotesEditor.delete(notes, 99L))
    }

    @Test
    fun `the list is capped at 500 notes, dropping the oldest`() {
        var notes = emptyList<Note>()
        for (i in 1..505) {
            notes = NotesEditor.create(notes, "Note $i", "body", now = i.toLong()).notes
        }
        assertEquals(NotesCodec.MAX_NOTES, notes.size)
        assertEquals(505L, notes.first().id)
        assertFalse(notes.any { it.id <= 5L })
    }

    @Test
    fun `storage saves and loads through a real file and survives a broken file`() {
        val dir = File.createTempFile("notes-test", "").apply { delete(); mkdirs() }
        try {
            val file = File(dir, "notes.txt")
            val storage = NotesStorage(file)
            assertTrue(storage.load().isEmpty())
            val notes = listOf(Note(1L, "Hello", "World\nSecond line", 42L))
            assertTrue(storage.save(notes))
            assertEquals(notes, storage.load())
            assertTrue(storage.save(emptyList()))
            assertTrue(storage.load().isEmpty())
            file.writeText("garbage\n123")
            assertTrue(storage.load().isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }
}
