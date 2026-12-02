package dev.slne.surf.lobby.core.client.cosmetic.service

import dev.slne.surf.lobby.core.client.i18n.language
import dev.slne.surf.core.api.playtime.SurfPlaytimeApi
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticUnlock
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticSounds
import dev.slne.surf.lobby.core.client.cosmetic.platform.CosmeticPlatform
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.player.UnlockLookup
import dev.slne.surf.lobby.core.client.cosmetic.rpc.cosmeticRpcService
import dev.slne.surf.lobby.core.client.feature.CoreFeature
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** Pure helpers of the playtime unlocks. */
object PlaytimeClaims {
    /** Whole hours of [seconds] of playtime (rounded down, never negative). */
    fun hours(seconds: Long): Int = (seconds.coerceAtLeast(0) / 3600).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    /**
     * Whether [catalog] has a published PLAYTIME cosmetic or variant with at most [hours] that
     * [unlocks] does not contain yet, i.e. whether asking the microservice can unlock anything.
     */
    fun hasClaimable(catalog: Collection<Cosmetic>, unlocks: UnlockLookup, hours: Int): Boolean =
        catalog.any { cosmetic ->
            (cosmetic.published && cosmetic.unlockType == UnlockType.PLAYTIME &&
                    (cosmetic.playtimeHours ?: Int.MAX_VALUE) <= hours && !unlocks.hasUnlock(cosmetic.id, null)) ||
                    cosmetic.variants.any { variant ->
                        variant.published && variant.unlockType == UnlockType.PLAYTIME &&
                                (variant.playtimeHours ?: Int.MAX_VALUE) <= hours &&
                                !unlocks.hasUnlock(cosmetic.id, variant.key)
                    }
        }

    /** The required hours of the unlocked entry, as shown in the unlock message. */
    fun requiredHours(cosmetic: Cosmetic?, unlock: CosmeticUnlock): Int? {
        if (cosmetic == null) return null
        return if (unlock.variantKey == null) cosmetic.playtimeHours else cosmetic.variant(unlock.variantKey!!)?.playtimeHours
    }
}

/**
 * Unlocks PLAYTIME cosmetics: reads the player's total playtime from surf-core, lets the
 * microservice grant everything reached (`claimPlaytime`) and announces every new unlock in the
 * chat with a sound (`cosmetic.unlock.playtime`).
 *
 * Runs when a player joins and when the wardrobe opens ([claimIfDue], at most once a minute).
 */
object CosmeticPlaytimeService {
    /** Minimum time between two automatic claims of one player. */
    val CLAIM_INTERVAL: Duration = 1.minutes

    private val lastClaim = ConcurrentHashMap<UUID, Long>()

    /**
     * Claims now. Skips the microservice when the cached catalog shows nothing to unlock. Returns
     * the new unlocks.
     */
    suspend fun claim(playerUuid: UUID, notify: Boolean = true): List<CosmeticUnlock> {
        lastClaim[playerUuid] = System.currentTimeMillis()
        // Without surf-core's playtime feature on this server nothing can be claimed here.
        if (!CoreFeature.PLAYTIME.isEnabled) return emptyList()
        val hours = PlaytimeClaims.hours(SurfPlaytimeApi.getTotalPlaytime(playerUuid))
        if (hours <= 0) return emptyList()

        val state = CosmeticPlayerCache[playerUuid]
        if (CosmeticCatalog.isLoaded && state != null &&
            !PlaytimeClaims.hasClaimable(CosmeticCatalog.all, state, hours)
        ) {
            return emptyList()
        }

        val unlocks = cosmeticRpcService.claimPlaytime(playerUuid, hours)
        CosmeticGrantService.applyNewUnlocks(playerUuid, unlocks)
        if (notify) announce(playerUuid, unlocks)
        return unlocks
    }

    /** [claim] unless the last claim of the player was less than [CLAIM_INTERVAL] ago. */
    suspend fun claimIfDue(playerUuid: UUID): List<CosmeticUnlock> {
        val last = lastClaim[playerUuid]
        if (last != null && System.currentTimeMillis() - last < CLAIM_INTERVAL.inWholeMilliseconds) return emptyList()
        return claim(playerUuid)
    }

    fun forget(playerUuid: UUID) {
        lastClaim.remove(playerUuid)
    }

    private fun announce(playerUuid: UUID, unlocks: List<CosmeticUnlock>) {
        if (unlocks.isEmpty()) return
        val audience = CosmeticPlatform.audience(playerUuid) ?: return
        for (unlock in unlocks) {
            val cosmetic = CosmeticCatalog[unlock.cosmeticId]
            val name = cosmetic?.let { CosmeticMessages.displayName(audience.language(), it, unlock.variantKey?.let(it::variant)) } ?: unlock.cosmeticId
            val hours = PlaytimeClaims.requiredHours(cosmetic, unlock)
            audience.sendMessage(if (hours != null) CosmeticMessages.unlockedByPlaytime(audience, name, hours) else CosmeticMessages.unlocked(audience, name))
            CosmeticSounds.playUnlock(audience)
        }
    }
}
