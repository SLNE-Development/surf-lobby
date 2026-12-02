package dev.slne.surf.lobby.api.parkour.model

import java.util.*

/**
 * A parkour of this lobby server, as it is at the moment it was read.
 *
 * @property uuid the stable id of the parkour; the runs in the database refer to it
 * @property identifier the short name commands address the parkour by
 * @property displayName the name players see
 * @property world the world the parkour lies in, as written in the configuration
 * @property activePlayers how many players are running the parkour right now
 */
data class ParkourInfo(
    val uuid: UUID,
    val identifier: String,
    val displayName: String,
    val world: String,
    val activePlayers: Int,
)
