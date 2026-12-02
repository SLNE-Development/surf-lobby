package dev.slne.surf.lobby.core.client.lobby.visibility

import dev.slne.surf.lobby.api.visibility.PlayerVisibilityState
import java.util.*
import java.util.concurrent.ConcurrentHashMap

/**
 * The [PlayerVisibilityState] of every player on this server. Players start with
 * [PlayerVisibilityState.ALL]; the state is forgotten when they leave.
 */
object PlayerVisibilityStates {
    private val states = ConcurrentHashMap<UUID, PlayerVisibilityState>()

    fun get(uuid: UUID): PlayerVisibilityState = states.getOrDefault(uuid, PlayerVisibilityState.ALL)

    fun set(uuid: UUID, state: PlayerVisibilityState) {
        states[uuid] = state
    }

    fun remove(uuid: UUID) {
        states.remove(uuid)
    }
}

/** The state the visibility item switches to from this one. */
fun PlayerVisibilityState.next(): PlayerVisibilityState =
    PlayerVisibilityState.entries[(ordinal + 1) % PlayerVisibilityState.entries.size]

/**
 * Whether a player in this state sees another player. [isTeamMember] and [isFriend] describe the
 * other player and are only evaluated by the state that needs them.
 */
inline fun PlayerVisibilityState.shows(isTeamMember: () -> Boolean, isFriend: () -> Boolean): Boolean =
    when (this) {
        PlayerVisibilityState.ALL -> true
        PlayerVisibilityState.TEAM -> isTeamMember()
        PlayerVisibilityState.FRIENDS -> isFriend()
        PlayerVisibilityState.NONE -> false
    }
