package dev.slne.surf.lobby.api.cosmetic.event

import dev.slne.surf.api.core.event.SurfSyncEvent
import dev.slne.surf.lobby.api.cosmetic.model.UnlockSource
import java.util.*

/**
 * Fired on the lobby server that caused it after a player newly unlocked a cosmetic
 * ([variantKey] `null`) or a variant: a purchase was paid, playtime was reached or it was granted.
 * Not fired for unlocks that already existed.
 */
class CosmeticUnlockEvent(
    val playerUuid: UUID,
    val cosmeticId: String,
    val variantKey: String?,
    val source: UnlockSource,
) : SurfSyncEvent()
