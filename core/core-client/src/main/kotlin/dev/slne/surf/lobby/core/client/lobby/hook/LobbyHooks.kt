package dev.slne.surf.lobby.core.client.lobby.hook

import dev.slne.surf.lobby.core.client.lobby.hotbar.HotbarSlots
import java.util.*

/**
 * What the lobby needs from the parkour feature. The parkour feature registers its implementation
 * with [LobbyHooks.parkour] while it loads.
 */
interface ParkourHook {
    /** Whether the player is running a parkour; double jump and elytra boost are off meanwhile. */
    fun isInParkour(playerUuid: UUID): Boolean

    /** Opens the parkour menu (hotbar slot [HotbarSlots.PARKOUR]). */
    fun openParkourMenu(playerUuid: UUID)
}

/**
 * What the lobby needs from the cosmetic feature. The cosmetic feature registers its
 * implementation with [LobbyHooks.wardrobe] while it loads.
 */
interface WardrobeHook {
    /** Opens the wardrobe (hotbar slot [HotbarSlots.WARDROBE] and the navigator's wardrobe button). */
    fun openWardrobe(playerUuid: UUID)
}

/**
 * The features the lobby hands players over to. Each is `null` until its feature registers itself;
 * the lobby items leading there tell the player that the feature is not available meanwhile.
 *
 * The gadget of the cosmetic feature needs no hook: the cosmetic feature places it in
 * [HotbarSlots.GADGET] itself, after the lobby filled the hotbar.
 */
object LobbyHooks {
    @Volatile
    var parkour: ParkourHook? = null

    @Volatile
    var wardrobe: WardrobeHook? = null

    /** Whether the player is running a parkour; `false` without a parkour feature. */
    fun isInParkour(playerUuid: UUID): Boolean = parkour?.isInParkour(playerUuid) == true
}
