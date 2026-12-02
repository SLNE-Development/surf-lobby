package dev.slne.surf.lobby.microservice.cosmetic.db.repository

import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.core.common.cosmetic.validation.CatalogViolation
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticCatalogValidation

/**
 * The rows of the catalog tables, already mapped to the API types but not yet put together:
 * [cosmetics] have no variants and no details.
 */
data class CatalogParts(
    val cosmetics: List<Cosmetic>,
    val variants: List<CosmeticVariant> = emptyList(),
    val pets: Map<String, PetDetails> = emptyMap(),
    val petAbilities: List<Pair<String, PetAbility>> = emptyList(),
    val effects: Map<String, EffectDetails> = emptyMap(),
    val gadgets: Map<String, GadgetDetails> = emptyMap(),
    val titles: Map<String, TitleDetails> = emptyMap(),
    val emotes: Map<String, EmoteDetails> = emptyMap(),
)

/** An assembled catalog: the [valid] entries and the rule violations of every left-out entry by id. */
data class AssembledCatalog(
    val valid: List<Cosmetic>,
    val invalid: Map<String, List<CatalogViolation>>,
)

/** Puts the catalog rows together. Pure, so the mapping can be unit-tested without a database. */
object CosmeticCatalogAssembler {

    /** Catalog order: slot (declaration order), sort order, id. */
    val CATALOG_ORDER: Comparator<Cosmetic> =
        compareBy<Cosmetic>({ it.slot.ordinal }, { it.sortOrder }, { it.id })

    private val VARIANT_ORDER: Comparator<CosmeticVariant> =
        compareBy<CosmeticVariant>({ it.sortOrder }, { it.key })

    /**
     * Attaches variants and details to their cosmetics, sorts everything and separates the
     * entries that break a catalog rule ([CosmeticCatalogValidation]). Variants and details of
     * unknown cosmetics are ignored.
     */
    fun assemble(parts: CatalogParts): AssembledCatalog {
        val variantsByCosmetic = parts.variants.groupBy { it.cosmeticId }
        val abilitiesByCosmetic = parts.petAbilities.groupBy({ it.first }, { it.second })

        val valid = ArrayList<Cosmetic>(parts.cosmetics.size)
        val invalid = LinkedHashMap<String, List<CatalogViolation>>()

        for (base in parts.cosmetics.sortedWith(CATALOG_ORDER)) {
            val id = base.id
            val cosmetic = base.copy(
                variants = variantsByCosmetic[id].orEmpty().sortedWith(VARIANT_ORDER),
                pet = parts.pets[id]?.let { pet ->
                    pet.copy(abilities = abilitiesByCosmetic[id].orEmpty().sortedBy { it.ordinal }.toSet())
                },
                effect = parts.effects[id],
                gadget = parts.gadgets[id],
                title = parts.titles[id],
                emote = parts.emotes[id],
            )
            val violations = CosmeticCatalogValidation.violations(cosmetic)
            if (violations.isEmpty()) valid += cosmetic else invalid[id] = violations
        }

        return AssembledCatalog(valid, invalid)
    }
}
