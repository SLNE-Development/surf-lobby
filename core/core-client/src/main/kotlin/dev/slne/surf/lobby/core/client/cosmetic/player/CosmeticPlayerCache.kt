package dev.slne.surf.lobby.core.client.cosmetic.player

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.lobby.api.cosmetic.event.CosmeticEquipEvent
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.core.client.cosmetic.listener.CosmeticListeners
import dev.slne.surf.lobby.core.client.cosmetic.rpc.cosmeticRpcService
import java.util.*
import java.util.concurrent.ConcurrentHashMap

private val log = logger()

/**
 * The cosmetic data ([CosmeticPlayerState]) of the players online on this lobby server, loaded
 * with `findPlayerData` when they join and dropped when they quit.
 *
 * Changes are made by the cosmetic services after the microservice stored them; they replace the
 * cached state as a whole ([update]).
 */
object CosmeticPlayerCache {
    private val states = ConcurrentHashMap<UUID, CosmeticPlayerState>()

    /** The cached data of the player, or `null` while it is not loaded (not online, still loading). */
    operator fun get(playerUuid: UUID): CosmeticPlayerState? = states[playerUuid]

    fun isCached(playerUuid: UUID): Boolean = states.containsKey(playerUuid)

    /** Every player whose data is cached. */
    val cachedPlayers: Set<UUID> get() = states.keys.toSet()

    /** Loads the player's data from the microservice into the cache. */
    suspend fun load(playerUuid: UUID): CosmeticPlayerState {
        val state = CosmeticPlayerState.of(cosmeticRpcService.findPlayerData(playerUuid))
        states[playerUuid] = state
        return state
    }

    /**
     * [load] for a player who just joined; drops the data again if they already left while it was
     * loading (their quit no longer clears it). Returns the state, or `null` if they left.
     */
    suspend fun loadJoined(playerUuid: UUID, isOnline: () -> Boolean): CosmeticPlayerState? {
        val state = load(playerUuid)
        if (!isOnline()) {
            invalidate(playerUuid)
            return null
        }
        return state
    }

    fun invalidate(playerUuid: UUID) {
        states.remove(playerUuid)
    }

    /**
     * Replaces the cached state of the player with [transform] of it, if it is cached. Returns the
     * new state, or `null` if nothing is cached.
     */
    fun update(playerUuid: UUID, transform: (CosmeticPlayerState) -> CosmeticPlayerState): CosmeticPlayerState? =
        states.computeIfPresent(playerUuid) { _, state -> transform(state) }

    /**
     * Reloads the data of a cached player from the microservice after a change that may have
     * touched several parts at once (revoke, failed purchase) and reports every difference to the
     * listeners; equip changes also fire [CosmeticEquipEvent]. Does nothing for players that are not
     * cached.
     */
    suspend fun refresh(playerUuid: UUID) {
        if (!isCached(playerUuid)) return
        val loaded = CosmeticPlayerState.of(cosmeticRpcService.findPlayerData(playerUuid))
        var previous: CosmeticPlayerState? = null
        states.computeIfPresent(playerUuid) { _, old ->
            previous = old
            loaded
        }
        val old = previous ?: return
        notifyDifferences(playerUuid, old, loaded)
    }

    /** Fires the listener callbacks (and equip events) for everything that differs between [old] and [new]. */
    fun notifyDifferences(playerUuid: UUID, old: CosmeticPlayerState, new: CosmeticPlayerState) {
        for (slot in CosmeticSlot.EQUIPPABLE) {
            val before = old.equippedId(slot)
            val after = new.equippedId(slot)
            if (before != after) fireEquipChanged(playerUuid, slot, before, after)
        }
        for (cosmeticId in old.styles.keys + new.styles.keys) {
            if (old.styles[cosmeticId] != new.styles[cosmeticId]) {
                CosmeticListeners.fire { it.onStyleChanged(playerUuid, cosmeticId) }
            }
        }
        for (cosmeticId in old.petSettings.keys + new.petSettings.keys) {
            if (old.petSettings[cosmeticId] != new.petSettings[cosmeticId]) {
                CosmeticListeners.fire { it.onPetSettingsChanged(playerUuid, cosmeticId) }
            }
        }
        for (cosmeticId in old.effectSettings.keys + new.effectSettings.keys) {
            if (old.effectSettings[cosmeticId] != new.effectSettings[cosmeticId]) {
                CosmeticListeners.fire { it.onEffectSettingsChanged(playerUuid, cosmeticId) }
            }
        }
        if (old.unlocks != new.unlocks || old.variantUnlocks != new.variantUnlocks) {
            CosmeticListeners.fire { it.onUnlocksChanged(playerUuid) }
        }
        if (old.outfits != new.outfits) {
            CosmeticListeners.fire { it.onOutfitsChanged(playerUuid) }
        }
    }

    /** Fires [CosmeticEquipEvent] and [CosmeticChangeListener.onEquipChanged][dev.slne.surf.lobby.core.client.cosmetic.listener.CosmeticChangeListener.onEquipChanged]. */
    fun fireEquipChanged(playerUuid: UUID, slot: CosmeticSlot, previousCosmeticId: String?, cosmeticId: String?) {
        CosmeticListeners.fire { it.onEquipChanged(playerUuid, slot, previousCosmeticId, cosmeticId) }
        try {
            CosmeticEquipEvent(playerUuid, slot, previousCosmeticId, cosmeticId).call()
        } catch (e: Exception) {
            log.atWarning().withCause(e).log("A listener of CosmeticEquipEvent failed")
        }
    }
}
