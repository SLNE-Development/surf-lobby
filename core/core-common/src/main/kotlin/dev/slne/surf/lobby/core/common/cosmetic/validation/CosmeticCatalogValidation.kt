package dev.slne.surf.lobby.core.common.cosmetic.validation

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules.COSMETIC_ID_MAX_LENGTH
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules.DESCRIPTION_MAX_LENGTH
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules.EMOTE_GLYPH_MAX_LENGTH
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules.ENTITY_TYPE_MAX_LENGTH
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules.MODEL_MAX_LENGTH
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules.NAME_MAX_LENGTH
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules.PARTICLE_MAX_LENGTH
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules.PET_VARIANT_MAX_LENGTH
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules.SOUND_MAX_LENGTH
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules.TITLE_TEXT_MAX_LENGTH
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules.UNLOCK_HINT_MAX_LENGTH
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules.VARIANT_KEY_MAX_LENGTH

/**
 * One broken rule of a catalog entry.
 *
 * @property path the offending field, e.g. `price` or `variants[gold].price`
 */
data class CatalogViolation(val path: String, val message: String) {
    override fun toString(): String = "$path: $message"
}

/**
 * Rules for catalog entries beyond what the database enforces on a single row: the details that
 * belong to the slot, trophy unlock type, key formats and lengths. Most row rules are repeated so
 * an entry built elsewhere (tests, admin tooling) is checked completely.
 *
 * The microservice leaves entries with violations out of the catalog and logs them; the lobby may
 * use the same check before it shows an entry.
 */
object CosmeticCatalogValidation {

    /** Every rule [cosmetic] breaks; empty if it is valid. */
    fun violations(cosmetic: Cosmetic): List<CatalogViolation> = buildList {
        fun fail(path: String, message: String) = add(CatalogViolation(path, message))

        if (!CosmeticRules.isValidCosmeticId(cosmetic.id)) {
            fail("id", "must match ${CosmeticRules.KEY_PATTERN.pattern} with at most $COSMETIC_ID_MAX_LENGTH characters")
        }
        checkTextKey(cosmetic.nameKey, NAME_MAX_LENGTH, "nameKey", allowEmpty = false, ::fail)
        checkTextKey(cosmetic.descriptionKey, DESCRIPTION_MAX_LENGTH, "descriptionKey", allowEmpty = true, ::fail)
        cosmetic.model?.let { checkText(it, MODEL_MAX_LENGTH, "model", allowEmpty = false, ::fail) }
        cosmetic.unlockHintKey?.let { checkTextKey(it, UNLOCK_HINT_MAX_LENGTH, "unlockHintKey", allowEmpty = false, ::fail) }
        checkUnlock(cosmetic.unlockType, cosmetic.price, cosmetic.playtimeHours, "", ::fail)

        if (cosmetic.slot == CosmeticSlot.TROPHY && cosmetic.unlockType != UnlockType.GRANT) {
            fail("unlockType", "trophies must be GRANT")
        }
        val from = cosmetic.availableFrom
        val until = cosmetic.availableUntil
        if (from != null && until != null && !from.isBefore(until)) {
            fail("availableUntil", "must be after availableFrom")
        }

        checkDetails(cosmetic, ::fail)

        val keys = HashSet<String>()
        for (variant in cosmetic.variants) {
            if (!keys.add(variant.key)) fail("variants[${variant.key}]", "duplicate key")
            if (variant.cosmeticId != cosmetic.id) fail("variants[${variant.key}].cosmeticId", "must be ${cosmetic.id}")
            checkVariant(variant, ::fail)
        }
    }

    /** Whether [cosmetic] breaks no rule. */
    fun isValid(cosmetic: Cosmetic): Boolean = violations(cosmetic).isEmpty()

    /**
     * The rule shared by cosmetics and variants and enforced by the database:
     * price exactly for PURCHASE (> 0), playtime hours exactly for PLAYTIME (> 0).
     */
    fun isValidUnlock(unlockType: UnlockType, price: Long?, playtimeHours: Int?): Boolean {
        var valid = true
        checkUnlock(unlockType, price, playtimeHours, "") { _, _ -> valid = false }
        return valid
    }

    private fun checkVariant(variant: CosmeticVariant, fail: (String, String) -> Unit) {
        val prefix = "variants[${variant.key}]."
        if (!CosmeticRules.isValidVariantKey(variant.key)) {
            fail(prefix + "key", "must match ${CosmeticRules.KEY_PATTERN.pattern} with at most $VARIANT_KEY_MAX_LENGTH characters")
        }
        checkTextKey(variant.nameKey, NAME_MAX_LENGTH, prefix + "nameKey", allowEmpty = false, fail)
        checkTextKey(variant.descriptionKey, DESCRIPTION_MAX_LENGTH, prefix + "descriptionKey", allowEmpty = true, fail)
        variant.model?.let { checkText(it, MODEL_MAX_LENGTH, prefix + "model", allowEmpty = false, fail) }
        variant.petVariant?.let { checkText(it, PET_VARIANT_MAX_LENGTH, prefix + "petVariant", allowEmpty = false, fail) }
        variant.unlockHintKey?.let { checkTextKey(it, UNLOCK_HINT_MAX_LENGTH, prefix + "unlockHintKey", allowEmpty = false, fail) }
        checkUnlock(variant.unlockType, variant.price, variant.playtimeHours, prefix, fail)
    }

    private fun checkUnlock(
        unlockType: UnlockType,
        price: Long?,
        playtimeHours: Int?,
        prefix: String,
        fail: (String, String) -> Unit,
    ) {
        if (unlockType == UnlockType.PURCHASE) {
            if (price == null || price <= 0) fail(prefix + "price", "PURCHASE requires a price > 0")
        } else if (price != null) {
            fail(prefix + "price", "only PURCHASE entries have a price")
        }
        if (unlockType == UnlockType.PLAYTIME) {
            if (playtimeHours == null || playtimeHours <= 0) fail(prefix + "playtimeHours", "PLAYTIME requires playtime hours > 0")
        } else if (playtimeHours != null) {
            fail(prefix + "playtimeHours", "only PLAYTIME entries have playtime hours")
        }
    }

    private fun checkDetails(cosmetic: Cosmetic, fail: (String, String) -> Unit) {
        val slot = cosmetic.slot
        fun expect(path: String, present: Boolean, wanted: Boolean) {
            if (present && !wanted) fail(path, "only allowed for its own slot, not $slot")
            if (!present && wanted) fail(path, "required for slot $slot")
        }
        expect("pet", cosmetic.pet != null, slot == CosmeticSlot.PET)
        expect("effect", cosmetic.effect != null, slot.isEffect)
        expect("gadget", cosmetic.gadget != null, slot == CosmeticSlot.GADGET)
        expect("title", cosmetic.title != null, slot == CosmeticSlot.TITLE)
        expect("emote", cosmetic.emote != null, slot == CosmeticSlot.EMOTE)

        cosmetic.pet?.entityType?.let { checkText(it, ENTITY_TYPE_MAX_LENGTH, "pet.entityType", allowEmpty = false, fail) }
        cosmetic.effect?.let { effect ->
            checkText(effect.particle, PARTICLE_MAX_LENGTH, "effect.particle", allowEmpty = false, fail)
            effect.sound?.let { checkText(it, SOUND_MAX_LENGTH, "effect.sound", allowEmpty = false, fail) }
            if (!(effect.radius > 0f)) fail("effect.radius", "must be > 0")
            if (!(effect.height >= 0f)) fail("effect.height", "must be >= 0")
            if (effect.density !in 1..Short.MAX_VALUE) fail("effect.density", "must be in 1..${Short.MAX_VALUE}")
        }
        cosmetic.gadget?.let { gadget ->
            if (gadget.cooldownSeconds !in 0..Short.MAX_VALUE) fail("gadget.cooldownSeconds", "must be in 0..${Short.MAX_VALUE}")
            gadget.maxRange?.let { if (it !in 1..Short.MAX_VALUE) fail("gadget.maxRange", "must be in 1..${Short.MAX_VALUE}") }
        }
        cosmetic.title?.let { checkText(it.text, TITLE_TEXT_MAX_LENGTH, "title.text", allowEmpty = false, fail) }
        cosmetic.emote?.let { checkText(it.glyph, EMOTE_GLYPH_MAX_LENGTH, "emote.glyph", allowEmpty = false, fail) }
    }

    private fun checkText(
        value: String,
        maxLength: Int,
        path: String,
        allowEmpty: Boolean,
        fail: (String, String) -> Unit,
    ) {
        if (!allowEmpty && value.isBlank()) fail(path, "must not be blank")
        if (value.length > maxLength) fail(path, "must have at most $maxLength characters")
    }

    /**
     * Catalog texts are translation keys only ([CosmeticRules.TEXT_KEY_PATTERN]); [allowEmpty]
     * lets an empty value mean "no text" (description).
     */
    private fun checkTextKey(
        value: String,
        maxLength: Int,
        path: String,
        allowEmpty: Boolean,
        fail: (String, String) -> Unit,
    ) {
        if (allowEmpty && value.isEmpty()) return
        if (!CosmeticRules.isValidTextKey(value)) {
            fail(path, "must be a translation key matching ${CosmeticRules.TEXT_KEY_PATTERN.pattern}")
        }
        if (value.length > maxLength) fail(path, "must have at most $maxLength characters")
    }
}
