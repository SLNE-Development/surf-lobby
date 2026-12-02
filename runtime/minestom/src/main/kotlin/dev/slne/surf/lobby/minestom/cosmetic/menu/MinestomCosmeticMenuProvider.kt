package dev.slne.surf.lobby.minestom.cosmetic.menu

import dev.slne.surf.api.minestom.inventory.framework.register
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.listener.CosmeticListeners
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.i18n.translate
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.service.CosmeticGrantService
import net.minestom.server.entity.Player
import java.util.*

/**
 * The wardrobe menus (spec 7.8, GUI canvas): main menu, categories, variants, outfits, trophies
 * and the emote wheel as inventory views; purchase, colour, pet, effect and outfit dialogs.
 * Open menus follow changes live ([MenuRefreshListener]).
 */
object MinestomCosmeticMenuProvider : CosmeticMenuProvider {

    override fun onLoad() {
        WardrobeView.register()
        CategoryView.register()
        VariantsView.register()
        OutfitsView.register()
        TrophiesView.register()
        EmoteWheelView.register()
    }

    override fun onEnable() {
        CosmeticListeners.register(MenuRefreshListener)
    }

    override fun onDisable() {
        CosmeticListeners.unregister(MenuRefreshListener)
        OpenMenus.clear()
    }

    /** Whether the catalog and the player's data are loaded; tells the player otherwise. */
    private fun ready(player: Player): Boolean {
        if (CosmeticCatalog.isLoaded && CosmeticPlayerCache.isCached(player.uuid)) return true
        player.sendMessage(player.translate(CosmeticMessages.CATALOG_NOT_LOADED))
        return false
    }

    override fun openWardrobe(player: Player) {
        onMain { if (ready(player)) WardrobeView.show(player, WardrobeData) }
    }

    override fun openEmotes(player: Player) {
        onMain { if (ready(player)) EmoteWheelView.show(player, EmoteData()) }
    }

    override fun openPetSettings(player: Player) {
        onMain {
            if (!ready(player)) return@onMain
            val pet = CosmeticPlayerCache[player.uuid]?.equippedId(CosmeticSlot.PET)?.let { CosmeticCatalog[it] }
            if (pet == null) openWardrobe(player) else PetDialog.open(player, pet, back = { it.closeInventory() })
        }
    }

    override fun openTrophies(viewer: Player, targetUuid: UUID, targetName: String) {
        if (!CosmeticCatalog.isLoaded) {
            viewer.sendMessage(viewer.translate(CosmeticMessages.CATALOG_NOT_LOADED))
            return
        }
        viewer.launchAction {
            val trophies = CosmeticGrantService.trophies(targetUuid)
            TrophiesView.show(viewer, TrophiesData(targetUuid, targetName, targetUuid == viewer.uuid, trophies))
        }
    }
}
