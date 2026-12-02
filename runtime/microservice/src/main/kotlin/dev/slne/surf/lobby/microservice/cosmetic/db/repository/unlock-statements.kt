package dev.slne.surf.lobby.microservice.cosmetic.db.repository

import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.ResultRow
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.TextColumnType
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.and
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.eq
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.vendors.ForUpdateOption
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.deleteWhere
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.javatime.CurrentTimestampWithTimeZone
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.insertIgnore
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.selectAll
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.transactions.TransactionManager
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticUnlock
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.api.cosmetic.model.UnlockSource
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticEquippedTable
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticPurchaseSql
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticUnlockTable
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticVariantUnlockTable
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import java.time.OffsetDateTime
import java.util.*

/*
 * Unlock statements shared by several repositories. None of them opens a transaction: they must
 * be called inside the caller's suspendTransaction so they become part of it.
 */

/**
 * Takes the per-player advisory lock ([CosmeticPurchaseSql.PLAYER_LOCK]) for the rest of the
 * current transaction. Every path that reads and then writes the player's unlocks takes it first,
 * so two such paths for the same player (two purchases, a purchase and a grant) run one after the
 * other instead of both acting on a snapshot without the other's unlock.
 */
internal suspend fun lockPlayerUnlocks(playerUuid: UUID) {
    // Collected, so the statement really runs (R2DBC executes lazily).
    TransactionManager.current()
        .exec(CosmeticPurchaseSql.PLAYER_LOCK, listOf(TextColumnType() to playerUuid.toString())) { 1 }
        ?.toList()
}

/**
 * `CURRENT_TIMESTAMP` of the database (the start of the current transaction). Every stored
 * timestamp and every comparison with one uses this clock, so instances with skewed JVM clocks
 * agree on ages and leases.
 */
internal suspend fun databaseNow(): OffsetDateTime =
    checkNotNull(
        TransactionManager.current()
            .exec("SELECT CURRENT_TIMESTAMP") { it.get(0, OffsetDateTime::class.java) }
            ?.toList()
            ?.singleOrNull()
    ) { "The database returned no CURRENT_TIMESTAMP" }

internal fun ResultRow.toBaseUnlock() = CosmeticUnlock(
    cosmeticId = this[CosmeticUnlockTable.cosmeticId],
    variantKey = null,
    source = this[CosmeticUnlockTable.unlockSource],
    purchaseId = this[CosmeticUnlockTable.purchaseId],
    unlockedAt = this[CosmeticUnlockTable.unlockedAt].toInstant(),
)

internal fun ResultRow.toVariantUnlock() = CosmeticUnlock(
    cosmeticId = this[CosmeticVariantUnlockTable.cosmeticId],
    variantKey = this[CosmeticVariantUnlockTable.variantKey],
    source = this[CosmeticVariantUnlockTable.unlockSource],
    purchaseId = this[CosmeticVariantUnlockTable.purchaseId],
    unlockedAt = this[CosmeticVariantUnlockTable.unlockedAt].toInstant(),
)

/**
 * The player's unlock of the cosmetic ([variantKey] `null`) or of the variant, or `null`. With
 * [lockShared] the row is read `FOR SHARE`: until the caller's transaction ends nobody can delete
 * it (a revoke or a failed purchase waits), so a write that depends on the ownership cannot
 * interleave with its removal.
 */
internal suspend fun selectUnlock(
    playerUuid: UUID,
    cosmeticId: String,
    variantKey: String?,
    lockShared: Boolean = false,
): CosmeticUnlock? =
    if (variantKey == null) {
        CosmeticUnlockTable.selectAll()
            .where { (CosmeticUnlockTable.playerUuid eq playerUuid) and (CosmeticUnlockTable.cosmeticId eq cosmeticId) }
            .let { if (lockShared) it.forUpdate(ForUpdateOption.PostgreSQL.ForShare()) else it }
            .map { it.toBaseUnlock() }
            .firstOrNull()
    } else {
        CosmeticVariantUnlockTable.selectAll()
            .where {
                (CosmeticVariantUnlockTable.playerUuid eq playerUuid) and
                        (CosmeticVariantUnlockTable.cosmeticId eq cosmeticId) and
                        (CosmeticVariantUnlockTable.variantKey eq variantKey)
            }
            .let { if (lockShared) it.forUpdate(ForUpdateOption.PostgreSQL.ForShare()) else it }
            .map { it.toVariantUnlock() }
            .firstOrNull()
    }

/**
 * Whether the player owns [cosmetic] ([CosmeticRules.ownsCosmetic]); an unlock it relies on is
 * locked `FOR SHARE` (see [selectUnlock]).
 */
internal suspend fun ownsCosmeticLocked(playerUuid: UUID, cosmetic: Cosmetic): Boolean =
    CosmeticRules.ownsCosmetic(
        cosmetic,
        !cosmetic.unlockType.ownedWithoutUnlock && selectUnlock(playerUuid, cosmetic.id, null, lockShared = true) != null,
    )

/**
 * Whether the player owns [variant] ([CosmeticRules.ownsVariant]); an unlock it relies on is
 * locked `FOR SHARE` (see [selectUnlock]).
 */
internal suspend fun ownsVariantLocked(playerUuid: UUID, variant: CosmeticVariant): Boolean =
    CosmeticRules.ownsVariant(
        variant,
        !variant.unlockType.ownedWithoutUnlock &&
                selectUnlock(playerUuid, variant.cosmeticId, variant.key, lockShared = true) != null,
    )

/**
 * Inserts the unlock unless the player already has one (`ON CONFLICT DO NOTHING`). Returns the
 * stored unlock and whether it was inserted now.
 */
internal suspend fun insertUnlockIfMissing(
    playerUuid: UUID,
    cosmeticId: String,
    variantKey: String?,
    source: UnlockSource,
    purchaseId: UUID?,
): Pair<CosmeticUnlock, Boolean> {
    val inserted = if (variantKey == null) {
        CosmeticUnlockTable.insertIgnore {
            it[this.playerUuid] = playerUuid
            it[this.cosmeticId] = cosmeticId
            it[this.unlockSource] = source
            it[this.purchaseId] = purchaseId
            it[this.unlockedAt] = CurrentTimestampWithTimeZone
        }.insertedCount > 0
    } else {
        CosmeticVariantUnlockTable.insertIgnore {
            it[this.playerUuid] = playerUuid
            it[this.cosmeticId] = cosmeticId
            it[this.variantKey] = variantKey
            it[this.unlockSource] = source
            it[this.purchaseId] = purchaseId
            it[this.unlockedAt] = CurrentTimestampWithTimeZone
        }.insertedCount > 0
    }
    val unlock = checkNotNull(selectUnlock(playerUuid, cosmeticId, variantKey)) {
        "Unlock $playerUuid/$cosmeticId/${variantKey ?: "-"} vanished right after it was stored"
    }
    return unlock to inserted
}

/** Removes the player's equipped row of [cosmeticId], in whatever slot. */
internal suspend fun deleteEquippedCosmetic(playerUuid: UUID, cosmeticId: String): Int =
    CosmeticEquippedTable.deleteWhere {
        (CosmeticEquippedTable.playerUuid eq playerUuid) and (CosmeticEquippedTable.cosmeticId eq cosmeticId)
    }
