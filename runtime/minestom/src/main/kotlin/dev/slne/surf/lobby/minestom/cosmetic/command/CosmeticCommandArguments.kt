package dev.slne.surf.lobby.minestom.cosmetic.command

import dev.slne.surf.api.minestom.command.CommandAPICommand
import dev.slne.surf.api.minestom.command.dsl.stringArgument
import dev.slne.surf.api.minestom.command.executor.CommandArguments
import dev.slne.surf.api.minestom.command.suggestion.ArgumentSuggestions
import dev.slne.surf.core.api.minestom.command.argument.OfflinePlayerArgument
import dev.slne.surf.core.api.minestom.command.argument.offlinePlayerArgument
import dev.slne.surf.core.api.player.SurfPlayer
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.command.CommandMessages
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.minestom.command.failCommand
import kotlinx.coroutines.Deferred
import java.util.*
import net.kyori.adventure.audience.Audience

/** A player addressed by name in a command, possibly offline. */
data class CommandTarget(val uuid: UUID, val name: String)

/**
 * `<spieler>`: any known player, online or offline, through surf-core's [OfflinePlayerArgument]
 * (suggests the online players the sender may see, vanished players only like offline ones).
 * Read it with [target].
 */
fun CommandAPICommand.targetArgument(nodeName: String, optional: Boolean = false): CommandAPICommand =
    offlinePlayerArgument(nodeName, optional)

/**
 * The player given in the [targetArgument] [nodeName], `null` if that optional argument is
 * missing. Fails the command for [sender] with [CommandMessages.PLAYER_NOT_FOUND] for an unknown name.
 */
suspend fun CommandArguments.target(sender: Audience, nodeName: String): CommandTarget? {
    val player = getOptional<Deferred<SurfPlayer?>>(nodeName)?.await()
        ?: if (getRaw(nodeName) == null) return null else failCommand(sender, CommandMessages.PLAYER_NOT_FOUND)
    val name = player.name ?: player.lastKnownName() ?: getRaw(nodeName) ?: player.uuid.toString()
    return CommandTarget(player.uuid, name)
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
