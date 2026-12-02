package dev.slne.surf.lobby.microservice.cosmetic.db.repository

import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.and
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.eq
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.javatime.CurrentTimestampWithTimeZone
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.deleteWhere
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.selectAll
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.transactions.suspendTransaction
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.upsert
import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.core.common.cosmetic.rpc.CosmeticPlayerData
import dev.slne.surf.lobby.core.common.cosmetic.rpc.StyleResult
import dev.slne.surf.lobby.microservice.cosmetic.db.table.*
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import java.util.*

/** Styles, pet and effect settings and the equipped cosmetics of players. */
object CosmeticPlayerRepository {

    /** Everything stored for the player, read in one transaction. */
    suspend fun findPlayerData(playerUuid: UUID): CosmeticPlayerData = suspendTransaction {
        CosmeticPlayerData(
            playerUuid = playerUuid,
            unlocks = selectUnlocks(playerUuid),
            styles = CosmeticStyleTable.selectAll()
                .where { CosmeticStyleTable.playerUuid eq playerUuid }
                .map {
                    CosmeticStyle(
                        cosmeticId = it[CosmeticStyleTable.cosmeticId],
                        variantKey = it[CosmeticStyleTable.variantKey],
                        color = it[CosmeticStyleTable.color]?.let(CosmeticColor::parse),
                    )
                }
                .toList(),
            petSettings = CosmeticPetSettingsTable.selectAll()
                .where { CosmeticPetSettingsTable.playerUuid eq playerUuid }
                .map {
                    PetSettings(
                        cosmeticId = it[CosmeticPetSettingsTable.cosmeticId],
                        name = it[CosmeticPetSettingsTable.name],
                        showName = it[CosmeticPetSettingsTable.showName],
                        baby = it[CosmeticPetSettingsTable.baby],
                        behavior = it[CosmeticPetSettingsTable.behavior],
                    )
                }
                .toList(),
            effectSettings = CosmeticEffectSettingsTable.selectAll()
                .where { CosmeticEffectSettingsTable.playerUuid eq playerUuid }
                .map { EffectSettings(it[CosmeticEffectSettingsTable.cosmeticId], it[CosmeticEffectSettingsTable.mode]) }
                .toList(),
            equipped = CosmeticEquippedTable.selectAll()
                .where { CosmeticEquippedTable.playerUuid eq playerUuid }
                .map {
                    EquippedCosmetic(
                        slot = it[CosmeticEquippedTable.slot],
                        cosmeticId = it[CosmeticEquippedTable.cosmeticId],
                        equippedAt = it[CosmeticEquippedTable.equippedAt].toInstant(),
                    )
                }
                .toList()
                .sortedBy { it.slot.ordinal },
            outfits = selectOutfits(playerUuid),
        )
    }

    /**
     * Equips [cosmetic] in its slot, replacing what was there, if the player owns it. Check and
     * write are one transaction and the unlock is locked `FOR SHARE` ([ownsCosmeticLocked]), so a
     * concurrent revoke or failed purchase either removes the unlock before (answer `false`) or
     * waits and then removes the equipped row too. Returns whether it was equipped.
     */
    suspend fun saveEquippedIfOwned(playerUuid: UUID, cosmetic: Cosmetic): Boolean = suspendTransaction {
        if (!ownsCosmeticLocked(playerUuid, cosmetic)) return@suspendTransaction false
        CosmeticEquippedTable.upsert(CosmeticEquippedTable.playerUuid, CosmeticEquippedTable.slot) {
            it[this.playerUuid] = playerUuid
            it[this.slot] = cosmetic.slot
            it[this.cosmeticId] = cosmetic.id
            it[this.equippedAt] = CurrentTimestampWithTimeZone
        }
        true
    }

    /** Empties [slot]; returns whether something was equipped. */
    suspend fun deleteEquipped(playerUuid: UUID, slot: CosmeticSlot): Boolean = suspendTransaction {
        CosmeticEquippedTable.deleteWhere {
            (CosmeticEquippedTable.playerUuid eq playerUuid) and (CosmeticEquippedTable.slot eq slot)
        } > 0
    }

    /**
     * Stores [style] of [cosmetic] (with [variant], the entry of `style.variantKey`) if the player
     * owns the cosmetic and the variant; a style without variant and colour removes the row. Check
     * and write are one transaction with the unlocks locked `FOR SHARE` (see
     * [saveEquippedIfOwned]). Returns [StyleResult.Saved] or [StyleResult.NotOwned].
     */
    suspend fun saveStyleIfOwned(
        playerUuid: UUID,
        cosmetic: Cosmetic,
        variant: CosmeticVariant?,
        style: CosmeticStyle,
    ): StyleResult = suspendTransaction {
        if (!ownsCosmeticLocked(playerUuid, cosmetic)) return@suspendTransaction StyleResult.NotOwned(cosmetic.id, null)
        if (variant != null && !ownsVariantLocked(playerUuid, variant)) {
            return@suspendTransaction StyleResult.NotOwned(cosmetic.id, variant.key)
        }
        writeStyle(playerUuid, style)
        StyleResult.Saved(style)
    }

    /** Stores [style]; a style without variant and colour removes the row. Inside a transaction. */
    private suspend fun writeStyle(playerUuid: UUID, style: CosmeticStyle) {
        if (style.variantKey == null && style.color == null) {
            CosmeticStyleTable.deleteWhere {
                (CosmeticStyleTable.playerUuid eq playerUuid) and (CosmeticStyleTable.cosmeticId eq style.cosmeticId)
            }
        } else {
            CosmeticStyleTable.upsert(CosmeticStyleTable.playerUuid, CosmeticStyleTable.cosmeticId) {
                it[this.playerUuid] = playerUuid
                it[this.cosmeticId] = style.cosmeticId
                it[this.variantKey] = style.variantKey
                it[this.color] = style.color?.toHex()
            }
        }
    }

    suspend fun savePetSettings(playerUuid: UUID, settings: PetSettings) {
        suspendTransaction {
            CosmeticPetSettingsTable.upsert(CosmeticPetSettingsTable.playerUuid, CosmeticPetSettingsTable.cosmeticId) {
                it[this.playerUuid] = playerUuid
                it[this.cosmeticId] = settings.cosmeticId
                it[this.name] = settings.name
                it[this.showName] = settings.showName
                it[this.baby] = settings.baby
                it[this.behavior] = settings.behavior
            }
        }
    }

    suspend fun saveEffectSettings(playerUuid: UUID, settings: EffectSettings) {
        suspendTransaction {
            CosmeticEffectSettingsTable.upsert(CosmeticEffectSettingsTable.playerUuid, CosmeticEffectSettingsTable.cosmeticId) {
                it[this.playerUuid] = playerUuid
                it[this.cosmeticId] = settings.cosmeticId
                it[this.mode] = settings.mode
            }
        }
    }
}
