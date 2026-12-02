package dev.slne.surf.lobby.minestom.cosmetic

import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticLifecycle
import dev.slne.surf.lobby.core.client.cosmetic.listener.CosmeticListeners
import dev.slne.surf.lobby.core.client.lobby.hook.LobbyHooks
import dev.slne.surf.lobby.core.client.lobby.hook.WardrobeHook
import dev.slne.surf.lobby.minestom.MinestomLobbyFeature
import dev.slne.surf.lobby.minestom.cosmetic.command.cosmeticAdminActions
import dev.slne.surf.lobby.minestom.cosmetic.command.emoteCommand
import dev.slne.surf.lobby.minestom.cosmetic.command.trophiesCommand
import dev.slne.surf.lobby.minestom.cosmetic.command.trophyAdminActions
import dev.slne.surf.lobby.minestom.cosmetic.command.wardrobeCommand
import dev.slne.surf.lobby.minestom.cosmetic.menu.CosmeticMenuProvider
import dev.slne.surf.lobby.minestom.cosmetic.menu.CosmeticMenus
import dev.slne.surf.lobby.minestom.cosmetic.render.CosmeticRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.CosmeticRendering
import net.minestom.server.entity.Player
import java.util.*

/**
 * Cosmetics ("Garderobe") including trophies: catalog, player data, purchases, outfits, playtime
 * unlocks, `/wardrobe`, `/trophies`, `/emote` and `/surflobby cosmetic …`.
 *
 * The visible part is provided by two extension points, set in [onLoad]:
 * - [CosmeticRendering.renderer] ([CosmeticRenderer]): everything shown in the world,
 * - [CosmeticMenus.provider] ([CosmeticMenuProvider]): the wardrobe, trophies and emote menus.
 */
object CosmeticMinestomFeature : MinestomLobbyFeature {
    override val id = "cosmetic"

    /** The lobby's hotbar item and navigator button open the wardrobe through this hook. */
    private object Wardrobe : WardrobeHook {
        override fun openWardrobe(playerUuid: UUID) {
            ConnectionManager.getOnlinePlayerByUuid(playerUuid)?.let(CosmeticMenus::openWardrobe)
        }
    }

    override suspend fun onLoad() {
        // ---------------------------------------------------------------------------------
        // EXTENSION POINTS: each implementation replaces exactly one of these two lines.
        CosmeticRendering.renderer = dev.slne.surf.lobby.minestom.cosmetic.render.MinestomCosmeticRenderer // rendering: set the CosmeticRenderer here
        CosmeticMenus.provider = CosmeticMenuProvider.UNAVAILABLE // menus: set the CosmeticMenuProvider here
        // ---------------------------------------------------------------------------------

        CosmeticRendering.renderer.onLoad()
        CosmeticMenus.provider.onLoad()

        LobbyHooks.wardrobe = Wardrobe
    }

    override suspend fun onEnable() {
        CosmeticListeners.register(CosmeticRenderBridge)
        CosmeticLifecycle.enable()

        wardrobeCommand()
        trophiesCommand()
        emoteCommand()

        CosmeticRendering.renderer.onEnable()
        CosmeticMenus.provider.onEnable()
    }

    override suspend fun onDisable() {
        CosmeticMenus.provider.onDisable()
        CosmeticRendering.renderer.onDisable()

        CosmeticLifecycle.disable()
        CosmeticListeners.unregister(CosmeticRenderBridge)

        if (LobbyHooks.wardrobe === Wardrobe) {
            LobbyHooks.wardrobe = null
        }
    }

    override fun onPlayerJoin(player: Player) {
        CosmeticLifecycle.onJoin(player.uuid)
    }

    override fun onPlayerQuit(player: Player) {
        try {
            CosmeticRendering.renderer.onPlayerQuit(player)
        } finally {
            CosmeticLifecycle.onQuit(player.uuid)
        }
    }

    override fun adminActions() = cosmeticAdminActions()
}

/** Only contributes `/surflobby trophy give|take`; trophies are cosmetics of slot TROPHY. */
object TrophyMinestomFeature : MinestomLobbyFeature {
    override val id = "trophy"

    override fun adminActions() = trophyAdminActions()
}
