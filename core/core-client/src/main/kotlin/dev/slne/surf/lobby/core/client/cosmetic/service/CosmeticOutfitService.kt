package dev.slne.surf.lobby.core.client.cosmetic.service

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.api.cosmetic.model.Outfit
import dev.slne.surf.lobby.api.cosmetic.model.OutfitItem
import dev.slne.surf.lobby.api.cosmetic.result.EquipResult
import dev.slne.surf.lobby.core.client.cosmetic.access.CosmeticAccess
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.listener.CosmeticListeners
import dev.slne.surf.lobby.core.client.cosmetic.permission.CosmeticPermissions
import dev.slne.surf.lobby.core.client.cosmetic.platform.CosmeticPlatform
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerState
import dev.slne.surf.lobby.core.client.cosmetic.rpc.cosmeticRpcService
import dev.slne.surf.lobby.core.common.cosmetic.rpc.OutfitSaveResult
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules
import java.util.*

/**
 * Which items of an outfit are applied: [apply] are usable now (with the variant they were saved
 * with), [skipped] are not (unknown, inactive, not unlocked, no permission, wrong slot).
 */
data class OutfitPlan(val apply: List<OutfitItem>, val skipped: List<OutfitItem>)

/** Result of [CosmeticOutfitService.apply]. */
sealed interface OutfitApplyResult {
    /** [applied] are equipped now (with their style), [skipped] were not usable. */
    data class Applied(val outfit: Outfit, val applied: List<OutfitItem>, val skipped: List<OutfitItem>) : OutfitApplyResult

    /** The player has no outfit at that position (or their data is not loaded). */
    data class UnknownOutfit(val position: Int) : OutfitApplyResult
}

/** Pure outfit logic. */
object OutfitApplication {

    /**
     * Splits the items of [outfit] into those that are usable now ([usable] for the cosmetic and,
     * if the item selects one, its variant) and those that are skipped.
     */
    fun plan(
        outfit: Outfit,
        lookup: (String) -> Cosmetic?,
        usable: (Cosmetic, CosmeticVariant?) -> Boolean,
    ): OutfitPlan {
        val apply = mutableListOf<OutfitItem>()
        val skipped = mutableListOf<OutfitItem>()
        for (item in outfit.items) {
            val cosmetic = lookup(item.cosmeticId)
            val variant = item.variantKey?.let { key -> cosmetic?.variant(key) }
            val ok = cosmetic != null && cosmetic.slot == item.slot && item.slot.equippable &&
                    (item.variantKey == null || variant != null) && usable(cosmetic, variant)
            if (ok) apply += item else skipped += item
        }
        return OutfitPlan(apply, skipped)
    }

    /** The items an outfit saved now would contain: everything equipped, with its style. */
    fun itemsOf(state: CosmeticPlayerState): List<OutfitItem> =
        state.equipped.values.filter { it.slot.equippable }.sortedBy { it.slot.ordinal }.map { equipped ->
            val style = state.style(equipped.cosmeticId)
            OutfitItem(equipped.slot, equipped.cosmeticId, style?.variantKey, style?.color)
        }
}

/**
 * The outfits of the players on this server: save what is equipped, apply (equip every usable
 * item, skip the rest), delete. 3 outfits per player, 9 with
 * [CosmeticPermissions.OUTFITS_PREMIUM].
 */
object CosmeticOutfitService {

    /** How many outfits the player may save. */
    fun maxOutfits(playerUuid: UUID): Int =
        if (CosmeticPlatform.hasPermission(playerUuid, CosmeticPermissions.OUTFITS_PREMIUM)) {
            CosmeticRules.PREMIUM_OUTFIT_LIMIT
        } else {
            CosmeticRules.DEFAULT_OUTFIT_LIMIT
        }

    /** The player's outfits ordered by position (empty while not loaded). */
    fun outfits(playerUuid: UUID): List<Outfit> = CosmeticPlayerCache[playerUuid]?.outfitList.orEmpty()

    /**
     * Saves what the player has equipped (with styles) as outfit [name] at [position], replacing
     * an outfit there.
     */
    suspend fun saveCurrent(playerUuid: UUID, position: Int, name: String): OutfitSaveResult {
        val state = CosmeticPlayerCache[playerUuid] ?: return OutfitSaveResult.PositionOutOfRange(position, 0)
        val items = OutfitApplication.itemsOf(state)
        val trimmed = name.trim()
        val max = maxOutfits(playerUuid)

        CosmeticRules.validateOutfit(position, trimmed, items, max) { CosmeticCatalog[it] }?.let { return it }

        val result = cosmeticRpcService.saveOutfit(playerUuid, position, trimmed, items, max)
        if (result is OutfitSaveResult.Saved) {
            CosmeticPlayerCache.update(playerUuid) { it.withOutfit(result.outfit) }
            CosmeticListeners.fire { it.onOutfitsChanged(playerUuid) }
        }
        return result
    }

    /** Renames [outfit] and keeps its items as they were saved. */
    suspend fun rename(playerUuid: UUID, outfit: Outfit, name: String): OutfitSaveResult {
        val trimmed = name.trim()
        val max = maxOutfits(playerUuid)

        CosmeticRules.validateOutfit(outfit.position, trimmed, outfit.items, max) { CosmeticCatalog[it] }?.let { return it }

        val result = cosmeticRpcService.saveOutfit(playerUuid, outfit.position, trimmed, outfit.items, max)
        if (result is OutfitSaveResult.Saved) {
            CosmeticPlayerCache.update(playerUuid) { it.withOutfit(result.outfit) }
            CosmeticListeners.fire { it.onOutfitsChanged(playerUuid) }
        }
        return result
    }

    /**
     * Applies the outfit at [position]: equips every usable item with the variant and colour it was
     * saved with and skips the rest; slots without an item are left alone.
     */
    suspend fun apply(playerUuid: UUID, position: Int): OutfitApplyResult {
        val state = CosmeticPlayerCache[playerUuid] ?: return OutfitApplyResult.UnknownOutfit(position)
        val outfit = state.outfits[position] ?: return OutfitApplyResult.UnknownOutfit(position)

        val plan = OutfitApplication.plan(outfit, { CosmeticCatalog[it] }) { cosmetic, variant ->
            CosmeticAccess.canUse(playerUuid, cosmetic, variant)
        }

        val applied = mutableListOf<OutfitItem>()
        val skipped = plan.skipped.toMutableList()
        for (item in plan.apply) {
            val current = CosmeticPlayerCache[playerUuid] ?: break
            if (current.equippedId(item.slot) != item.cosmeticId) {
                val result = CosmeticEquipService.equip(playerUuid, item.cosmeticId)
                if (result !is EquipResult.Equipped) {
                    skipped += item
                    continue
                }
            }
            val cosmetic = CosmeticCatalog[item.cosmeticId]
            val variant = item.variantKey?.let { cosmetic?.variant(it) }
            val tintable = variant?.tintable ?: cosmetic?.tintable ?: false
            val color = if (tintable) item.color else null
            val style = current.style(item.cosmeticId)
            if (style?.variantKey != item.variantKey || style?.color != color) {
                CosmeticEquipService.saveStyle(playerUuid, item.cosmeticId, item.variantKey, color)
            }
            applied += item
        }
        return OutfitApplyResult.Applied(outfit, applied, skipped)
    }

    /** Deletes the outfit at [position]; returns whether it existed. */
    suspend fun delete(playerUuid: UUID, position: Int): Boolean {
        val deleted = cosmeticRpcService.deleteOutfit(playerUuid, position)
        if (deleted) {
            CosmeticPlayerCache.update(playerUuid) { it.withoutOutfit(position) }
            CosmeticListeners.fire { it.onOutfitsChanged(playerUuid) }
        }
        return deleted
    }
}
