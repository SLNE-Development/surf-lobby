package dev.slne.surf.lobby.api.cosmetic.result

import kotlinx.serialization.Serializable

/**
 * Result of a complete purchase of a cosmetic or a variant with Funken (reservation, ownership,
 * commit). [variantKey] is `null` when the base cosmetic was bought.
 */
@Serializable
sealed interface PurchaseResult {
    /** The player paid [price] Funken and owns the cosmetic (or variant) now. */
    @Serializable
    data class Purchased(val cosmeticId: String, val variantKey: String?, val price: Long) : PurchaseResult

    /** No cosmetic with [cosmeticId] exists. */
    @Serializable
    data class UnknownCosmetic(val cosmeticId: String) : PurchaseResult

    /** The cosmetic has no variant [variantKey]. */
    @Serializable
    data class UnknownVariant(val cosmeticId: String, val variantKey: String) : PurchaseResult

    /** The entry cannot be bought: it is not [dev.slne.surf.lobby.api.cosmetic.model.UnlockType.PURCHASE], disabled or unpublished. */
    @Serializable
    data class NotForSale(val cosmeticId: String, val variantKey: String?) : PurchaseResult

    /** The cosmetic is outside of its sale window (`availableFrom` / `availableUntil`). */
    @Serializable
    data class OutsideSaleWindow(val cosmeticId: String) : PurchaseResult

    /** The player already owns it. */
    @Serializable
    data class AlreadyOwned(val cosmeticId: String, val variantKey: String?) : PurchaseResult

    /** A variant was requested but the player cannot use the base cosmetic. */
    @Serializable
    data class BaseNotOwned(val cosmeticId: String, val variantKey: String) : PurchaseResult

    /** Another purchase of the same entry by the same player is still running. */
    @Serializable
    data class AlreadyPending(val cosmeticId: String, val variantKey: String?) : PurchaseResult

    /**
     * The player lacks `surf.lobby.cosmetic.use.<id>`, or is not on the lobby server asked to buy
     * (permissions can only be checked there).
     */
    @Serializable
    data class NoPermission(val cosmeticId: String) : PurchaseResult

    /** The player cannot afford [price] Funken. Nothing was charged. */
    @Serializable
    data class InsufficientFunds(val price: Long) : PurchaseResult

    /** The Funken currency is disabled or unknown. Nothing was charged. */
    @Serializable
    data object CurrencyUnavailable : PurchaseResult

    /**
     * The purchase failed for another reason (service unreachable, rollback). Nothing was charged,
     * or the charge is rolled back by the recovery job.
     */
    @Serializable
    data class Failed(val cosmeticId: String, val variantKey: String?) : PurchaseResult
}
