package dev.hub.app.install

import dev.hub.app.data.ExtensionManifest
import dev.hub.app.data.ExtensionRepository
import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.PublisherKeys
import dev.hub.app.plugin.ExtensionStorage
import java.io.File
import kotlin.concurrent.withLock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/**
 * Puts the version kept in `<id>.previous` back after a bad update.
 *
 * Three rules make a rollback safe even though it moves code that is already on disk:
 * - the kept-aside copy must pass the same Ed25519 check a release passes, against the key pinned
 *   for this extension, so a tampered file is refused instead of installed;
 * - permissions are the intersection of what is approved now and what the older manifest asks for,
 *   so rolling back can never re-grant something the user revoked;
 * - the registry write only happens while the record still matches the published key the check was
 *   made against, and the newer files are put back if that write is refused.
 *
 * The extension's private data directory is never touched.
 */
class ExtensionRollback(
    private val repository: ExtensionRepository,
    private val storage: ExtensionStorage,
    private val json: Json,
) {

    sealed interface Result {
        data class Done(val version: String) : Result
        data class Refused(val message: String) : Result
    }

    /** The version kept aside for rollback, or null when there is nothing to roll back to. */
    fun previousVersion(extension: InstalledExtension): String? =
        readManifest(extension.id)?.version

    /**
     * Rolls back to the version kept aside for [extension]. [expectedVersion] is the version
     * the user confirmed in the UI; if the kept manifest's version does not match, the rollback
     * is refused so a stale confirmation cannot roll back to the wrong version.
     */
    suspend fun rollback(extension: InstalledExtension, expectedVersion: String): Result =
        withContext(Dispatchers.IO) {
            rollbackLocked(extension, expectedVersion)
        }

    /**
     * Rolls back without version verification. Used by the refresh path that only needs the
     * current previous version.
     */
    suspend fun rollbackUnverified(extension: InstalledExtension): Result =
        withContext(Dispatchers.IO) {
            rollbackLocked(extension, null)
        }

    private suspend fun rollbackLocked(extension: InstalledExtension, expectedVersion: String?): Result {
        val previousDir = storage.previousDir(extension.id)
        val manifest = readManifest(extension.id)
            ?: return Result.Refused(
                "Hub has no earlier version of ${extension.name} to roll back to. " +
                    "The copy kept for rollback only exists after an update.",
            )
        if (manifest.id != extension.id) {
            return Result.Refused("The copy kept for rollback belongs to another extension, so Hub left everything alone.")
        }
        // If the caller passed a version they confirmed in the UI, verify the kept manifest
        // matches before proceeding. This prevents a stale confirmation from rolling back to
        // the wrong version when the kept copy was replaced between the sheet opening and now.
        if (expectedVersion != null && manifest.version != expectedVersion) {
            return Result.Refused(
                "Hub kept v${manifest.version} for rollback, not v$expectedVersion. " +
                    "The version to roll back to changed since you confirmed. Tap Roll back again " +
                    "to confirm the current version.",
            )
        }
        val apk = File(previousDir, ExtensionStorage.APK_NAME)
        if (!apk.isFile || apk.length() == 0L) {
            return Result.Refused("The copy kept for rollback is missing its plugin code, so Hub left everything alone.")
        }
        val manifestJson = File(previousDir, ExtensionStorage.MANIFEST_NAME).readText()
        val signatureText = File(previousDir, ExtensionStorage.SIGNATURE_NAME)
            .takeIf { it.isFile }
            ?.readText()
        val pinnedKey = extension.publisherKey?.takeIf { it.isNotBlank() }

        when {
            signatureText != null -> when (
                val verification = ExtensionSignature.verify(
                    apk = apk,
                    manifestJson = manifestJson,
                    id = manifest.id,
                    version = manifest.version,
                    envelopeText = signatureText,
                    json = json,
                )
            ) {
                is ExtensionSignature.Verification.Invalid -> return Result.Refused(
                    "The copy kept for rollback failed its signature check (${verification.reason}), " +
                        "so Hub refused to install it. Open the extension and install the release again.",
                )

                is ExtensionSignature.Verification.Valid -> if (
                    pinnedKey != null && !PublisherKeys.same(pinnedKey, verification.publicKey)
                ) {
                    return Result.Refused(
                        "The copy kept for rollback is signed by a different publisher key than the " +
                            "installed version, so Hub refused it.",
                    )
                }
            }

            // Nothing pinned means a bundled sample or an unsigned developer-mode install; a pinned
            // extension without the stored signature cannot be verified, so it is refused.
            pinnedKey != null -> return Result.Refused(
                "The copy kept for rollback has no signature, but this extension is pinned to a " +
                    "publisher key. Hub refused it.",
            )
        }

        // The swap runs under the per-extension install lock so an open cannot read half-swapped
        // files; the registry write is suspend, so it happens between two short locked steps.
        val swapped = storage.installLock(extension.id).withLock { storage.beginRollback(extension.id) }
        if (!swapped) {
            return Result.Refused("Hub could not move the kept copy into place, so nothing changed.")
        }
        // Pass the manifest-loaded fields and the manifest's requested permission IDs. commitRollback
        // derives the rolled-back permissions from the CURRENT stored record and preserves the
        // current autoUpdate, enabled and other fields, so a stale Home-sheet snapshot cannot
        // overwrite the user's latest settings.
        // The swap above is not undone by a failed registry write on its own: until the record
        // is replaced, the registry still describes the newer version while the older files are
        // live. A throw or a cancellation must therefore put the newer files back, or the two
        // disagree until the next install.
        val saved = try {
            repository.commitRollback(
                extension = extension.copy(
                    name = manifest.name,
                    version = manifest.version,
                    entryClass = manifest.entryClass,
                    icon = manifest.icon.ifBlank { extension.icon },
                    author = manifest.author.ifBlank { extension.author },
                    description = manifest.description.ifBlank { extension.description },
                ),
                manifestPermissionIds = manifest.permissionIds,
                expectedPinnedKey = extension.publisherKey,
            )
        } catch (e: CancellationException) {
            storage.installLock(extension.id).withLock { storage.abortRollback(extension.id) }
            throw e
        } catch (e: Exception) {
            // A recoverable write failure is reported like a refused write; the newer files are
            // put back first so the registry and the files still describe the same version.
            val restored = storage.installLock(extension.id).withLock {
                storage.abortRollback(extension.id)
            }
            return Result.Refused(
                if (restored) {
                    "${extension.name} could not be rolled back, so nothing changed."
                } else {
                    "${extension.name} could not be rolled back, and the newer files could not be " +
                        "put back. Open the extension and install the release again."
                },
            )
        }
        if (!saved) {
            val restored = storage.installLock(extension.id).withLock { storage.abortRollback(extension.id) }
            return Result.Refused(
                if (restored) {
                    "${extension.name} changed while Hub was rolling it back, so nothing changed."
                } else {
                    "${extension.name} changed while Hub was rolling it back, and the newer files " +
                        "could not be put back. Uninstall the extension and install it again."
                },
            )
        }
        storage.installLock(extension.id).withLock { storage.finishRollback(extension.id) }
        return Result.Done(manifest.version)
    }

    private fun readManifest(id: String): ExtensionManifest? {
        val file = File(storage.previousDir(id), ExtensionStorage.MANIFEST_NAME)
        if (!file.isFile) return null
        return try {
            json.decodeFromString(ExtensionManifest.serializer(), file.readText())
        } catch (_: Exception) {
            null
        }
    }
}
