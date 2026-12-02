package dev.slne.surf.lobby.microservice.cosmetic.db.repository

import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.ResultRow
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.and
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.eq
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.deleteWhere
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.insertIgnore
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.selectAll
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticUnlock
import dev.slne.surf.lobby.api.cosmetic.model.UnlockSource
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticEquippedTable
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticUnlockTable
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticVariantUnlockTable
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.*

/*
 * Unlock statements shared by several repositories. None of them opens a transaction: they must
 * be called inside the caller's suspendTransaction so they become part of it.
 */

internal fun nowUtc(): OffsetDateTime = OffsetDateTime.now(ZoneOffset.UTC)

internal fun Instant.toUtc(): OffsetDateTime = atOffset(ZoneOffset.UTC)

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

/** The player's unlock of the cosmetic ([variantKey] `null`) or of the variant, or `null`. */
internal suspend fun selectUnlock(playerUuid: UUID, cosmeticId: String, variantKey: String?): CosmeticUnlock? =
    if (variantKey == null) {
        CosmeticUnlockTable.selectAll()
            .where { (CosmeticUnlockTable.playerUuid eq playerUuid) and (CosmeticUnlockTable.cosmeticId eq cosmeticId) }
            .map { it.toBaseUnlock() }
            .firstOrNull()
    } else {
        CosmeticVariantUnlockTable.selectAll()
            .where {
                (CosmeticVariantUnlockTable.playerUuid eq playerUuid) and
                        (CosmeticVariantUnlockTable.cosmeticId eq cosmeticId) and
                        (CosmeticVariantUnlockTable.variantKey eq variantKey)
            }
            .map { it.toVariantUnlock() }
            .firstOrNull()
    }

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
    val now = nowUtc()
    val inserted = if (variantKey == null) {
        CosmeticUnlockTable.insertIgnore {
            it[this.playerUuid] = playerUuid
            it[this.cosmeticId] = cosmeticId
            it[this.unlockSource] = source
            it[this.purchaseId] = purchaseId
            it[this.unlockedAt] = now
        }.insertedCount > 0
    } else {
        CosmeticVariantUnlockTable.insertIgnore {
            it[this.playerUuid] = playerUuid
            it[this.cosmeticId] = cosmeticId
            it[this.variantKey] = variantKey
            it[this.unlockSource] = source
            it[this.purchaseId] = purchaseId
            it[this.unlockedAt] = now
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
