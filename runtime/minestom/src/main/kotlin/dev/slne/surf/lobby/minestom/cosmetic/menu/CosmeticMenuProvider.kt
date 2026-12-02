package dev.slne.surf.lobby.minestom.cosmetic.menu

import dev.slne.surf.lobby.core.client.cosmetic.CosmeticLifecycle
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.i18n.translate
import net.minestom.server.entity.Player
import java.util.*

/**
 * EXTENSION POINT for the menus of the cosmetic feature (spec 7.8): the wardrobe with its
 * categories, variants, purchase/colour/pet/effect dialogs and outfits, the trophies of a player
 * and the emote wheel.
 *
 * Set with [CosmeticMenus.provider] (one line in `CosmeticMinestomFeature.onLoad`). Until then
 * every entry point tells the player that the wardrobe is not available.
 *
 * The hotbar item, the navigator button, `/wardrobe` and `SurfCosmeticApi.openWardrobe` all end in
 * [CosmeticMenus.openWardrobe]; `/trophies [spieler]` ends in [CosmeticMenus.openTrophies].
 * Calls arrive on the thread of the click or command; open views on the main thread.
 */
interface CosmeticMenuProvider {

    /** The feature loads; register the views here (the view frame initialises them before enable). */
    fun onLoad() = Unit

    fun onEnable() = Unit

    fun onDisable() = Unit

    /** Opens the wardrobe's main menu for [player]. */
    fun openWardrobe(player: Player)

    /** Shows [viewer] the trophies of the player [targetUuid] ([targetName]), possibly themselves. */
    fun openTrophies(viewer: Player, targetUuid: UUID, targetName: String)

    /** Opens the emote wheel for [player]. */
    fun openEmotes(player: Player) = openWardrobe(player)

    /** Opens the settings of the equipped pet of [player] (Shift + right click on the own pet). */
    fun openPetSettings(player: Player) = openWardrobe(player)

    companion object {
        /** No menus yet: tells the player the wardrobe is not available. */
        val UNAVAILABLE: CosmeticMenuProvider = object : CosmeticMenuProvider {
            override fun openWardrobe(player: Player) {
                player.sendMessage(player.translate(CosmeticMessages.WARDROBE_UNAVAILABLE))
            }

            override fun openTrophies(viewer: Player, targetUuid: UUID, targetName: String) {
                viewer.sendMessage(viewer.translate(CosmeticMessages.TROPHIES_UNAVAILABLE))
            }
        }
    }
}

/** Holds the active [CosmeticMenuProvider]; the entry points every caller uses. */
object CosmeticMenus {
    @Volatile
    var provider: CosmeticMenuProvider = CosmeticMenuProvider.UNAVAILABLE

    /**
     * Opens the wardrobe. Also re-checks what the player wears and claims playtime unlocks in the
     * background ([CosmeticLifecycle.onWardrobeOpen]), so the provider does not have to.
     */
    fun openWardrobe(player: Player) {
        CosmeticLifecycle.onWardrobeOpen(player.uuid)
        provider.openWardrobe(player)
    }

    fun openTrophies(viewer: Player, targetUuid: UUID, targetName: String) =
        provider.openTrophies(viewer, targetUuid, targetName)

    fun openEmotes(player: Player) = provider.openEmotes(player)

    fun openPetSettings(player: Player) = provider.openPetSettings(player)
}
