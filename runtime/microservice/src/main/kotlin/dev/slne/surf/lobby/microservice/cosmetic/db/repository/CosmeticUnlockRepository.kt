package dev.slne.surf.lobby.microservice.cosmetic.db.repository

import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.JoinType
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.SortOrder
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.and
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.eq
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.lessEq
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.deleteWhere
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.select
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.selectAll
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.transactions.suspendTransaction
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.update
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticUnlock
import dev.slne.surf.lobby.api.cosmetic.model.OwnedTrophy
import dev.slne.surf.lobby.api.cosmetic.model.UnlockSource
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.microservice.cosmetic.db.table.*
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import java.util.*

/** Unlocks of cosmetics and variants. */
object CosmeticUnlockRepository {

    /** The player's unlock of the cosmetic ([variantKey] `null`) or of the variant, or `null`. */
    suspend fun findUnlock(playerUuid: UUID, cosmeticId: String, variantKey: String?): CosmeticUnlock? =
        suspendTransaction { selectUnlock(playerUuid, cosmeticId, variantKey) }

    /**
     * Stores the unlock unless it exists. Returns the stored unlock and whether it is new.
     */
    suspend fun grant(
        playerUuid: UUID,
        cosmeticId: String,
        variantKey: String?,
        source: UnlockSource,
    ): Pair<CosmeticUnlock, Boolean> = suspendTransaction {
        lockPlayerUnlocks(playerUuid)
        insertUnlockIfMissing(playerUuid, cosmeticId, variantKey, source, purchaseId = null)
    }

    /**
     * Base ([variantKey] `null`): deletes the cosmetic's unlock, all its variant unlocks and the
     * equipped row. Variant: deletes the variant unlock and resets styles selecting it.
     * Returns whether the requested unlock existed.
     */
    suspend fun revoke(playerUuid: UUID, cosmeticId: String, variantKey: String?): Boolean = suspendTransaction {
        lockPlayerUnlocks(playerUuid)
        if (variantKey == null) {
            CosmeticVariantUnlockTable.deleteWhere {
                (CosmeticVariantUnlockTable.playerUuid eq playerUuid) and (CosmeticVariantUnlockTable.cosmeticId eq cosmeticId)
            }
            val removed = CosmeticUnlockTable.deleteWhere {
                (CosmeticUnlockTable.playerUuid eq playerUuid) and (CosmeticUnlockTable.cosmeticId eq cosmeticId)
            } > 0
            deleteEquippedCosmetic(playerUuid, cosmeticId)
            removed
        } else {
            val removed = CosmeticVariantUnlockTable.deleteWhere {
                (CosmeticVariantUnlockTable.playerUuid eq playerUuid) and
                        (CosmeticVariantUnlockTable.cosmeticId eq cosmeticId) and
                        (CosmeticVariantUnlockTable.variantKey eq variantKey)
            } > 0
            CosmeticStyleTable.update({
                (CosmeticStyleTable.playerUuid eq playerUuid) and
                        (CosmeticStyleTable.cosmeticId eq cosmeticId) and
                        (CosmeticStyleTable.variantKey eq variantKey)
            }) {
                it[CosmeticStyleTable.variantKey] = null
            }
            removed
        }
    }

    /**
     * Grants every published PLAYTIME cosmetic and variant with `playtime_hours <= playtimeHours`
     * the player does not own yet. Returns the new unlocks.
     */
    suspend fun claimPlaytime(playerUuid: UUID, playtimeHours: Int): List<CosmeticUnlock> = suspendTransaction {
        lockPlayerUnlocks(playerUuid)
        val cosmeticIds = CosmeticTable.select(CosmeticTable.id)
            .where {
                (CosmeticTable.unlockType eq UnlockType.PLAYTIME) and
                        (CosmeticTable.published eq true) and
                        (CosmeticTable.playtimeHours lessEq playtimeHours)
            }
            .map { it[CosmeticTable.id] }
            .toList()
        val variants = CosmeticVariantTable.select(CosmeticVariantTable.cosmeticId, CosmeticVariantTable.variantKey)
            .where {
                (CosmeticVariantTable.unlockType eq UnlockType.PLAYTIME) and
                        (CosmeticVariantTable.published eq true) and
                        (CosmeticVariantTable.playtimeHours lessEq playtimeHours)
            }
            .map { it[CosmeticVariantTable.cosmeticId] to it[CosmeticVariantTable.variantKey] }
            .toList()

        val unlocked = ArrayList<CosmeticUnlock>()
        for (cosmeticId in cosmeticIds) {
            val (unlock, new) = insertUnlockIfMissing(playerUuid, cosmeticId, null, UnlockSource.PLAYTIME, null)
            if (new) unlocked += unlock
        }
        for ((cosmeticId, variantKey) in variants) {
            val (unlock, new) = insertUnlockIfMissing(playerUuid, cosmeticId, variantKey, UnlockSource.PLAYTIME, null)
            if (new) unlocked += unlock
        }
        unlocked
    }

    /** The player's trophies (unlocks of TROPHY cosmetics), oldest first, with whether each is equipped. */
    suspend fun findTrophies(playerUuid: UUID): List<OwnedTrophy> = suspendTransaction {
        val equipped = CosmeticEquippedTable.select(CosmeticEquippedTable.cosmeticId)
            .where { (CosmeticEquippedTable.playerUuid eq playerUuid) and (CosmeticEquippedTable.slot eq CosmeticSlot.TROPHY) }
            .map { it[CosmeticEquippedTable.cosmeticId] }
            .toList()
            .toSet()

        CosmeticUnlockTable
            .join(CosmeticTable, JoinType.INNER, CosmeticUnlockTable.cosmeticId, CosmeticTable.id)
            .select(CosmeticUnlockTable.cosmeticId, CosmeticUnlockTable.unlockedAt)
            .where { (CosmeticUnlockTable.playerUuid eq playerUuid) and (CosmeticTable.slot eq CosmeticSlot.TROPHY) }
            .orderBy(CosmeticUnlockTable.unlockedAt to SortOrder.ASC, CosmeticUnlockTable.cosmeticId to SortOrder.ASC)
            .map {
                val cosmeticId = it[CosmeticUnlockTable.cosmeticId]
                OwnedTrophy(cosmeticId, it[CosmeticUnlockTable.unlockedAt].toInstant(), cosmeticId in equipped)
            }
            .toList()
    }

    /** Every base and variant unlock of the player. */
    suspend fun findUnlocks(playerUuid: UUID): List<CosmeticUnlock> = suspendTransaction { selectUnlocks(playerUuid) }
}

/** Every base and variant unlock of the player. Must run inside a transaction. */
internal suspend fun selectUnlocks(playerUuid: UUID): List<CosmeticUnlock> {
    val base = CosmeticUnlockTable.selectAll()
        .where { CosmeticUnlockTable.playerUuid eq playerUuid }
        .map { it.toBaseUnlock() }
        .toList()
    val variants = CosmeticVariantUnlockTable.selectAll()
        .where { CosmeticVariantUnlockTable.playerUuid eq playerUuid }
        .map { it.toVariantUnlock() }
        .toList()
    return base + variants
}
