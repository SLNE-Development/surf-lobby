package dev.slne.surf.lobby.core.common.cosmetic.validation

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.api.cosmetic.model.OutfitItem
import dev.slne.surf.lobby.core.common.cosmetic.rpc.OutfitSaveResult

/**
 * Limits and checks shared by the lobby (to reject input early) and the microservice (to enforce
 * them). The lengths match the database columns (see `docs/cosmetics-schema.md`).
 */
object CosmeticRules {
    const val COSMETIC_ID_MAX_LENGTH = 64
    const val VARIANT_KEY_MAX_LENGTH = 32
    const val NAME_MAX_LENGTH = 64
    const val DESCRIPTION_MAX_LENGTH = 255
    const val MODEL_MAX_LENGTH = 128
    const val UNLOCK_HINT_MAX_LENGTH = 128
    const val PET_VARIANT_MAX_LENGTH = 32
    const val ENTITY_TYPE_MAX_LENGTH = 64
    const val PARTICLE_MAX_LENGTH = 64
    const val SOUND_MAX_LENGTH = 64
    const val TITLE_TEXT_MAX_LENGTH = 32
    const val EMOTE_GLYPH_MAX_LENGTH = 8
    const val PET_NAME_MAX_LENGTH = 16
    const val OUTFIT_NAME_MAX_LENGTH = 24

    /** Outfit slots of every player. */
    const val DEFAULT_OUTFIT_LIMIT = 3

    /** Outfit slots with `surf.lobby.cosmetic.outfits.premium`; also the hard limit. */
    const val PREMIUM_OUTFIT_LIMIT = 9

    /** Allowed form of cosmetic ids and variant keys (they are part of permission nodes). */
    val KEY_PATTERN: Regex = Regex("^[a-z0-9][a-z0-9_-]*$")

    fun isValidCosmeticId(id: String): Boolean = id.length <= COSMETIC_ID_MAX_LENGTH && KEY_PATTERN.matches(id)

    fun isValidVariantKey(key: String): Boolean = key.length <= VARIANT_KEY_MAX_LENGTH && KEY_PATTERN.matches(key)

    /**
     * Form of the catalog texts (name, description, unlock hint of cosmetics and variants): a
     * translation key of the `cosmetic` namespace, e.g. `cosmetic.catalog.chef-hat.name`. The texts
     * themselves live in surf-core's translations (German and English); raw text is not allowed.
     */
    val TEXT_KEY_PATTERN: Regex = Regex("""^cosmetic(\.[a-z0-9][a-z0-9_-]*)+$""")

    /** Whether [key] is a valid catalog text key (see [TEXT_KEY_PATTERN]). */
    fun isValidTextKey(key: String): Boolean = TEXT_KEY_PATTERN.matches(key)

    /**
     * The pet name to store for player input [raw]: trimmed, `null` if blank (= use the
     * cosmetic's name). Does not validate; see [isValidPetName].
     */
    fun normalizePetName(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

    /** Whether [name] (already normalized) is 1 to 16 characters of plain text. */
    fun isValidPetName(name: String): Boolean = isValidDisplayText(name, PET_NAME_MAX_LENGTH)

    /** Whether [name] (trimmed) is 1 to 24 characters of plain text. */
    fun isValidOutfitName(name: String): Boolean = isValidDisplayText(name.trim(), OUTFIT_NAME_MAX_LENGTH)

    /** No surrounding whitespace, 1 to [maxLength] characters, no control characters and no legacy colour codes. */
    private fun isValidDisplayText(text: String, maxLength: Int): Boolean =
        text.isNotEmpty() && text.length <= maxLength && text == text.trim() &&
                text.none { it.isISOControl() || it == '§' }

    /** Whether the player owns [cosmetic] as far as the microservice can tell (FREE, PREMIUM or an unlock). */
    fun ownsCosmetic(cosmetic: Cosmetic, hasUnlock: Boolean): Boolean =
        cosmetic.unlockType.ownedWithoutUnlock || hasUnlock

    /** Whether the player owns [variant] as far as the microservice can tell (FREE, PREMIUM or an unlock). */
    fun ownsVariant(variant: CosmeticVariant, hasUnlock: Boolean): Boolean =
        variant.unlockType.ownedWithoutUnlock || hasUnlock

    /**
     * Checks an outfit before it is saved. [lookup] resolves catalog entries (the lobby's cache or
     * the database). Returns the rejection, or `null` if the outfit may be saved.
     */
    fun validateOutfit(
        position: Int,
        name: String,
        items: List<OutfitItem>,
        maxOutfits: Int,
        lookup: (String) -> Cosmetic?,
    ): OutfitSaveResult? {
        if (maxOutfits !in 1..PREMIUM_OUTFIT_LIMIT || position !in 0 until maxOutfits) {
            return OutfitSaveResult.PositionOutOfRange(position, maxOutfits)
        }
        if (!isValidOutfitName(name)) return OutfitSaveResult.InvalidName(name)

        val seen = HashSet<CosmeticSlot>()
        for (item in items) {
            if (!item.slot.equippable) return OutfitSaveResult.NotEquippable(item.slot)
            if (!seen.add(item.slot)) return OutfitSaveResult.DuplicateSlot(item.slot)
        }
        for (item in items) {
            val cosmetic = lookup(item.cosmeticId) ?: return OutfitSaveResult.UnknownCosmetic(item.cosmeticId)
            if (cosmetic.slot != item.slot) return OutfitSaveResult.WrongSlot(item.cosmeticId, item.slot, cosmetic.slot)
        }
        return null
    }
}
