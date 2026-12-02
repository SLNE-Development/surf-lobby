package dev.slne.surf.lobby.api.cosmetic

import dev.slne.surf.api.core.util.requiredService
import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.api.cosmetic.result.EquipResult
import dev.slne.surf.lobby.api.cosmetic.result.GrantResult
import dev.slne.surf.lobby.api.cosmetic.result.PurchaseResult
import java.util.*

private val instance = requiredService<SurfCosmeticApi>()

/**
 * Cosmetics ("Garderobe") including trophies. Only available on lobby servers.
 *
 * Non-suspending members answer from the lobby server's local state: the cached catalog and the
 * data of players connected to this server. For players on other servers they return `null`,
 * `false` or an empty result. Suspending members go to the microservice and work for every
 * player (except equipping and buying, which check permissions and therefore need the player on
 * this server); changes for a player on another lobby server reach that server on their next join.
 *
 * A cosmetic is *usable* for a player (see [canUseCosmetic]) when it is
 * [active][Cosmetic.active], the player has `surf.lobby.cosmetic.use.<id>` and it is unlocked:
 * [UnlockType.FREE], owned through an unlock, or [UnlockType.PREMIUM] with
 * `surf.lobby.cosmetic.premium.<id>`. A variant additionally has to be active and unlocked itself
 * (premium: `surf.lobby.cosmetic.premium.<id>.<key>`).
 */
interface SurfCosmeticApi {
    /** Every entry of the cached catalog, including inactive ones (see [Cosmetic.active]). */
    fun cosmetics(): Collection<Cosmetic>

    /** Every entry of the cached catalog in [slot], ordered by sort order and id. */
    fun cosmetics(slot: CosmeticSlot): List<Cosmetic>

    /** The catalog entry with [cosmeticId], or `null`. */
    fun cosmetic(cosmeticId: String): Cosmetic?

    /** The cosmetic the player has equipped in [slot], or `null`. */
    fun equippedCosmetic(playerUuid: UUID, slot: CosmeticSlot): Cosmetic?

    /** Every cosmetic the player has equipped, by slot. */
    fun equippedCosmetics(playerUuid: UUID): Map<CosmeticSlot, Cosmetic>

    /**
     * Whether the player has an unlock of the cosmetic (or of its variant [variantKey]), or the
     * entry is [UnlockType.FREE]. Ignores permissions and the enabled/published flags; see
     * [canUseCosmetic] for the full rule.
     */
    fun ownsCosmetic(playerUuid: UUID, cosmeticId: String, variantKey: String? = null): Boolean

    /** Whether the player may use the cosmetic (and the variant [variantKey], if given) right now. */
    fun canUseCosmetic(playerUuid: UUID, cosmeticId: String, variantKey: String? = null): Boolean

    /** What the player chose for the cosmetic (variant, colour), or `null` for the defaults. */
    fun cosmeticStyle(playerUuid: UUID, cosmeticId: String): CosmeticStyle?

    /** Opens the wardrobe menu for the player. */
    fun openWardrobe(playerUuid: UUID)

    /**
     * Equips the cosmetic in its slot, replacing what was equipped there. The player must be on
     * this server (permissions are checked here); otherwise [EquipResult.NoPermission].
     */
    suspend fun equipCosmetic(playerUuid: UUID, cosmeticId: String): EquipResult

    /** Empties [slot]. */
    suspend fun unequipCosmetic(playerUuid: UUID, slot: CosmeticSlot): EquipResult

    /**
     * Grants the cosmetic (or its variant [variantKey]) to the player. Idempotent: an existing
     * unlock is kept and reported as [GrantResult.AlreadyOwned].
     */
    suspend fun grantCosmetic(
        playerUuid: UUID,
        cosmeticId: String,
        variantKey: String? = null,
        source: UnlockSource = UnlockSource.GRANT,
    ): GrantResult

    /**
     * Removes the player's unlock of the cosmetic (or only of its variant [variantKey]). Revoking
     * the cosmetic also removes the unlocks of its variants and unequips it. Returns whether an
     * unlock existed.
     */
    suspend fun revokeCosmetic(playerUuid: UUID, cosmeticId: String, variantKey: String? = null): Boolean

    /**
     * Buys the cosmetic (or its variant [variantKey]) for the player with Funken at the current
     * catalog price. The player must be on this server (permissions are checked here); otherwise
     * [PurchaseResult.NoPermission]. While a purchase of the player runs on this server, another
     * one answers [PurchaseResult.AlreadyPending].
     */
    suspend fun purchaseCosmetic(playerUuid: UUID, cosmeticId: String, variantKey: String? = null): PurchaseResult

    /** The trophies the player owns, oldest first. */
    suspend fun ownedTrophies(playerUuid: UUID): List<OwnedTrophy>

    companion object : SurfCosmeticApi by instance {
        val INSTANCE: SurfCosmeticApi get() = instance
    }
}
