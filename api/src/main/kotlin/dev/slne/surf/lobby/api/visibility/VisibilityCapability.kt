package dev.slne.surf.lobby.api.visibility

import java.util.*

/** Player visibility as seen by a single player. See [SurfVisibilityApi]. */
interface VisibilityCapability {
    val uuid: UUID

    /** Which other players this player currently sees. */
    val visibilityState: PlayerVisibilityState
        get() = SurfVisibilityApi.visibilityState(uuid)

    /** Changes which other players this player sees. */
    fun setVisibilityState(state: PlayerVisibilityState) =
        SurfVisibilityApi.setVisibilityState(uuid, state)
}
