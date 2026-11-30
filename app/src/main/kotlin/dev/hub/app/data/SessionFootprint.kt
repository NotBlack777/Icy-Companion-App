package dev.hub.app.data

/**
 * Turns a measured heap change into the "approx." size Hub shows for a cached extension.
 *
 * Hub cannot ask the runtime how much memory one class loader holds, so the number is an estimate:
 * the heap growth measured around the load. A plugin that loads little still needs a class loader
 * and its dex mapping, so there is a small floor; and the result is rounded up so a jittery
 * measurement does not look precise.
 *
 * Pure and Android-free, so the arithmetic is unit tested.
 */
object SessionFootprint {

    /**
     * What a loaded plugin costs before it allocates anything: the class loader, its dex mapping
     * and the plugin instance. 128 KB, not megabytes: a small plugin must not be reported as big.
     */
    const val BASE_BYTES = 128L * 1024

    /** Estimates are rounded up to this size, so "1.4 MB" style false precision cannot appear. */
    const val GRANULARITY_BYTES = 4L * 1024

    /**
     * The estimate for one session, in bytes. A negative or tiny measured growth (the load reused
     * classes Hub already had, or a GC ran during the load) falls back to [BASE_BYTES].
     */
    fun estimate(heapGrowthBytes: Long): Long =
        roundUp(heapGrowthBytes.coerceAtLeast(BASE_BYTES), GRANULARITY_BYTES)

    private fun roundUp(value: Long, step: Long): Long = ((value + step - 1) / step) * step
}
