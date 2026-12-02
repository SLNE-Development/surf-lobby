package dev.slne.surf.lobby.api.navigator

import java.util.*

/** Getting around the lobby as a single player. See [SurfNavigatorApi]. */
interface NavigatorCapability {
    val uuid: UUID

    /** Opens the navigator for this player. */
    fun openNavigator() = SurfNavigatorApi.openNavigator(uuid)

    /** Teleports this player to the lobby spawn. */
    fun teleportToSpawn() = SurfNavigatorApi.teleportToSpawn(uuid)
}
