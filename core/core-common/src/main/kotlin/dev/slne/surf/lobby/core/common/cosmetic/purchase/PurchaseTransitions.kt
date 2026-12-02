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
 * PENDING --ATTACH_TRANSACTION--> PENDING   (not leased; only without a transaction or with the same one)
 * PENDING --COMPLETE------------> COMPLETED (only with an attached transaction)
 * PENDING --FAIL----------------> FAILED    (only if the attached transaction is the expected one)
 * COMPLETED, FAILED: final
 * ```
 *
 * The microservice executes every transition as one conditional
 * `UPDATE … WHERE purchase_id = ? AND state = 'PENDING' [AND …]` (attach: on the row locked
 * `FOR UPDATE`) whose condition matches [check]; when no row was updated, [check] on the current
 * row explains why. Times ([check]'s `now`, leases, `created_at`) always come from the database
 * clock, never from the JVM of a lobby server or microservice instance.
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
     * Why [action] may not be applied to the purchase [purchaseId] whose current row is
     * [purchase] (`null` if it does not exist) at [now], or `null` if it may.
     *
     * [transactionId] is, for [PurchaseAction.ATTACH_TRANSACTION], the id to attach (attaching
     * the same id again is allowed: idempotent) and, for [PurchaseAction.FAIL], the transaction the
     * caller expects to be attached (`null`: none). [PurchaseAction.COMPLETE] ignores it.
     *
     * - no row: [PurchaseUpdateResult.UnknownPurchase]
     * - not PENDING: [PurchaseUpdateResult.NotPending]
     * - attach while the recovery job holds the lease: [PurchaseUpdateResult.Leased]
     * - attach of another transaction, complete without one, fail with another one than expected:
     *   [PurchaseUpdateResult.TransactionMismatch]
     */
    fun check(
        purchaseId: UUID,
        purchase: CosmeticPurchase?,
        action: PurchaseAction,
        transactionId: UUID?,
        now: Instant,
    ): PurchaseUpdateResult? = when {
        purchase == null -> PurchaseUpdateResult.UnknownPurchase(purchaseId)
        target(purchase.state, action) == null -> PurchaseUpdateResult.NotPending(purchase)
        else -> when (action) {
            PurchaseAction.ATTACH_TRANSACTION -> when {
                isLeased(purchase, now) -> PurchaseUpdateResult.Leased(purchase)
                purchase.transactionId != null && purchase.transactionId != transactionId ->
                    PurchaseUpdateResult.TransactionMismatch(purchase)

                else -> null
            }

            PurchaseAction.COMPLETE ->
                if (purchase.transactionId == null) PurchaseUpdateResult.TransactionMismatch(purchase) else null

            PurchaseAction.FAIL ->
                if (purchase.transactionId != transactionId) PurchaseUpdateResult.TransactionMismatch(purchase) else null
        }
    }

    /** Whether one lobby server's recovery job holds the lease on [purchase] at [now]. */
    fun isLeased(purchase: CosmeticPurchase, now: Instant): Boolean =
        purchase.leaseUntil != null && purchase.leaseUntil.isAfter(now)

    /**
     * Whether the recovery job may claim [purchase] at [now]: still pending, older than
     * [STALE_AFTER] and not leased by another server (no lease or an expired one).
     */
    fun isStale(purchase: CosmeticPurchase, now: Instant): Boolean =
        purchase.state == PurchaseState.PENDING &&
                !purchase.createdAt.isAfter(now.minus(STALE_AFTER)) &&
                !isLeased(purchase, now)
}
