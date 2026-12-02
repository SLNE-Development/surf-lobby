package dev.slne.surf.lobby.api.cosmetic.result

import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import kotlinx.serialization.Serializable

/**
 * Result of equipping or unequipping a cosmetic.
 *
 * The microservice checks existence, slot, the enabled/published flags and ownership; the lobby
 * additionally checks the permissions ([NoPermission]).
 */
@Serializable
sealed interface EquipResult {
    /** [cosmeticId] is now equipped in [slot] (also if it already was). */
    @Serializable
    data class Equipped(val slot: CosmeticSlot, val cosmeticId: String) : EquipResult

    /** [slot] is now empty (also if it already was). */
    @Serializable
    data class Unequipped(val slot: CosmeticSlot) : EquipResult

    /** No cosmetic with [cosmeticId] exists. */
    @Serializable
    data class UnknownCosmetic(val cosmeticId: String) : EquipResult

    /** The cosmetic is an emote; emotes are played, not equipped. */
    @Serializable
    data class NotEquippable(val cosmeticId: String) : EquipResult

    /** The cosmetic belongs to [actualSlot], not to the requested slot. */
    @Serializable
    data class WrongSlot(val cosmeticId: String, val actualSlot: CosmeticSlot) : EquipResult

    /** The cosmetic is disabled or not published. */
    @Serializable
    data class Inactive(val cosmeticId: String) : EquipResult

    /** The player has not unlocked the cosmetic. */
    @Serializable
    data class NotOwned(val cosmeticId: String) : EquipResult

    /**
     * The player lacks `surf.lobby.cosmetic.use.<id>` or, for premium cosmetics, the premium
     * permission, or is not on the lobby server asked to equip (permissions can only be checked
     * there). Lobby only.
     */
    @Serializable
    data class NoPermission(val cosmeticId: String) : EquipResult
}
