package dev.slne.surf.lobby.core.common.cosmetic.rpc

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.Outfit
import kotlinx.serialization.Serializable

/**
 * Result of [CosmeticRpcService.saveOutfit]. Every variant except [Saved] stored nothing. The
 * checks are shared with the lobby: [validateOutfit][dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules.validateOutfit].
 */
@Serializable
sealed interface OutfitSaveResult {
    /** The outfit was stored (created or replaced at its position). */
    @Serializable
    data class Saved(val outfit: Outfit) : OutfitSaveResult

    /** [position] is not in `0 until maxOutfits`, or `maxOutfits` exceeds the hard limit of 9. */
    @Serializable
    data class PositionOutOfRange(val position: Int, val maxOutfits: Int) : OutfitSaveResult

    /** The name is blank, longer than 24 characters or contains control characters or `§`. */
    @Serializable
    data class InvalidName(val name: String) : OutfitSaveResult

    /** Two items use [slot]. */
    @Serializable
    data class DuplicateSlot(val slot: CosmeticSlot) : OutfitSaveResult

    /** An item uses [slot], which cannot be equipped ([CosmeticSlot.EMOTE]). */
    @Serializable
    data class NotEquippable(val slot: CosmeticSlot) : OutfitSaveResult

    @Serializable
    data class UnknownCosmetic(val cosmeticId: String) : OutfitSaveResult

    /** The item's cosmetic belongs to [actualSlot], not to the item's [slot]. */
    @Serializable
    data class WrongSlot(val cosmeticId: String, val slot: CosmeticSlot, val actualSlot: CosmeticSlot) : OutfitSaveResult
}
