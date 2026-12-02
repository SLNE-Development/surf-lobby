package dev.slne.surf.lobby.minestom.parkour.world

import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourLocation
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourVector
import dev.slne.surf.lobby.core.client.parkour.model.geometry.matchesWorld
import dev.slne.surf.lobby.core.client.parkour.model.geometry.worldNameOf
import dev.slne.surf.lobby.minestom.LobbyMinestomPlugin
import net.minestom.server.coordinate.Point
import net.minestom.server.coordinate.Pos
import net.minestom.server.instance.Instance

/**
 * The key the lobby world is assumed to have if surf-minestom-lobby did not tag it.
 */
private const val DEFAULT_WORLD_KEY = "surf:lobby"

/**
 * The lobby world, or `null` while the server has not created it.
 */
private val lobbyInstanceOrNull: Instance?
    get() = runCatching { LobbyMinestomPlugin.lobbyInstance }.getOrNull()

/** The key the lobby world is stored under (`surf:<database key>`). */
private val Instance.worldKey: String
    get() = getTag(LobbyMinestomPlugin.LOBBY_WORLD_KEY_TAG) ?: DEFAULT_WORLD_KEY

/**
 * The name parkours address the lobby world by: the value of its key (`lobby`).
 */
val lobbyWorldName: String
    get() = worldNameOf(lobbyInstanceOrNull?.worldKey ?: DEFAULT_WORLD_KEY)

/**
 * The instance a parkour configured for [world] runs in: the lobby world if [world] is its full
 * key or the key's value, otherwise `null`.
 */
fun findParkourInstance(world: String): Instance? {
    val lobby = lobbyInstanceOrNull ?: return null
    return lobby.takeIf { matchesWorld(it.worldKey, world) }
}

/**
 * The name a parkour created in [instance] addresses its world by, or `null` if [instance] is not
 * the lobby world.
 */
fun parkourWorldNameOf(instance: Instance): String? =
    if (instance == lobbyInstanceOrNull) worldNameOf(instance.worldKey) else null

/** The instance this location lies in, or `null` while its world is not loaded. */
fun ParkourLocation.instance(): Instance? = findParkourInstance(world)

/** This location as a Minestom position. */
fun ParkourLocation.toPos() = Pos(x, y, z, yaw, pitch)

/** This point as a platform-neutral parkour vector. */
fun Point.toParkourVector() = ParkourVector(x(), y(), z())
