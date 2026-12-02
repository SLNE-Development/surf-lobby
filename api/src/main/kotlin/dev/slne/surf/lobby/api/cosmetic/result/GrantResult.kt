package dev.slne.surf.lobby.api.cosmetic.result

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticUnlock
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import kotlinx.serialization.Serializable

/** Result of granting a cosmetic or a variant to a player. Granting is idempotent. */
@Serializable
sealed interface GrantResult {
    /** The unlock was stored. */
    @Serializable
    data class Granted(val unlock: CosmeticUnlock) : GrantResult

    /** The player already owned it; the existing unlock is unchanged. */
    @Serializable
    data class AlreadyOwned(val unlock: CosmeticUnlock) : GrantResult

    /** No cosmetic with [cosmeticId] exists. */
    @Serializable
    data class UnknownCosmetic(val cosmeticId: String) : GrantResult

    /** The cosmetic has no variant [variantKey]. */
    @Serializable
    data class UnknownVariant(val cosmeticId: String, val variantKey: String) : GrantResult

    /**
     * The entry is [UnlockType.FREE] or [UnlockType.PREMIUM] and therefore never stored as an
     * unlock (everyone, or everyone with the premium permission, already has it).
     */
    @Serializable
    data class NotGrantable(
        val cosmeticId: String,
        val variantKey: String?,
        val unlockType: UnlockType,
    ) : GrantResult
}
