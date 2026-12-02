package dev.slne.surf.lobby.api.parkour.event

import dev.slne.surf.api.core.event.SurfSyncEvent
import dev.slne.surf.lobby.api.parkour.model.ParkourInfo
import java.util.*

/**
 * Fired on the lobby server after the run of [playerUuid] on [parkour] ended (the player fell,
 * left the server or the parkours were reloaded) and the run was handed to the microservice.
 *
 * Fired from a coroutine on Minestom's main scheduler; listeners must not block.
 *
 * @property jumps the jumps the player made in this run
 * @property timeMillis how long the run lasted
 * @property newHighscore whether [jumps] beat the player's stored highscore
 * @property saved whether the microservice stored the run (`false` if it was not reachable)
 */
class ParkourRunFinishedEvent(
    val playerUuid: UUID,
    val parkour: ParkourInfo,
    val jumps: Int,
    val timeMillis: Long,
    val newHighscore: Boolean,
    val saved: Boolean,
) : SurfSyncEvent()
