package dev.slne.surf.lobby.microservice.cosmetic.db.repository

import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.SortOrder
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.and
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.eq
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.inList
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.batchInsert
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.deleteWhere
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.select
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.selectAll
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.transactions.suspendTransaction
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.upsert
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import dev.slne.surf.lobby.api.cosmetic.model.Outfit
import dev.slne.surf.lobby.api.cosmetic.model.OutfitItem
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticOutfitItemTable
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticOutfitTable
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.flow.toList
import java.util.*

/** Saved outfits. Validation happens before ([dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules.validateOutfit]). */
object CosmeticOutfitRepository {

    /**
     * Creates or replaces the outfit at [position]: the outfit row keeps its id, its items are
     * replaced by [items].
     */
    suspend fun saveOutfit(playerUuid: UUID, position: Int, name: String, items: List<OutfitItem>): Outfit =
        suspendTransaction {
            CosmeticOutfitTable.upsert(CosmeticOutfitTable.playerUuid, CosmeticOutfitTable.position) {
                it[this.playerUuid] = playerUuid
                it[this.position] = position.toShort()
                it[this.name] = name
            }
            val outfitId = CosmeticOutfitTable.select(CosmeticOutfitTable.id)
                .where { (CosmeticOutfitTable.playerUuid eq playerUuid) and (CosmeticOutfitTable.position eq position.toShort()) }
                .map { it[CosmeticOutfitTable.id] }
                .single()

            CosmeticOutfitItemTable.deleteWhere { CosmeticOutfitItemTable.outfitId eq outfitId }
            CosmeticOutfitItemTable.batchInsert(items, shouldReturnGeneratedValues = false) { item ->
                this[CosmeticOutfitItemTable.outfitId] = outfitId
                this[CosmeticOutfitItemTable.slot] = item.slot
                this[CosmeticOutfitItemTable.cosmeticId] = item.cosmeticId
                this[CosmeticOutfitItemTable.variantKey] = item.variantKey
                this[CosmeticOutfitItemTable.color] = item.color?.toHex()
            }

            Outfit(outfitId, position, name, items.sortedBy { it.slot.ordinal })
        }

    /** Deletes the outfit at [position] (its items cascade); returns whether it existed. */
    suspend fun deleteOutfit(playerUuid: UUID, position: Int): Boolean = suspendTransaction {
        CosmeticOutfitTable.deleteWhere {
            (CosmeticOutfitTable.playerUuid eq playerUuid) and (CosmeticOutfitTable.position eq position.toShort())
        } > 0
    }
}

/** The player's outfits ordered by position, with their items. Must run inside a transaction. */
internal suspend fun selectOutfits(playerUuid: UUID): List<Outfit> {
    val outfits = CosmeticOutfitTable.selectAll()
        .where { CosmeticOutfitTable.playerUuid eq playerUuid }
        .orderBy(CosmeticOutfitTable.position, SortOrder.ASC)
        .map { Triple(it[CosmeticOutfitTable.id], it[CosmeticOutfitTable.position].toInt(), it[CosmeticOutfitTable.name]) }
        .toList()
    if (outfits.isEmpty()) return emptyList()

    val items = CosmeticOutfitItemTable.selectAll()
        .where { CosmeticOutfitItemTable.outfitId inList outfits.map { it.first } }
        .map {
            it[CosmeticOutfitItemTable.outfitId] to OutfitItem(
                slot = it[CosmeticOutfitItemTable.slot],
                cosmeticId = it[CosmeticOutfitItemTable.cosmeticId],
                variantKey = it[CosmeticOutfitItemTable.variantKey],
                color = it[CosmeticOutfitItemTable.color]?.let(CosmeticColor::parse),
            )
        }
        .toList()
        .groupBy({ it.first }, { it.second })

    return outfits.map { (id, position, name) ->
        Outfit(id, position, name, items[id].orEmpty().sortedBy { it.slot.ordinal })
    }
}
