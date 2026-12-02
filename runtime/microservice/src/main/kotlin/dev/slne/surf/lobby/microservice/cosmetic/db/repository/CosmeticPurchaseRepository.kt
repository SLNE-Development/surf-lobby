package dev.slne.surf.lobby.microservice.cosmetic.db.repository

import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.Op
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.ResultRow
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.SortOrder
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.and
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.eq
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.inList
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.isNotNull
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.isNull
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.lessEq
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.or
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.vendors.ForUpdateOption
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.deleteWhere
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.insertIgnore
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.select
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.selectAll
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.transactions.suspendTransaction
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.update
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticUnlock
import dev.slne.surf.lobby.api.cosmetic.model.UnlockSource
import dev.slne.surf.lobby.core.common.cosmetic.purchase.CosmeticPurchase
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseAction
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseState
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseTransitions
import dev.slne.surf.lobby.core.common.cosmetic.rpc.PurchaseStart
import dev.slne.surf.lobby.core.common.cosmetic.rpc.PurchaseUpdateResult
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticPurchaseTable
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticUnlockTable
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticVariantUnlockTable
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import java.time.Duration
import java.util.*

/**
 * Purchases and their state machine ([PurchaseTransitions]). Every transition is a conditional
 * `UPDATE … WHERE purchase_id = ? AND state = 'PENDING' …`, so concurrent callers (several lobby
 * servers, several microservice instances) cannot apply two transitions to the same purchase.
 */
object CosmeticPurchaseRepository {
    /** [createPurchase] retries when the purchase it conflicted with was settled in between. */
    private const val CREATE_ATTEMPTS = 3

    suspend fun findPurchase(purchaseId: UUID): CosmeticPurchase? = suspendTransaction { selectPurchase(purchaseId) }

    /** Id of a PENDING purchase of the same entry by the player, or `null`. */
    suspend fun findPendingPurchaseId(playerUuid: UUID, cosmeticId: String, variantKey: String?): UUID? =
        suspendTransaction { selectPendingPurchaseId(playerUuid, cosmeticId, variantKey) }

    /**
     * Stores [purchase] (state PENDING) with `INSERT … ON CONFLICT DO NOTHING`. The insert loses
     * against an existing row with the same id ([PurchaseStart.DuplicatePurchaseId]) and against
     * another PENDING purchase of the same entry by the player (the partial unique index
     * `cosmetic_purchase_pending_uq`, [PurchaseStart.AlreadyPending]); the index makes the second
     * of two concurrent purchases fail here even though both passed the earlier checks.
     */
    suspend fun createPurchase(purchase: CosmeticPurchase): PurchaseStart = suspendTransaction {
        repeat(CREATE_ATTEMPTS) {
            val inserted = CosmeticPurchaseTable.insertIgnore {
                it[this.purchaseId] = purchase.purchaseId
                it[this.playerUuid] = purchase.playerUuid
                it[this.cosmeticId] = purchase.cosmeticId
                it[this.variantKey] = purchase.variantKey
                it[this.price] = purchase.price
                it[this.transactionId] = null
                it[this.state] = PurchaseState.PENDING
                it[this.createdAt] = purchase.createdAt.toUtc()
                it[this.updatedAt] = purchase.updatedAt.toUtc()
                it[this.leaseUntil] = null
            }.insertedCount > 0
            if (inserted) return@suspendTransaction PurchaseStart.Started(purchase)

            if (selectPurchase(purchase.purchaseId) != null) {
                return@suspendTransaction PurchaseStart.DuplicatePurchaseId(purchase.purchaseId, purchase.cosmeticId, purchase.variantKey)
            }
            val pending = selectPendingPurchaseId(purchase.playerUuid, purchase.cosmeticId, purchase.variantKey)
            if (pending != null) {
                return@suspendTransaction PurchaseStart.AlreadyPending(purchase.cosmeticId, purchase.variantKey, pending)
            }
            // The conflicting purchase was settled in between: try again.
        }
        error("Purchase ${purchase.purchaseId} kept conflicting with a purchase that vanished")
    }

    /**
     * Stores [transactionId] and grants the ownership in the same database transaction. Rejects
     * with [PurchaseUpdateResult.AlreadyOwned] if the player owns the entry through anything but
     * this purchase: the purchase row is locked (`FOR UPDATE`), the player's unlocks are
     * serialized by [lockPlayerUnlocks], and the unlock is inserted *before* the transaction is
     * stored, so an unlock this purchase did not insert (another purchase, a grant, a playtime
     * claim, committed or still running) always answers `AlreadyOwned` and nothing changes.
     */
    suspend fun attachTransaction(purchaseId: UUID, transactionId: UUID): PurchaseUpdateResult = suspendTransaction {
        val current = selectPurchase(purchaseId, lock = true)
        if (current == null || !PurchaseTransitions.isAllowed(current, PurchaseAction.ATTACH_TRANSACTION, transactionId)) {
            return@suspendTransaction PurchaseTransitions.rejection(purchaseId, current, PurchaseAction.ATTACH_TRANSACTION)
        }

        lockPlayerUnlocks(current.playerUuid)
        val (unlock, _) = grantPurchase(current)
        if (unlock.purchaseId != purchaseId) {
            return@suspendTransaction PurchaseUpdateResult.AlreadyOwned(current)
        }

        val updated = CosmeticPurchaseTable.update({
            pending(purchaseId) and
                    (CosmeticPurchaseTable.transactionId.isNull() or (CosmeticPurchaseTable.transactionId eq transactionId))
        }) {
            it[CosmeticPurchaseTable.transactionId] = transactionId
            it[CosmeticPurchaseTable.updatedAt] = nowUtc()
        }
        // The row is locked and was checked above; anything else must roll the unlock back.
        check(updated == 1) { "Purchase $purchaseId changed while it was locked" }

        PurchaseUpdateResult.Updated(checkNotNull(selectPurchase(purchaseId)))
    }

    /** PENDING (with a transaction) -> COMPLETED; clears the lease and re-ensures the ownership. */
    suspend fun completePurchase(purchaseId: UUID): PurchaseUpdateResult = suspendTransaction {
        val updated = CosmeticPurchaseTable.update({
            pending(purchaseId) and CosmeticPurchaseTable.transactionId.isNotNull()
        }) {
            it[CosmeticPurchaseTable.state] = PurchaseState.COMPLETED
            it[CosmeticPurchaseTable.leaseUntil] = null
            it[CosmeticPurchaseTable.updatedAt] = nowUtc()
        }
        val purchase = selectPurchase(purchaseId)
        if (updated == 0 || purchase == null) {
            return@suspendTransaction PurchaseTransitions.rejection(purchaseId, purchase, PurchaseAction.COMPLETE)
        }

        lockPlayerUnlocks(purchase.playerUuid)
        grantPurchase(purchase)
        PurchaseUpdateResult.Updated(purchase)
    }

    /**
     * PENDING -> FAILED; removes every unlock granted by the purchase and unequips the cosmetic if
     * its base unlock was removed.
     */
    suspend fun failPurchase(purchaseId: UUID): PurchaseUpdateResult = suspendTransaction {
        val updated = CosmeticPurchaseTable.update({ pending(purchaseId) }) {
            it[CosmeticPurchaseTable.state] = PurchaseState.FAILED
            it[CosmeticPurchaseTable.leaseUntil] = null
            it[CosmeticPurchaseTable.updatedAt] = nowUtc()
        }
        val purchase = selectPurchase(purchaseId)
        if (updated == 0 || purchase == null) {
            return@suspendTransaction PurchaseTransitions.rejection(purchaseId, purchase, PurchaseAction.FAIL)
        }

        lockPlayerUnlocks(purchase.playerUuid)
        CosmeticVariantUnlockTable.deleteWhere { CosmeticVariantUnlockTable.purchaseId eq purchaseId }
        val baseRemoved = CosmeticUnlockTable.deleteWhere { CosmeticUnlockTable.purchaseId eq purchaseId } > 0
        if (baseRemoved) deleteEquippedCosmetic(purchase.playerUuid, purchase.cosmeticId)

        PurchaseUpdateResult.Updated(purchase)
    }

    /**
     * Claims at most [limit] stale purchases (see [PurchaseTransitions.isStale]) for [lease]:
     * the rows are locked with `FOR UPDATE SKIP LOCKED`, so concurrent claims never return the
     * same purchase, and `lease_until` is set so later claims skip them until the lease expires.
     */
    suspend fun claimStalePurchases(limit: Int, lease: Duration): List<CosmeticPurchase> = suspendTransaction {
        val now = nowUtc()
        val candidates = CosmeticPurchaseTable.selectAll()
            .where {
                (CosmeticPurchaseTable.state eq PurchaseState.PENDING) and
                        (CosmeticPurchaseTable.createdAt lessEq now.minus(PurchaseTransitions.STALE_AFTER)) and
                        (CosmeticPurchaseTable.leaseUntil.isNull() or (CosmeticPurchaseTable.leaseUntil lessEq now))
            }
            .orderBy(CosmeticPurchaseTable.createdAt, SortOrder.ASC)
            .limit(limit)
            .forUpdate(ForUpdateOption.PostgreSQL.ForUpdate(ForUpdateOption.PostgreSQL.MODE.SKIP_LOCKED))
            .map { it.toPurchase() }
            .toList()
        if (candidates.isEmpty()) return@suspendTransaction emptyList()

        val ids = candidates.map { it.purchaseId }
        val leaseUntil = now.plus(lease)
        CosmeticPurchaseTable.update({
            (CosmeticPurchaseTable.purchaseId inList ids) and (CosmeticPurchaseTable.state eq PurchaseState.PENDING)
        }) {
            it[CosmeticPurchaseTable.leaseUntil] = leaseUntil
        }
        candidates.map { it.copy(leaseUntil = leaseUntil.toInstant()) }
    }
}

private fun pending(purchaseId: UUID): Op<Boolean> =
    (CosmeticPurchaseTable.purchaseId eq purchaseId) and (CosmeticPurchaseTable.state eq PurchaseState.PENDING)

/**
 * Grants the purchased entry with the purchase id, unless the player has an unlock already.
 * Returns the stored unlock (the existing one if there was one) and whether it was inserted now.
 */
private suspend fun grantPurchase(purchase: CosmeticPurchase): Pair<CosmeticUnlock, Boolean> =
    insertUnlockIfMissing(
        purchase.playerUuid,
        purchase.cosmeticId,
        purchase.variantKey,
        UnlockSource.PURCHASE,
        purchase.purchaseId
    )

private suspend fun selectPendingPurchaseId(playerUuid: UUID, cosmeticId: String, variantKey: String?): UUID? =
    CosmeticPurchaseTable.select(CosmeticPurchaseTable.purchaseId)
        .where {
            (CosmeticPurchaseTable.playerUuid eq playerUuid) and
                    (CosmeticPurchaseTable.cosmeticId eq cosmeticId) and
                    (if (variantKey == null) CosmeticPurchaseTable.variantKey.isNull() else CosmeticPurchaseTable.variantKey eq variantKey) and
                    (CosmeticPurchaseTable.state eq PurchaseState.PENDING)
        }
        .map { it[CosmeticPurchaseTable.purchaseId] }
        .firstOrNull()

private suspend fun selectPurchase(purchaseId: UUID, lock: Boolean = false): CosmeticPurchase? {
    val query = CosmeticPurchaseTable.selectAll().where { CosmeticPurchaseTable.purchaseId eq purchaseId }
    val locked = if (lock) query.forUpdate(ForUpdateOption.ForUpdate) else query
    return locked.map { it.toPurchase() }.firstOrNull()
}

private fun ResultRow.toPurchase() = CosmeticPurchase(
    purchaseId = this[CosmeticPurchaseTable.purchaseId],
    playerUuid = this[CosmeticPurchaseTable.playerUuid],
    cosmeticId = this[CosmeticPurchaseTable.cosmeticId],
    variantKey = this[CosmeticPurchaseTable.variantKey],
    price = this[CosmeticPurchaseTable.price],
    transactionId = this[CosmeticPurchaseTable.transactionId],
    state = this[CosmeticPurchaseTable.state],
    createdAt = this[CosmeticPurchaseTable.createdAt].toInstant(),
    updatedAt = this[CosmeticPurchaseTable.updatedAt].toInstant(),
    leaseUntil = this[CosmeticPurchaseTable.leaseUntil]?.toInstant(),
)
