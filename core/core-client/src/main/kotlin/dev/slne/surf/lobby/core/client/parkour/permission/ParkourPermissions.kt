package dev.slne.surf.lobby.core.client.parkour.permission

import dev.slne.surf.lobby.core.client.command.AdminPermissions

/**
 * Every permission node of the parkour feature.
 *
 * See docs/command-conventions.md for the scheme and the mapping from the old surf-parkour nodes.
 */
object ParkourPermissions {
    private const val COMMAND = "surf.lobby.command.parkour"
    private const val ADMIN = "${AdminPermissions.ADMIN}.parkour"

    // Player commands (/parkour ...)
    const val COMMAND_PARKOUR = COMMAND
    const val COMMAND_PLAY = "$COMMAND.play"
    const val COMMAND_LIST = "$COMMAND.list"
    const val COMMAND_STATS = "$COMMAND.stats"

    // Admin actions (/surflobby parkour ...)
    const val ADMIN_CREATE = "$ADMIN.create"
    const val ADMIN_RELOAD = "$ADMIN.reload"
    const val ADMIN_LIST = "$ADMIN.list"
}
