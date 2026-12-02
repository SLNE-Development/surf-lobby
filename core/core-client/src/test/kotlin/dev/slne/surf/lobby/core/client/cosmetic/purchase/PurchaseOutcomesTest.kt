package dev.slne.surf.lobby.core.client.cosmetic.purchase

import dev.slne.surf.core.api.transaction.PendingTransactionResult
import dev.slne.surf.core.api.transaction.Transaction
import dev.slne.surf.core.api.transaction.TransactionCommitResult
import dev.slne.surf.core.api.transaction.TransactionRollbackResult
import dev.slne.surf.core.api.transaction.TransactionState
import dev.slne.surf.core.api.transaction.account.Account
import dev.slne.surf.core.api.transaction.currency.Currency
import dev.slne.surf.core.api.transaction.data.TransactionData
import dev.slne.surf.core.api.transaction.transactional.PendingExecutionDecision
import dev.slne.surf.core.api.transaction.transactional.PendingExecutionResult
import dev.slne.surf.core.api.transaction.transactional.PendingLifecycleFailure
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.api.cosmetic.result.PurchaseResult
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.NOW
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.PLAYER
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.cosmetic
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticTestData.variant
import dev.slne.surf.lobby.core.common.cosmetic.purchase.CosmeticPurchase
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseState
import dev.slne.surf.lobby.core.common.cosmetic.rpc.PurchaseUpdateResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Instant
import java.util.*

class PurchaseOutcomesTest {
    private val purchase = CosmeticPurchase(
        purchaseId = UUID.randomUUID(),
        playerUuid = PLAYER,
        cosmeticId = "hat",
        price = 500,
        state = PurchaseState.PENDING,
        createdAt = NOW,
        updatedAt = NOW,
    )
    private val transaction = FakeTransaction()

    @Test
    fun `only an attached purchase is committed`() {
        assertEquals(AttachOutcome.ATTACHED, PurchaseOutcomes.attachOutcome(PurchaseUpdateResult.Updated(purchase)))
        assertEquals(AttachOutcome.ALREADY_OWNED, PurchaseOutcomes.attachOutcome(PurchaseUpdateResult.AlreadyOwned(purchase)))
        assertEquals(AttachOutcome.REJECTED, PurchaseOutcomes.attachOutcome(PurchaseUpdateResult.NotPending(purchase)))
        assertEquals(AttachOutcome.REJECTED, PurchaseOutcomes.attachOutcome(PurchaseUpdateResult.TransactionMismatch(purchase)))
        assertEquals(AttachOutcome.REJECTED, PurchaseOutcomes.attachOutcome(PurchaseUpdateResult.UnknownPurchase(purchase.purchaseId)))
        assertEquals(AttachOutcome.REJECTED, PurchaseOutcomes.attachOutcome(PurchaseUpdateResult.Leased(purchase)))

        assertTrue(PurchaseOutcomes.decision(AttachOutcome.ATTACHED) is PendingExecutionDecision.Commit)
        assertTrue(PurchaseOutcomes.decision(AttachOutcome.ALREADY_OWNED) is PendingExecutionDecision.Rollback)
        assertTrue(PurchaseOutcomes.decision(AttachOutcome.REJECTED) is PendingExecutionDecision.Rollback)
    }

    @Test
    fun `a completed withdrawal completes the purchase`() {
        val outcome = PurchaseOutcomes.of(PendingExecutionResult.Completed(AttachOutcome.ATTACHED, transaction), "hat", null, 500)
        assertEquals(PurchaseOutcome(PurchaseResult.Purchased("hat", null, 500), PurchaseFollowUp.COMPLETE), outcome)
    }

    @Test
    fun `a failed reservation fails the purchase`() {
        fun outcome(result: PendingTransactionResult) =
            PurchaseOutcomes.of(PendingExecutionResult.ReservationFailed(result), "hat", "gold", 500)

        assertEquals(
            PurchaseOutcome(PurchaseResult.InsufficientFunds(500), PurchaseFollowUp.FAIL),
            outcome(PendingTransactionResult.SenderInsufficientFunds),
        )
        assertEquals(PurchaseResult.CurrencyUnavailable, outcome(PendingTransactionResult.CurrencyDisabled("funken")).result)
        assertEquals(PurchaseResult.Failed("hat", "gold"), outcome(PendingTransactionResult.InvalidTimeout).result)
    }

    @Test
    fun `a rollback fails the purchase and tells why`() {
        val owned = PurchaseOutcomes.of(PendingExecutionResult.RolledBack(AttachOutcome.ALREADY_OWNED, transaction), "hat", null, 500)
        assertEquals(PurchaseOutcome(PurchaseResult.AlreadyOwned("hat", null), PurchaseFollowUp.FAIL), owned)

        val rejected = PurchaseOutcomes.of(PendingExecutionResult.RolledBack(AttachOutcome.REJECTED, transaction), "hat", null, 500)
        assertEquals(PurchaseOutcome(PurchaseResult.Failed("hat", null), PurchaseFollowUp.FAIL), rejected)
    }

    @Test
    fun `unclear outcomes are left to the recovery job`() {
        val failure = PendingLifecycleFailure.Thrown(RuntimeException("lost"))
        val commitFailed = PurchaseOutcomes.of(PendingExecutionResult.CommitFailed(AttachOutcome.ATTACHED, transaction, failure), "hat", null, 500)
        val rollbackFailed = PurchaseOutcomes.of(PendingExecutionResult.RollbackFailed(AttachOutcome.REJECTED, transaction, failure), "hat", null, 500)
        assertEquals(PurchaseFollowUp.RECOVER, commitFailed.followUp)
        assertEquals(PurchaseFollowUp.RECOVER, rollbackFailed.followUp)
        assertEquals(PurchaseResult.Failed("hat", null), commitFailed.result)
    }

    @Test
    fun `recovery follows the state of the transaction`() {
        val attached = purchase.copy(transactionId = UUID.randomUUID())
        assertEquals(RecoveryAction.COMPLETE, PurchaseOutcomes.recovery(attached, TransactionState.COMMITTED))
        assertEquals(RecoveryAction.FAIL, PurchaseOutcomes.recovery(attached, TransactionState.ROLLED_BACK))
        assertEquals(RecoveryAction.FAIL, PurchaseOutcomes.recovery(attached, TransactionState.EXPIRED))
        assertEquals(RecoveryAction.WAIT, PurchaseOutcomes.recovery(attached, TransactionState.PENDING))
        assertEquals(RecoveryAction.FAIL, PurchaseOutcomes.recovery(attached, null))
    }

    @Test
    fun `a purchase without transaction fails and a final one is left alone`() {
        assertEquals(RecoveryAction.FAIL, PurchaseOutcomes.recovery(purchase, TransactionState.COMMITTED))
        assertEquals(RecoveryAction.WAIT, PurchaseOutcomes.recovery(purchase.copy(state = PurchaseState.COMPLETED), null))
    }

    private class FakeTransaction : Transaction {
        override val identifier: UUID = UUID.randomUUID()
        override val initiator: UUID? = PLAYER
        override val senderAccountId: UUID? = null
        override val receiverAccountId: UUID? = null
        override val currency: Currency get() = error("not needed")
        override val amount: BigDecimal = BigDecimal.valueOf(500)
        override val ignoreMinimumAmount: Boolean = false
        override val state: TransactionState = TransactionState.PENDING
        override val expiresAt: Instant? = null
        override val data: Set<TransactionData> = emptySet()
        override suspend fun receiverAccount(): Account? = null
        override suspend fun senderAccount(): Account? = null
        override suspend fun commit(): TransactionCommitResult = error("not needed")
        override suspend fun rollback(): TransactionRollbackResult = error("not needed")
        override suspend fun refresh(): Transaction? = this
    }

    @Test
    fun `purchases need the buyer online on this server`() {
        val hat = cosmetic("hat", unlockType = UnlockType.PURCHASE)
        // A remote API call used to skip every permission check.
        assertEquals(
            PurchaseResult.NoPermission("hat"),
            PurchaseOutcomes.localRejection("hat", null, hat, online = false, hasUsePermission = { true }, baseUnlocked = { true }),
        )
        assertNull(PurchaseOutcomes.localRejection("hat", null, hat, online = true, hasUsePermission = { true }, baseUnlocked = { false }))
    }

    @Test
    fun `purchases need the use permission and a known cosmetic`() {
        val hat = cosmetic("hat", unlockType = UnlockType.PURCHASE)
        assertEquals(
            PurchaseResult.NoPermission("hat"),
            PurchaseOutcomes.localRejection("hat", null, hat, online = true, hasUsePermission = { false }, baseUnlocked = { true }),
        )
        assertEquals(
            PurchaseResult.UnknownCosmetic("missing"),
            PurchaseOutcomes.localRejection("missing", null, null, online = true, hasUsePermission = { true }, baseUnlocked = { true }),
        )
    }

    @Test
    fun `a variant of a premium cosmetic needs the premium base`() {
        val premium = cosmetic("crown", unlockType = UnlockType.PREMIUM, variants = listOf(variant("crown", "gold", UnlockType.PURCHASE)))
        assertEquals(
            PurchaseResult.BaseNotOwned("crown", "gold"),
            PurchaseOutcomes.localRejection("crown", "gold", premium, online = true, hasUsePermission = { true }, baseUnlocked = { false }),
        )
        assertNull(PurchaseOutcomes.localRejection("crown", "gold", premium, online = true, hasUsePermission = { true }, baseUnlocked = { true }))
        // Only asked for premium bases.
        val bought = cosmetic("hat", unlockType = UnlockType.PURCHASE, variants = listOf(variant("hat", "gold", UnlockType.PURCHASE)))
        assertNull(PurchaseOutcomes.localRejection("hat", "gold", bought, online = true, hasUsePermission = { true }, baseUnlocked = { error("asked") }))
    }
}
