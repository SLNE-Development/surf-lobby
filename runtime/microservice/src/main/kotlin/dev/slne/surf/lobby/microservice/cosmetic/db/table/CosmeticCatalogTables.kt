package dev.slne.surf.lobby.microservice.cosmetic.db.table

import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.ReferenceOption
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.Table
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.javatime.CurrentTimestampWithTimeZone
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.microservice.LobbySchemas
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.AVAILABILITY_RULE
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.PLAYTIME_RULE
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.PRICE_RULE
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.textKey
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.TROPHY_RULE
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.colorFormat
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.compare
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.enumIn
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.keyFormat
import dev.slne.surf.lobby.microservice.cosmetic.db.table.CosmeticSqlChecks.notBlank

/*
 * Catalog tables: written by surf-web, only read by the microservice. Every table lives in
 * LobbySchemas.cosmetics. Deleting a catalog row cascades to its variants, details and to all
 * player data referencing it (purchases keep their history, they have no foreign key).
 * docs/cosmetics-schema.md lists every column and constraint; keep it in sync.
 */

private fun table(name: String) = "${LobbySchemas.cosmetics}.$name"

/** `cosmetic`: one row per catalog entry. */
object CosmeticTable : Table(table("cosmetic")) {
    val id = varchar("id", 64)
    val slot = enumerationByName<CosmeticSlot>("slot", 16)
    val name = varchar("name", 64)
    val description = varchar("description", 255).default("")
    val rarity = enumerationByName<CosmeticRarity>("rarity", 16).default(CosmeticRarity.COMMON)
    val model = varchar("model", 128).nullable()
    val tintable = bool("tintable").default(false)
    val defaultColor = char("default_color", 7).nullable()
    val unlockType = enumerationByName<UnlockType>("unlock_type", 16)
    val price = long("price").nullable()
    val playtimeHours = integer("playtime_hours").nullable()
    val unlockHint = varchar("unlock_hint", 128).nullable()
    val availableFrom = timestampWithTimeZone("available_from").nullable()
    val availableUntil = timestampWithTimeZone("available_until").nullable()
    val sortOrder = integer("sort_order").default(0)
    val published = bool("published").default(false)
    val enabled = bool("enabled").default(true)
    val updatedAt = timestampWithTimeZone("updated_at").defaultExpression(CurrentTimestampWithTimeZone)

    override val primaryKey = PrimaryKey(id, name = "cosmetic_pk")

    init {
        checkSql("cosmetic_id_format", keyFormat("id"))
        checkSql("cosmetic_slot_check", enumIn("slot", CosmeticSlot.entries))
        checkSql("cosmetic_rarity_check", enumIn("rarity", CosmeticRarity.entries))
        checkSql("cosmetic_unlock_type_check", enumIn("unlock_type", UnlockType.entries))
        checkSql("cosmetic_name_not_blank", notBlank("name"))
        checkSql("cosmetic_name_key", textKey("name"))
        checkSql("cosmetic_description_key", textKey("description", allowEmpty = true))
        checkSql("cosmetic_unlock_hint_key", textKey("unlock_hint"))
        checkSql("cosmetic_default_color_format", colorFormat("default_color"))
        checkSql("cosmetic_price_rule", PRICE_RULE)
        checkSql("cosmetic_playtime_rule", PLAYTIME_RULE)
        checkSql("cosmetic_trophy_rule", TROPHY_RULE)
        checkSql("cosmetic_availability_rule", AVAILABILITY_RULE)
        index("cosmetic_slot_sort_idx", false, slot, sortOrder)
    }
}

/** `cosmetic_variant`: variants of a cosmetic, same unlock rules as the cosmetic itself. */
object CosmeticVariantTable : Table(table("cosmetic_variant")) {
    val cosmeticId = reference(
        "cosmetic_id", CosmeticTable.id,
        onDelete = ReferenceOption.CASCADE, onUpdate = ReferenceOption.CASCADE,
        fkName = "cosmetic_variant_cosmetic_fk"
    )
    val variantKey = varchar("variant_key", 32)
    val name = varchar("name", 64)
    val description = varchar("description", 255).default("")
    val model = varchar("model", 128).nullable()
    val petVariant = varchar("pet_variant", 32).nullable()
    val tintable = bool("tintable").default(false)
    val defaultColor = char("default_color", 7).nullable()
    val unlockType = enumerationByName<UnlockType>("unlock_type", 16)
    val price = long("price").nullable()
    val playtimeHours = integer("playtime_hours").nullable()
    val unlockHint = varchar("unlock_hint", 128).nullable()
    val sortOrder = integer("sort_order").default(0)
    val published = bool("published").default(false)
    val enabled = bool("enabled").default(true)

    override val primaryKey = PrimaryKey(cosmeticId, variantKey, name = "cosmetic_variant_pk")

    init {
        checkSql("cosmetic_variant_key_format", keyFormat("variant_key"))
        checkSql("cosmetic_variant_unlock_type_check", enumIn("unlock_type", UnlockType.entries))
        checkSql("cosmetic_variant_name_not_blank", notBlank("name"))
        checkSql("cosmetic_variant_name_key", textKey("name"))
        checkSql("cosmetic_variant_description_key", textKey("description", allowEmpty = true))
        checkSql("cosmetic_variant_unlock_hint_key", textKey("unlock_hint"))
        checkSql("cosmetic_variant_default_color_format", colorFormat("default_color"))
        checkSql("cosmetic_variant_price_rule", PRICE_RULE)
        checkSql("cosmetic_variant_playtime_rule", PLAYTIME_RULE)
    }
}

/** `cosmetic_pet`: details of PET cosmetics. */
object CosmeticPetTable : Table(table("cosmetic_pet")) {
    val cosmeticId = reference(
        "cosmetic_id", CosmeticTable.id,
        onDelete = ReferenceOption.CASCADE, onUpdate = ReferenceOption.CASCADE,
        fkName = "cosmetic_pet_cosmetic_fk"
    )
    val entityType = varchar("entity_type", 64).nullable()
    val canBeBaby = bool("can_be_baby").default(false)

    override val primaryKey = PrimaryKey(cosmeticId, name = "cosmetic_pet_pk")
}

/** `cosmetic_pet_ability`: abilities of a pet, one row each. */
object CosmeticPetAbilityTable : Table(table("cosmetic_pet_ability")) {
    val cosmeticId = reference(
        "cosmetic_id", CosmeticPetTable.cosmeticId,
        onDelete = ReferenceOption.CASCADE, onUpdate = ReferenceOption.CASCADE,
        fkName = "cosmetic_pet_ability_pet_fk"
    )
    val ability = enumerationByName<PetAbility>("ability", 16)

    override val primaryKey = PrimaryKey(cosmeticId, ability, name = "cosmetic_pet_ability_pk")

    init {
        checkSql("cosmetic_pet_ability_check", enumIn("ability", PetAbility.entries))
    }
}

/** `cosmetic_effect`: details of particle effect cosmetics (PARTICLE, GROUND, TRAIL, JUMP, ARRIVAL). */
object CosmeticEffectTable : Table(table("cosmetic_effect")) {
    val cosmeticId = reference(
        "cosmetic_id", CosmeticTable.id,
        onDelete = ReferenceOption.CASCADE, onUpdate = ReferenceOption.CASCADE,
        fkName = "cosmetic_effect_cosmetic_fk"
    )
    val shape = enumerationByName<EffectShape>("shape", 16)
    val particle = varchar("particle", 64)
    val radius = float("radius")
    val height = float("height")
    val density = short("density")
    val sound = varchar("sound", 64).nullable()

    override val primaryKey = PrimaryKey(cosmeticId, name = "cosmetic_effect_pk")

    init {
        checkSql("cosmetic_effect_shape_check", enumIn("shape", EffectShape.entries))
        checkSql("cosmetic_effect_radius_positive", compare("radius", ">", 0))
        checkSql("cosmetic_effect_height_not_negative", compare("height", ">=", 0))
        checkSql("cosmetic_effect_density_positive", compare("density", ">", 0))
    }
}

/** `cosmetic_gadget`: details of GADGET cosmetics. */
object CosmeticGadgetTable : Table(table("cosmetic_gadget")) {
    val cosmeticId = reference(
        "cosmetic_id", CosmeticTable.id,
        onDelete = ReferenceOption.CASCADE, onUpdate = ReferenceOption.CASCADE,
        fkName = "cosmetic_gadget_cosmetic_fk"
    )
    val gadgetType = enumerationByName<GadgetType>("gadget_type", 16)
    val cooldownSeconds = short("cooldown_seconds")
    val maxRange = short("max_range").nullable()

    override val primaryKey = PrimaryKey(cosmeticId, name = "cosmetic_gadget_pk")

    init {
        checkSql("cosmetic_gadget_type_check", enumIn("gadget_type", GadgetType.entries))
        checkSql("cosmetic_gadget_cooldown_not_negative", compare("cooldown_seconds", ">=", 0))
        checkSql("cosmetic_gadget_max_range_positive", compare("max_range", ">", 0))
    }
}

/** `cosmetic_title`: details of TITLE cosmetics. */
object CosmeticTitleTable : Table(table("cosmetic_title")) {
    val cosmeticId = reference(
        "cosmetic_id", CosmeticTable.id,
        onDelete = ReferenceOption.CASCADE, onUpdate = ReferenceOption.CASCADE,
        fkName = "cosmetic_title_cosmetic_fk"
    )
    val text = varchar("text", 32)
    val color = char("color", 7)

    override val primaryKey = PrimaryKey(cosmeticId, name = "cosmetic_title_pk")

    init {
        checkSql("cosmetic_title_text_not_blank", notBlank("text"))
        checkSql("cosmetic_title_color_format", colorFormat("color"))
    }
}

/** `cosmetic_emote`: details of EMOTE cosmetics. */
object CosmeticEmoteTable : Table(table("cosmetic_emote")) {
    val cosmeticId = reference(
        "cosmetic_id", CosmeticTable.id,
        onDelete = ReferenceOption.CASCADE, onUpdate = ReferenceOption.CASCADE,
        fkName = "cosmetic_emote_cosmetic_fk"
    )
    val glyph = varchar("glyph", 8)

    override val primaryKey = PrimaryKey(cosmeticId, name = "cosmetic_emote_pk")

    init {
        checkSql("cosmetic_emote_glyph_not_blank", notBlank("glyph"))
    }
}
