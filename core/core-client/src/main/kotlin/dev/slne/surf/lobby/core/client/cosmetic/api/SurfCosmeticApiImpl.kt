package dev.slne.surf.lobby.core.client.cosmetic.api

import com.google.auto.service.AutoService
import dev.slne.surf.lobby.api.cosmetic.SurfCosmeticApi
import dev.slne.surf.lobby.api.cosmetic.model.*
import dev.slne.surf.lobby.api.cosmetic.result.EquipResult
import dev.slne.surf.lobby.api.cosmetic.result.GrantResult
import dev.slne.surf.lobby.api.cosmetic.result.PurchaseResult
import dev.slne.surf.lobby.core.client.cosmetic.access.CosmeticAccess
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.message.CosmeticMessages
import dev.slne.surf.lobby.core.client.i18n.translate
import dev.slne.surf.lobby.core.client.cosmetic.platform.CosmeticPlatform
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.purchase.CosmeticPurchaseService
import dev.slne.surf.lobby.core.client.cosmetic.service.CosmeticEquipService
import dev.slne.surf.lobby.core.client.cosmetic.service.CosmeticGrantService
import dev.slne.surf.lobby.core.client.lobby.hook.LobbyHooks
import net.kyori.adventure.util.Services
import java.util.*

/**
 * Answers from the cached catalog and the cached data of the players on this server; suspending
 * members go through the cosmetic services (and fire the cosmetic events there).
 */
@AutoService(SurfCosmeticApi::class)
class SurfCosmeticApiImpl : SurfCosmeticApi, Services.Fallback {
    override fun cosmetics(): Collection<Cosmetic> = CosmeticCatalog.all

    override fun cosmetics(slot: CosmeticSlot): List<Cosmetic> = CosmeticCatalog.bySlot(slot)

    override fun cosmetic(cosmeticId: String): Cosmetic? = CosmeticCatalog[cosmeticId]

    override fun equippedCosmetic(playerUuid: UUID, slot: CosmeticSlot): Cosmetic? =
        CosmeticPlayerCache[playerUuid]?.equippedId(slot)?.let { CosmeticCatalog[it] }

    override fun equippedCosmetics(playerUuid: UUID): Map<CosmeticSlot, Cosmetic> {
        val state = CosmeticPlayerCache[playerUuid] ?: return emptyMap()
        val snapshot = CosmeticCatalog.current
        return state.equipped.mapNotNull { (slot, equipped) -> snapshot[equipped.cosmeticId]?.let { slot to it } }.toMap()
    }

    override fun ownsCosmetic(playerUuid: UUID, cosmeticId: String, variantKey: String?): Boolean =
        CosmeticAccess.owns(playerUuid, cosmeticId, variantKey)

    override fun canUseCosmetic(playerUuid: UUID, cosmeticId: String, variantKey: String?): Boolean =
        CosmeticAccess.canUse(playerUuid, cosmeticId, variantKey)

    override fun cosmeticStyle(playerUuid: UUID, cosmeticId: String): CosmeticStyle? =
        CosmeticPlayerCache[playerUuid]?.style(cosmeticId)

    override fun openWardrobe(playerUuid: UUID) {
        val wardrobe = LobbyHooks.wardrobe
        if (wardrobe != null) {
            wardrobe.openWardrobe(playerUuid)
        } else {
            CosmeticPlatform.audience(playerUuid)?.let { it.sendMessage(it.translate(CosmeticMessages.WARDROBE_UNAVAILABLE)) }
        }
    }

    override suspend fun equipCosmetic(playerUuid: UUID, cosmeticId: String): EquipResult =
        CosmeticEquipService.equip(playerUuid, cosmeticId)

    override suspend fun unequipCosmetic(playerUuid: UUID, slot: CosmeticSlot): EquipResult =
        CosmeticEquipService.unequip(playerUuid, slot)

    override suspend fun grantCosmetic(
        playerUuid: UUID,
        cosmeticId: String,
        variantKey: String?,
        source: UnlockSource,
    ): GrantResult = CosmeticGrantService.grant(playerUuid, cosmeticId, variantKey, source)

    override suspend fun revokeCosmetic(playerUuid: UUID, cosmeticId: String, variantKey: String?): Boolean =
        CosmeticGrantService.revoke(playerUuid, cosmeticId, variantKey)

    override suspend fun purchaseCosmetic(playerUuid: UUID, cosmeticId: String, variantKey: String?): PurchaseResult =
        CosmeticPurchaseService.purchase(playerUuid, cosmeticId, variantKey)

    override suspend fun ownedTrophies(playerUuid: UUID): List<OwnedTrophy> = CosmeticGrantService.trophies(playerUuid)
}
