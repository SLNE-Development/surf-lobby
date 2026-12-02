package dev.slne.surf.lobby.core.client.lobby.permission

import dev.slne.surf.lobby.core.client.command.AdminPermissions

/**
 * Every permission node of the lobby feature.
 *
 * See docs/command-conventions.md for the scheme. Nodes that existed before the conventions keep
 * their names, so the LuckPerms groups stay valid.
 */
object LobbyPermissions {
    private const val PREFIX = "surf.lobby"
    private const val COMMAND = "$PREFIX.command"

    // Player commands
    const val COMMAND_SPAWN = "$COMMAND.spawn"

    // Admin actions (/surflobby lobby ...)
    const val ADMIN_RELOAD = "${AdminPermissions.ADMIN}.lobby.reload"

    // Bypasses
    const val EVENT_BYPASS = "$PREFIX.event.bypass"
    const val QUEUE_BYPASS = "$PREFIX.queue.bypass"
    const val SURVIVAL_BYPASS = "$PREFIX.survival.bypass"

    /** Left-clicking the survival or event server in the navigator queues instead of teleporting. */
    const val INSTANT_JOIN = "$PREFIX.instantjoin"

    // Hotbar and movement
    const val PUSHBACK_ATTACK = "$PREFIX.pushback.attack"

    /** Gets the pushback item; also makes the player immune to other players' pushback. */
    const val PUSHBACK_ITEM = "$PREFIX.pushback.item"
    const val PLAYER_VISIBILITY_ITEM = "$PREFIX.playervisibility.item"

    /** Marks a team member for the [PLAYER_VISIBILITY_ITEM]'s "only team members" state. */
    const val PLAYER_VISIBILITY_TEAM = "$PREFIX.playervisibility.team"
    const val ELYTRA_BOOST = "$PREFIX.elytraboost"
}
