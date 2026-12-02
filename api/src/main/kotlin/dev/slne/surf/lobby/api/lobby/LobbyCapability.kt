package dev.slne.surf.lobby.api.lobby

import java.util.*

/** The lobby as seen by a single player. See [SurfLobbyCoreApi]. */
interface LobbyCapability {
    val uuid: UUID

    /** Which other players this player currently sees. */
    val visibilityState: PlayerVisibilityState
        get() = SurfLobbyCoreApi.visibilityState(uuid)

    /** Changes which other players this player sees. */
    fun setVisibilityState(state: PlayerVisibilityState) =
        SurfLobbyCoreApi.setVisibilityState(uuid, state)

    /** Opens the navigator for this player. */
    fun openNavigator() = SurfLobbyCoreApi.openNavigator(uuid)

    /** Teleports this player to the lobby spawn. */
    fun teleportToSpawn() = SurfLobbyCoreApi.teleportToSpawn(uuid)
}
