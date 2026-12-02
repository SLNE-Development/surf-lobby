package dev.slne.surf.lobby.api.lobby

import dev.slne.surf.api.core.util.requiredService
import java.util.*

private val instance = requiredService<SurfLobbyCoreApi>()

/**
 * The lobby itself: its menus, the player visibility and the spawn. Only available on lobby
 * servers; every member acts on players connected to this server and does nothing for anyone else.
 */
interface SurfLobbyCoreApi {
    /** Opens the navigator for the player. */
    fun openNavigator(playerUuid: UUID)

    /** Which other players the player currently sees; [PlayerVisibilityState.ALL] by default. */
    fun visibilityState(playerUuid: UUID): PlayerVisibilityState

    /**
     * Changes which other players the player sees, as if they had picked [state] with the
     * visibility item in their hotbar (the item is updated, no message is sent).
     */
    fun setVisibilityState(playerUuid: UUID, state: PlayerVisibilityState)

    /** Teleports the player to the lobby spawn. */
    fun teleportToSpawn(playerUuid: UUID)

    companion object : SurfLobbyCoreApi by instance {
        val INSTANCE: SurfLobbyCoreApi get() = instance
    }
}
