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

    @Test
    fun `attach is idempotent for the same transaction only`() {
        assertTrue(PurchaseTransitions.isAllowed(purchase(), PurchaseAction.ATTACH_TRANSACTION, transactionId))
        assertTrue(PurchaseTransitions.isAllowed(purchase(transactionId = transactionId), PurchaseAction.ATTACH_TRANSACTION, transactionId))
        assertFalse(PurchaseTransitions.isAllowed(purchase(transactionId = UUID.randomUUID()), PurchaseAction.ATTACH_TRANSACTION, transactionId))
    }

    @Test
    fun `complete needs an attached transaction while fail does not`() {
        assertFalse(PurchaseTransitions.isAllowed(purchase(), PurchaseAction.COMPLETE))
        assertTrue(PurchaseTransitions.isAllowed(purchase(transactionId = transactionId), PurchaseAction.COMPLETE))
        assertTrue(PurchaseTransitions.isAllowed(purchase(), PurchaseAction.FAIL))
        assertFalse(PurchaseTransitions.isAllowed(purchase(PurchaseState.COMPLETED, transactionId), PurchaseAction.FAIL))
    }

    @Test
    fun `rejections explain why nothing changed`() {
        assertEquals(PurchaseUpdateResult.UnknownPurchase(purchaseId), PurchaseTransitions.rejection(purchaseId, null, PurchaseAction.COMPLETE))
        val completed = purchase(PurchaseState.COMPLETED, transactionId)
        assertEquals(PurchaseUpdateResult.NotPending(completed), PurchaseTransitions.rejection(purchaseId, completed, PurchaseAction.FAIL))
        val pending = purchase()
        assertEquals(PurchaseUpdateResult.TransactionMismatch(pending), PurchaseTransitions.rejection(purchaseId, pending, PurchaseAction.COMPLETE))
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
