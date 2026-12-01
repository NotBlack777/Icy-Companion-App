package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * store.json's `id` is optional, so the Store must recognise an already-installed extension from
 * its repository too. Without that, installing an id-less entry for an extension that is already
 * installed fails with "uninstall it first", which is a dead end.
 */
class StoreInstallMatchTest {

    private val compass = extension(id = "compass", repo = "owner/hub-compass")
    private val twin = extension(id = "twin", repo = "someone/other-plugin")
    private val bundled = extension(id = "game2048", repo = null)

    private fun extension(id: String, repo: String?) = InstalledExtension(
        id = id,
        name = id,
        version = "1.0.0",
        entryClass = "com.example.Entry",
        icon = "x",
        permissions = emptyList(),
        author = "",
        description = "",
        repo = repo,
    )

    @Test
    fun `an entry with an id matches that installed id`() {
        val entry = StoreEntry(name = "Compass", repo = "someone/fork", id = "compass")
        assertEquals(compass, StoreInstallMatch.installedFor(entry, listOf(compass, twin)))
    }

    @Test
    fun `an entry without an id matches the extension from the same repository`() {
        val entry = StoreEntry(name = "Compass", repo = "owner/hub-compass")
        assertEquals(compass, StoreInstallMatch.installedFor(entry, listOf(compass, twin)))
    }

    @Test
    fun `repository matching ignores letter case`() {
        val entry = StoreEntry(name = "Compass", repo = "Owner/Hub-Compass")
        assertEquals(compass, StoreInstallMatch.installedFor(entry, listOf(compass)))
    }

    @Test
    fun `an entry without an id does not match a different repository`() {
        val entry = StoreEntry(name = "Something else", repo = "owner/unknown")
        assertNull(StoreInstallMatch.installedFor(entry, listOf(compass, twin)))
    }

    @Test
    fun `a supplied id is not widened to another repository`() {
        val entry = StoreEntry(name = "Twin", repo = "owner/hub-compass", id = "twin")
        assertEquals(twin, StoreInstallMatch.installedFor(entry, listOf(compass, twin)))

        val unknownId = StoreEntry(name = "Unknown", repo = "owner/hub-compass", id = "nope")
        assertNull(StoreInstallMatch.installedFor(unknownId, listOf(compass, twin)))
    }

    @Test
    fun `a bundled extension is never matched by repository`() {
        val entry = StoreEntry(name = "2048", repo = "owner/hub-2048")
        assertNull(StoreInstallMatch.installedFor(entry, listOf(bundled)))
    }

    @Test
    fun `an entry with neither id nor repo matches nothing`() {
        assertNull(StoreInstallMatch.installedFor(StoreEntry(name = "x", repo = ""), listOf(compass)))
    }

    @Test
    fun `a first install has no match`() {
        assertNull(StoreInstallMatch.installedFor(StoreEntry(name = "New", repo = "owner/new"), emptyList()))
    }
}
