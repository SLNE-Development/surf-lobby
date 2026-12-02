package dev.slne.surf.lobby.core.client.cosmetic.purchase

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class InFlightKeysTest {
    private val keys = InFlightKeys<UUID>()
    private val player = UUID.randomUUID()

    @Test
    fun `a key can be acquired once until it is released`() {
        assertTrue(keys.tryAcquire(player))
        assertFalse(keys.tryAcquire(player))
        assertTrue(player in keys)

        keys.release(player)
        assertFalse(player in keys)
        assertTrue(keys.tryAcquire(player))
    }

    @Test
    fun `keys are independent`() {
        assertTrue(keys.tryAcquire(player))
        assertTrue(keys.tryAcquire(UUID.randomUUID()))
    }

    @Test
    fun `a second run on the same key is turned away while the first is running`() {
        val result = keys.runExclusive(player, busy = { "busy" }) {
            keys.runExclusive(player, busy = { "busy" }) { "nested" }
        }
        assertEquals("busy", result)
        assertFalse(player in keys)
    }

    @Test
    fun `the key is released when the block throws`() {
        assertThrows(IllegalStateException::class.java) {
            keys.runExclusive(player, busy = { Unit }) { error("boom") }
        }
        assertFalse(player in keys)
    }

    @Test
    fun `only one of many concurrent runs gets in`() {
        val threads = 16
        val pool = Executors.newFixedThreadPool(threads)
        val start = CountDownLatch(1)
        val inside = CountDownLatch(1)
        val release = CountDownLatch(1)
        val admitted = AtomicInteger()
        val turnedAway = AtomicInteger()
        try {
            repeat(threads) {
                pool.execute {
                    start.await()
                    keys.runExclusive(player, busy = { turnedAway.incrementAndGet() }) {
                        admitted.incrementAndGet()
                        inside.countDown()
                        release.await(5, TimeUnit.SECONDS)
                    }
                }
            }
            start.countDown()
            assertTrue(inside.await(5, TimeUnit.SECONDS))
            // Everyone but the admitted run is turned away while it holds the key.
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            while (turnedAway.get() < threads - 1 && System.nanoTime() < deadline) Thread.onSpinWait()
            release.countDown()
        } finally {
            pool.shutdown()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
        }
        assertEquals(1, admitted.get())
        assertEquals(threads - 1, turnedAway.get())
    }
}
