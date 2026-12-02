package dev.slne.surf.lobby.core.client.parkour.model

import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourLocation
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourRegion
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourVector
import dev.slne.surf.lobby.api.parkour.result.ParkourStartResult
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.*

class ParkourExitTest {

    private val reservations = ParkourReservations<Parkour>()

    private val parkour = Parkour(
        uuid = UUID.randomUUID(),
        identifier = "lobby",
        displayName = "Lobby",
        boundingBox = ParkourRegion.of(ParkourVector(0, 0, 0), ParkourVector(10, 10, 10)),
        world = "lobby",
        respawnLocation = ParkourLocation("lobby", 0.5, 1.0, 0.5)
    )

    @Test
    fun `lets a player start again even if they had no blocks left`() {
        val player = UUID.randomUUID()
        parkour.waitPlease.add(player)

        parkour.exit(player, reservations)

        assertFalse(player in parkour.waitPlease)
    }

    @Test
    fun `only clears the player who left`() {
        val leaving = UUID.randomUUID()
        val waiting = UUID.randomUUID()
        parkour.waitPlease.add(leaving)
        parkour.waitPlease.add(waiting)

        parkour.exit(leaving, reservations)

        assertTrue(waiting in parkour.waitPlease)
    }

    @Test
    fun `releases the claim of the player who left`() {
        val player = UUID.randomUUID()
        reservations.reserve(player, parkour)
        parkour.waitPlease.add(player)

        parkour.exit(player, reservations)

        assertNull(reservations.holder(player))
    }

    @Test
    fun `a closed parkour starts no runs`() {
        val player = UUID.randomUUID()
        parkour.close()

        assertEquals(ParkourStartResult.UnknownParkour, runBlocking { parkour.start(player, reservations) })
        assertNull(reservations.holder(player))
        assertFalse(player in parkour.players)
    }

    @Test
    fun `picks the block material from the list for everyone`() {
        repeat(32) {
            assertTrue(Parkour.randomBlockMaterial() in Parkour.BLOCK_MATERIALS)
        }
    }
}
