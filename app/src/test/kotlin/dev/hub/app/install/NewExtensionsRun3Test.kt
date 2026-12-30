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
 * Phase 6 run 3: QR Scanner & Generator and Flashlight. Mirrors NewExtensionsTest. These two need
 * the camera permission (scanning and the torch), so they are not zero-permission extensions, but
 * they ask for no other permission.
 */
class NewExtensionsRun3Test {

    private val json = Json { ignoreUnknownKeys = true }

    private fun repoRoot(): File =
        listOf(File(".."), File(".")).firstOrNull { File(it, "extensions/qr").isDirectory }
            ?: throw AssertionError("could not find the repository root from ${File(".").absolutePath}")

    private val expected = listOf(
        Triple("qr", "QR Scanner & Generator", "dev.hub.extensions.qr.QrExtension"),
        Triple("flashlight", "Flashlight", "dev.hub.extensions.flashlight.FlashlightExtension"),
    )

    private fun manifest(root: File, folder: String): ExtensionManifest =
        json.decodeFromString(
            ExtensionManifest.serializer(),
            File(root, "extensions/$folder/manifest.json").readText(),
        )

    @Test
    fun `the two run 3 extensions have valid manifests asking only for camera`() {
        val root = repoRoot()
        for ((folder, name, entryClass) in expected) {
            val dir = File(root, "extensions/$folder")
            val manifest = manifest(root, folder)
            val problems = ManifestValidator.validate(manifest)
            assertTrue(problems.toString(), problems.isEmpty())
            assertEquals(name, manifest.name)
            assertEquals(entryClass, manifest.entryClass)
            assertEquals(listOf("camera"), manifest.permissions)
            assertEquals("1.0.0", manifest.version)
            val source = File(dir, "plugin/src/main/kotlin/" + entryClass.replace('.', '/') + ".kt")
            assertTrue("missing entry class file $source", source.isFile)
            assertTrue(source.readText().contains("class ${entryClass.substringAfterLast('.')}"))
        }
        val ids = expected.map { (folder, _, _) -> manifest(root, folder).id }
        assertEquals(listOf("qr", "flashlight"), ids)
        assertEquals(ids.size, ids.toSet().size)
        val qrSource = File(root, "extensions/qr/plugin/src/main/kotlin/dev/hub/extensions/qr/QrExtension.kt").readText()
        assertTrue(qrSource.contains("HubPermission.CAMERA"))
        val flashlightSource = File(root, "extensions/flashlight/plugin/src/main/kotlin/dev/hub/extensions/flashlight/FlashlightExtension.kt").readText()
        assertTrue(flashlightSource.contains("CameraManager"))
        assertTrue(flashlightSource.contains("hub.theme"))
        assertTrue(qrSource.contains("hub.theme"))
    }

    @Test
    fun `each run 3 extension keeps the template release pipeline and can build alone`() {
        val root = repoRoot()
        for ((folder, _, _) in expected) {
            val dir = File(root, "extensions/$folder")
            listOf(
                "settings.gradle.kts",
                "build.gradle.kts",
                "gradle.properties",
                "gradlew",
                "gradle/wrapper/gradle-wrapper.jar",
                "gradle/libs.versions.toml",
                "scripts/sign-extension.sh",
                ".github/workflows/release.yml",
                "manifest.json",
                "plugin/build.gradle.kts",
                "plugin/src/main/AndroidManifest.xml",
            ).forEach { path ->
                assertTrue("missing ${File(dir, path)}", File(dir, path).isFile)
            }
            assertTrue("$dir should contain plugin/", File(dir, "plugin").isDirectory)
            val build = File(dir, "plugin/build.gradle.kts").readText()
            assertTrue("$folder must not shrink release builds", build.contains("isMinifyEnabled = false"))
            assertTrue("$folder must keep Compose and SDK compileOnly", build.contains("compileOnly"))
            val workflow = File(dir, ".github/workflows/release.yml").readText()
            assertTrue("$folder workflow must sign the plugin", workflow.contains("sign-extension.sh"))
            assertTrue("$folder workflow must upload extension.sig", workflow.contains("extension.sig"))
            assertTrue("$folder needs a README with release steps", File(dir, "README.md").isFile)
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
}
