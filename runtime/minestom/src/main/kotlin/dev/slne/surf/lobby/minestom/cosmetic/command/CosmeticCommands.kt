package dev.slne.surf.lobby.minestom.cosmetic.command

import dev.slne.surf.api.minestom.command.dsl.commandAPICommand
import dev.slne.surf.api.minestom.command.dsl.playerExecutor
import dev.slne.surf.api.minestom.command.dsl.stringArgument
import dev.slne.surf.api.minestom.command.suggestion.ArgumentSuggestions
import dev.slne.surf.api.minestom.coroutine.minestomScope
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticLifecycle
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.cosmetic.permission.CosmeticPermissions
import dev.slne.surf.lobby.core.client.cosmetic.service.ActionCheck
import dev.slne.surf.lobby.core.client.cosmetic.service.CosmeticActions
import dev.slne.surf.lobby.core.client.cosmetic.service.CosmeticGrantService
import dev.slne.surf.lobby.core.client.cosmetic.service.TrophyCheck
import dev.slne.surf.lobby.minestom.command.MinestomAdminAction
import dev.slne.surf.lobby.minestom.command.anyExecutorSuspend
import dev.slne.surf.lobby.minestom.command.playerExecutorSuspend
import dev.slne.surf.lobby.minestom.cosmetic.menu.CosmeticMenus
import dev.slne.surf.lobby.minestom.cosmetic.render.CosmeticRendering
import kotlinx.coroutines.launch
import net.kyori.adventure.text.Component
import net.minestom.server.entity.Player

/** `/wardrobe` (`/garderobe`): opens the wardrobe. */
fun wardrobeCommand() = commandAPICommand("wardrobe") {
    withAliases("garderobe")
    withPermission(CosmeticPermissions.COMMAND_WARDROBE)
    playerExecutor { player, _ -> CosmeticMenus.openWardrobe(player) }
}

/** `/trophies [spieler]`: shows the own trophies or those of another player. */
fun trophiesCommand() = commandAPICommand("trophies") {
    withPermission(CosmeticPermissions.COMMAND_TROPHIES)
    targetArgument("spieler", optional = true)

    playerExecutorSuspend { player, args ->
        val target = args.target(player, "spieler") ?: CommandTarget(player.uuid, player.username)
        minestomScope.launch { CosmeticMenus.openTrophies(player, target.uuid, target.name) }
    }
}

/** `/emote <name>`: plays an emote the player may use. */
fun emoteCommand() = commandAPICommand("emote") {
    withPermission(CosmeticPermissions.COMMAND_EMOTE)
    stringArgument("name") {
        replaceSuggestions(ArgumentSuggestions.stringCollection { info ->
            val player = info.sender as? Player ?: return@stringCollection emptyList()
            CosmeticActions.usableEmotes(player.uuid).map { it.id }
        })
    }

    playerExecutor { player, args -> playEmote(player, args.get<String>("name")) }
}

/** Plays the emote [input] (id or name) for [player] if the checks pass; used by `/emote` and the emote wheel. */
fun playEmote(player: Player, input: String) {
    when (val check = CosmeticActions.tryPlayEmote(player.uuid, input)) {
        is ActionCheck.Ready -> {
            if (!CosmeticRendering.renderer.playEmote(player, check.cosmetic)) {
                player.sendMessage(CosmeticMessages.error("Emotes sind gerade nicht verfügbar."))
            }
        }

        else -> check.message()?.let(player::sendMessage)
    }
}

/** The actions of `/surflobby cosmetic`. */
fun cosmeticAdminActions() = listOf(
    MinestomAdminAction(
        "grant",
        CosmeticPermissions.ADMIN_COSMETIC_GRANT,
        "Schaltet einem Spieler einen Gegenstand (oder eine Variante) frei",
        "<spieler> <cosmetic> [variante]",
    ) {
        targetArgument("spieler")
        cosmeticIdArgument("cosmetic")
        variantKeyArgument("variante", "cosmetic")

        anyExecutorSuspend { sender, args ->
            val target = args.target(sender, "spieler") ?: return@anyExecutorSuspend
            val cosmeticId = args.get<String>("cosmetic")
            val variantKey = args.getOptional<String>("variante")
            val result = CosmeticGrantService.grant(target.uuid, cosmeticId, variantKey)
            sender.sendMessage(CosmeticMessages.grantResult(result, target.name, displayName(cosmeticId, variantKey)))
        }
    },

    MinestomAdminAction(
        "revoke",
        CosmeticPermissions.ADMIN_COSMETIC_REVOKE,
        "Nimmt einem Spieler einen Gegenstand (oder eine Variante) weg",
        "<spieler> <cosmetic> [variante]",
    ) {
        targetArgument("spieler")
        cosmeticIdArgument("cosmetic")
        variantKeyArgument("variante", "cosmetic")

        anyExecutorSuspend { sender, args ->
            val target = args.target(sender, "spieler") ?: return@anyExecutorSuspend
            val cosmeticId = args.get<String>("cosmetic")
            val variantKey = args.getOptional<String>("variante")
            val removed = CosmeticGrantService.revoke(target.uuid, cosmeticId, variantKey)
            sender.sendMessage(CosmeticMessages.revokeResult(removed, target.name, displayName(cosmeticId, variantKey)))
        }
    },

    MinestomAdminAction(
        "reload",
        CosmeticPermissions.ADMIN_COSMETIC_RELOAD,
        "Lädt den Katalog (oder einen Eintrag) auf allen Lobby-Servern neu",
        "[cosmetic]",
    ) {
        stringArgument("cosmetic", optional = true) {
            replaceSuggestions(ArgumentSuggestions.stringCollection { CosmeticCatalog.all.map { it.id } })
        }

        anyExecutorSuspend { sender, args ->
            val cosmeticId = args.getOptional<String>("cosmetic")
            val servers = CosmeticLifecycle.requestCatalogReload(cosmeticId)
            sender.sendMessage(
                if (servers == null) CosmeticMessages.catalogReloadedLocally(cosmeticId)
                else CosmeticMessages.catalogReloadRequested(cosmeticId, servers)
            )
        }
    },
)

/** The actions of `/surflobby trophy`. */
fun trophyAdminActions() = listOf(
    MinestomAdminAction(
        "give",
        CosmeticPermissions.ADMIN_TROPHY_GIVE,
        "Gibt einem Spieler eine Trophäe",
        "<spieler> <trophäe>",
    ) {
        targetArgument("spieler")
        cosmeticIdArgument("trophy", CosmeticSlot.TROPHY)

        anyExecutorSuspend { sender, args ->
            val target = args.target(sender, "spieler") ?: return@anyExecutorSuspend
            val trophyId = args.get<String>("trophy")
            if (!checkTrophy(trophyId, sender::sendMessage)) return@anyExecutorSuspend

            val result = CosmeticGrantService.grant(target.uuid, trophyId, requiredSlot = CosmeticSlot.TROPHY)
            sender.sendMessage(CosmeticMessages.grantResult(result, target.name, displayName(trophyId, null)))
        }
    },

    MinestomAdminAction(
        "take",
        CosmeticPermissions.ADMIN_TROPHY_TAKE,
        "Nimmt einem Spieler eine Trophäe weg",
        "<spieler> <trophäe>",
    ) {
        targetArgument("spieler")
        cosmeticIdArgument("trophy", CosmeticSlot.TROPHY)

        anyExecutorSuspend { sender, args ->
            val target = args.target(sender, "spieler") ?: return@anyExecutorSuspend
            val trophyId = args.get<String>("trophy")
            if (!checkTrophy(trophyId, sender::sendMessage)) return@anyExecutorSuspend

            val removed = CosmeticGrantService.revoke(target.uuid, trophyId, requiredSlot = CosmeticSlot.TROPHY)
            sender.sendMessage(CosmeticMessages.revokeResult(removed, target.name, displayName(trophyId, null)))
        }
    },
)

/**
 * Accepts only trophies of this server's catalog ([CosmeticGrantService.trophyCheck]); the
 * microservice checks the slot again against its own catalog.
 */
private fun checkTrophy(cosmeticId: String, send: (Component) -> Unit): Boolean =
    when (CosmeticGrantService.trophyCheck(CosmeticCatalog[cosmeticId])) {
        TrophyCheck.TROPHY -> true
        TrophyCheck.UNKNOWN -> {
            send(
                if (CosmeticCatalog.isLoaded) CosmeticMessages.unknownCosmetic(cosmeticId)
                else CosmeticMessages.error(CosmeticMessages.CATALOG_NOT_LOADED)
            )
            false
        }

        TrophyCheck.NOT_A_TROPHY -> {
            send(CosmeticMessages.notATrophy(cosmeticId))
            false
        }
    }

private fun displayName(cosmeticId: String, variantKey: String?): String {
    val cosmetic = CosmeticCatalog[cosmeticId] ?: return if (variantKey == null) cosmeticId else "$cosmeticId ($variantKey)"
    val variant = variantKey?.let(cosmetic::variant)
    return if (variantKey != null && variant == null) "${cosmetic.name} ($variantKey)" else CosmeticMessages.displayName(cosmetic, variant)
}
