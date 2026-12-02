package dev.slne.surf.lobby.api.parkour

import dev.slne.surf.api.core.util.requiredService
import dev.slne.surf.lobby.api.parkour.model.ParkourInfo
import dev.slne.surf.lobby.api.parkour.model.ParkourStats
import dev.slne.surf.lobby.api.parkour.result.ParkourStartResult
import java.util.*

private val instance = requiredService<SurfParkourApi>()

/**
 * The endless jump and runs of the lobby. Only available on lobby servers; members acting on a
 * player only do something for players connected to this server.
 */
interface SurfParkourApi {
    /** Whether the player is running a parkour on this server right now. */
    fun isInParkour(playerUuid: UUID): Boolean

    /** The parkour the player is running right now, or `null`. */
    fun currentParkour(playerUuid: UUID): ParkourInfo?

    /** Opens the parkour menu for the player. */
    fun openParkourMenu(playerUuid: UUID)

    /** Every parkour of this server, with the number of players running it right now. */
    fun parkours(): List<ParkourInfo>

    /**
     * The stats of every run the player has finished on any lobby server, or `null` if they have
     * never finished one. Answers from the local cache when possible, asks the microservice
     * otherwise.
     */
    suspend fun stats(playerUuid: UUID): ParkourStats?

    /**
     * Starts the parkour with [identifier] for the player, as if they had started it from the
     * parkour menu (the player gets the same messages).
     */
    suspend fun startParkour(playerUuid: UUID, identifier: String): ParkourStartResult

    companion object : SurfParkourApi by instance {
        val INSTANCE: SurfParkourApi get() = instance
    }
}
