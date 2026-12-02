package dev.slne.surf.lobby.api.visibility

import dev.slne.surf.api.core.util.requiredService
import java.util.*

private val instance = requiredService<SurfVisibilityApi>()

/**
 * Which other players a player sees in the lobby. Only available on lobby servers; every member
 * acts on players connected to this server and does nothing for anyone else.
 */
interface SurfVisibilityApi {
    /** Which other players the player currently sees; [PlayerVisibilityState.ALL] by default. */
    fun visibilityState(playerUuid: UUID): PlayerVisibilityState

    /**
     * Changes which other players the player sees, as if they had picked [state] with the
     * visibility item in their hotbar (the item is updated, no message is sent).
     */
    fun setVisibilityState(playerUuid: UUID, state: PlayerVisibilityState)

    companion object : SurfVisibilityApi by instance {
        val INSTANCE: SurfVisibilityApi get() = instance
    }
}
