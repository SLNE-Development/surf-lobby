package dev.slne.surf.lobby.core.client.cosmetic.purchase

import java.util.concurrent.ConcurrentHashMap

/**
 * Keys with an operation in flight (thread-safe). [tryAcquire] succeeds for one caller per key
 * until that caller calls [release]; every other caller is turned away immediately instead of
 * waiting.
 */
class InFlightKeys<K : Any> {
    private val keys: MutableSet<K> = ConcurrentHashMap.newKeySet()

    /** Marks [key] as in flight; `false` if it already is. */
    fun tryAcquire(key: K): Boolean = keys.add(key)

    /** Ends the operation on [key] started by a successful [tryAcquire]. */
    fun release(key: K) {
        keys.remove(key)
    }

    /** Whether an operation on [key] is in flight. */
    operator fun contains(key: K): Boolean = key in keys

    /**
     * Runs [block] while [key] is in flight, or returns [busy] without running it if another
     * operation on [key] is in flight already.
     */
    inline fun <R> runExclusive(key: K, busy: () -> R, block: () -> R): R {
        if (!tryAcquire(key)) return busy()
        try {
            return block()
        } finally {
            release(key)
        }
    }
}
