package dev.slne.surf.lobby.core.common.cosmetic.rpc

import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.api.cosmetic.result.EquipResult
import dev.slne.surf.lobby.api.cosmetic.result.GrantResult
import dev.slne.surf.lobby.core.common.cosmetic.purchase.CosmeticPurchase
import dev.slne.surf.rabbitmq.api.rpc.RpcService
import java.util.*

/**
 * The cosmetic catalog and the cosmetic data of every player, stored by the microservice.
 *
 * The microservice never caches: catalog entries and prices are read from the database on every
 * call. It validates existence, slots, the `enabled`/`published` flags and ownership; it knows no
 * permissions, so it treats [UnlockType.PREMIUM] entries like [UnlockType.FREE] ones ("owned")
 * and the lobby checks the premium and use permissions before calling.
 *
 * "Owned" below means: the entry is FREE or PREMIUM, or the player has an unlock of it.
 */
@RpcService
interface CosmeticRpcService {

    // ---------------------------------------------------------------- catalog

    /**
     * The whole catalog including inactive entries, ordered by slot, sort order and id. Entries
     * that violate the catalog rules
     * ([CosmeticCatalogValidation][dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticCatalogValidation])
     * are left out and logged.
     */
    suspend fun findCatalog(): List<Cosmetic>

    /** The catalog entry [cosmeticId] (also if inactive), or `null` if it does not exist or is invalid. */
    suspend fun findCosmetic(cosmeticId: String): Cosmetic?

    // ---------------------------------------------------------------- player data

    /** Everything stored for [playerUuid]; empty lists for a new player. */
    suspend fun findPlayerData(playerUuid: UUID): CosmeticPlayerData

    /**
     * Equips [cosmeticId] in [slot], or empties [slot] if [cosmeticId] is `null`. The cosmetic
     * must exist, belong to [slot], be equippable, active and owned. Never returns
     * [EquipResult.NoPermission].
     */
    suspend fun saveEquipped(playerUuid: UUID, slot: CosmeticSlot, cosmeticId: String?): EquipResult

    /**
     * Stores the selected variant and colour of [cosmeticId]; both `null` removes the style. The
     * cosmetic (and the variant, if given) must exist, be active and owned; a colour requires the
     * selected entry (variant if given, else the cosmetic) to be tintable.
     */
    suspend fun saveStyle(playerUuid: UUID, cosmeticId: String, variantKey: String?, color: CosmeticColor?): StyleResult

    /**
     * Stores [settings] for an owned [CosmeticSlot.PET] cosmetic. The name is trimmed; a blank
     * name is stored as `null`.
     */
    suspend fun savePetSettings(playerUuid: UUID, settings: PetSettings): CosmeticSettingsResult

    /** Stores [settings] for an owned effect cosmetic ([CosmeticSlot.isEffect]). */
    suspend fun saveEffectSettings(playerUuid: UUID, settings: EffectSettings): CosmeticSettingsResult

    /**
     * Grants every published [UnlockType.PLAYTIME] cosmetic and variant whose `playtimeHours` is
     * at most [playtimeHours] and that [playerUuid] does not own yet (source
     * [UnlockSource.PLAYTIME]). Returns only the new unlocks.
     */
    suspend fun claimPlaytime(playerUuid: UUID, playtimeHours: Int): List<CosmeticUnlock>

    /**
     * Grants [cosmeticId] (or its variant [variantKey]) to [playerUuid] with [source]. Idempotent:
     * an existing unlock is returned as [GrantResult.AlreadyOwned]. FREE and PREMIUM entries are
     * [GrantResult.NotGrantable]. Granting a variant does not grant the base cosmetic. With
     * [requiredSlot] the cosmetic must belong to that slot, otherwise [GrantResult.WrongSlot]
     * (trophy commands pass [CosmeticSlot.TROPHY]). Checks in
     * [GrantRules][dev.slne.surf.lobby.core.common.cosmetic.validation.GrantRules].
     */
    suspend fun grant(
        playerUuid: UUID,
        cosmeticId: String,
        variantKey: String?,
        source: UnlockSource,
        requiredSlot: CosmeticSlot?,
    ): GrantResult

    /**
     * With [variantKey] `null`: removes the unlock of [cosmeticId] and every variant unlock of it
     * and unequips it. With [variantKey]: removes only that variant unlock and resets a style
     * selecting it to the base. Outfits are left alone (applying them skips unusable items).
     * With [requiredSlot] nothing is removed (`false`) unless [cosmeticId] is a known cosmetic of
     * that slot. Returns whether an unlock was removed.
     */
    suspend fun revoke(playerUuid: UUID, cosmeticId: String, variantKey: String?, requiredSlot: CosmeticSlot?): Boolean

    // ---------------------------------------------------------------- purchases

    /**
     * Step 1 of a purchase: validates that [cosmeticId] (or its variant [variantKey]) exists, is
     * active, is [UnlockType.PURCHASE], is in the cosmetic's sale window, is not owned yet, that
     * the base is owned (variants) and that no other purchase of the same entry is pending; then
     * stores a PENDING purchase with the current catalog price.
     */
    suspend fun createPurchase(purchaseId: UUID, playerUuid: UUID, cosmeticId: String, variantKey: String?): PurchaseStart

    /**
     * Step 2, called inside the surf-core pending-withdrawal decision: stores
     * [transactionId] and grants ownership (source PURCHASE, with the purchase id) in the same
     * database transaction. The state stays PENDING. Idempotent for the same [transactionId].
     * Refused with [PurchaseUpdateResult.Leased] while the recovery job holds the lease (it may
     * be failing the purchase), with [PurchaseUpdateResult.AlreadyOwned] if the player owns the
     * entry through anything but this purchase.
     */
    suspend fun attachPurchaseTransaction(purchaseId: UUID, transactionId: UUID): PurchaseUpdateResult

    /**
     * Step 3a, after the Funken were committed: PENDING (with a transaction) -> COMPLETED and the
     * lease is cleared. Ownership is (re-)ensured idempotently.
     */
    suspend fun completePurchase(purchaseId: UUID): PurchaseUpdateResult

    /**
     * Step 3b, when the Funken were not committed: PENDING -> FAILED, removes every unlock granted
     * by this purchase and unequips the cosmetic if its base unlock was removed.
     *
     * Only if the attached transaction is [expectedTransactionId] (`transaction_id IS NOT DISTINCT
     * FROM ?`, `null`: none attached); otherwise [PurchaseUpdateResult.TransactionMismatch] and
     * nothing changes. The live purchase flow passes the transaction it attached, the recovery job
     * the one of its claimed snapshot, so recovery never fails a purchase a lobby server attached a
     * transaction to (and may be committing) after the claim.
     */
    suspend fun failPurchase(purchaseId: UUID, expectedTransactionId: UUID?): PurchaseUpdateResult

    /**
     * Recovery: claims at most [limit] purchases that are PENDING for longer than two minutes and
     * not leased (or whose lease expired), oldest first, and leases them for [leaseSeconds] so no
     * other server handles them meanwhile (and no transaction can be attached meanwhile). Returns
     * the claimed purchases with their new lease. Ages and leases use the database clock.
     */
    suspend fun claimStalePurchases(limit: Int, leaseSeconds: Int): List<CosmeticPurchase>

    // ---------------------------------------------------------------- outfits

    /**
     * Creates or replaces the outfit at [position] (`0 until maxOutfits`; the lobby passes 3, or
     * 9 with `surf.lobby.cosmetic.outfits.premium`). Ownership of the items is not required:
     * applying an outfit skips unusable items.
     */
    suspend fun saveOutfit(
        playerUuid: UUID,
        position: Int,
        name: String,
        items: List<OutfitItem>,
        maxOutfits: Int,
    ): OutfitSaveResult

    /** Deletes the outfit at [position]; returns whether it existed. */
    suspend fun deleteOutfit(playerUuid: UUID, position: Int): Boolean

    // ---------------------------------------------------------------- trophies

    /** The trophies ([CosmeticSlot.TROPHY] unlocks) of [playerUuid], oldest first, also for offline players. */
    suspend fun findTrophies(playerUuid: UUID): List<OwnedTrophy>
}
