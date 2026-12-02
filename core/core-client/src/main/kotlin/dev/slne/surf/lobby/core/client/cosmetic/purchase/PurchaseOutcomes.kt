package dev.slne.surf.lobby.core.client.cosmetic.purchase

import dev.slne.surf.core.api.transaction.PendingTransactionResult
import dev.slne.surf.core.api.transaction.TransactionState
import dev.slne.surf.core.api.transaction.transactional.PendingExecutionDecision
import dev.slne.surf.core.api.transaction.transactional.PendingExecutionResult
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.api.cosmetic.result.PurchaseResult
import dev.slne.surf.lobby.core.common.cosmetic.purchase.CosmeticPurchase
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseState
import dev.slne.surf.lobby.core.common.cosmetic.rpc.PurchaseUpdateResult

/** What `attachPurchaseTransaction` answered inside the pending-withdrawal decision. */
enum class AttachOutcome {
    /** Stored; the player owns the entry now. Commit the Funken. */
    ATTACHED,

    /** The player obtained the entry another way meanwhile. Roll back. */
    ALREADY_OWNED,

    /** The purchase is gone, final, has another transaction or is leased by the recovery job. Roll back. */
    REJECTED,
}

/** What the lobby does with the purchase row after the Funken step. */
enum class PurchaseFollowUp {
    /** `completePurchase`. */
    COMPLETE,

    /** `failPurchase`. */
    FAIL,

    /** Nothing now: the outcome is unknown; the recovery job settles it. */
    RECOVER,
}

/** The result for the player together with the follow-up for the purchase row. */
data class PurchaseOutcome(val result: PurchaseResult, val followUp: PurchaseFollowUp)

/** What the recovery job does with a stale purchase ([PurchaseOutcomes.recovery]). */
enum class RecoveryAction {
    COMPLETE,
    FAIL,

    /** The transaction is still pending; try again once the lease expired. */
    WAIT,
}

/** The pure decisions of the purchase flow (spec 7.5). */
object PurchaseOutcomes {

    /**
     * The checks only a lobby server can make, before anything is stored: the microservice knows
     * no permissions and treats PREMIUM entries as owned, so a purchase whose buyer is not
     * [online] on this server (permissions cannot be checked) is [PurchaseResult.NoPermission],
     * as is one without the use permission of [cosmetic] (the cached catalog entry, `null` if
     * unknown here: [PurchaseResult.UnknownCosmetic]). A variant of a PREMIUM cosmetic needs the
     * premium base ([baseUnlocked], only asked then).
     */
    fun localRejection(
        cosmeticId: String,
        variantKey: String?,
        cosmetic: Cosmetic?,
        online: Boolean,
        hasUsePermission: (Cosmetic) -> Boolean,
        baseUnlocked: (Cosmetic) -> Boolean,
    ): PurchaseResult? {
        if (!online) return PurchaseResult.NoPermission(cosmeticId)
        if (cosmetic == null) return PurchaseResult.UnknownCosmetic(cosmeticId)
        if (!hasUsePermission(cosmetic)) return PurchaseResult.NoPermission(cosmeticId)
        if (variantKey != null && cosmetic.unlockType == UnlockType.PREMIUM && !baseUnlocked(cosmetic)) {
            return PurchaseResult.BaseNotOwned(cosmeticId, variantKey)
        }
        return null
    }

    /** Maps the answer of `attachPurchaseTransaction` to the decision on the Funken reservation. */
    fun attachOutcome(result: PurchaseUpdateResult): AttachOutcome = when (result) {
        is PurchaseUpdateResult.Updated -> AttachOutcome.ATTACHED
        is PurchaseUpdateResult.AlreadyOwned -> AttachOutcome.ALREADY_OWNED
        is PurchaseUpdateResult.UnknownPurchase,
        is PurchaseUpdateResult.NotPending,
        is PurchaseUpdateResult.TransactionMismatch,
        is PurchaseUpdateResult.Leased,
            -> AttachOutcome.REJECTED
    }

    /** Commit only when the purchase was attached. */
    fun decision(outcome: AttachOutcome): PendingExecutionDecision<AttachOutcome> =
        if (outcome == AttachOutcome.ATTACHED) PendingExecutionDecision.Commit(outcome) else PendingExecutionDecision.Rollback(outcome)

    /**
     * Maps the result of `withPendingWithdrawalDecision` to what the player is told and what
     * happens with the purchase row.
     */
    fun of(
        execution: PendingExecutionResult<AttachOutcome>,
        cosmeticId: String,
        variantKey: String?,
        price: Long,
    ): PurchaseOutcome {
        val failed = PurchaseResult.Failed(cosmeticId, variantKey)
        return when (execution) {
            is PendingExecutionResult.Completed -> PurchaseOutcome(
                PurchaseResult.Purchased(cosmeticId, variantKey, price),
                PurchaseFollowUp.COMPLETE,
            )

            is PendingExecutionResult.ReservationFailed -> PurchaseOutcome(
                reservationFailure(execution.result, cosmeticId, variantKey, price),
                PurchaseFollowUp.FAIL,
            )

            is PendingExecutionResult.RolledBack -> PurchaseOutcome(
                if (execution.value == AttachOutcome.ALREADY_OWNED) PurchaseResult.AlreadyOwned(cosmeticId, variantKey) else failed,
                PurchaseFollowUp.FAIL,
            )

            is PendingExecutionResult.ExternalFailureRolledBack -> PurchaseOutcome(failed, PurchaseFollowUp.FAIL)

            // The reservation may still be committed or expire: let the recovery job look it up.
            is PendingExecutionResult.RollbackFailed,
            is PendingExecutionResult.ExternalFailureRollbackFailed,
            is PendingExecutionResult.CommitFailed,
                -> PurchaseOutcome(failed, PurchaseFollowUp.RECOVER)
        }
    }

    /** The player's result when the Funken could not be reserved. */
    fun reservationFailure(result: PendingTransactionResult, cosmeticId: String, variantKey: String?, price: Long): PurchaseResult =
        when (result) {
            PendingTransactionResult.SenderInsufficientFunds -> PurchaseResult.InsufficientFunds(price)
            is PendingTransactionResult.CurrencyDisabled -> PurchaseResult.CurrencyUnavailable
            else -> PurchaseResult.Failed(cosmeticId, variantKey)
        }

    /**
     * What the recovery job does with the stale [purchase] whose transaction is in
     * [transactionState] (`null`: no transaction attached, or surf-core does not know it).
     *
     * [RecoveryAction.FAIL] is executed as `failPurchase(purchaseId, purchase.transactionId)`: if a
     * lobby server attached a transaction after the claim (the snapshot has none), the fail is
     * refused instead of failing a purchase that may be committed right now.
     */
    fun recovery(purchase: CosmeticPurchase, transactionState: TransactionState?): RecoveryAction {
        if (purchase.state != PurchaseState.PENDING) return RecoveryAction.WAIT
        if (purchase.transactionId == null || transactionState == null) return RecoveryAction.FAIL
        return when (transactionState) {
            TransactionState.COMMITTED -> RecoveryAction.COMPLETE
            TransactionState.ROLLED_BACK, TransactionState.EXPIRED -> RecoveryAction.FAIL
            TransactionState.PENDING -> RecoveryAction.WAIT
        }
    }
}
