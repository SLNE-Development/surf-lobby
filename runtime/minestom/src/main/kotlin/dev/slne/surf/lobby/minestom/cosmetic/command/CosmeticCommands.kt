package dev.slne.surf.lobby.minestom.cosmetic.command

import dev.slne.surf.lobby.core.client.i18n.language
import dev.slne.surf.lobby.core.client.cosmetic.catalog.displayName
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
import dev.slne.surf.lobby.core.client.i18n.translate
import net.kyori.adventure.audience.Audience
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
                player.sendMessage(player.translate(CosmeticMessages.EMOTES_UNAVAILABLE))
            }
        }

        else -> check.message(player)?.let(player::sendMessage)
    }
}

/** The actions of `/surflobby cosmetic`. */
fun cosmeticAdminActions() = listOf(
    MinestomAdminAction(
        "grant",
        CosmeticPermissions.ADMIN_COSMETIC_GRANT,
        "cosmetic.admin.help.grant",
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
            sender.sendMessage(CosmeticMessages.grantResult(sender, result, target.name, displayName(sender.language(), cosmeticId, variantKey)))
        }
    },

    MinestomAdminAction(
        "revoke",
        CosmeticPermissions.ADMIN_COSMETIC_REVOKE,
        "cosmetic.admin.help.revoke",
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
            sender.sendMessage(CosmeticMessages.revokeResult(sender, removed, target.name, displayName(sender.language(), cosmeticId, variantKey)))
        }
    },

    MinestomAdminAction(
        "reload",
        CosmeticPermissions.ADMIN_COSMETIC_RELOAD,
        "cosmetic.admin.help.reload",
        "[cosmetic]",
    ) {
        stringArgument("cosmetic", optional = true) {
            replaceSuggestions(ArgumentSuggestions.stringCollection { CosmeticCatalog.all.map { it.id } })
        }

        anyExecutorSuspend { sender, args ->
            val cosmeticId = args.getOptional<String>("cosmetic")
            val servers = CosmeticLifecycle.requestCatalogReload(cosmeticId)
            sender.sendMessage(
                if (servers == null) CosmeticMessages.catalogReloadedLocally(sender, cosmeticId)
                else CosmeticMessages.catalogReloadRequested(sender, cosmeticId, servers)
            )
        }
    },
)

/** The actions of `/surflobby trophy`. */
fun trophyAdminActions() = listOf(
    MinestomAdminAction(
        "give",
        CosmeticPermissions.ADMIN_TROPHY_GIVE,
        "cosmetic.admin.help.trophy-give",
        "<spieler> <trophäe>",
    ) {
        targetArgument("spieler")
        cosmeticIdArgument("trophy", CosmeticSlot.TROPHY)

        anyExecutorSuspend { sender, args ->
            val target = args.target(sender, "spieler") ?: return@anyExecutorSuspend
            val trophyId = args.get<String>("trophy")
            if (!checkTrophy(trophyId, sender)) return@anyExecutorSuspend

            val result = CosmeticGrantService.grant(target.uuid, trophyId, requiredSlot = CosmeticSlot.TROPHY)
            sender.sendMessage(CosmeticMessages.grantResult(sender, result, target.name, displayName(sender.language(), trophyId, null)))
        }
    },

    MinestomAdminAction(
        "take",
        CosmeticPermissions.ADMIN_TROPHY_TAKE,
        "cosmetic.admin.help.trophy-take",
        "<spieler> <trophäe>",
    ) {
        targetArgument("spieler")
        cosmeticIdArgument("trophy", CosmeticSlot.TROPHY)

        anyExecutorSuspend { sender, args ->
            val target = args.target(sender, "spieler") ?: return@anyExecutorSuspend
            val trophyId = args.get<String>("trophy")
            if (!checkTrophy(trophyId, sender)) return@anyExecutorSuspend

            val removed = CosmeticGrantService.revoke(target.uuid, trophyId, requiredSlot = CosmeticSlot.TROPHY)
            sender.sendMessage(CosmeticMessages.revokeResult(sender, removed, target.name, displayName(sender.language(), trophyId, null)))
        }
    },
)

/**
 * Accepts only trophies of this server's catalog ([CosmeticGrantService.trophyCheck]); the
 * microservice checks the slot again against its own catalog.
 */
private fun checkTrophy(cosmeticId: String, sender: Audience): Boolean =
    when (CosmeticGrantService.trophyCheck(CosmeticCatalog[cosmeticId])) {
        TrophyCheck.TROPHY -> true
        TrophyCheck.UNKNOWN -> {
            sender.sendMessage(
                if (CosmeticCatalog.isLoaded) CosmeticMessages.unknownCosmetic(sender, cosmeticId)
                else sender.translate(CosmeticMessages.CATALOG_NOT_LOADED)
            )
            false
        }

        TrophyCheck.NOT_A_TROPHY -> {
            sender.sendMessage(CosmeticMessages.notATrophy(sender, cosmeticId))
            false
        }
    }

private fun displayName(language: String, cosmeticId: String, variantKey: String?): String {
    val cosmetic = CosmeticCatalog[cosmeticId] ?: return if (variantKey == null) cosmeticId else "$cosmeticId ($variantKey)"
    val variant = variantKey?.let(cosmetic::variant)
    return if (variantKey != null && variant == null) "${cosmetic.displayName(language)} ($variantKey)" else CosmeticMessages.displayName(language, cosmetic, variant)
}
