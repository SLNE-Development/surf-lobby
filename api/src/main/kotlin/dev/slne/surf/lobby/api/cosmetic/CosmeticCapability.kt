package dev.slne.surf.lobby.api.cosmetic

import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.api.cosmetic.result.EquipResult
import dev.slne.surf.lobby.api.cosmetic.result.GrantResult
import dev.slne.surf.lobby.api.cosmetic.result.PurchaseResult
import java.util.*

/** Cosmetics as seen by a single player. See [SurfCosmeticApi]. */
interface CosmeticCapability {
    val uuid: UUID

    /** The cosmetic this player has equipped in [slot], or `null`. */
    fun equippedCosmetic(slot: CosmeticSlot): Cosmetic? = SurfCosmeticApi.equippedCosmetic(uuid, slot)

    /** Every cosmetic this player has equipped, by slot. */
    fun equippedCosmetics(): Map<CosmeticSlot, Cosmetic> = SurfCosmeticApi.equippedCosmetics(uuid)

    /** See [SurfCosmeticApi.ownsCosmetic]. */
    fun ownsCosmetic(cosmeticId: String, variantKey: String? = null): Boolean =
        SurfCosmeticApi.ownsCosmetic(uuid, cosmeticId, variantKey)

    /** See [SurfCosmeticApi.canUseCosmetic]. */
    fun canUseCosmetic(cosmeticId: String, variantKey: String? = null): Boolean =
        SurfCosmeticApi.canUseCosmetic(uuid, cosmeticId, variantKey)

    /** See [SurfCosmeticApi.cosmeticStyle]. */
    fun cosmeticStyle(cosmeticId: String): CosmeticStyle? = SurfCosmeticApi.cosmeticStyle(uuid, cosmeticId)

    /** Opens the wardrobe menu for this player. */
    fun openWardrobe() = SurfCosmeticApi.openWardrobe(uuid)

    /** See [SurfCosmeticApi.equipCosmetic]. */
    suspend fun equipCosmetic(cosmeticId: String): EquipResult = SurfCosmeticApi.equipCosmetic(uuid, cosmeticId)

    /** See [SurfCosmeticApi.unequipCosmetic]. */
    suspend fun unequipCosmetic(slot: CosmeticSlot): EquipResult = SurfCosmeticApi.unequipCosmetic(uuid, slot)

    /** See [SurfCosmeticApi.grantCosmetic]. */
    suspend fun grantCosmetic(
        cosmeticId: String,
        variantKey: String? = null,
        source: UnlockSource = UnlockSource.GRANT,
    ): GrantResult = SurfCosmeticApi.grantCosmetic(uuid, cosmeticId, variantKey, source)

    /** See [SurfCosmeticApi.revokeCosmetic]. */
    suspend fun revokeCosmetic(cosmeticId: String, variantKey: String? = null): Boolean =
        SurfCosmeticApi.revokeCosmetic(uuid, cosmeticId, variantKey)

    /** See [SurfCosmeticApi.purchaseCosmetic]. */
    suspend fun purchaseCosmetic(cosmeticId: String, variantKey: String? = null): PurchaseResult =
        SurfCosmeticApi.purchaseCosmetic(uuid, cosmeticId, variantKey)

    /** See [SurfCosmeticApi.ownedTrophies]. */
    suspend fun ownedTrophies(): List<OwnedTrophy> = SurfCosmeticApi.ownedTrophies(uuid)
}
