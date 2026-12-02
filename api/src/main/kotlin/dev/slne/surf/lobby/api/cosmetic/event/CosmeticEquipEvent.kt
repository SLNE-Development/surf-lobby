package dev.slne.surf.lobby.api.cosmetic.event

import dev.slne.surf.api.core.event.SurfSyncEvent
import dev.slne.surf.lobby.api.cosmetic.model.CosmeticSlot
import java.util.*

/**
 * Fired on the lobby server of the player after what the player has equipped in [slot] changed
 * and was stored: by the player, by applying an outfit, or because a cosmetic became unusable
 * (catalog change, revoke, failed purchase).
 *
 * @property previousCosmeticId what was equipped before, `null` if the slot was empty
 * @property cosmeticId what is equipped now, `null` if the slot is empty now
 */
class CosmeticEquipEvent(
    val playerUuid: UUID,
    val slot: CosmeticSlot,
    val previousCosmeticId: String?,
    val cosmeticId: String?,
) : SurfSyncEvent()
