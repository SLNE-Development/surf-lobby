package dev.slne.surf.lobby.core.client.cosmetic.service

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticColor
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticStyle
import dev.slne.surf.lobby.api.cosmetic.model.EffectSettings
import dev.slne.surf.lobby.api.cosmetic.model.PetSettings
import dev.slne.surf.lobby.api.cosmetic.result.EquipResult
import dev.slne.surf.lobby.core.client.cosmetic.access.CosmeticAccess
import dev.slne.surf.lobby.core.client.cosmetic.access.CosmeticUsability
import dev.slne.surf.lobby.core.client.cosmetic.catalog.CosmeticCatalog
import dev.slne.surf.lobby.core.client.cosmetic.listener.CosmeticListeners
import dev.slne.surf.lobby.core.client.cosmetic.platform.CosmeticPlatform
import dev.slne.surf.lobby.core.client.cosmetic.player.CosmeticPlayerCache
import dev.slne.surf.lobby.core.client.cosmetic.rpc.cosmeticRpcService
import dev.slne.surf.lobby.core.common.cosmetic.rpc.CosmeticSettingsResult
import dev.slne.surf.lobby.core.common.cosmetic.rpc.StyleResult
import dev.slne.surf.lobby.core.common.cosmetic.validation.CosmeticRules
import java.util.*

/**
 * Equipping, unequipping and styling cosmetics: checks the permissions on this server, stores the
 * change with the microservice (which checks existence, flags and ownership), updates
 * [CosmeticPlayerCache] and notifies the listeners (and fires
 * [CosmeticEquipEvent][dev.slne.surf.lobby.api.cosmetic.event.CosmeticEquipEvent]).
 *
 * Permission checks need the player on this server and the microservice knows no permissions
 * (it treats PREMIUM entries as owned), so equipping and selecting a variant require the player to
 * be online here ([EquipResult.NoPermission] / [StyleResult.NotOwned] otherwise). Unequipping works
 * for every player.
 */
object CosmeticEquipService {

    /**
     * Equips [cosmeticId] in its slot, replacing what was equipped there. The player must be online
     * on this server, so the permissions can be checked ([EquipResult.NoPermission] otherwise).
     */
    suspend fun equip(playerUuid: UUID, cosmeticId: String): EquipResult {
        val cosmetic = CosmeticCatalog[cosmeticId] ?: return EquipResult.UnknownCosmetic(cosmeticId)
        if (!cosmetic.slot.equippable) return EquipResult.NotEquippable(cosmeticId)
        if (!CosmeticPlatform.isOnline(playerUuid)) return EquipResult.NoPermission(cosmeticId)

        CosmeticUsability.toEquipRejection(cosmeticId, CosmeticAccess.usability(playerUuid, cosmetic))?.let { return it }

        val result = cosmeticRpcService.saveEquipped(playerUuid, cosmetic.slot, cosmeticId)
        if (result is EquipResult.Equipped) applyEquipped(playerUuid, result.slot, result.cosmeticId)
        return result
    }

    /** Empties [slot]. */
    suspend fun unequip(playerUuid: UUID, slot: CosmeticSlot): EquipResult {
        if (!slot.equippable) return EquipResult.Unequipped(slot)
        val result = cosmeticRpcService.saveEquipped(playerUuid, slot, null)
        if (result is EquipResult.Unequipped) applyEquipped(playerUuid, slot, null)
        return result
    }

    /**
     * Empties [slot] because [cosmeticId] is no longer usable, unless the player changed the slot
     * meanwhile. Returns whether it was emptied.
     */
    suspend fun unequipUnusable(playerUuid: UUID, slot: CosmeticSlot, cosmeticId: String): Boolean {
        if (CosmeticPlayerCache[playerUuid]?.equippedId(slot) != cosmeticId) return false
        return unequip(playerUuid, slot) is EquipResult.Unequipped
    }

    /**
     * Selects [variantKey] (`null` = base) and [color] (`null` = default colour) for [cosmeticId].
     * A variant needs the player online on this server (a premium variant needs its permission).
     */
    suspend fun saveStyle(playerUuid: UUID, cosmeticId: String, variantKey: String?, color: CosmeticColor?): StyleResult {
        if (variantKey != null) {
            if (!CosmeticPlatform.isOnline(playerUuid)) return StyleResult.NotOwned(cosmeticId, variantKey)
            val cosmetic = CosmeticCatalog[cosmeticId] ?: return StyleResult.UnknownCosmetic(cosmeticId)
            val variant = cosmetic.variant(variantKey) ?: return StyleResult.UnknownVariant(cosmeticId, variantKey)
            if (!CosmeticAccess.isUnlocked(playerUuid, variant)) return StyleResult.NotOwned(cosmeticId, variantKey)
        }

        val result = cosmeticRpcService.saveStyle(playerUuid, cosmeticId, variantKey, color)
        if (result is StyleResult.Saved) applyStyle(playerUuid, result.style)
        return result
    }

    /** Stores the pet settings; the name is normalised ([CosmeticRules.normalizePetName]) first. */
    suspend fun savePetSettings(playerUuid: UUID, settings: PetSettings): CosmeticSettingsResult {
        val name = CosmeticRules.normalizePetName(settings.name)
        if (name != null && !CosmeticRules.isValidPetName(name)) return CosmeticSettingsResult.InvalidName(name)
        val normalized = settings.copy(name = name)

        val result = cosmeticRpcService.savePetSettings(playerUuid, normalized)
        if (result == CosmeticSettingsResult.Saved) {
            CosmeticPlayerCache.update(playerUuid) { it.withPetSettings(normalized) }
            CosmeticListeners.fire { it.onPetSettingsChanged(playerUuid, normalized.cosmeticId) }
        }
        return result
    }

    suspend fun saveEffectSettings(playerUuid: UUID, settings: EffectSettings): CosmeticSettingsResult {
        val result = cosmeticRpcService.saveEffectSettings(playerUuid, settings)
        if (result == CosmeticSettingsResult.Saved) {
            CosmeticPlayerCache.update(playerUuid) { it.withEffectSettings(settings) }
            CosmeticListeners.fire { it.onEffectSettingsChanged(playerUuid, settings.cosmeticId) }
        }
        return result
    }

    private fun applyEquipped(playerUuid: UUID, slot: CosmeticSlot, cosmeticId: String?) {
        var previous: String? = null
        val updated = CosmeticPlayerCache.update(playerUuid) { state ->
            previous = state.equippedId(slot)
            state.withEquipped(slot, cosmeticId)
        }
        if (updated != null && previous != cosmeticId) {
            CosmeticPlayerCache.fireEquipChanged(playerUuid, slot, previous, cosmeticId)
        }
    }

    private fun applyStyle(playerUuid: UUID, style: CosmeticStyle) {
        var changed = false
        CosmeticPlayerCache.update(playerUuid) { state ->
            val next = state.withStyle(style)
            changed = next != state
            next
        }
        if (changed) CosmeticListeners.fire { it.onStyleChanged(playerUuid, style.cosmeticId) }
    }
}
