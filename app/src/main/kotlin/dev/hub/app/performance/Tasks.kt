package dev.hub.app.performance

import dev.hub.app.data.StoreCatalog
import dev.hub.app.data.StoreEntry
import dev.hub.app.data.StoreSort
import dev.hub.app.rust.RustBridge
import dev.hub.app.theme.EffectTypes
import java.security.MessageDigest
import kotlin.math.cos
import kotlin.math.sin

interface HashTask {
    fun sha256(input: ByteArray): ByteArray
}

object KotlinHashTask : HashTask {
    override fun sha256(input: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(input)
}

object RustHashTask : HashTask {
    override fun sha256(input: ByteArray): ByteArray {
        if (!RustBridge.loaded) return KotlinHashTask.sha256(input)
        RustBridge.markRustCall()
        return try {
            RustBridge.sha256(input)
        } finally {
            RustBridge.clearRustCall()
        }
    }
}

interface StoreSearchTask {
    fun search(
        entries: List<StoreEntry>,
        query: String,
        sort: StoreSort,
        releaseDates: Map<String, String?> = emptyMap(),
    ): List<StoreEntry>
}

object KotlinStoreSearchTask : StoreSearchTask {
    override fun search(
        entries: List<StoreEntry>,
        query: String,
        sort: StoreSort,
        releaseDates: Map<String, String?>,
    ): List<StoreEntry> = StoreCatalog.arrange(entries, query, sort, releaseDates)
}

object RustStoreSearchTask : StoreSearchTask {
    override fun search(
        entries: List<StoreEntry>,
        query: String,
        sort: StoreSort,
        releaseDates: Map<String, String?>,
    ): List<StoreEntry> {
        if (!RustBridge.loaded) return KotlinStoreSearchTask.search(entries, query, sort, releaseDates)
        RustBridge.markRustCall()
        return try {
            val names = entries.map { it.name }.toTypedArray()
            val authors = entries.map { it.author }.toTypedArray()
            val repos = entries.map { it.repo }.toTypedArray()
            val descriptions = entries.map { it.description }.toTypedArray()
            val addedAt = entries.map { it.addedAt }.toTypedArray()
            val releaseArray = entries.map { releaseDates[it.repo.trim()] ?: "" }.toTypedArray()
            val indices = RustBridge.storeSearch(names, authors, repos, descriptions, addedAt, releaseArray, query, sort.ordinal)
            indices.map { entries[it] }
        } finally {
            RustBridge.clearRustCall()
        }
    }
}

interface EffectTask {
    fun run(iterations: Int, layers: Int, density: Float): Double
}

object KotlinEffectTask : EffectTask {
    override fun run(iterations: Int, layers: Int, density: Float): Double {
        val safeLayers = layers.coerceIn(1, EffectTypes.MAX_LAYERS)
        val safeDensity = if (density.isNaN()) 0f else density.coerceIn(0f, 1f)
        val count = (EffectTypes.MAX_PARTICLES * safeDensity).toInt().coerceIn(0, EffectTypes.MAX_PARTICLES)
        var acc = 0.0
        repeat(iterations.coerceAtLeast(1)) { frame ->
            repeat(safeLayers) { layer ->
                repeat(count) { i ->
                    val a = hash01(i, layer + frame)
                    val b = hash01(i, layer + frame + 7)
                    acc += sin(a * 6.2831853f) * cos(b * 6.2831853f) + (i + layer + frame) * 0.000001
                }
            }
        }
        if (acc.isNaN()) throw IllegalStateException("benchmark failed")
        return acc
    }

    private fun hash01(index: Int, salt: Int): Float {
        var x = index * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        return (x and 0x7fffffff) / 2147483647f
    }
}

object RustEffectTask : EffectTask {
    override fun run(iterations: Int, layers: Int, density: Float): Double =
        if (!RustBridge.loaded) KotlinEffectTask.run(iterations, layers, density)
        else {
            RustBridge.markRustCall()
            try {
                RustBridge.effectSimulation(iterations, layers, density)
            } finally {
                RustBridge.clearRustCall()
            }
        }
}
