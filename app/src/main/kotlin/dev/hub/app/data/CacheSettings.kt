package dev.hub.app.data

import kotlin.math.roundToInt

/**
 * What Hub should do when the user leaves an extension.
 *
 * ASK shows the "Keep <name> in cache?" dialog, ALWAYS parks it paused without asking, and NEVER
 * closes it completely. The choice can be changed from Settings or the home screen menu.
 */
enum class CacheBehavior {
    ASK, ALWAYS, NEVER;

    companion object {
        fun fromId(id: String?): CacheBehavior = entries.firstOrNull { it.name == id } ?: ASK
    }
}

/**
 * Bounds and arithmetic for the in-memory extension cache. Kept free of Android types so the
 * numbers can be unit tested on a plain JVM.
 */
object CacheLimits {

    const val MIN_MB = 32
    const val MAX_MB = 512

    /** The automatic limit never goes above this, so one cached plugin cannot eat the heap. */
    const val MAX_AUTO_MB = 256

    const val DEFAULT_MB = 128

    /** One arrow press in the memory allocation control changes the limit by this much. */
    const val STEP_MB = 16

    /** One sixteenth of the free RAM, before the min/max clamp. */
    private const val AUTO_SHARE = 16

    private const val MB = 1024L * 1024L

    /**
     * A sensible limit for "Auto": a small fraction of what the device has free right now. A
     * device that reports nothing (or a tiny number) gets the default instead of a useless value.
     */
    fun autoLimitMb(availableRamBytes: Long): Int {
        if (availableRamBytes <= 0L) return DEFAULT_MB
        val freeMb = (availableRamBytes / MB).toInt()
        return (freeMb / AUTO_SHARE).coerceIn(MIN_MB, MAX_AUTO_MB)
    }

    fun clampMb(mb: Int): Int = mb.coerceIn(MIN_MB, MAX_MB)

    /**
     * One arrow press: [direction] is +1 or -1. The result is always a usable limit, so pressing
     * the left arrow at the minimum keeps the old value instead of going out of range.
     */
    fun stepMb(current: Int, direction: Int): Int =
        clampMb(clampMb(current) + STEP_MB * direction.coerceIn(-1, 1))

    /**
     * The slider's nearest step, measured from [MIN_MB], so 32/48/64… snap exactly and a value
     * typed between two steps lands on the closer one.
     */
    fun snapMb(mb: Int): Int {
        val steps = ((clampMb(mb) - MIN_MB).toFloat() / STEP_MB).roundToInt()
        return clampMb(MIN_MB + steps * STEP_MB)
    }

    /** How full the usage bar is: 0 when nothing is cached, 1 when the limit is reached. */
    fun usageFraction(usedBytes: Long, limitBytes: Long): Float =
        if (limitBytes <= 0L || usedBytes <= 0L) 0f else (usedBytes.toDouble() / limitBytes).toFloat().coerceIn(0f, 1f)

    fun bytes(mb: Int): Long = clampMb(mb) * MB

    /** The behavior saved when the user ticks "Remember my choice for this extension". */
    fun rememberedBehavior(keepInCache: Boolean): CacheBehavior =
        if (keepInCache) CacheBehavior.ALWAYS else CacheBehavior.NEVER
}

/** The outcome of an eviction check: which cached extensions to drop, and whether to cache. */
data class EvictionPlan(val evictIds: List<String>, val keepIncoming: Boolean)

object CacheEviction {

    /**
     * Chooses the least recently used cached extensions to drop so that [incomingBytes] fits
     * under [limitBytes]. [existing] has to be in least-recently-used-first order.
     *
     * An extension larger than the whole limit is not cached at all: parking it would only evict
     * everything else and still be over budget.
     */
    fun plan(existing: List<Pair<String, Long>>, incomingBytes: Long, limitBytes: Long): EvictionPlan {
        if (incomingBytes > limitBytes) return EvictionPlan(emptyList(), keepIncoming = false)
        var total = incomingBytes + existing.sumOf { it.second }
        val evict = mutableListOf<String>()
        for ((id, bytes) in existing) {
            if (total <= limitBytes) break
            evict += id
            total -= bytes
        }
        return EvictionPlan(evict, keepIncoming = true)
    }
}
