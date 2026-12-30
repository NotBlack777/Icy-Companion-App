package dev.hub.app.install

import dev.hub.app.data.ExtensionManifest
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 6 new extensions: the first two (Calculator and Unit Converter) live as standalone
 * template-style extension folders. They must be valid, ask for no permissions, keep their
 * signing/release pipeline, and stay out of the Store until a signed release exists.
 */
class NewExtensionsTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun repoRoot(): File =
        listOf(File(".."), File(".")).firstOrNull { File(it, "extensions/calculator").isDirectory }
            ?: throw AssertionError("could not find the repository root from ${File(".").absolutePath}")

    private val expected = listOf(
        Triple("calculator", "Calculator", "dev.hub.extensions.calculator.CalculatorExtension"),
        Triple("unitconverter", "Unit Converter", "dev.hub.extensions.unitconverter.UnitConverterExtension"),
    )

    @Test
    fun `the two new extensions have valid manifests with no permissions`() {
        val root = repoRoot()
        for ((folder, name, entryClass) in expected) {
            val dir = File(root, "extensions/$folder")
            val manifest = json.decodeFromString(
                ExtensionManifest.serializer(),
                File(dir, "manifest.json").readText(),
            )
            assertTrue(manifest.problems().toString(), manifest.problems().isEmpty())
            assertEquals(name, manifest.name)
            assertEquals(entryClass, manifest.entryClass)
            assertTrue("${manifest.id} must ask for no permissions", manifest.permissions.isEmpty())
            assertEquals("1.0.0", manifest.version)
            val source = File(dir, "plugin/src/main/kotlin/" + entryClass.replace('.', '/') + ".kt")
            assertTrue("missing entry class file $source", source.isFile)
            assertTrue(source.readText().contains("class ${entryClass.substringAfterLast('.')}"))
        }
        // Unique ids so Hub can install both side by side.
        val ids = expected.map { (folder, _, _) ->
            json.decodeFromString(ExtensionManifest.serializer(), File(root, "extensions/$folder/manifest.json").readText()).id
        }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(listOf("calculator", "unit-converter"), ids)
    }

    @Test
    fun `each extension keeps the template release pipeline and can build alone`() {
        val root = repoRoot()
        for ((folder, _, _) in expected) {
            val dir = File(root, "extensions/$folder")
            listOf(
                "settings.gradle.kts",
                "build.gradle.kts",
                "gradle.properties",
                "plugins",
                "gradlew",
                "gradle/wrapper/gradle-wrapper.jar",
                "gradle/libs.versions.toml",
                "scripts/sign-extension.sh",
                ".github/workflows/release.yml",
                "manifest.json",
                "plugin/build.gradle.kts",
                "plugin/src/main/AndroidManifest.xml",
            ).forEach { path ->
                val file = File(dir, path)
                if (path == "plugins") {
                    assertTrue("$dir should contain plugin/", File(dir, "plugin").isDirectory)
                } else {
                    assertTrue("missing $file", file.isFile)
                }
            }
            val build = File(dir, "plugin/build.gradle.kts").readText()
            assertTrue("$folder must not shrink release builds", build.contains("isMinifyEnabled = false"))
            assertTrue("$folder must keep Compose and SDK compileOnly", build.contains("compileOnly"))
            val workflow = File(dir, ".github/workflows/release.yml").readText()
            assertTrue("$folder workflow must sign the plugin", workflow.contains("sign-extension.sh"))
            assertTrue("$folder workflow must upload extension.sig", workflow.contains("extension.sig"))
        }
    }

    @Test
    fun `extensions are listed in the store with their release repository`() {
        val root = repoRoot()
        val store = json.parseToJsonElement(File(root, "store/store.json").readText()).jsonObject
        val entries = store["extensions"]?.jsonArray ?: throw AssertionError("store has no extensions")
        val repos = entries.mapNotNull { it.jsonObject["repo"]?.jsonPrimitive?.content }
        for ((folder, _, _) in expected) {
            val manifest = json.decodeFromString(
                ExtensionManifest.serializer(),
                File(root, "extensions/$folder/manifest.json").readText(),
            )
            val entry = entries.firstOrNull { it.jsonObject["name"]?.jsonPrimitive?.content == manifest.name }
                ?: throw AssertionError("${manifest.name} is missing from the store")
            val repo = entry.jsonObject["repo"]?.jsonPrimitive?.content.orEmpty()
            assertTrue("${manifest.name} needs an owner/repo", repo.startsWith("NotBlack777/hub-"))
            assertEquals(manifest.icon, entry.jsonObject["icon"]?.jsonPrimitive?.content)
        }
        assertTrue(repos.size >= 8)
        // The store still lists every theme pack too.
        assertTrue(entries.count { it.jsonObject["type"]?.jsonPrimitive?.content == "theme" } >= 29)
    }

    private fun ExtensionManifest.problems() = ManifestValidator.validate(this)
}
