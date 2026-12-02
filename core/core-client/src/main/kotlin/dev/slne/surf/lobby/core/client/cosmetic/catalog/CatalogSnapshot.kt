package dev.slne.surf.lobby.core.client.cosmetic.catalog

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot

/**
 * An immutable view of the cosmetic catalog. Replaced as a whole by [CosmeticCatalog], so readers
 * never see a half-updated catalog.
 *
 * @property byId every entry (including inactive ones) by id, in catalog order
 * @property bySlot the entries of each slot ordered by sort order, then id; every slot is present
 */
class CatalogSnapshot private constructor(
    val byId: Map<String, Cosmetic>,
    val bySlot: Map<CosmeticSlot, List<Cosmetic>>,
) {
    /** Every entry, ordered by slot, sort order and id. */
    val all: List<Cosmetic> = byId.values.toList()

    operator fun get(cosmeticId: String): Cosmetic? = byId[cosmeticId]

    /** This snapshot with [cosmetic] added or replaced. */
    fun with(cosmetic: Cosmetic): CatalogSnapshot = of(byId.values.filter { it.id != cosmetic.id } + cosmetic)

    /** This snapshot without the entry [cosmeticId]. */
    fun without(cosmeticId: String): CatalogSnapshot =
        if (cosmeticId !in byId) this else of(byId.values.filter { it.id != cosmeticId })

    companion object {
        /** Slot, then sort order, then id: the order of the microservice's `findCatalog`. */
        val ORDER: Comparator<Cosmetic> =
            compareBy<Cosmetic> { it.slot.ordinal }.thenBy { it.sortOrder }.thenBy { it.id }

        val EMPTY = of(emptyList())

        /** A snapshot of [cosmetics]; of two entries with the same id the later one wins. */
        fun of(cosmetics: Collection<Cosmetic>): CatalogSnapshot {
            val unique = LinkedHashMap<String, Cosmetic>()
            for (cosmetic in cosmetics) unique[cosmetic.id] = cosmetic

            val sorted = unique.values.sortedWith(ORDER)
            val byId = LinkedHashMap<String, Cosmetic>(sorted.size * 2)
            for (cosmetic in sorted) byId[cosmetic.id] = cosmetic

            val grouped = sorted.groupBy { it.slot }
            val bySlot = CosmeticSlot.entries.associateWith { grouped[it].orEmpty() }
            return CatalogSnapshot(byId, bySlot)
        }
    }
}
