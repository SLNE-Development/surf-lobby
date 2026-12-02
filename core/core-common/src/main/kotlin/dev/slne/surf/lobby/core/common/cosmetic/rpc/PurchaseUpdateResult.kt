package dev.slne.surf.lobby.core.common.cosmetic.rpc

import dev.slne.surf.api.core.serializer.java.uuid.SerializableUUID
import dev.slne.surf.lobby.core.common.cosmetic.purchase.CosmeticPurchase
import kotlinx.serialization.Serializable

/**
 * Result of [CosmeticRpcService.attachPurchaseTransaction], [CosmeticRpcService.completePurchase]
 * and [CosmeticRpcService.failPurchase]. See
 * [PurchaseTransitions][dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseTransitions].
 */
@Serializable
sealed interface PurchaseUpdateResult {
    /** The transition was applied; [purchase] is the row afterwards. */
    @Serializable
    data class Updated(val purchase: CosmeticPurchase) : PurchaseUpdateResult

    /** No purchase with [purchaseId] exists. */
    @Serializable
    data class UnknownPurchase(val purchaseId: SerializableUUID) : PurchaseUpdateResult

    /**
     * The purchase is no longer PENDING (another server or an earlier call finished it); [purchase]
     * carries the final state. Calling complete/fail twice therefore reports this instead of
     * [Updated].
     */
    @Serializable
    data class NotPending(val purchase: CosmeticPurchase) : PurchaseUpdateResult

    /**
     * Attach: another transaction is already attached. Complete: no transaction is attached yet.
     * Fail: the attached transaction is not the expected one (a lobby server attached one after
     * the recovery job looked at the purchase). Nothing changed.
     */
    @Serializable
    data class TransactionMismatch(val purchase: CosmeticPurchase) : PurchaseUpdateResult

    /**
     * Attach only: the recovery job of a lobby server holds the lease on the purchase
     * ([CosmeticPurchase.leaseUntil] is in the future) and may fail it any moment. Nothing changed;
     * the lobby rolls the reservation back.
     */
    @Serializable
    data class Leased(val purchase: CosmeticPurchase) : PurchaseUpdateResult

    /**
     * Attach only: the player obtained the entry another way after the purchase was created.
     * Nothing changed; the lobby rolls the reservation back and fails the purchase.
     */
    @Serializable
    data class AlreadyOwned(val purchase: CosmeticPurchase) : PurchaseUpdateResult
}
