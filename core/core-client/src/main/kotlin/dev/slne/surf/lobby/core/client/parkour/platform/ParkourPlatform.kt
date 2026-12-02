package dev.slne.surf.lobby.core.client.parkour.platform

import dev.slne.surf.api.core.util.requiredService
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourLocation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.format.TextColor
import java.util.*

private val platform = requiredService<ParkourPlatform>()

/**
 * A block state as the platform writes it (e.g. `minecraft:air`), kept to put a replaced block
 * back exactly as it was.
 */
@JvmInline
value class BlockState(val state: String)

/**
 * The platform operations the shared parkour logic relies on, implemented once by the runtime
 * module.
 */
interface ParkourPlatform {

    /** The name of the lobby world; the world a newly written config falls back to. */
    val defaultWorld: String

    /** Whether a parkour configured for [world] can run on this server. */
    fun isKnownWorld(world: String): Boolean

    /** The player identified by [playerUuid], or `null` while they are not on this server. */
    fun audience(playerUuid: UUID): Audience?

    /** The name of the player, or `null` while they are not on this server. */
    fun playerName(playerUuid: UUID): String?

    /** The encoded skin textures of the player, or `null` while they are offline or have no skin. */
    fun skinTexture(playerUuid: UUID): String?

    /** The yaw the player looks at, or `null` while they are not on this server. */
    fun yaw(playerUuid: UUID): Float?

    /** Launches [block] on the context the platform runs game logic on; failures are logged. */
    fun launch(block: suspend CoroutineScope.() -> Unit): Job

    /**
     * Whether the block at [location] and the [headroom] blocks above it are air (and loaded), so a
     * parkour block may be placed there and a player can stand on it.
     */
    fun isFree(location: ParkourLocation, headroom: Int): Boolean

    /**
     * Places [type] at [location] if the block there is air. Returns the state that was replaced,
     * or `null` if nothing was placed (the world is not air there or not loaded).
     */
    fun placeBlock(location: ParkourLocation, type: Key): BlockState?

    /** Puts [previous] back at [location]. */
    fun restoreBlock(location: ParkourLocation, previous: BlockState)

    /** Moves the player to [location]. */
    fun teleport(playerUuid: UUID, location: ParkourLocation)

    /** Stops the player from moving any further. */
    fun resetVelocity(playerUuid: UUID)

    /** Outlines the block at [location] in [color] for the player only. */
    fun highlightBlock(playerUuid: UUID, location: ParkourLocation, color: TextColor)

    /** Removes an outline [highlightBlock] added. */
    fun clearHighlight(playerUuid: UUID, location: ParkourLocation)

    companion object : ParkourPlatform by platform {
        val INSTANCE: ParkourPlatform get() = platform
    }
}
