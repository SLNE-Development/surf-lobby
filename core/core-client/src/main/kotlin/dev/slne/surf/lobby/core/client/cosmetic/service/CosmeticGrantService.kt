package dev.slne.surf.lobby.core.client.cosmetic.service

import dev.slne.surf.lobby.core.client.i18n.language
import dev.slne.surf.api.core.util.logger
import dev.slne.surf.lobby.api.cosmetic.event.CosmeticUnlockEvent
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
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

/** Result of [CosmeticGrantService.trophyCheck]. */
enum class TrophyCheck {
    TROPHY,

    /** Not in the catalog of this server. */
    UNKNOWN,

    /** A cosmetic of another slot. */
    NOT_A_TROPHY,
}

/**
 * Granting and revoking cosmetics, variants and trophies (admin actions, events, other plugins
 * through the API). Works for players on any server: the cache of this server is updated directly,
 * the lobby server the player is on (if another one) reloads through the player-changed channel.
 */
object CosmeticGrantService {

    /**
     * Grants [cosmeticId] (or its variant [variantKey]) with [source]. On a new unlock the cache is
     * updated, [CosmeticUnlockEvent] is fired and, with [notify], the player (if online here) is
     * told with a sound. With [requiredSlot] only a cosmetic of that slot is granted
     * ([GrantResult.WrongSlot] otherwise, checked by the microservice against its catalog).
     */
    suspend fun grant(
        playerUuid: UUID,
        cosmeticId: String,
        variantKey: String? = null,
        source: UnlockSource = UnlockSource.GRANT,
        notify: Boolean = true,
        requiredSlot: CosmeticSlot? = null,
    ): GrantResult {
        val result = cosmeticRpcService.grant(playerUuid, cosmeticId, variantKey, source, requiredSlot)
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
     * change (unequipped, style reset) reaches the listeners. With [requiredSlot] nothing is
     * removed unless the cosmetic belongs to that slot (checked by the microservice).
     */
    suspend fun revoke(
        playerUuid: UUID,
        cosmeticId: String,
        variantKey: String? = null,
        requiredSlot: CosmeticSlot? = null,
    ): Boolean {
        val removed = cosmeticRpcService.revoke(playerUuid, cosmeticId, variantKey, requiredSlot)
        if (removed) {
            CosmeticPlayerCache.refresh(playerUuid)
            if (!CosmeticPlatform.isOnline(playerUuid)) CosmeticLifecycle.announcePlayerChange(playerUuid)
        }
        return removed
    }

    /**
     * Whether `/surflobby trophy give|take` may act on [cosmetic] (the entry of the cached
     * catalog, `null` if this server does not know the id): only known TROPHY cosmetics. The
     * microservice checks the slot again (`requiredSlot`), so a stale catalog cannot widen it.
     */
    fun trophyCheck(cosmetic: Cosmetic?): TrophyCheck = when {
        cosmetic == null -> TrophyCheck.UNKNOWN
        cosmetic.slot != CosmeticSlot.TROPHY -> TrophyCheck.NOT_A_TROPHY
        else -> TrophyCheck.TROPHY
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
        val name = cosmetic?.let { c -> CosmeticMessages.displayName(audience.language(), c, unlock.variantKey?.let(c::variant)) } ?: unlock.cosmeticId

        audience.sendMessage(
            if (cosmetic?.slot == CosmeticSlot.TROPHY) CosmeticMessages.trophyReceived(audience, name) else CosmeticMessages.unlocked(audience, name)
        )
        CosmeticSounds.playUnlock(audience)
    }
}
