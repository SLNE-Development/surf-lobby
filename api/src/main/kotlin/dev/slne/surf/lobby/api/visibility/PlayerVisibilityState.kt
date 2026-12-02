package dev.slne.surf.lobby.api.visibility

/**
 * Which other players a player sees in the lobby. The visibility item in the hotbar cycles through
 * the states in declaration order.
 */
enum class PlayerVisibilityState {
    /** Every player. */
    ALL,

    /** Only team members (players with `surf.lobby.playervisibility.team`). */
    TEAM,

    /** Only the player's friends. */
    FRIENDS,

    /** Nobody. */
    NONE,
}
