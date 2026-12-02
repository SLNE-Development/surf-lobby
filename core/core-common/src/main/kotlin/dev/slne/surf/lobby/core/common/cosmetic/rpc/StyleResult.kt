package dev.slne.surf.lobby.core.common.cosmetic.rpc

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticStyle
import kotlinx.serialization.Serializable

/** Result of [CosmeticRpcService.saveStyle]. Every variant except [Saved] stored nothing. */
@Serializable
sealed interface StyleResult {
    /** The style was stored ([style] with variant and colour `null` means the row was removed). */
    @Serializable
    data class Saved(val style: CosmeticStyle) : StyleResult

    @Serializable
    data class UnknownCosmetic(val cosmeticId: String) : StyleResult

    @Serializable
    data class UnknownVariant(val cosmeticId: String, val variantKey: String) : StyleResult

    /** The cosmetic or the variant ([variantKey] set) is disabled or unpublished. */
    @Serializable
    data class Inactive(val cosmeticId: String, val variantKey: String?) : StyleResult

    /** The player owns neither the cosmetic nor, if [variantKey] is set, that variant. */
    @Serializable
    data class NotOwned(val cosmeticId: String, val variantKey: String?) : StyleResult

    /** A colour was given but the selected entry (variant or base) is not tintable. */
    @Serializable
    data class NotTintable(val cosmeticId: String, val variantKey: String?) : StyleResult
}
