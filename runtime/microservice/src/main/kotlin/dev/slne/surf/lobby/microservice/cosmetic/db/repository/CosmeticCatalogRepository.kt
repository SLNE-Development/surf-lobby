package dev.slne.surf.lobby.microservice.cosmetic.db.repository

import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.Column
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.ResultRow
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.Table
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.eq
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.Query
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.selectAll
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.transactions.suspendTransaction
import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.microservice.cosmetic.db.table.*
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList

/**
 * Reads the catalog tables. Never caches: every call reads the current rows (surf-web may have
 * changed them a moment ago).
 */
object CosmeticCatalogRepository {

    /** The whole catalog, assembled and validated. */
    suspend fun findCatalog(): AssembledCatalog = suspendTransaction {
        CosmeticCatalogAssembler.assemble(loadCatalogParts(null))
    }

    /** The catalog entry [cosmeticId], assembled and validated (it may be in [AssembledCatalog.invalid]). */
    suspend fun findCosmetic(cosmeticId: String): AssembledCatalog = suspendTransaction {
        CosmeticCatalogAssembler.assemble(loadCatalogParts(cosmeticId))
    }
}

/** Reads every catalog row, or only those of [cosmeticId]. Must run inside a transaction. */
internal suspend fun loadCatalogParts(cosmeticId: String?): CatalogParts {
    fun Table.rows(idColumn: Column<String>): Query =
        if (cosmeticId == null) selectAll() else selectAll().where { idColumn eq cosmeticId }

    return CatalogParts(
        cosmetics = CosmeticTable.rows(CosmeticTable.id).map { it.toCosmetic() }.toList(),
        variants = CosmeticVariantTable.rows(CosmeticVariantTable.cosmeticId).map { it.toVariant() }.toList(),
        pets = CosmeticPetTable.rows(CosmeticPetTable.cosmeticId)
            .map { it[CosmeticPetTable.cosmeticId] to it.toPetDetails() }.toList().toMap(),
        petAbilities = CosmeticPetAbilityTable.rows(CosmeticPetAbilityTable.cosmeticId)
            .map { it[CosmeticPetAbilityTable.cosmeticId] to it[CosmeticPetAbilityTable.ability] }.toList(),
        effects = CosmeticEffectTable.rows(CosmeticEffectTable.cosmeticId)
            .map { it[CosmeticEffectTable.cosmeticId] to it.toEffectDetails() }.toList().toMap(),
        gadgets = CosmeticGadgetTable.rows(CosmeticGadgetTable.cosmeticId)
            .map { it[CosmeticGadgetTable.cosmeticId] to it.toGadgetDetails() }.toList().toMap(),
        titles = CosmeticTitleTable.rows(CosmeticTitleTable.cosmeticId)
            .map { it[CosmeticTitleTable.cosmeticId] to it.toTitleDetails() }.toList().toMap(),
        emotes = CosmeticEmoteTable.rows(CosmeticEmoteTable.cosmeticId)
            .map { it[CosmeticEmoteTable.cosmeticId] to EmoteDetails(it[CosmeticEmoteTable.glyph]) }.toList().toMap(),
    )
}

private fun ResultRow.toCosmetic() = Cosmetic(
    id = this[CosmeticTable.id],
    slot = this[CosmeticTable.slot],
    nameKey = this[CosmeticTable.name],
    descriptionKey = this[CosmeticTable.description],
    rarity = this[CosmeticTable.rarity],
    model = this[CosmeticTable.model],
    tintable = this[CosmeticTable.tintable],
    defaultColor = this[CosmeticTable.defaultColor]?.let(CosmeticColor::parse),
    unlockType = this[CosmeticTable.unlockType],
    price = this[CosmeticTable.price],
    playtimeHours = this[CosmeticTable.playtimeHours],
    unlockHintKey = this[CosmeticTable.unlockHint],
    availableFrom = this[CosmeticTable.availableFrom]?.toInstant(),
    availableUntil = this[CosmeticTable.availableUntil]?.toInstant(),
    sortOrder = this[CosmeticTable.sortOrder],
    published = this[CosmeticTable.published],
    enabled = this[CosmeticTable.enabled],
    updatedAt = this[CosmeticTable.updatedAt].toInstant(),
)

private fun ResultRow.toVariant() = CosmeticVariant(
    cosmeticId = this[CosmeticVariantTable.cosmeticId],
    key = this[CosmeticVariantTable.variantKey],
    nameKey = this[CosmeticVariantTable.name],
    descriptionKey = this[CosmeticVariantTable.description],
    model = this[CosmeticVariantTable.model],
    petVariant = this[CosmeticVariantTable.petVariant],
    tintable = this[CosmeticVariantTable.tintable],
    defaultColor = this[CosmeticVariantTable.defaultColor]?.let(CosmeticColor::parse),
    unlockType = this[CosmeticVariantTable.unlockType],
    price = this[CosmeticVariantTable.price],
    playtimeHours = this[CosmeticVariantTable.playtimeHours],
    unlockHintKey = this[CosmeticVariantTable.unlockHint],
    sortOrder = this[CosmeticVariantTable.sortOrder],
    published = this[CosmeticVariantTable.published],
    enabled = this[CosmeticVariantTable.enabled],
)

private fun ResultRow.toPetDetails() = PetDetails(
    entityType = this[CosmeticPetTable.entityType],
    canBeBaby = this[CosmeticPetTable.canBeBaby],
)

private fun ResultRow.toEffectDetails() = EffectDetails(
    shape = this[CosmeticEffectTable.shape],
    particle = this[CosmeticEffectTable.particle],
    radius = this[CosmeticEffectTable.radius],
    height = this[CosmeticEffectTable.height],
    density = this[CosmeticEffectTable.density].toInt(),
    sound = this[CosmeticEffectTable.sound],
)

private fun ResultRow.toGadgetDetails() = GadgetDetails(
    type = this[CosmeticGadgetTable.gadgetType],
    cooldownSeconds = this[CosmeticGadgetTable.cooldownSeconds].toInt(),
    maxRange = this[CosmeticGadgetTable.maxRange]?.toInt(),
)

private fun ResultRow.toTitleDetails() = TitleDetails(
    text = this[CosmeticTitleTable.text],
    color = CosmeticColor.parse(this[CosmeticTitleTable.color]) ?: CosmeticColor.of(0xFFFFFF),
)
