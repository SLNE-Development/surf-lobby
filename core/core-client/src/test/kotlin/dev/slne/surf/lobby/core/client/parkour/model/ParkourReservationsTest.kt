package dev.slne.surf.lobby.core.client.parkour.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class ParkourReservationsTest {
    private val reservations = ParkourReservations<String>()
    private val player = UUID.randomUUID()

    @Test
    fun `claims a free player`() {
        assertNull(reservations.reserve(player, "lobby"))
        assertTrue(reservations.isHeldBy(player, "lobby"))
    }

    @Test
    fun `a second start of another parkour gets the parkour holding the player`() {
        reservations.reserve(player, "lobby")

        assertSame("lobby", reservations.reserve(player, "tower"))
        assertTrue(reservations.isHeldBy(player, "lobby"))
    }

    @Test
    fun `a second start of the same parkour is refused too`() {
        reservations.reserve(player, "lobby")

        assertEquals("lobby", reservations.reserve(player, "lobby"))
    }

    @Test
    fun `only the holding parkour releases the claim`() {
        reservations.reserve(player, "lobby")

        assertFalse(reservations.release(player, "tower"))
        assertTrue(reservations.isHeldBy(player, "lobby"))

        assertTrue(reservations.release(player, "lobby"))
        assertNull(reservations.holder(player))
    }

    @Test
    fun `a cancelled claim is no longer held by the starting parkour`() {
        reservations.reserve(player, "lobby")

        reservations.cancel(player)

        assertFalse(reservations.isHeldBy(player, "lobby"))
        assertFalse(reservations.release(player, "lobby"))
    }

    @Test
    fun `exactly one of many concurrent starts claims the player`() {
        val threads = 16
        val pool = Executors.newFixedThreadPool(threads)
        val ready = CountDownLatch(1)
        val winners = AtomicInteger()

        repeat(threads) { index ->
            pool.execute {
                ready.await()
                if (reservations.reserve(player, "parkour-$index") == null) {
                    winners.incrementAndGet()
                }
            }
        }

        ready.countDown()
        pool.shutdown()
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS))
        assertEquals(1, winners.get())
    }

    @Test
    fun `releasing a parkour drops only its claims`() {
        val other = UUID.randomUUID()
        val elsewhere = UUID.randomUUID()
        reservations.reserve(player, "lobby")
        reservations.reserve(other, "lobby")
        reservations.reserve(elsewhere, "tower")

        assertEquals(2, reservations.releaseAll("lobby"))
        assertNull(reservations.holder(player))
        assertNull(reservations.holder(other))
        assertTrue(reservations.isHeldBy(elsewhere, "tower"))
        assertEquals(0, reservations.releaseAll("lobby"))
    }
}
