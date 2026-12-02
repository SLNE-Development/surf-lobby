package dev.slne.surf.lobby.core.client.cosmetic.listener

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CatalogChange
import java.util.*
import java.util.concurrent.CopyOnWriteArrayList

private val log = logger()

/**
 * Notified after the cached cosmetic data of a player on this server changed (and was stored).
 * Every member has an empty default, so implementations override only what they need.
 *
 * Callbacks run on whatever thread made the change (usually a coroutine of
 * [CosmeticPlatform.launch][dev.slne.surf.lobby.core.client.cosmetic.platform.CosmeticPlatform.launch]);
 * implementations that touch the world hop to the right thread themselves. The runtime bridges
 * these callbacks to the renderer (`CosmeticRendering`) on the server thread.
 */
interface CosmeticChangeListener {
    /** The player's data was loaded after they joined (and checked; unusable cosmetics are already unequipped). */
    fun onPlayerLoaded(playerUuid: UUID) = Unit

    /** What the player has equipped in [slot] changed from [previousCosmeticId] to [cosmeticId] (`null` = empty). */
    fun onEquipChanged(playerUuid: UUID, slot: CosmeticSlot, previousCosmeticId: String?, cosmeticId: String?) = Unit

    /** The selected variant or colour of [cosmeticId] changed. */
    fun onStyleChanged(playerUuid: UUID, cosmeticId: String) = Unit

    /** The pet settings of [cosmeticId] changed. */
    fun onPetSettingsChanged(playerUuid: UUID, cosmeticId: String) = Unit

    /** The effect settings of [cosmeticId] changed. */
    fun onEffectSettingsChanged(playerUuid: UUID, cosmeticId: String) = Unit

    /** The player gained or lost unlocks (purchase, playtime, grant, revoke). */
    fun onUnlocksChanged(playerUuid: UUID) = Unit

    /** The player's outfits changed. */
    fun onOutfitsChanged(playerUuid: UUID) = Unit

    /** The catalog changed; called before online players are re-checked. */
    fun onCatalogChanged(change: CatalogChange) = Unit
}

/** The registered [CosmeticChangeListener]s; a failing listener does not keep the others from running. */
object CosmeticListeners {
    private val listeners = CopyOnWriteArrayList<CosmeticChangeListener>()

    fun register(listener: CosmeticChangeListener) {
        listeners.addIfAbsent(listener)
    }

    fun unregister(listener: CosmeticChangeListener) {
        listeners.remove(listener)
    }

    /** Calls [action] on every listener. */
    fun fire(action: (CosmeticChangeListener) -> Unit) {
        for (listener in listeners) {
            try {
                action(listener)
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("A cosmetic change listener failed")
            }
        }
    }
}
