package dev.slne.surf.lobby.core.common.cosmetic

import dev.slne.surf.lobby.core.common.cosmetic.CosmeticFixtures.NOW
import dev.slne.surf.lobby.core.common.cosmetic.purchase.CosmeticPurchase
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseAction
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseState
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseTransitions
import dev.slne.surf.lobby.core.common.cosmetic.rpc.PurchaseUpdateResult
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.util.*

class PurchaseTransitionsTest {
    private val purchaseId = UUID.randomUUID()
    private val transactionId = UUID.randomUUID()

    private fun purchase(
        state: PurchaseState = PurchaseState.PENDING,
        transactionId: UUID? = null,
        ageSeconds: Long = 0,
        leaseUntilOffsetSeconds: Long? = null,
    ) = CosmeticPurchase(
        purchaseId = purchaseId,
        playerUuid = UUID.randomUUID(),
        cosmeticId = "chef_hat",
        price = 500,
        transactionId = transactionId,
        state = state,
        createdAt = NOW.minusSeconds(ageSeconds),
        updatedAt = NOW.minusSeconds(ageSeconds),
        leaseUntil = leaseUntilOffsetSeconds?.let { NOW.plusSeconds(it) },
    )

    @Test
    fun `only pending purchases change state`() {
        assertEquals(PurchaseState.PENDING, PurchaseTransitions.target(PurchaseState.PENDING, PurchaseAction.ATTACH_TRANSACTION))
        assertEquals(PurchaseState.COMPLETED, PurchaseTransitions.target(PurchaseState.PENDING, PurchaseAction.COMPLETE))
        assertEquals(PurchaseState.FAILED, PurchaseTransitions.target(PurchaseState.PENDING, PurchaseAction.FAIL))
        for (final in listOf(PurchaseState.COMPLETED, PurchaseState.FAILED)) {
            PurchaseAction.entries.forEach { assertNull(PurchaseTransitions.target(final, it), "$final $it") }
        }
    }

    private fun check(purchase: CosmeticPurchase?, action: PurchaseAction, transactionId: UUID? = null) =
        PurchaseTransitions.check(purchaseId, purchase, action, transactionId, NOW)

    @Test
    fun `attach is idempotent for the same transaction only`() {
        assertNull(check(purchase(), PurchaseAction.ATTACH_TRANSACTION, transactionId))
        assertNull(check(purchase(transactionId = transactionId), PurchaseAction.ATTACH_TRANSACTION, transactionId))
        val other = purchase(transactionId = UUID.randomUUID())
        assertEquals(PurchaseUpdateResult.TransactionMismatch(other), check(other, PurchaseAction.ATTACH_TRANSACTION, transactionId))
    }

    @Test
    fun `attach is refused while the recovery job holds the lease`() {
        val leased = purchase(ageSeconds = 600, leaseUntilOffsetSeconds = 30)
        assertEquals(PurchaseUpdateResult.Leased(leased), check(leased, PurchaseAction.ATTACH_TRANSACTION, transactionId))
        // Also the same transaction again: the recovery job may be failing it from its snapshot.
        val leasedWithTransaction = leased.copy(transactionId = transactionId)
        assertEquals(
            PurchaseUpdateResult.Leased(leasedWithTransaction),
            check(leasedWithTransaction, PurchaseAction.ATTACH_TRANSACTION, transactionId),
        )
        // An expired lease does not block.
        assertNull(check(purchase(ageSeconds = 600, leaseUntilOffsetSeconds = 0), PurchaseAction.ATTACH_TRANSACTION, transactionId))
        assertNull(check(purchase(ageSeconds = 600, leaseUntilOffsetSeconds = -5), PurchaseAction.ATTACH_TRANSACTION, transactionId))
    }

    @Test
    fun `complete needs an attached transaction`() {
        val pending = purchase()
        assertEquals(PurchaseUpdateResult.TransactionMismatch(pending), check(pending, PurchaseAction.COMPLETE))
        assertNull(check(purchase(transactionId = transactionId), PurchaseAction.COMPLETE))
        // A lease does not keep a committed purchase from completing.
        assertNull(check(purchase(transactionId = transactionId, leaseUntilOffsetSeconds = 60), PurchaseAction.COMPLETE))
    }

    @Test
    fun `fail only applies to the expected transaction`() {
        assertNull(check(purchase(), PurchaseAction.FAIL, null))
        assertNull(check(purchase(transactionId = transactionId), PurchaseAction.FAIL, transactionId))
        assertNull(check(purchase(transactionId = transactionId, leaseUntilOffsetSeconds = 60), PurchaseAction.FAIL, transactionId))

        // The recovery snapshot had no transaction, a lobby server attached one since.
        val attachedSince = purchase(transactionId = transactionId)
        assertEquals(PurchaseUpdateResult.TransactionMismatch(attachedSince), check(attachedSince, PurchaseAction.FAIL, null))
        // The live flow expects its transaction, the row has none (its attach never arrived).
        val none = purchase()
        assertEquals(PurchaseUpdateResult.TransactionMismatch(none), check(none, PurchaseAction.FAIL, transactionId))
        val other = purchase(transactionId = UUID.randomUUID())
        assertEquals(PurchaseUpdateResult.TransactionMismatch(other), check(other, PurchaseAction.FAIL, transactionId))
    }

    @Test
    fun `rejections explain why nothing changed`() {
        assertEquals(PurchaseUpdateResult.UnknownPurchase(purchaseId), check(null, PurchaseAction.COMPLETE))
        val completed = purchase(PurchaseState.COMPLETED, transactionId)
        for (action in PurchaseAction.entries) {
            assertEquals(PurchaseUpdateResult.NotPending(completed), check(completed, action, transactionId), action.name)
        }
        val failed = purchase(PurchaseState.FAILED)
        assertEquals(PurchaseUpdateResult.NotPending(failed), check(failed, PurchaseAction.FAIL, null))
    }

    @Test
    fun `a lease is held while it lies in the future`() {
        assertTrue(PurchaseTransitions.isLeased(purchase(leaseUntilOffsetSeconds = 1), NOW))
        assertFalse(PurchaseTransitions.isLeased(purchase(leaseUntilOffsetSeconds = 0), NOW))
        assertFalse(PurchaseTransitions.isLeased(purchase(), NOW))
    }

    @Test
    fun `stale purchases are pending older than two minutes and not leased`() {
        assertTrue(PurchaseTransitions.isStale(purchase(ageSeconds = 120), NOW))
        assertFalse(PurchaseTransitions.isStale(purchase(ageSeconds = 119), NOW))
        assertFalse(PurchaseTransitions.isStale(purchase(PurchaseState.FAILED, ageSeconds = 600), NOW))
        assertFalse(PurchaseTransitions.isStale(purchase(ageSeconds = 600, leaseUntilOffsetSeconds = 30), NOW))
        assertTrue(PurchaseTransitions.isStale(purchase(ageSeconds = 600, leaseUntilOffsetSeconds = 0), NOW))
    }
}
