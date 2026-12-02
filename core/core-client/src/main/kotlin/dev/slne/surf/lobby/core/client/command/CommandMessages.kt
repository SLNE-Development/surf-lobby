package dev.slne.surf.lobby.core.client.command

import dev.slne.surf.lobby.core.client.i18n.translate
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component

/**
 * The texts every command uses for the same situation, so that "unknown player", "player not
 * online", missing permissions and so on read the same in every feature: surf-core's shared
 * `common.command.*` keys (complete messages with their prefix).
 */
object CommandMessages {
    const val PLAYER_NOT_FOUND = "common.command.player-not-found"
    const val PLAYER_NOT_ONLINE = "common.command.player-not-online"
    const val NO_PERMISSION = "common.command.no-permission"
    const val PLAYERS_ONLY = "common.command.players-only"
    const val SERVICE_UNAVAILABLE = "common.command.service-unavailable"

    /** One help line for a sender who may run nothing (without prefix). */
    const val NOTHING_AVAILABLE = "lobby.help.nothing-available"

    /**
     * Reports to [receiver] that the configuration of [feature] was read from disk again, which
     * took [millis].
     */
    fun configReloaded(receiver: Audience, feature: String, millis: Long): Component =
        receiver.translate("common.command.config-reloaded", "feature" to feature, "millis" to "${millis}ms")

    /**
     * Reports to [receiver] that reading the configuration of [feature] failed, optionally with the
     * [reason]; the old configuration stays active.
     */
    fun configReloadFailed(receiver: Audience, feature: String, reason: String? = null): Component =
        if (reason == null) {
            receiver.translate("common.config.reload-failed", "feature" to feature)
        } else {
            receiver.translate("common.config.reload-failed-reason", "feature" to feature, "reason" to reason)
        }
}
