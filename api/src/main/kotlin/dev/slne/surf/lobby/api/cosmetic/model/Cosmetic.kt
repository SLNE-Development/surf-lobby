package dev.slne.surf.lobby.api.cosmetic.model

import dev.slne.surf.api.core.serializer.java.datetime.datetime.instant.SerializableInstant
import kotlinx.serialization.Serializable
import java.time.Instant

/**
 * One entry of the cosmetic catalog (table `cosmetic` and its detail tables). Read-only: the
 * catalog is edited in surf-web.
 *
 * Exactly the details that belong to [slot] are set: [pet] for [CosmeticSlot.PET], [effect] for
 * the effect slots ([CosmeticSlot.isEffect]), [gadget] for [CosmeticSlot.GADGET], [title] for
 * [CosmeticSlot.TITLE] and [emote] for [CosmeticSlot.EMOTE]; all others are `null`. Entries
 * violating that (or any other catalog rule) are left out of the catalog by the microservice.
 *
 * A player may use a cosmetic when it is [active], they have the permission
 * `surf.lobby.cosmetic.use.<id>` and it is unlocked for them (see [UnlockType]).
 *
 * @property id unique, `[a-z0-9][a-z0-9_-]*`, at most 64 characters; part of permission nodes
 * @property nameKey translation key of the display name (`cosmetic.catalog.<id>.name`), at most
 *   64 characters; catalog texts are translation keys only (German and English in surf-core's
 *   translations), never raw text
 * @property descriptionKey translation key of the description, at most 255 characters, empty =
 *   no description
 * @property model the `item_model` / equippable asset id (`namespace:path`), `null` to use the
 *   fallback icon of the slot
 * @property tintable whether players may choose a colour ([CosmeticStyle.color])
 * @property defaultColor the colour used when the player chose none (only meaningful if [tintable])
 * @property price price in Funken, set exactly when [unlockType] is [UnlockType.PURCHASE] (> 0)
 * @property playtimeHours set exactly when [unlockType] is [UnlockType.PLAYTIME] (> 0)
 * @property unlockHintKey translation key of a short text telling players how to get a
 *   [UnlockType.GRANT] cosmetic
 * @property availableFrom start of the sale window (inclusive), `null` = no start
 * @property availableUntil end of the sale window (exclusive), `null` = no end. The window only
 *   restricts purchasing; owned cosmetics stay usable outside of it.
 * @property sortOrder ascending order within the slot, ties broken by [id]
 * @property published `false` while the entry is a draft; unpublished entries are hidden
 * @property enabled kill switch; disabled entries are unequipped and hidden
 * @property updatedAt last change in surf-web
 * @property variants the variants of this cosmetic, ordered by [CosmeticVariant.sortOrder]
 */
@Serializable
data class Cosmetic(
    val id: String,
    val slot: CosmeticSlot,
    val nameKey: String,
    val descriptionKey: String = "",
    val rarity: CosmeticRarity = CosmeticRarity.COMMON,
    val model: String? = null,
    val tintable: Boolean = false,
    val defaultColor: CosmeticColor? = null,
    val unlockType: UnlockType,
    val price: Long? = null,
    val playtimeHours: Int? = null,
    val unlockHintKey: String? = null,
    val availableFrom: SerializableInstant? = null,
    val availableUntil: SerializableInstant? = null,
    val sortOrder: Int = 0,
    val published: Boolean = true,
    val enabled: Boolean = true,
    val updatedAt: SerializableInstant = Instant.EPOCH,
    val variants: List<CosmeticVariant> = emptyList(),
    val pet: PetDetails? = null,
    val effect: EffectDetails? = null,
    val gadget: GadgetDetails? = null,
    val title: TitleDetails? = null,
    val emote: EmoteDetails? = null,
) {
    /** Whether the entry is [enabled] and [published], i.e. visible and usable at all. */
    val active: Boolean
        get() = enabled && published

    /** The permission every player needs to use this cosmetic. */
    val usePermission: String
        get() = "surf.lobby.cosmetic.use.$id"

    /** The permission that unlocks this cosmetic if it is [UnlockType.PREMIUM]. */
    val premiumPermission: String
        get() = "surf.lobby.cosmetic.premium.$id"

    /** The variant with [key], or `null`. */
    fun variant(key: String): CosmeticVariant? = variants.firstOrNull { it.key == key }

    /** Whether [now] lies in the sale window `[availableFrom, availableUntil)`. */
    fun isInSaleWindow(now: Instant): Boolean =
        (availableFrom == null || !now.isBefore(availableFrom)) &&
                (availableUntil == null || now.isBefore(availableUntil))

    /** Whether the cosmetic itself can be bought at [now]: [active], [UnlockType.PURCHASE] and in the sale window. */
    fun isForSale(now: Instant): Boolean =
        active && unlockType == UnlockType.PURCHASE && isInSaleWindow(now)
}

/**
 * A variant of a [Cosmetic] (table `cosmetic_variant`), e.g. another model or pet colour. A
 * variant is only usable together with its base cosmetic and is unlocked on its own (see
 * [UnlockType]).
 *
 * @property cosmeticId the base cosmetic
 * @property key unique within the cosmetic, `[a-z0-9][a-z0-9_-]*`, at most 32 characters
 * @property model replaces [Cosmetic.model] when set
 * @property petVariant the vanilla variant of a pet entity (e.g. a cat type), only for pets
 * @property tintable whether players may choose a colour while this variant is selected
 * @property price see [Cosmetic.price]; variants are sold in the base cosmetic's sale window
 */
@Serializable
data class CosmeticVariant(
    val cosmeticId: String,
    val key: String,
    val nameKey: String,
    val descriptionKey: String = "",
    val model: String? = null,
    val petVariant: String? = null,
    val tintable: Boolean = false,
    val defaultColor: CosmeticColor? = null,
    val unlockType: UnlockType,
    val price: Long? = null,
    val playtimeHours: Int? = null,
    val unlockHintKey: String? = null,
    val sortOrder: Int = 0,
    val published: Boolean = true,
    val enabled: Boolean = true,
) {
    /** Whether the variant is [enabled] and [published]. */
    val active: Boolean
        get() = enabled && published

    /** The permission that unlocks this variant if it is [UnlockType.PREMIUM]. */
    val premiumPermission: String
        get() = "surf.lobby.cosmetic.premium.$cosmeticId.$key"
}

/**
 * Details of a [CosmeticSlot.PET] cosmetic (tables `cosmetic_pet`, `cosmetic_pet_ability`).
 *
 * @property entityType the vanilla entity type (`minecraft:cat`), or `null` for a custom model
 *   shown as an item display ([Cosmetic.model])
 * @property canBeBaby whether the owner may switch the pet to its baby form
 */
@Serializable
data class PetDetails(
    val entityType: String? = null,
    val canBeBaby: Boolean = false,
    val abilities: Set<PetAbility> = emptySet(),
)

/**
 * Details of a particle effect cosmetic (slots [CosmeticSlot.EFFECT_SLOTS], table
 * `cosmetic_effect`).
 *
 * @property particle the particle key (`minecraft:flame`)
 * @property radius radius of the shape in blocks (> 0)
 * @property height height of the shape in blocks (>= 0)
 * @property density points per drawn frame (> 0)
 * @property sound an optional sound key played with the effect
 */
@Serializable
data class EffectDetails(
    val shape: EffectShape,
    val particle: String,
    val radius: Float,
    val height: Float,
    val density: Int,
    val sound: String? = null,
)

/**
 * Details of a [CosmeticSlot.GADGET] cosmetic (table `cosmetic_gadget`).
 *
 * @property cooldownSeconds cooldown between two uses (>= 0)
 * @property maxRange range in blocks (> 0) where the gadget has one ([GadgetType.GRAPPLE])
 */
@Serializable
data class GadgetDetails(
    val type: GadgetType,
    val cooldownSeconds: Int,
    val maxRange: Int? = null,
)

/**
 * Details of a [CosmeticSlot.TITLE] cosmetic (table `cosmetic_title`).
 *
 * @property text the title shown above the name, plain text, at most 32 characters
 */
@Serializable
data class TitleDetails(
    val text: String,
    val color: CosmeticColor,
)

/**
 * Details of a [CosmeticSlot.EMOTE] cosmetic (table `cosmetic_emote`).
 *
 * @property glyph the resource pack glyph shown in the speech bubble, at most 8 characters
 */
@Serializable
data class EmoteDetails(
    val glyph: String,
)
