package dev.slne.surf.lobby.api.parkour

import dev.slne.surf.lobby.api.parkour.model.ParkourInfo
import dev.slne.surf.lobby.api.parkour.model.ParkourStats
import dev.slne.surf.lobby.api.parkour.result.ParkourStartResult
import java.util.*

/** The parkour as seen by a single player. See [SurfParkourApi]. */
interface ParkourCapability {
    val uuid: UUID

    /** Whether this player is running a parkour on this server right now. */
    val isInParkour: Boolean
        get() = SurfParkourApi.isInParkour(uuid)

    /** The parkour this player is running right now, or `null`. */
    val currentParkour: ParkourInfo?
        get() = SurfParkourApi.currentParkour(uuid)

    /** Opens the parkour menu for this player. */
    fun openParkourMenu() = SurfParkourApi.openParkourMenu(uuid)

    /** The parkour stats of this player, or `null` if they have never finished a run. */
    suspend fun parkourStats(): ParkourStats? = SurfParkourApi.stats(uuid)

    /** Starts the parkour with [identifier] for this player. */
    suspend fun startParkour(identifier: String): ParkourStartResult =
        SurfParkourApi.startParkour(uuid, identifier)
}
