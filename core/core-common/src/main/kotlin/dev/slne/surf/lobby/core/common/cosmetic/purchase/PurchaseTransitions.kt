package dev.slne.surf.lobby.core.common.cosmetic.purchase

import dev.slne.surf.lobby.core.common.cosmetic.rpc.PurchaseUpdateResult
import java.time.Duration
import java.time.Instant
import java.util.*

/** A state change requested for a [CosmeticPurchase]. */
enum class PurchaseAction {
    /** Store the surf-core transaction id and grant ownership; the state stays [PurchaseState.PENDING]. */
    ATTACH_TRANSACTION,

    /** The Funken were committed. */
    COMPLETE,

    /** The Funken were not (or will never be) committed. */
    FAIL,
}

/**
 * The purchase state machine, free of any database access.
 *
 * ```
 * PENDING --ATTACH_TRANSACTION--> PENDING   (only without a transaction or with the same one)
 * PENDING --COMPLETE------------> COMPLETED (only with an attached transaction)
 * PENDING --FAIL----------------> FAILED
 * COMPLETED, FAILED: final
 * ```
 *
 * The microservice executes every transition as one conditional
 * `UPDATE … WHERE purchase_id = ? AND state = 'PENDING' [AND …]` whose condition matches
 * [isAllowed]; when no row was updated, [rejection] explains why. That keeps concurrent lobby
 * servers and several microservice instances safe without locks.
 */
object PurchaseTransitions {
    /** Minimum age of a [PurchaseState.PENDING] purchase before the recovery job claims it. */
    val STALE_AFTER: Duration = Duration.ofMinutes(2)

    /** The state after [action] on a purchase in [state], or `null` if the action is not allowed in that state. */
    fun target(state: PurchaseState, action: PurchaseAction): PurchaseState? = when (state) {
        PurchaseState.PENDING -> when (action) {
            PurchaseAction.ATTACH_TRANSACTION -> PurchaseState.PENDING
            PurchaseAction.COMPLETE -> PurchaseState.COMPLETED
            PurchaseAction.FAIL -> PurchaseState.FAILED
        }

        PurchaseState.COMPLETED, PurchaseState.FAILED -> null
    }

    /**
     * Whether [action] may be applied to [purchase]. [transactionId] is the id to attach and only
     * used for [PurchaseAction.ATTACH_TRANSACTION]; attaching the same id again is allowed
     * (idempotent).
     */
    fun isAllowed(purchase: CosmeticPurchase, action: PurchaseAction, transactionId: UUID? = null): Boolean {
        if (target(purchase.state, action) == null) return false
        return when (action) {
            PurchaseAction.ATTACH_TRANSACTION -> purchase.transactionId == null || purchase.transactionId == transactionId
            PurchaseAction.COMPLETE -> purchase.transactionId != null
            PurchaseAction.FAIL -> true
        }
    }

    /**
     * Why [action] was not applied to the purchase [purchaseId], given its current row [purchase]
     * (`null` if it does not exist). Only meaningful when [isAllowed] is `false`.
     */
    fun rejection(purchaseId: UUID, purchase: CosmeticPurchase?, action: PurchaseAction): PurchaseUpdateResult = when {
        purchase == null -> PurchaseUpdateResult.UnknownPurchase(purchaseId)
        purchase.state != PurchaseState.PENDING -> PurchaseUpdateResult.NotPending(purchase)
        else -> when (action) {
            PurchaseAction.ATTACH_TRANSACTION, PurchaseAction.COMPLETE -> PurchaseUpdateResult.TransactionMismatch(purchase)
            PurchaseAction.FAIL -> PurchaseUpdateResult.NotPending(purchase)
        }
    }

    /**
     * Whether the recovery job may claim [purchase] at [now]: still pending, older than
     * [STALE_AFTER] and not leased by another server (no lease or an expired one).
     */
    fun isStale(purchase: CosmeticPurchase, now: Instant): Boolean =
        purchase.state == PurchaseState.PENDING &&
                !purchase.createdAt.isAfter(now.minus(STALE_AFTER)) &&
                (purchase.leaseUntil == null || !purchase.leaseUntil.isAfter(now))
}
