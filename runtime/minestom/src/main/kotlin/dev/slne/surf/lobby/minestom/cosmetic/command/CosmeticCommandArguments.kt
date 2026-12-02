package dev.slne.surf.lobby.minestom.cosmetic.command

import dev.slne.surf.api.minestom.command.CommandAPICommand
import dev.slne.surf.api.minestom.command.dsl.stringArgument
import dev.slne.surf.api.minestom.command.suggestion.ArgumentSuggestions
import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.core.api.common.SurfCoreApi
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.command.CommandMessages
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.minestom.command.failCommand
import java.util.*

/** A player addressed by name in a command, possibly offline. */
data class CommandTarget(val uuid: UUID, val name: String)

/**
 * Resolves [name]: a player on this server, then one online in the network, then a known offline
 * player. Fails the command with [CommandMessages.PLAYER_NOT_FOUND] otherwise.
 */
suspend fun resolveTarget(name: String): CommandTarget {
    ConnectionManager.onlinePlayers.firstOrNull { it.username.equals(name, ignoreCase = true) }
        ?.let { return CommandTarget(it.uuid, it.username) }
    val player = SurfCoreApi.getPlayer(name) ?: SurfCoreApi.getOfflinePlayer(name)
        ?: failCommand(CommandMessages.PLAYER_NOT_FOUND)
    return CommandTarget(player.uuid, player.lastKnownName ?: name)
}

/** `<spieler>`: a player name, suggesting the players online in the network. */
fun CommandAPICommand.targetArgument(nodeName: String, optional: Boolean = false): CommandAPICommand =
    stringArgument(nodeName, optional) {
        replaceSuggestions(ArgumentSuggestions.stringCollection {
            SurfCoreApi.getOnlinePlayers().mapNotNull { it.lastKnownName }
        })
    }

/** `<cosmetic>`: a cosmetic id (also unknown ones), suggesting the catalog entries of [slot] (all if `null`). */
fun CommandAPICommand.cosmeticIdArgument(nodeName: String, slot: CosmeticSlot? = null): CommandAPICommand =
    stringArgument(nodeName) {
        replaceSuggestions(ArgumentSuggestions.stringCollection {
            (if (slot == null) CosmeticCatalog.all else CosmeticCatalog.bySlot(slot)).map { it.id }
        })
    }

/** `[variante]`: a variant key of the cosmetic given in [cosmeticNode]. */
fun CommandAPICommand.variantKeyArgument(nodeName: String, cosmeticNode: String): CommandAPICommand =
    stringArgument(nodeName, optional = true) {
        replaceSuggestions(ArgumentSuggestions.stringCollection { info ->
            info.previousArgs.getRaw(cosmeticNode)?.let { CosmeticCatalog[it] }?.variants?.map { it.key }.orEmpty()
        })
    }
