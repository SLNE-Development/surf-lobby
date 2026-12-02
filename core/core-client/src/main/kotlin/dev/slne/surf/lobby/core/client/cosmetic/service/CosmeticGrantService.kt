package dev.slne.surf.lobby.core.client.cosmetic.service

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.lobby.api.cosmetic.event.CosmeticUnlockEvent
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticUnlock
import dev.slne.surf.lobby.api.cosmetic.model.OwnedTrophy
import dev.slne.surf.lobby.api.cosmetic.model.UnlockSource
import dev.slne.surf.lobby.api.cosmetic.result.GrantResult
import dev.slne.surf.lobby.core.client.cosmetic.CosmeticLifecycle
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.listener.CosmeticListeners
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticSounds
import dev.slne.surf.lobby.core.client.cosmetic.platform.CosmeticPlatform
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.rpc.cosmeticRpcService
import java.util.*

private val log = logger()

/**
 * Granting and revoking cosmetics, variants and trophies (admin actions, events, other plugins
 * through the API). Works for players on any server: the cache of this server is updated directly,
 * the lobby server the player is on (if another one) reloads through the player-changed channel.
 */
object CosmeticGrantService {

    /**
     * Grants [cosmeticId] (or its variant [variantKey]) with [source]. On a new unlock the cache is
     * updated, [CosmeticUnlockEvent] is fired and, with [notify], the player (if online here) is
     * told with a sound.
     */
    suspend fun grant(
        playerUuid: UUID,
        cosmeticId: String,
        variantKey: String? = null,
        source: UnlockSource = UnlockSource.GRANT,
        notify: Boolean = true,
    ): GrantResult {
        val result = cosmeticRpcService.grant(playerUuid, cosmeticId, variantKey, source)
        if (result is GrantResult.Granted) {
            applyNewUnlocks(playerUuid, listOf(result.unlock))
            if (notify) notifyGranted(playerUuid, result.unlock)
            if (!CosmeticPlatform.isOnline(playerUuid)) CosmeticLifecycle.announcePlayerChange(playerUuid)
        }
        return result
    }

    /**
     * Removes the unlock of [cosmeticId] (with its variants and the equipped slot) or only of the
     * variant [variantKey]. Reloads the cached data of the player afterwards, so every resulting
     * change (unequipped, style reset) reaches the listeners.
     */
    suspend fun revoke(playerUuid: UUID, cosmeticId: String, variantKey: String? = null): Boolean {
        val removed = cosmeticRpcService.revoke(playerUuid, cosmeticId, variantKey)
        if (removed) {
            CosmeticPlayerCache.refresh(playerUuid)
            if (!CosmeticPlatform.isOnline(playerUuid)) CosmeticLifecycle.announcePlayerChange(playerUuid)
        }
        return removed
    }

    /** The trophies of the player, oldest first (also for offline players). */
    suspend fun trophies(playerUuid: UUID): List<OwnedTrophy> = cosmeticRpcService.findTrophies(playerUuid)

    /**
     * Adds [unlocks] (new ones, as answered by the microservice) to the cache of the player and
     * fires [CosmeticUnlockEvent] for each.
     */
    fun applyNewUnlocks(playerUuid: UUID, unlocks: List<CosmeticUnlock>) {
        if (unlocks.isEmpty()) return
        CosmeticPlayerCache.update(playerUuid) { it.withUnlocks(unlocks) }
        CosmeticListeners.fire { it.onUnlocksChanged(playerUuid) }
        for (unlock in unlocks) {
            try {
                CosmeticUnlockEvent(playerUuid, unlock.cosmeticId, unlock.variantKey, unlock.source).call()
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("A listener of CosmeticUnlockEvent failed")
            }
        }
    }

    private fun notifyGranted(playerUuid: UUID, unlock: CosmeticUnlock) {
        val audience = CosmeticPlatform.audience(playerUuid) ?: return
        val cosmetic = CosmeticCatalog[unlock.cosmeticId]
        val name = cosmetic?.let { c -> CosmeticMessages.displayName(c, unlock.variantKey?.let(c::variant)) } ?: unlock.cosmeticId

        audience.sendMessage(
            if (cosmetic?.slot == CosmeticSlot.TROPHY) CosmeticMessages.trophyReceived(name) else CosmeticMessages.unlocked(name)
        )
        CosmeticSounds.playUnlock(audience)
    }
}
