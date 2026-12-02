package dev.slne.surf.lobby.core.common.cosmetic.purchase

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.core.common.cosmetic.rpc.PurchaseStart
import java.time.Instant
import java.util.*

/** What the microservice knows about the buyer when a purchase is created. */
data class PurchaseContext(
    /** The player has an unlock of the base cosmetic. */
    val hasBaseUnlock: Boolean,
    /** The player has an unlock of the requested variant (always `false` for a base purchase). */
    val hasVariantUnlock: Boolean,
    /** Id of a PENDING purchase of the same entry by the same player, if any. */
    val pendingPurchaseId: UUID?,
)

/** The checks of [CosmeticRpcService.createPurchase][dev.slne.surf.lobby.core.common.cosmetic.rpc.CosmeticRpcService.createPurchase], free of database access. */
object PurchaseRules {

    /**
     * Checks a purchase of [cosmetic] (`null` = unknown id [cosmeticId]) or its variant
     * [variantKey] at [now]. Returns the rejection, or `null` if the purchase may start; the
     * price is then [price].
     */
    fun check(
        cosmeticId: String,
        cosmetic: Cosmetic?,
        variantKey: String?,
        now: Instant,
        context: PurchaseContext,
    ): PurchaseStart? {
        if (cosmetic == null) return PurchaseStart.UnknownCosmetic(cosmeticId)
        val baseOwned = cosmetic.unlockType.ownedWithoutUnlock || context.hasBaseUnlock

        if (variantKey == null) {
            if (!cosmetic.active || cosmetic.unlockType != UnlockType.PURCHASE) {
                return PurchaseStart.NotForSale(cosmeticId, null)
            }
            if (!cosmetic.isInSaleWindow(now)) return PurchaseStart.OutsideSaleWindow(cosmeticId)
            if (baseOwned) return PurchaseStart.AlreadyOwned(cosmeticId, null)
        } else {
            val variant = cosmetic.variant(variantKey) ?: return PurchaseStart.UnknownVariant(cosmeticId, variantKey)
            if (!cosmetic.active || !variant.active || variant.unlockType != UnlockType.PURCHASE) {
                return PurchaseStart.NotForSale(cosmeticId, variantKey)
            }
            if (!cosmetic.isInSaleWindow(now)) return PurchaseStart.OutsideSaleWindow(cosmeticId)
            if (context.hasVariantUnlock) return PurchaseStart.AlreadyOwned(cosmeticId, variantKey)
            if (!baseOwned) return PurchaseStart.BaseNotOwned(cosmeticId, variantKey)
        }

        context.pendingPurchaseId?.let { return PurchaseStart.AlreadyPending(cosmeticId, variantKey, it) }
        return null
    }

    /** The catalog price of [cosmetic] or its variant [variantKey]; only valid after [check] passed. */
    fun price(cosmetic: Cosmetic, variantKey: String?): Long {
        val price = if (variantKey == null) cosmetic.price else cosmetic.variant(variantKey)?.price
        return checkNotNull(price) { "${cosmetic.id}/${variantKey ?: "-"} has no price" }
    }
}
