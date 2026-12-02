package dev.slne.surf.lobby.minestom.cosmetic

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.api.minestom.coroutine.minestomScope
import dev.slne.surf.api.minestom.extension.ConnectionManager
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.access.CosmeticAccess
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CatalogChange
import dev.slne.surf.lobby.core.client.cosmetic.listener.CosmeticChangeListener
import dev.slne.surf.lobby.minestom.cosmetic.render.CosmeticRenderer
import dev.slne.surf.lobby.minestom.cosmetic.render.CosmeticRendering
import kotlinx.coroutines.launch
import net.minestom.server.entity.Player
import java.util.*

private val log = logger()

/**
 * Forwards the changes of core-client ([CosmeticChangeListener]) to the active
 * [CosmeticRenderer] on the main thread, with the Minestom [Player].
 */
object CosmeticRenderBridge : CosmeticChangeListener {

    private inline fun onMain(crossinline action: (CosmeticRenderer) -> Unit) {
        minestomScope.launch {
            try {
                action(CosmeticRendering.renderer)
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("The cosmetic renderer failed")
            }
        }
    }

    private inline fun forPlayer(playerUuid: UUID, crossinline action: (CosmeticRenderer, Player) -> Unit) = onMain { renderer ->
        val player = ConnectionManager.getOnlinePlayerByUuid(playerUuid) ?: return@onMain
        action(renderer, player)
    }

    override fun onPlayerLoaded(playerUuid: UUID) = forPlayer(playerUuid) { renderer, player ->
        renderer.onPlayerJoin(player)
    }

    override fun onEquipChanged(playerUuid: UUID, slot: CosmeticSlot, previousCosmeticId: String?, cosmeticId: String?) =
        forPlayer(playerUuid) { renderer, player ->
            renderer.onEquipChanged(player, slot, previousCosmeticId, CosmeticAccess.resolveEquipped(playerUuid, slot))
        }

    override fun onStyleChanged(playerUuid: UUID, cosmeticId: String) = forPlayer(playerUuid) { renderer, player ->
        renderer.onStyleChanged(player, cosmeticId)
    }

    override fun onPetSettingsChanged(playerUuid: UUID, cosmeticId: String) = forPlayer(playerUuid) { renderer, player ->
        renderer.onPetSettingsChanged(player, cosmeticId)
    }

    override fun onEffectSettingsChanged(playerUuid: UUID, cosmeticId: String) = forPlayer(playerUuid) { renderer, player ->
        renderer.onEffectSettingsChanged(player, cosmeticId)
    }

    override fun onCatalogChanged(change: CatalogChange) = onMain { it.onCatalogChanged(change) }
}
