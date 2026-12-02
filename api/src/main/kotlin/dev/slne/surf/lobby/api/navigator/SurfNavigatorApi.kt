package dev.slne.surf.lobby.api.navigator

import dev.slne.surf.api.core.util.requiredService
import java.util.*

private val instance = requiredService<SurfNavigatorApi>()

/**
 * Getting around the lobby: the navigator menu and the spawn. Only available on lobby servers;
 * every member acts on players connected to this server and does nothing for anyone else.
 */
interface SurfNavigatorApi {
    /** Opens the navigator for the player. */
    fun openNavigator(playerUuid: UUID)

    /** Teleports the player to the lobby spawn. */
    fun teleportToSpawn(playerUuid: UUID)

    companion object : SurfNavigatorApi by instance {
        val INSTANCE: SurfNavigatorApi get() = instance
    }
}
