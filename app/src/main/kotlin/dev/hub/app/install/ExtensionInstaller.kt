package dev.hub.app.install

import android.content.Context
import android.net.Uri
import dev.hub.app.data.ExtensionManifest
import dev.hub.app.data.ExtensionRepository
import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.PublisherKeys
import dev.hub.app.data.SettingsRepository
import dev.hub.app.data.compareVersions
import dev.hub.app.data.isVersionDowngrade
import dev.hub.app.data.isVersionAtLeast
import dev.hub.app.github.GitHubClient
import dev.hub.app.github.HubException
import dev.hub.app.github.RepoRef
import dev.hub.app.github.UntrustedExtensionException
import dev.hub.app.plugin.ExtensionStorage
import dev.hub.app.plugin.PublishException
import dalvik.system.DexClassLoader
import dev.hub.sdk.HubExtension
import dev.hub.sdk.HubSdk
import java.io.File
import java.util.zip.ZipFile
import kotlin.concurrent.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** A release that passed every check but is not written to disk yet. */
data class PendingInstall(
    val manifest: ExtensionManifest,
    /** Null for a file picked on this device: there is no release to compare with. */
    val repo: RepoRef?,
    val releaseTag: String,
    val apkFile: File,
    val manifestJson: String,
    /** The verified `extension.sig` text, kept with the install so a rollback can re-check it. */
    val signatureText: String? = null,
    val updating: InstalledExtension? = null,
    /** Null only when Developer mode allowed an unsigned first install. */
    val publisher: VerifiedPublisher? = null,
    /** Public key that was pinned for this id when the preview was built, if any. */
    val pinnedKeyAtPrepare: String? = null,
    /** True when the APK came from a file on this device instead of a GitHub release. */
    val local: Boolean = false,
)

/**
 * The install pipeline from the README: fetch the release, read and validate the manifest, check
 * the entry class really exists, then write into private storage as read-only files.
 */
class ExtensionInstaller(
    private val context: Context,
    private val repository: ExtensionRepository,
    private val github: GitHubClient,
    private val storage: ExtensionStorage,
    private val settings: SettingsRepository,
    private val json: Json,
) {

    /**
     * Downloads and validates a release without touching the registry. The UI shows the returned
     * permissions and warning before calling [install].
     */
    suspend fun prepare(repo: RepoRef, updating: InstalledExtension? = null): PendingInstall =
        withContext(Dispatchers.IO) {
            val release = github.latestRelease(repo)

            val manifestAsset = release.assetNamed(HubSdk.MANIFEST_ASSET)
                ?: throw HubException(
                    "The latest release of ${repo.slug} (${release.tagName}) has no manifest.json asset.\n\n" +
                        "The publishing workflow must attach manifest.json next to the .apk.",
                )
            val apkAsset = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                ?: throw HubException(
                    "The latest release of ${repo.slug} (${release.tagName}) has no .apk asset.\n\n" +
                        "Tag a release that contains a compiled plugin.",
                )

            val manifestText = github.fetchText(manifestAsset.downloadUrl)
            val manifest = parseManifest(manifestText)
            validateOrThrow(manifest, repo.slug)

            if (updating != null && manifest.id != updating.id) {
                throw HubException(
                    "That release publishes \"${manifest.id}\", but the extension being updated is \"${updating.id}\". " +
                        "Uninstall the old extension first if this is intentional.",
                )
            }
            val existing = repository.get(manifest.id)
            if (existing != null && existing.id != updating?.id) {
                throw HubException(
                    "An extension with the id \"${manifest.id}\" is already installed.\n\n" +
                        "Uninstall it first if you want to replace it with this repository.",
                )
            }
            if (updating != null && isDowngrade(manifest.version, updating.version)) {
                throw HubException(
                    "${manifest.name} ${manifest.version} is older than the installed ${updating.version}.\n\n" +
                        "Hub does not downgrade extensions.",
                )
            }

            val signatureAsset = release.assetNamed(HubSdk.SIGNATURE_ASSET)
            val signatureText = signatureAsset?.let { github.fetchText(it.downloadUrl) }

            val temp = storage.downloadTemp("${manifest.id}-${System.currentTimeMillis()}.apk")
            github.download(apkAsset.downloadUrl, temp)

            // Preflight compatibility: refuse to install something this device cannot run.
            CompatibilityChecker.check(manifest, apkMinSdk(temp), apkNativeAbis(temp))?.let { problem ->
                temp.delete()
                throw HubException(problem)
            }

            // Signature first: the APK must prove its publisher before DexClassLoader ever opens
            // it, and before a single byte reaches the install directory. The hash is taken from
            // the file on disk, not from the network stream.
            val publisher = when (
                val trust = SignaturePolicy.evaluate(
                    apk = temp,
                    manifestJson = manifestText,
                    manifest = manifest,
                    envelopeText = signatureText,
                    pinnedPublicKey = updating?.publisherKey,
                    developerMode = settings.current().developerMode,
                    json = json,
                )
            ) {
                is TrustResult.Refused -> {
                    temp.delete()
                    throw UntrustedExtensionException(trust.message)
                }

                TrustResult.UnsignedDeveloperMode -> null
                is TrustResult.Signed -> trust.publisher
            }

            verifyEntryClass(manifest, temp)?.let { problem ->
                temp.delete()
                throw HubException(problem)
            }

            PendingInstall(
                manifest = manifest,
                repo = repo,
                releaseTag = release.tagName,
                apkFile = temp,
                manifestJson = manifestText,
                signatureText = signatureText,
                updating = updating,
                publisher = publisher,
                pinnedKeyAtPrepare = updating?.publisherKey ?: repository.get(manifest.id)?.publisherKey,
            )
        }

    /**
     * Prepares an APK the user picked on this device. A local build has no release and no
     * `extension.sig`, so it can only be a first install or an update of an unsigned local one,
     * and only while Developer mode is on.
     */
    suspend fun prepareLocal(
        apkUri: Uri,
        apkName: String?,
        manifestUri: Uri,
        manifestName: String?,
    ): PendingInstall = withContext(Dispatchers.IO) {
        LocalInstallFiles.developerModeProblem(settings.current().developerMode)?.let {
            throw HubException(it)
        }

        val resolver = context.contentResolver
        fun declaredSize(uri: Uri): Long = runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)

        LocalInstallFiles.problem(
            apkName = apkName,
            manifestName = manifestName,
            apkBytes = declaredSize(apkUri),
            manifestBytes = declaredSize(manifestUri),
        )?.let { throw HubException(it) }

        val manifestText = readLocalText(manifestUri, LocalInstallFiles.MAX_MANIFEST_BYTES)
        val manifest = parseManifest(manifestText)
        validateOrThrow(manifest, "that local manifest.json")

        // A local build may replace an earlier local install, but never signed code: the signature
        // policy below refuses that, so this only checks for a downgrade.
        val existing = repository.get(manifest.id)
        if (existing != null && isDowngrade(manifest.version, existing.version)) {
            throw HubException(
                "${manifest.name} ${manifest.version} is older than the installed ${existing.version}.\n\n" +
                    "Hub does not downgrade extensions. Uninstall it first if you want this build.",
            )
        }

        val temp = storage.downloadTemp("${manifest.id}-local-${System.currentTimeMillis()}.apk")
        try {
            copyLocalApk(apkUri, temp)

            CompatibilityChecker.check(manifest, apkMinSdk(temp), apkNativeAbis(temp))?.let { throw HubException(it) }

            val trust = SignaturePolicy.evaluate(
                apk = temp,
                manifestJson = manifestText,
                manifest = manifest,
                envelopeText = null,
                pinnedPublicKey = existing?.publisherKey,
                developerMode = true,
                json = json,
            )
            if (trust is TrustResult.Refused) throw UntrustedExtensionException(trust.message)

            verifyEntryClass(manifest, temp)?.let { throw HubException(it) }

            PendingInstall(
                manifest = manifest,
                repo = null,
                releaseTag = "Local file",
                apkFile = temp,
                manifestJson = manifestText,
                updating = existing,
                publisher = null,
                pinnedKeyAtPrepare = existing?.publisherKey,
                local = true,
            )
        } catch (t: Throwable) {
            temp.delete()
            throw t
        }
    }

    /** Writes a pending install to private storage and registers it. */
    suspend fun install(pending: PendingInstall, unattended: Boolean = false): InstalledExtension = withContext(Dispatchers.IO) {
        commit(
            manifest = pending.manifest,
            apk = pending.apkFile,
            manifestJson = pending.manifestJson,
            signatureText = pending.signatureText,
            repo = pending.repo?.slug,
            releaseTag = pending.releaseTag,
            local = pending.local,
            publisherKey = pending.publisher?.publicKey,
            expectedPinnedKey = pending.pinnedKeyAtPrepare,
            expectedRecordPresent = pending.updating != null,
            unattended = unattended,
        )
    }

    /**
     * Installs one of the sample plugins shipped inside Hub's assets, or replaces a bundled copy
     * with a newer one when [upgrade] is true. An upgrade only keeps permissions still approved.
     */
    suspend fun installBundled(
        apkAssetName: String,
        manifestText: String,
        upgrade: Boolean = false,
    ): InstalledExtension =
        withContext(Dispatchers.IO) {
            val manifest = parseManifest(manifestText)
            validateOrThrow(manifest, "the bundled samples")

            val temp = storage.downloadTemp("${manifest.id}-bundled.apk")
            try {
                context.assets.open("bundled/$apkAssetName").use { input ->
                    temp.outputStream().use { output -> input.copyTo(output) }
                }

                CompatibilityChecker.check(manifest, apkMinSdk(temp), apkNativeAbis(temp))?.let { problem -> throw HubException(problem) }

                verifyEntryClass(manifest, temp)?.let { problem -> throw HubException(problem) }

                // Bundled samples are inside Hub's own signed APK, so they carry no detached
                // signature and pin nothing. An upgrade must find the bundled record still there,
                // and it is applied like an unattended update so revoked permissions stay revoked.
                commit(
                    manifest,
                    temp,
                    manifestText,
                    repo = null,
                    releaseTag = null,
                    publisherKey = null,
                    expectedRecordPresent = upgrade,
                    unattended = upgrade,
                )
            } finally {
                // commit() already deletes the copy it moved into place; this covers the failures
                // so a fixed-name bundled temp is never left behind. Remote installs keep theirs.
                temp.delete()
            }
        }

    /** The version published in the repository's latest release manifest, or null when unknown. */
    suspend fun remoteVersion(repo: RepoRef): String? = withContext(Dispatchers.IO) {
        val release = github.latestRelease(repo)
        val asset = release.assetNamed(HubSdk.MANIFEST_ASSET) ?: return@withContext null
        val manifest = parseManifest(github.fetchText(asset.downloadUrl))
        manifest.version
    }

    fun parseManifest(text: String): ExtensionManifest = try {
        json.decodeFromString(ExtensionManifest.serializer(), text)
    } catch (e: Exception) {
        throw HubException(
            "manifest.json is not a valid Hub manifest.\n\n" +
                (e.message?.take(200) ?: "A required field is missing."),
        )
    }

    private fun validateOrThrow(manifest: ExtensionManifest, source: String) {
        val problems = ManifestValidator.validate(manifest)
        if (problems.isNotEmpty()) {
            throw HubException(
                "The manifest in $source has problems:\n\n" + problems.joinToString("\n") { "• $it" },
            )
        }
        if (!isVersionAtLeast(HubSdk.VERSION, manifest.minHubVersion)) {
            throw HubException(
                "${manifest.name} ${manifest.version} needs Hub ${manifest.minHubVersion} or newer.\n\n" +
                    "This is Hub ${HubSdk.VERSION}. Update Hub and try again.",
            )
        }
    }

    /**
     * Writes a prepared install. [expectedPinnedKey] and [expectedRecordPresent] are what the
     * preview verified against; the registry write only happens if the record still matches them,
     * so a pin cannot be swapped or an uninstall raced between the two steps. The registry is
     * updated before the files are published: refused code never becomes visible at the live path.
     */
    private suspend fun commit(
        manifest: ExtensionManifest,
        apk: File,
        manifestJson: String,
        repo: String?,
        releaseTag: String?,
        publisherKey: String?,
        signatureText: String? = null,
        local: Boolean = false,
        expectedPinnedKey: String? = null,
        expectedRecordPresent: Boolean = false,
        unattended: Boolean = false,
    ): InstalledExtension = storage.withTransaction(manifest.id) {
        commitLocked(manifest, apk, manifestJson, repo, releaseTag, publisherKey, signatureText, local,
            expectedPinnedKey, expectedRecordPresent, unattended)
    }

    private suspend fun commitLocked(
        manifest: ExtensionManifest, apk: File, manifestJson: String, repo: String?,
        releaseTag: String?, publisherKey: String?, signatureText: String?, local: Boolean,
        expectedPinnedKey: String?, expectedRecordPresent: Boolean, unattended: Boolean,
    ): InstalledExtension {
        val previous = repository.get(manifest.id)

        // The replacement is written into a staging directory first: the live install stays
        // usable until every file of the new version is on disk.
        val staging = storage.stagingDir(manifest.id)
        try {
            val apkTarget = File(staging, ExtensionStorage.APK_NAME)
            apk.copyTo(apkTarget, overwrite = true)
            File(staging, ExtensionStorage.MANIFEST_NAME).writeText(manifestJson)
            if (!signatureText.isNullOrBlank()) {
                // Stored beside the approved files, not re-fetched later: a rollback must verify
                // exactly the signature this install was approved with.
                File(staging, ExtensionStorage.SIGNATURE_NAME).writeText(signatureText)
            }
            storage.markInstallReadOnly(staging)
        } catch (t: Throwable) {
            staging.deleteRecursively()
            throw t
        }

        // Never re-add a permission the user revoked. An unattended update keeps only the
        // permissions still approved in the current saved record; a manual install grants the
        // manifest's requested permissions because the user approved them in the preview.
        val permissionsToSave = if (previous == null) {
            manifest.permissionIds
        } else if (unattended) {
            previous.permissions.filter { it in manifest.permissionIds }
        } else {
            manifest.permissionIds
        }

        val record = InstalledExtension(
            id = manifest.id,
            name = manifest.name,
            version = manifest.version,
            entryClass = manifest.entryClass,
            icon = manifest.icon.ifBlank { "🧩" },
            permissions = permissionsToSave,
            author = manifest.author,
            description = manifest.description,
            repo = repo ?: previous?.repo,
            releaseTag = releaseTag ?: previous?.releaseTag,
            local = local,
            // Stored canonicalized so later comparisons do not depend on the spelling in the file.
            publisherKey = (publisherKey ?: previous?.publisherKey)?.let { PublisherKeys.canonicalize(it) ?: it },
            installedAt = System.currentTimeMillis(),
            enabled = previous?.enabled ?: true,
            launchCrashes = 0,
            latestVersion = null,
            // A pinned extension stays pinned across updates, and the last failure is kept as
            // evidence until a newer one replaces it.
            autoUpdate = previous?.autoUpdate ?: true,
            lastCrash = previous?.lastCrash,
        )
        // The plugin's own data directory is deliberately left alone across updates.
        //
        // Compare-and-set instead of a plain upsert: the pin re-check and the registry write are one
        // atomic edit, so a key pinned (or an uninstall) between the preview and this point cannot be
        // bypassed. Doing this before publication also means a refusal changes no live files.
        val saved = try {
            repository.upsertIfPinMatches(record, expectedPinnedKey, expectedRecordPresent)
        } catch (t: Throwable) {
            staging.deleteRecursively()
            throw t
        }
        if (!saved) {
            staging.deleteRecursively()
            throw UntrustedExtensionException(
                "${manifest.name} changed while this install was being prepared: it was uninstalled, " +
                    "or its pinned publisher key no longer matches.\n\n" +
                    "Hub refused the install and changed nothing. Open the extension's screen again " +
                    "so you can review it.",
            )
        }

        try {
            // Holding the per-extension lock means an open cannot read the new files with the
            // record it loaded before this update started.
            storage.installLock(manifest.id).withLock { storage.publishStaged(manifest.id) }
        } catch (t: PublishException) {
            val registryRestored = repository.restoreIfCurrent(record, previous)
            // Only put the old files back when the publish really moved them, and only claim a
            // rollback when both the registry and the directory are back in place.
            val filesRestored = !t.liveFilesMoved ||
                !storage.hasPrevious(manifest.id) ||
                storage.restorePrevious(manifest.id)
            staging.deleteRecursively()
            if (!registryRestored || !filesRestored) {
                throw HubException(
                    "${manifest.name} could not be updated, and Hub could not fully roll the change " +
                        "back.\n\nUninstall the extension and install it again.",
                )
            }
            throw t
        }
        // The replaced version is kept in `<id>.previous` for one rollback. The next successful
        // update moves the then-current files over it, so only one rollback is ever available.
        apk.delete()
        return record
    }

    /**
     * Proves the declared entry class is really in the archive and implements the SDK interface,
     * using exactly the class loader Hub will use at launch time.
     */
    private fun verifyEntryClass(manifest: ExtensionManifest, apk: File): String? {
        return try {
            if (!containsDex(apk)) {
                return "The .apk has no classes.dex, so there is no plugin code to load."
            }
            // Loaded from the APK, exactly as Hub does at launch: this covers multi-dex plugins,
            // whose entry class is not necessarily in classes.dex.
            storage.markReadOnly(apk)
            val loader = DexClassLoader(
                apk.absolutePath,
                storage.codeCacheFor(manifest.id).absolutePath,
                null,
                HubExtension::class.java.classLoader,
            )
            val type = Class.forName(manifest.entryClass, false, loader)
            if (!HubExtension::class.java.isAssignableFrom(type)) {
                "entryClass ${manifest.entryClass} does not implement dev.hub.sdk.HubExtension."
            } else {
                null
            }
        } catch (_: ClassNotFoundException) {
            "entryClass ${manifest.entryClass} was not found in the plugin. Check the class name in manifest.json."
        } catch (t: Throwable) {
            "Hub could not load the plugin code: ${t.message ?: t::class.java.simpleName}"
        }
    }

    private fun apkMinSdk(apk: File): Int? = try {
        context.packageManager.getPackageArchiveInfo(apk.absolutePath, 0)?.applicationInfo?.minSdkVersion
    } catch (_: Exception) {
        null
    }

    private fun apkNativeAbis(apk: File): List<String> = try {
        java.util.zip.ZipFile(apk).use { zip ->
            zip.entries().asSequence()
                .map { it.name }
                .filter { it.startsWith("lib/") && it.endsWith(".so") }
                .map { it.removePrefix("lib/").substringBefore('/') }
                .distinct()
                .toList()
        }
    } catch (_: Exception) {
        emptyList()
    }

    /** True when the archive has at least one dex, including the extra ones of a multi-dex build. */
    private fun containsDex(apk: File): Boolean = try {
        ZipFile(apk).use { zip ->
            zip.entries().asSequence().any { entry ->
                DEX_ENTRY.matches(entry.name) && entry.size > 0L
            }
        }
    } catch (_: Exception) {
        false
    }

    /** Reads a picked text file, stopping before it can grow past [maxBytes]. */
    private fun readLocalText(uri: Uri, maxBytes: Long): String {
        val bytes = java.io.ByteArrayOutputStream()
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) throw HubException("That manifest.json is larger than Hub expects.")
                bytes.write(buffer, 0, read)
            }
        } ?: throw HubException("Hub could not open that file. Pick it again.")
        return bytes.toString(Charsets.UTF_8.name())
    }

    /** Copies a picked APK into the download cache, refusing anything over the plugin limit. */
    private fun copyLocalApk(uri: Uri, destination: File) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            destination.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > LocalInstallFiles.MAX_APK_BYTES) {
                        throw HubException(
                            "That APK is larger than Hub's ${LocalInstallFiles.MAX_APK_BYTES / 1_048_576} MB limit for plugins.",
                        )
                    }
                    output.write(buffer, 0, read)
                }
            }
        } ?: throw HubException("Hub could not open that APK. Pick it again.")
    }

    /** True when the newer manifest is older than what is installed, which Hub refuses to apply. */
    fun isDowngrade(incoming: String, installed: String): Boolean = isVersionDowngrade(incoming, installed)

    private companion object {
        val DEX_ENTRY = Regex("classes([2-9]|[1-9][0-9]+)?\\.dex")
    }
}
