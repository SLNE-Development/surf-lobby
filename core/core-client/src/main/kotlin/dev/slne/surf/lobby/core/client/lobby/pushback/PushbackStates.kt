package dev.slne.surf.lobby.core.client.lobby.pushback

import java.util.*
import java.util.concurrent.ConcurrentHashMap

/**
 * The players who turned their pushback on: every other player without
 * `surf.lobby.pushback.item` near them is pushed away.
 */
object PushbackStates {
    private val pushbacks: MutableSet<UUID> = ConcurrentHashMap.newKeySet()

    /** The radius in blocks within which other players are pushed away. */
    const val RANGE = 3.0

    /** The horizontal pushback strength in blocks per tick. */
    const val FORCE = -0.5

    /** The vertical pushback strength in blocks per tick. */
    const val Y_FORCE = 0.5

    fun isEnabled(uuid: UUID): Boolean = uuid in pushbacks

    /** Turns the pushback of the player on or off and returns whether it is on now. */
    fun toggle(uuid: UUID): Boolean = if (pushbacks.remove(uuid)) false else pushbacks.add(uuid)

    fun remove(uuid: UUID) {
        pushbacks.remove(uuid)
    }

    fun all(): Set<UUID> = pushbacks
}
