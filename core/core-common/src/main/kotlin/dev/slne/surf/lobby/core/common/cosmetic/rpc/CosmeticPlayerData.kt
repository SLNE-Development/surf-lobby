package dev.slne.surf.lobby.core.common.cosmetic.rpc

import dev.slne.surf.api.core.serializer.java.uuid.SerializableUUID
import dev.slne.surf.lobby.api.cosmetic.model.*
import kotlinx.serialization.Serializable

/**
 * Everything the microservice stores about one player's cosmetics, loaded on join
 * ([CosmeticRpcService.findPlayerData]).
 *
 * @property unlocks base unlocks (`variantKey == null`) and variant unlocks
 * @property styles one per cosmetic with a non-default style
 * @property equipped at most one per slot, never [CosmeticSlot.EMOTE]
 * @property outfits ordered by position
 */
@Serializable
data class CosmeticPlayerData(
    val playerUuid: SerializableUUID,
    val unlocks: List<CosmeticUnlock> = emptyList(),
    val styles: List<CosmeticStyle> = emptyList(),
    val petSettings: List<PetSettings> = emptyList(),
    val effectSettings: List<EffectSettings> = emptyList(),
    val equipped: List<EquippedCosmetic> = emptyList(),
    val outfits: List<Outfit> = emptyList(),
)
