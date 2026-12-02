package dev.slne.surf.lobby.core.common.cosmetic.rpc

import dev.slne.surf.api.core.serializer.java.uuid.SerializableUUID
import dev.slne.surf.lobby.api.cosmetic.result.PurchaseResult
import dev.slne.surf.lobby.core.common.cosmetic.purchase.CosmeticPurchase
import kotlinx.serialization.Serializable

/** Result of [CosmeticRpcService.createPurchase]. Every variant except [Started] stored nothing. */
@Serializable
sealed interface PurchaseStart {
    /** The purchase was stored as PENDING with the validated catalog price [CosmeticPurchase.price]. */
    @Serializable
    data class Started(val purchase: CosmeticPurchase) : PurchaseStart

    @Serializable
    data class UnknownCosmetic(val cosmeticId: String) : PurchaseStart

    @Serializable
    data class UnknownVariant(val cosmeticId: String, val variantKey: String) : PurchaseStart

    /** Not [dev.slne.surf.lobby.api.cosmetic.model.UnlockType.PURCHASE], disabled or unpublished (cosmetic or variant). */
    @Serializable
    data class NotForSale(val cosmeticId: String, val variantKey: String?) : PurchaseStart

    /** Now is outside the cosmetic's `[availableFrom, availableUntil)`. */
    @Serializable
    data class OutsideSaleWindow(val cosmeticId: String) : PurchaseStart

    @Serializable
    data class AlreadyOwned(val cosmeticId: String, val variantKey: String?) : PurchaseStart

    /** A variant was requested but the player owns the base cosmetic neither through an unlock nor for free/premium. */
    @Serializable
    data class BaseNotOwned(val cosmeticId: String, val variantKey: String) : PurchaseStart

    /** The player has another PENDING purchase of the same entry ([pendingPurchaseId]). */
    @Serializable
    data class AlreadyPending(val cosmeticId: String, val variantKey: String?, val pendingPurchaseId: SerializableUUID) :
        PurchaseStart

    /** A purchase with this id already exists. The lobby must generate a fresh id. */
    @Serializable
    data class DuplicatePurchaseId(val purchaseId: SerializableUUID, val cosmeticId: String, val variantKey: String?) :
        PurchaseStart
}

/**
 * The [PurchaseResult] to report to the player when the purchase could not be started, or `null`
 * for [PurchaseStart.Started].
 */
fun PurchaseStart.toRejectedPurchaseResult(): PurchaseResult? = when (this) {
    is PurchaseStart.Started -> null
    is PurchaseStart.UnknownCosmetic -> PurchaseResult.UnknownCosmetic(cosmeticId)
    is PurchaseStart.UnknownVariant -> PurchaseResult.UnknownVariant(cosmeticId, variantKey)
    is PurchaseStart.NotForSale -> PurchaseResult.NotForSale(cosmeticId, variantKey)
    is PurchaseStart.OutsideSaleWindow -> PurchaseResult.OutsideSaleWindow(cosmeticId)
    is PurchaseStart.AlreadyOwned -> PurchaseResult.AlreadyOwned(cosmeticId, variantKey)
    is PurchaseStart.BaseNotOwned -> PurchaseResult.BaseNotOwned(cosmeticId, variantKey)
    is PurchaseStart.AlreadyPending -> PurchaseResult.AlreadyPending(cosmeticId, variantKey)
    is PurchaseStart.DuplicatePurchaseId -> PurchaseResult.Failed(cosmeticId, variantKey)
}
