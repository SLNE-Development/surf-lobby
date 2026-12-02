package dev.slne.surf.lobby.api.cosmetic.model

import dev.slne.surf.api.core.serializer.java.datetime.datetime.instant.SerializableInstant
import dev.slne.surf.api.core.serializer.java.uuid.SerializableUUID
import kotlinx.serialization.Serializable

/**
 * A stored unlock of a cosmetic ([variantKey] `null`, table `cosmetic_unlock`) or of one of its
 * variants (table `cosmetic_variant_unlock`).
 *
 * [UnlockType.FREE] and [UnlockType.PREMIUM] entries are never stored as unlocks.
 *
 * @property purchaseId the purchase that granted it, only for [UnlockSource.PURCHASE]
 */
@Serializable
data class CosmeticUnlock(
    val cosmeticId: String,
    val variantKey: String? = null,
    val source: UnlockSource,
    val purchaseId: SerializableUUID? = null,
    val unlockedAt: SerializableInstant,
)

/**
 * What a player chose for one of their cosmetics (table `cosmetic_style`): the selected variant
 * and colour. Missing styles mean "base cosmetic, default colour".
 *
 * @property variantKey the selected variant, `null` for the base cosmetic
 * @property color the chosen colour, `null` for the default colour; only for tintable entries
 */
@Serializable
data class CosmeticStyle(
    val cosmeticId: String,
    val variantKey: String? = null,
    val color: CosmeticColor? = null,
)

/**
 * A player's settings for one of their pets (table `cosmetic_pet_settings`).
 *
 * @property name custom name, plain text, 1 to 16 characters; `null` for the cosmetic's name
 * @property showName whether the name tag is shown
 * @property baby whether the baby form is shown (only if [PetDetails.canBeBaby])
 */
@Serializable
data class PetSettings(
    val cosmeticId: String,
    val name: String? = null,
    val showName: Boolean = true,
    val baby: Boolean = false,
    val behavior: PetBehavior = PetBehavior.FOLLOW,
)

/** A player's settings for one of their particle effects (table `cosmetic_effect_settings`). */
@Serializable
data class EffectSettings(
    val cosmeticId: String,
    val mode: EffectMode = EffectMode.ALWAYS,
)

/** The cosmetic a player has equipped in [slot] (table `cosmetic_equipped`). Never [CosmeticSlot.EMOTE]. */
@Serializable
data class EquippedCosmetic(
    val slot: CosmeticSlot,
    val cosmeticId: String,
    val equippedAt: SerializableInstant,
)

/**
 * A saved set of cosmetics (tables `cosmetic_outfit`, `cosmetic_outfit_item`).
 *
 * Applying an outfit equips every item that is usable for the player at that moment and skips
 * the rest; slots without an item are left alone.
 *
 * @property id database id, stable while the outfit exists
 * @property position slot in the outfit menu, `0` until the player's outfit limit (3, or 9 with
 *   `surf.lobby.cosmetic.outfits.premium`); unique per player
 * @property name plain text, 1 to 24 characters
 * @property items at most one item per slot, never [CosmeticSlot.EMOTE]
 */
@Serializable
data class Outfit(
    val id: Long,
    val position: Int,
    val name: String,
    val items: List<OutfitItem> = emptyList(),
)

/** One cosmetic of an [Outfit], with the style it had when the outfit was saved. */
@Serializable
data class OutfitItem(
    val slot: CosmeticSlot,
    val cosmeticId: String,
    val variantKey: String? = null,
    val color: CosmeticColor? = null,
)

/**
 * A trophy (a cosmetic of slot [CosmeticSlot.TROPHY]) owned by a player.
 *
 * @property equipped whether the player currently shows it in their offhand
 */
@Serializable
data class OwnedTrophy(
    val cosmeticId: String,
    val unlockedAt: SerializableInstant,
    val equipped: Boolean,
)
