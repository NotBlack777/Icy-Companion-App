package dev.hub.app.install

import dev.hub.app.data.ExtensionManifest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManifestValidatorTest {
    @Test
    fun `temporary directory suffixes cannot be installed as extension ids`() {
        fun errors(id: String) = ManifestValidator.validate(
            ExtensionManifest(id = id, name = "Example", version = "1.0.0", entryClass = "dev.example.Plugin"),
        )
        listOf("staging", "previous", "rollback").forEach { suffix ->
            assertTrue(errors("dev.example.$suffix").any { it.contains("id must not end") })
        }
        assertFalse(errors("dev.example.plugin").any { it.contains("id must not end") })
    }
}
