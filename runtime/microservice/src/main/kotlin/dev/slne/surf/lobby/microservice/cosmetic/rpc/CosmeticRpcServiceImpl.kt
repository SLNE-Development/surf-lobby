package dev.slne.surf.lobby.microservice.cosmetic.rpc

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.api.cosmetic.result.EquipResult
import dev.slne.surf.lobby.api.cosmetic.result.GrantResult
import dev.slne.surf.lobby.core.common.cosmetic.purchase.CosmeticPurchase
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseContext
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseRules
import dev.slne.surf.lobby.core.common.cosmetic.purchase.PurchaseState
import dev.slne.surf.lobby.core.common.cosmetic.rpc.*
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules
import dev.slne.surf.lobby.microservice.cosmetic.db.repository.*
import java.time.Duration
import java.time.Instant
import java.util.*

private val log = logger()

/**
 * The microservice side of [CosmeticRpcService]. Reads the catalog from the database on every
 * call (no caching), so prices and flags are always those surf-web stored last.
 */
object CosmeticRpcServiceImpl : CosmeticRpcService {
    /** Upper bound for [claimStalePurchases] so one call cannot lock the whole table. */
    private const val MAX_STALE_CLAIM = 100
    private val LEASE_RANGE = 10..3600

    // ---------------------------------------------------------------- catalog

    override suspend fun findCatalog(): List<Cosmetic> {
        val catalog = CosmeticCatalogRepository.findCatalog()
        logInvalid(catalog)
        return catalog.valid
    }

    override suspend fun findCosmetic(cosmeticId: String): Cosmetic? {
        val catalog = CosmeticCatalogRepository.findCosmetic(cosmeticId)
        logInvalid(catalog)
        return catalog.valid.firstOrNull()
    }

    private fun logInvalid(catalog: AssembledCatalog) {
        for ((id, violations) in catalog.invalid) {
            log.atWarning().log("Cosmetic %s is left out of the catalog: %s", id, violations.joinToString("; "))
        }
    }

    // ---------------------------------------------------------------- player data

    override suspend fun findPlayerData(playerUuid: UUID): CosmeticPlayerData =
        CosmeticPlayerRepository.findPlayerData(playerUuid)

    override suspend fun saveEquipped(playerUuid: UUID, slot: CosmeticSlot, cosmeticId: String?): EquipResult {
        if (cosmeticId == null) {
            CosmeticPlayerRepository.deleteEquipped(playerUuid, slot)
            return EquipResult.Unequipped(slot)
        }

        val cosmetic = findCosmetic(cosmeticId) ?: return EquipResult.UnknownCosmetic(cosmeticId)
        if (!cosmetic.slot.equippable) return EquipResult.NotEquippable(cosmeticId)
        if (cosmetic.slot != slot) return EquipResult.WrongSlot(cosmeticId, cosmetic.slot)
        if (!cosmetic.active) return EquipResult.Inactive(cosmeticId)
        if (!ownsCosmetic(playerUuid, cosmetic)) return EquipResult.NotOwned(cosmeticId)

        CosmeticPlayerRepository.saveEquipped(playerUuid, slot, cosmeticId)
        return EquipResult.Equipped(slot, cosmeticId)
    }

    override suspend fun saveStyle(
        playerUuid: UUID,
        cosmeticId: String,
        variantKey: String?,
        color: CosmeticColor?,
    ): StyleResult {
        val cosmetic = findCosmetic(cosmeticId) ?: return StyleResult.UnknownCosmetic(cosmeticId)
        if (!cosmetic.active) return StyleResult.Inactive(cosmeticId, null)
        if (!ownsCosmetic(playerUuid, cosmetic)) return StyleResult.NotOwned(cosmeticId, null)

        var tintable = cosmetic.tintable
        if (variantKey != null) {
            val variant = cosmetic.variant(variantKey) ?: return StyleResult.UnknownVariant(cosmeticId, variantKey)
            if (!variant.active) return StyleResult.Inactive(cosmeticId, variantKey)
            val hasUnlock = CosmeticUnlockRepository.findUnlock(playerUuid, cosmeticId, variantKey) != null
            if (!CosmeticRules.ownsVariant(variant, hasUnlock)) return StyleResult.NotOwned(cosmeticId, variantKey)
            tintable = variant.tintable
        }
        if (color != null && !tintable) return StyleResult.NotTintable(cosmeticId, variantKey)

        val style = CosmeticStyle(cosmeticId, variantKey, color)
        CosmeticPlayerRepository.saveStyle(playerUuid, style)
        return StyleResult.Saved(style)
    }

    override suspend fun savePetSettings(playerUuid: UUID, settings: PetSettings): CosmeticSettingsResult {
        val cosmeticId = settings.cosmeticId
        val cosmetic = findCosmetic(cosmeticId) ?: return CosmeticSettingsResult.UnknownCosmetic(cosmeticId)
        if (cosmetic.slot != CosmeticSlot.PET) return CosmeticSettingsResult.WrongSlot(cosmeticId, cosmetic.slot)
        if (!ownsCosmetic(playerUuid, cosmetic)) return CosmeticSettingsResult.NotOwned(cosmeticId)

        val name = CosmeticRules.normalizePetName(settings.name)
        if (name != null && !CosmeticRules.isValidPetName(name)) return CosmeticSettingsResult.InvalidName(name)
        if (settings.baby && cosmetic.pet?.canBeBaby != true) return CosmeticSettingsResult.BabyNotSupported(cosmeticId)

        CosmeticPlayerRepository.savePetSettings(playerUuid, settings.copy(name = name))
        return CosmeticSettingsResult.Saved
    }

    override suspend fun saveEffectSettings(playerUuid: UUID, settings: EffectSettings): CosmeticSettingsResult {
        val cosmeticId = settings.cosmeticId
        val cosmetic = findCosmetic(cosmeticId) ?: return CosmeticSettingsResult.UnknownCosmetic(cosmeticId)
        if (!cosmetic.slot.isEffect) return CosmeticSettingsResult.WrongSlot(cosmeticId, cosmetic.slot)
        if (!ownsCosmetic(playerUuid, cosmetic)) return CosmeticSettingsResult.NotOwned(cosmeticId)

        CosmeticPlayerRepository.saveEffectSettings(playerUuid, settings)
        return CosmeticSettingsResult.Saved
    }

    override suspend fun claimPlaytime(playerUuid: UUID, playtimeHours: Int): List<CosmeticUnlock> {
        if (playtimeHours <= 0) return emptyList()
        return CosmeticUnlockRepository.claimPlaytime(playerUuid, playtimeHours)
    }

    override suspend fun grant(
        playerUuid: UUID,
        cosmeticId: String,
        variantKey: String?,
        source: UnlockSource,
    ): GrantResult {
        val cosmetic = findCosmetic(cosmeticId) ?: return GrantResult.UnknownCosmetic(cosmeticId)
        val unlockType = if (variantKey == null) {
            cosmetic.unlockType
        } else {
            (cosmetic.variant(variantKey) ?: return GrantResult.UnknownVariant(cosmeticId, variantKey)).unlockType
        }
        if (unlockType.ownedWithoutUnlock) return GrantResult.NotGrantable(cosmeticId, variantKey, unlockType)

        val (unlock, new) = CosmeticUnlockRepository.grant(playerUuid, cosmeticId, variantKey, source)
        return if (new) GrantResult.Granted(unlock) else GrantResult.AlreadyOwned(unlock)
    }

    override suspend fun revoke(playerUuid: UUID, cosmeticId: String, variantKey: String?): Boolean =
        CosmeticUnlockRepository.revoke(playerUuid, cosmeticId, variantKey)

    // ---------------------------------------------------------------- purchases

    override suspend fun createPurchase(
        purchaseId: UUID,
        playerUuid: UUID,
        cosmeticId: String,
        variantKey: String?,
    ): PurchaseStart {
        val cosmetic = findCosmetic(cosmeticId)
        val context = PurchaseContext(
            hasBaseUnlock = cosmetic != null && CosmeticUnlockRepository.findUnlock(playerUuid, cosmeticId, null) != null,
            hasVariantUnlock = cosmetic != null && variantKey != null &&
                    CosmeticUnlockRepository.findUnlock(playerUuid, cosmeticId, variantKey) != null,
            pendingPurchaseId = CosmeticPurchaseRepository.findPendingPurchaseId(playerUuid, cosmeticId, variantKey),
        )
        val now = Instant.now()
        PurchaseRules.check(cosmeticId, cosmetic, variantKey, now, context)?.let { return it }

        val purchase = CosmeticPurchase(
            purchaseId = purchaseId,
            playerUuid = playerUuid,
            cosmeticId = cosmeticId,
            variantKey = variantKey,
            price = PurchaseRules.price(checkNotNull(cosmetic), variantKey),
            state = PurchaseState.PENDING,
            createdAt = now,
            updatedAt = now,
        )
        if (!CosmeticPurchaseRepository.createPurchase(purchase)) {
            return PurchaseStart.DuplicatePurchaseId(purchaseId, cosmeticId, variantKey)
        }
        return PurchaseStart.Started(purchase)
    }

    override suspend fun attachPurchaseTransaction(purchaseId: UUID, transactionId: UUID): PurchaseUpdateResult =
        CosmeticPurchaseRepository.attachTransaction(purchaseId, transactionId)

    override suspend fun completePurchase(purchaseId: UUID): PurchaseUpdateResult =
        CosmeticPurchaseRepository.completePurchase(purchaseId)

    override suspend fun failPurchase(purchaseId: UUID): PurchaseUpdateResult =
        CosmeticPurchaseRepository.failPurchase(purchaseId)

    override suspend fun claimStalePurchases(limit: Int, leaseSeconds: Int): List<CosmeticPurchase> {
        if (limit <= 0) return emptyList()
        val lease = Duration.ofSeconds(leaseSeconds.coerceIn(LEASE_RANGE).toLong())
        return CosmeticPurchaseRepository.claimStalePurchases(limit.coerceAtMost(MAX_STALE_CLAIM), lease)
    }

    // ---------------------------------------------------------------- outfits

    override suspend fun saveOutfit(
        playerUuid: UUID,
        position: Int,
        name: String,
        items: List<OutfitItem>,
        maxOutfits: Int,
    ): OutfitSaveResult {
        val catalog = if (items.isEmpty()) emptyMap() else findCatalog().associateBy { it.id }
        CosmeticRules.validateOutfit(position, name, items, maxOutfits) { catalog[it] }?.let { return it }

        return OutfitSaveResult.Saved(CosmeticOutfitRepository.saveOutfit(playerUuid, position, name.trim(), items))
    }

    override suspend fun deleteOutfit(playerUuid: UUID, position: Int): Boolean =
        CosmeticOutfitRepository.deleteOutfit(playerUuid, position)

    // ---------------------------------------------------------------- trophies

    override suspend fun findTrophies(playerUuid: UUID): List<OwnedTrophy> =
        CosmeticUnlockRepository.findTrophies(playerUuid)

    // ---------------------------------------------------------------- helpers

    /** FREE, PREMIUM (permission checked by the lobby) or an unlock of the base cosmetic. */
    private suspend fun ownsCosmetic(playerUuid: UUID, cosmetic: Cosmetic): Boolean =
        cosmetic.unlockType.ownedWithoutUnlock ||
                CosmeticUnlockRepository.findUnlock(playerUuid, cosmetic.id, null) != null
}
