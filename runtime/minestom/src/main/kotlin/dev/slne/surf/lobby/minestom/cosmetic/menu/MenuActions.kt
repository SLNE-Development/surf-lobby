package dev.slne.surf.lobby.minestom.cosmetic.menu

import dev.slne.surf.lobby.core.client.cosmetic.catalog.displayName
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.api.cosmetic.result.EquipResult
import dev.slne.surf.lobby.core.client.cosmetic.menu.CosmeticMenuTexts
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.service.CosmeticEquipService
import dev.slne.surf.lobby.core.client.i18n.languageOf
import net.minestom.server.entity.Player

/**
 * The equip actions of the menus. They run in the background; the menus are refreshed by
 * [MenuRefreshListener] once the change is stored.
 */
internal object MenuActions {

    fun equip(player: Player, cosmetic: Cosmetic) {
        player.launchAction { equipNow(player, cosmetic) }
    }

    fun unequip(player: Player, slot: CosmeticSlot) {
        player.launchAction {
            val result = CosmeticEquipService.unequip(player.uuid, slot)
            if (result !is EquipResult.Unequipped) {
                CosmeticMessages.equipFailure(player, result, CosmeticMenuTexts.slotName(languageOf(player.uuid), slot))?.let(player::sendMessage)
                player.playFailure()
            }
        }
    }

    /**
     * Selects [variant] (`null`: the base) of [cosmetic]. The chosen colour is kept when the new
     * selection is tintable.
     */
    fun selectVariant(player: Player, cosmetic: Cosmetic, variant: CosmeticVariant?) {
        player.launchAction { selectNow(player, cosmetic, variant) }
    }

    /** Equips [cosmetic] and reports a rejection; returns whether it is equipped. */
    suspend fun equipNow(player: Player, cosmetic: Cosmetic): Boolean {
        val result = CosmeticEquipService.equip(player.uuid, cosmetic.id)
        val failure = CosmeticMessages.equipFailure(player, result, cosmetic.displayName(player.menuLanguage)) ?: return true
        player.sendMessage(failure)
        player.playFailure()
        return false
    }

    /** Selects [variant] and reports a rejection; returns whether it was stored. */
    suspend fun selectNow(player: Player, cosmetic: Cosmetic, variant: CosmeticVariant?): Boolean {
        val style = CosmeticPlayerCache[player.uuid]?.style(cosmetic.id)
        val tintable = variant?.tintable ?: cosmetic.tintable
        val color: CosmeticColor? = if (tintable) style?.color else null
        val result = CosmeticEquipService.saveStyle(player.uuid, cosmetic.id, variant?.key, color)
        val failure = CosmeticMessages.styleFailure(player, result) ?: return true
        player.sendMessage(failure)
        player.playFailure()
        return false
    }
}
