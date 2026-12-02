package dev.slne.surf.lobby.core.client.cosmetic.access

import dev.slne.surf.lobby.core.client.i18n.language
import dev.slne.surf.lobby.core.client.cosmetic.catalog.displayName
import dev.slne.surf.api.core.util.logger
import dev.slne.surf.lobby.api.cosmetic.model.Cosmetic
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticVariant
import dev.slne.surf.lobby.api.cosmetic.model.UnlockType
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.cosmetic.platform.CosmeticPlatform
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.player.UnlockLookup
import dev.slne.surf.lobby.core.client.cosmetic.service.CosmeticEquipService
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.util.*

private val log = logger()

/**
 * The usability rule ([CosmeticUsability]) applied to the players on this server: their cached
 * unlocks ([CosmeticPlayerCache]), the cached catalog ([CosmeticCatalog]) and their permissions
 * ([CosmeticPlatform.hasPermission]).
 *
 * For players whose data is not cached (other servers, still loading) everything answers "not
 * usable" / "not owned".
 */
object CosmeticAccess {

    private fun unlocks(playerUuid: UUID): UnlockLookup = CosmeticPlayerCache[playerUuid] ?: UnlockLookup.NONE

    private fun permissions(playerUuid: UUID): (String) -> Boolean =
        { permission -> CosmeticPlatform.hasPermission(playerUuid, permission) }

    /** Why [cosmetic] (and [variant]) is or is not usable for the player. */
    fun usability(playerUuid: UUID, cosmetic: Cosmetic, variant: CosmeticVariant? = null): Usability =
        CosmeticUsability.check(cosmetic, variant, unlocks(playerUuid), permissions(playerUuid))

    /** Whether the player may use [cosmetic] (and [variant]) right now. */
    fun canUse(playerUuid: UUID, cosmetic: Cosmetic, variant: CosmeticVariant? = null): Boolean =
        usability(playerUuid, cosmetic, variant).usable

    /** [canUse] by ids; `false` for unknown ids and variants. */
    fun canUse(playerUuid: UUID, cosmeticId: String, variantKey: String? = null): Boolean {
        val cosmetic = CosmeticCatalog[cosmeticId] ?: return false
        return CosmeticUsability.checkVariantKey(cosmetic, variantKey, unlocks(playerUuid), permissions(playerUuid)).usable
    }

    /**
     * Whether the player owns the cosmetic (or the variant): it is FREE or the player has an unlock.
     * Ignores permissions (also for PREMIUM entries) and the enabled/published flags.
     */
    fun owns(playerUuid: UUID, cosmeticId: String, variantKey: String? = null): Boolean {
        if (CosmeticPlayerCache[playerUuid]?.hasUnlock(cosmeticId, variantKey) == true) return true
        val cosmetic = CosmeticCatalog[cosmeticId] ?: return false
        val type = if (variantKey == null) cosmetic.unlockType else cosmetic.variant(variantKey)?.unlockType
        return type == UnlockType.FREE
    }

    /** Whether the base cosmetic is unlocked for the player (FREE, unlock, or PREMIUM with permission). */
    fun isUnlocked(playerUuid: UUID, cosmetic: Cosmetic): Boolean =
        CosmeticUsability.isCosmeticUnlocked(cosmetic, unlocks(playerUuid), permissions(playerUuid))

    /** Whether the variant is unlocked for the player (FREE, unlock, or PREMIUM with permission). */
    fun isUnlocked(playerUuid: UUID, variant: CosmeticVariant): Boolean =
        CosmeticUsability.isVariantUnlocked(variant, unlocks(playerUuid), permissions(playerUuid))

    /** Whether the player could buy [cosmetic] (or [variant]) now; see [CosmeticUsability.isAvailableForPurchase]. */
    fun canPurchase(playerUuid: UUID, cosmetic: Cosmetic, variant: CosmeticVariant? = null, now: Instant = Instant.now()): Boolean =
        CosmeticUsability.isAvailableForPurchase(cosmetic, variant, now, unlocks(playerUuid), permissions(playerUuid))

    /**
     * What the renderer shows in [slot] for the player: the equipped cosmetic with its style, the
     * variant falling back to the base when it is not usable. `null` when nothing is equipped, the
     * cosmetic is unknown or not usable (it is about to be unequipped).
     */
    fun resolveEquipped(playerUuid: UUID, slot: CosmeticSlot): ResolvedCosmetic? {
        val state = CosmeticPlayerCache[playerUuid] ?: return null
        val cosmetic = state.equippedId(slot)?.let { CosmeticCatalog[it] } ?: return null
        if (!canUse(playerUuid, cosmetic)) return null
        return ResolvedCosmetic.resolve(cosmetic, state.style(cosmetic.id)) { canUse(playerUuid, cosmetic, it) }
    }

    /** [resolveEquipped] for every slot that shows something. */
    fun resolveAllEquipped(playerUuid: UUID): Map<CosmeticSlot, ResolvedCosmetic> =
        CosmeticSlot.EQUIPPABLE.mapNotNull { slot -> resolveEquipped(playerUuid, slot)?.let { slot to it } }.toMap()

    /**
     * Checks everything the player has equipped against the rule and unequips what is no longer
     * usable, telling them ("Dein <Name> wurde abgelegt, …"). Variants that are not usable are not
     * changed in storage; the renderer shows the base instead ([resolveEquipped]).
     *
     * Does nothing until the catalog is loaded, so an unreachable microservice at startup does not
     * strip everybody's cosmetics. Returns the slots that were emptied.
     */
    suspend fun revalidate(playerUuid: UUID): List<CosmeticSlot> {
        if (!CosmeticCatalog.isLoaded) return emptyList()
        val state = CosmeticPlayerCache[playerUuid] ?: return emptyList()
        val snapshot = CosmeticCatalog.current
        val permissions = permissions(playerUuid)
        val emptied = mutableListOf<CosmeticSlot>()

        for ((slot, equipped) in state.equipped) {
            val cosmetic = snapshot[equipped.cosmeticId]
            val check = CosmeticUsability.equipCheck(cosmetic, state.style(equipped.cosmeticId)?.variantKey, state, permissions)
            if (check != EquipCheck.UNEQUIP) continue

            try {
                if (CosmeticEquipService.unequipUnusable(playerUuid, slot, equipped.cosmeticId)) {
                    emptied += slot
                    CosmeticPlatform.audience(playerUuid)
                        ?.let { it.sendMessage(CosmeticMessages.unequippedUnavailable(it, cosmetic?.displayName(it.language()) ?: equipped.cosmeticId)) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to unequip %s of %s", equipped.cosmeticId, playerUuid)
            }
        }
        return emptied
    }

    /**
     * [revalidate] for every cached player; with [cosmeticId] only for those wearing it. Called
     * after a catalog change.
     */
    suspend fun revalidateOnline(cosmeticId: String? = null) {
        for (playerUuid in CosmeticPlayerCache.cachedPlayers) {
            val state = CosmeticPlayerCache[playerUuid] ?: continue
            if (cosmeticId != null && state.slotOf(cosmeticId) == null) continue
            revalidate(playerUuid)
        }
    }
}
