package dev.slne.surf.lobby.core.client.cosmetic.catalog

import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic

/** A change of the cached [CosmeticCatalog], passed to every [CosmeticCatalogListener]. */
sealed interface CatalogChange {
    /** The whole catalog was (re)loaded; anything may have changed. */
    data class Reloaded(val previous: CatalogSnapshot, val current: CatalogSnapshot) : CatalogChange

    /**
     * One entry was reloaded. [previous] or [current] is `null` when the entry was created or
     * deleted (or became invalid).
     */
    data class EntryChanged(val cosmeticId: String, val previous: Cosmetic?, val current: Cosmetic?) : CatalogChange

    /** Whether the entry [cosmeticId] may be affected by this change. */
    fun affects(cosmeticId: String): Boolean = when (this) {
        is Reloaded -> true
        is EntryChanged -> this.cosmeticId == cosmeticId
    }
}

/** Notified on the thread that applied the change, after the new snapshot is visible. */
fun interface CosmeticCatalogListener {
    fun onCatalogChanged(change: CatalogChange)
}
