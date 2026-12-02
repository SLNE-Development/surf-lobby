package dev.slne.surf.lobby.microservice.cosmetic.db.table

import dev.slne.surf.database.columns.nativeUuid
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.ReferenceOption
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.Table
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.javatime.CurrentTimestampWithTimeZone
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.EffectMode
import dev.slne.surf.lobby.api.cosmetic.model.PetBehavior
import dev.slne.surf.lobby.api.cosmetic.model.UnlockSource
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseState
import dev.slne.surf.lobby.microservice.LobbySchemas
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.EQUIPPABLE_SLOT_RULE
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.PURCHASE_ID_RULE
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.colorFormat
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.compare
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.enumIn
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.notBlank

/*
 * Player tables: written only by the microservice (surf-web reads them). Every table lives in
 * LobbySchemas.cosmetics. docs/cosmetics-schema.md lists every column and constraint.
 */

private fun table(name: String) = "${LobbySchemas.cosmetics}.$name"

private fun Table.cosmeticReference(fkName: String) = reference(
    "cosmetic_id", CosmeticTable.id,
    onDelete = ReferenceOption.CASCADE, onUpdate = ReferenceOption.CASCADE,
    fkName = fkName
)

/** `cosmetic_unlock`: cosmetics a player owns through an unlock. */
object CosmeticUnlockTable : Table(table("cosmetic_unlock")) {
    val playerUuid = nativeUuid("player_uuid")
    val cosmeticId = cosmeticReference("cosmetic_unlock_cosmetic_fk")
    val unlockSource = enumerationByName<UnlockSource>("source", 16)
    val purchaseId = nativeUuid("purchase_id").nullable()
    val unlockedAt = timestampWithTimeZone("unlocked_at").defaultExpression(CurrentTimestampWithTimeZone)

    override val primaryKey = PrimaryKey(playerUuid, cosmeticId, name = "cosmetic_unlock_pk")

    init {
        checkSql("cosmetic_unlock_source_check", enumIn("source", UnlockSource.entries))
        checkSql("cosmetic_unlock_purchase_rule", PURCHASE_ID_RULE)
        index("cosmetic_unlock_purchase_idx", false, purchaseId)
    }
}

/** `cosmetic_variant_unlock`: variants a player owns through an unlock. */
object CosmeticVariantUnlockTable : Table(table("cosmetic_variant_unlock")) {
    val playerUuid = nativeUuid("player_uuid")
    val cosmeticId = varchar("cosmetic_id", 64)
    val variantKey = varchar("variant_key", 32)
    val unlockSource = enumerationByName<UnlockSource>("source", 16)
    val purchaseId = nativeUuid("purchase_id").nullable()
    val unlockedAt = timestampWithTimeZone("unlocked_at").defaultExpression(CurrentTimestampWithTimeZone)

    override val primaryKey = PrimaryKey(playerUuid, cosmeticId, variantKey, name = "cosmetic_variant_unlock_pk")

    init {
        foreignKey(
            cosmeticId to CosmeticVariantTable.cosmeticId,
            variantKey to CosmeticVariantTable.variantKey,
            onUpdate = ReferenceOption.CASCADE,
            onDelete = ReferenceOption.CASCADE,
            name = "cosmetic_variant_unlock_variant_fk"
        )
        checkSql("cosmetic_variant_unlock_source_check", enumIn("source", UnlockSource.entries))
        checkSql("cosmetic_variant_unlock_purchase_rule", PURCHASE_ID_RULE)
        index("cosmetic_variant_unlock_purchase_idx", false, purchaseId)
    }
}

/** `cosmetic_style`: selected variant and colour per owned cosmetic. */
object CosmeticStyleTable : Table(table("cosmetic_style")) {
    val playerUuid = nativeUuid("player_uuid")
    val cosmeticId = cosmeticReference("cosmetic_style_cosmetic_fk")
    val variantKey = varchar("variant_key", 32).nullable()
    val color = char("color", 7).nullable()

    override val primaryKey = PrimaryKey(playerUuid, cosmeticId, name = "cosmetic_style_pk")

    init {
        checkSql("cosmetic_style_color_format", colorFormat("color"))
    }
}

/** `cosmetic_pet_settings`: name, baby form and behaviour per owned pet. */
object CosmeticPetSettingsTable : Table(table("cosmetic_pet_settings")) {
    val playerUuid = nativeUuid("player_uuid")
    val cosmeticId = cosmeticReference("cosmetic_pet_settings_cosmetic_fk")
    val name = varchar("name", 16).nullable()
    val showName = bool("show_name").default(true)
    val baby = bool("baby").default(false)
    val behavior = enumerationByName<PetBehavior>("behavior", 16).default(PetBehavior.FOLLOW)

    override val primaryKey = PrimaryKey(playerUuid, cosmeticId, name = "cosmetic_pet_settings_pk")

    init {
        checkSql("cosmetic_pet_settings_behavior_check", enumIn("behavior", PetBehavior.entries))
        checkSql("cosmetic_pet_settings_name_not_blank", notBlank("name"))
    }
}

/** `cosmetic_effect_settings`: display mode per owned effect. */
object CosmeticEffectSettingsTable : Table(table("cosmetic_effect_settings")) {
    val playerUuid = nativeUuid("player_uuid")
    val cosmeticId = cosmeticReference("cosmetic_effect_settings_cosmetic_fk")
    val mode = enumerationByName<EffectMode>("mode", 16).default(EffectMode.ALWAYS)

    override val primaryKey = PrimaryKey(playerUuid, cosmeticId, name = "cosmetic_effect_settings_pk")

    init {
        checkSql("cosmetic_effect_settings_mode_check", enumIn("mode", EffectMode.entries))
    }
}

/** `cosmetic_equipped`: the equipped cosmetic per player and slot. */
object CosmeticEquippedTable : Table(table("cosmetic_equipped")) {
    val playerUuid = nativeUuid("player_uuid")
    val slot = enumerationByName<CosmeticSlot>("slot", 16)
    val cosmeticId = cosmeticReference("cosmetic_equipped_cosmetic_fk")
    val equippedAt = timestampWithTimeZone("equipped_at").defaultExpression(CurrentTimestampWithTimeZone)

    override val primaryKey = PrimaryKey(playerUuid, slot, name = "cosmetic_equipped_pk")

    init {
        checkSql("cosmetic_equipped_slot_check", enumIn("slot", CosmeticSlot.entries))
        checkSql("cosmetic_equipped_slot_equippable", EQUIPPABLE_SLOT_RULE)
    }
}

/** `cosmetic_outfit`: saved outfits, unique per player and position. */
object CosmeticOutfitTable : Table(table("cosmetic_outfit")) {
    val id = long("id").autoIncrement()
    val playerUuid = nativeUuid("player_uuid")
    val position = short("position")
    val name = varchar("name", 24)

    override val primaryKey = PrimaryKey(id, name = "cosmetic_outfit_pk")

    init {
        uniqueIndex("cosmetic_outfit_player_position_uq", playerUuid, position)
        checkSql("cosmetic_outfit_position_not_negative", compare("position", ">=", 0))
        checkSql("cosmetic_outfit_name_not_blank", notBlank("name"))
    }
}

/** `cosmetic_outfit_item`: the cosmetics of an outfit, at most one per slot. */
object CosmeticOutfitItemTable : Table(table("cosmetic_outfit_item")) {
    val outfitId = reference(
        "outfit_id", CosmeticOutfitTable.id,
        onDelete = ReferenceOption.CASCADE, onUpdate = ReferenceOption.CASCADE,
        fkName = "cosmetic_outfit_item_outfit_fk"
    )
    val slot = enumerationByName<CosmeticSlot>("slot", 16)
    val cosmeticId = cosmeticReference("cosmetic_outfit_item_cosmetic_fk")
    val variantKey = varchar("variant_key", 32).nullable()
    val color = char("color", 7).nullable()

    override val primaryKey = PrimaryKey(outfitId, slot, name = "cosmetic_outfit_item_pk")

    init {
        checkSql("cosmetic_outfit_item_slot_check", enumIn("slot", CosmeticSlot.entries))
        checkSql("cosmetic_outfit_item_slot_equippable", EQUIPPABLE_SLOT_RULE)
        checkSql("cosmetic_outfit_item_color_format", colorFormat("color"))
    }
}

/**
 * `cosmetic_purchase`: every purchase with its state. No foreign key to the catalog, so the
 * history survives catalog deletions.
 */
object CosmeticPurchaseTable : Table(table("cosmetic_purchase")) {
    val purchaseId = nativeUuid("purchase_id")
    val playerUuid = nativeUuid("player_uuid")
    val cosmeticId = varchar("cosmetic_id", 64)
    val variantKey = varchar("variant_key", 32).nullable()
    val price = long("price")
    val transactionId = nativeUuid("transaction_id").nullable()
    val state = enumerationByName<PurchaseState>("state", 16)
    val createdAt = timestampWithTimeZone("created_at").defaultExpression(CurrentTimestampWithTimeZone)
    val updatedAt = timestampWithTimeZone("updated_at").defaultExpression(CurrentTimestampWithTimeZone)
    val leaseUntil = timestampWithTimeZone("lease_until").nullable()

    override val primaryKey = PrimaryKey(purchaseId, name = "cosmetic_purchase_pk")

    init {
        checkSql("cosmetic_purchase_state_check", enumIn("state", PurchaseState.entries))
        checkSql("cosmetic_purchase_price_positive", compare("price", ">", 0))
        index("cosmetic_purchase_state_created_idx", false, state, createdAt)
        index("cosmetic_purchase_player_idx", false, playerUuid)
    }
}
