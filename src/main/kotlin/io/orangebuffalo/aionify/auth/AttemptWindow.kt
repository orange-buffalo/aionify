package io.orangebuffalo.aionify.auth

import io.orangebuffalo.aionify.domain.TimeService
import java.time.Duration
import java.time.Instant

/** Fixed-window budget. Reserve before expensive work, so concurrent attempts count too. */
class AttemptWindow(
    private val clock: TimeService,
    private val limit: Int,
    private val duration: Duration,
) {
    private class Bucket(
        val until: Instant,
        var count: Int = 0,
    )

    private val buckets = LinkedHashMap<String, Bucket>()

    /** Returns a refund for this specific reservation, or null when the caller must back off. */
    @Synchronized
    fun reserve(key: String): (() -> Unit)? {
        val now = clock.now()
        val iterator = buckets.values.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().until > now) break
            iterator.remove()
        }
        val bucket =
            buckets[key] ?: run {
                if (buckets.size >= 16384) return null // Never evict an active limit to admit a new key.
                Bucket(now.plus(duration)).also { buckets[key] = it }
            }
        if (bucket.count >= limit) return null
        bucket.count++
        return {
            synchronized(this) {
                if (buckets[key] === bucket && --bucket.count == 0) buckets.remove(key)
            }
        }
    }

    @Synchronized
    fun clear(key: String) {
        buckets.remove(key)
    }

    @Synchronized
    fun clearAll() = buckets.clear()
}
