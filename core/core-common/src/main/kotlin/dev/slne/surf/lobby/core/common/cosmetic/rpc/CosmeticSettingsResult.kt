package dev.slne.surf.lobby.core.common.cosmetic.rpc

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import kotlinx.serialization.Serializable

/**
 * Result of [CosmeticRpcService.savePetSettings] and [CosmeticRpcService.saveEffectSettings].
 * Every variant except [Saved] stored nothing.
 */
@Serializable
sealed interface CosmeticSettingsResult {
    @Serializable
    data object Saved : CosmeticSettingsResult

    @Serializable
    data class UnknownCosmetic(val cosmeticId: String) : CosmeticSettingsResult

    /** The cosmetic is not a pet (pet settings) or not an effect (effect settings). */
    @Serializable
    data class WrongSlot(val cosmeticId: String, val actualSlot: CosmeticSlot) : CosmeticSettingsResult

    @Serializable
    data class NotOwned(val cosmeticId: String) : CosmeticSettingsResult

    /** The pet name is blank, longer than 16 characters or contains control characters or `§`. */
    @Serializable
    data class InvalidName(val name: String) : CosmeticSettingsResult

    /** `baby = true` for a pet without [dev.slne.surf.lobby.api.cosmetic.model.PetDetails.canBeBaby]. */
    @Serializable
    data class BabyNotSupported(val cosmeticId: String) : CosmeticSettingsResult
}
