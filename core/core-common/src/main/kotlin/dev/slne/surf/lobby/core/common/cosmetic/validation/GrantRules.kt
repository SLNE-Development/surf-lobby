package dev.slne.surf.lobby.core.common.cosmetic.validation

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.result.GrantResult

/**
 * The checks of [CosmeticRpcService.grant][dev.slne.surf.lobby.core.common.cosmetic.rpc.CosmeticRpcService.grant]
 * and [revoke][dev.slne.surf.lobby.core.common.cosmetic.rpc.CosmeticRpcService.revoke], free of
 * database access.
 */
object GrantRules {

    /**
     * Checks a grant of [cosmetic] (`null` = unknown id [cosmeticId]) or its variant [variantKey].
     * With [requiredSlot] the cosmetic must belong to that slot (e.g. `/surflobby trophy give`
     * passes [CosmeticSlot.TROPHY]). Returns the rejection, or `null` if the unlock may be stored.
     */
    fun check(cosmeticId: String, cosmetic: Cosmetic?, variantKey: String?, requiredSlot: CosmeticSlot?): GrantResult? {
        if (cosmetic == null) return GrantResult.UnknownCosmetic(cosmeticId)
        if (requiredSlot != null && cosmetic.slot != requiredSlot) {
            return GrantResult.WrongSlot(cosmeticId, cosmetic.slot, requiredSlot)
        }
        val unlockType = if (variantKey == null) {
            cosmetic.unlockType
        } else {
            (cosmetic.variant(variantKey) ?: return GrantResult.UnknownVariant(cosmeticId, variantKey)).unlockType
        }
        if (unlockType.ownedWithoutUnlock) return GrantResult.NotGrantable(cosmeticId, variantKey, unlockType)
        return null
    }

    /**
     * Whether an unlock of [cosmetic] may be revoked when the caller restricts it to
     * [requiredSlot]: always without a restriction (also for ids missing from the catalog, so stale
     * unlocks can be cleaned up), otherwise only for a known cosmetic of that slot.
     */
    fun mayRevoke(cosmetic: Cosmetic?, requiredSlot: CosmeticSlot?): Boolean =
        requiredSlot == null || cosmetic?.slot == requiredSlot
}
