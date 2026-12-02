package dev.slne.surf.lobby.core.client.parkour.model

import java.util.*
import java.util.concurrent.ConcurrentHashMap

/**
 * Which parkour each player is claimed by, across all parkours of the server.
 *
 * A start claims the player before it suspends to build the first blocks, so two starts (of the
 * same or of different parkours) can never both run for one player. The claim is held for the
 * whole run and released once its blocks are removed; cancelling it (the player quit while the
 * run was still starting) makes the start discard what it built.
 */
class ParkourReservations<P : Any> {
    private val holders = ConcurrentHashMap<UUID, P>()

    /**
     * Claims [player] for [parkour]. Returns `null` on success, otherwise the parkour already
     * holding the player (possibly [parkour] itself).
     */
    fun reserve(player: UUID, parkour: P): P? = holders.putIfAbsent(player, parkour)

    /** The parkour holding [player], or `null`. */
    fun holder(player: UUID): P? = holders[player]

    /** Whether [player] is still claimed by exactly [parkour]. */
    fun isHeldBy(player: UUID, parkour: P): Boolean = holders[player] === parkour

    /** Releases the claim of [parkour] on [player]; a claim of another parkour is kept. */
    fun release(player: UUID, parkour: P): Boolean = holders.remove(player, parkour)

    /** Drops whatever claim [player] has; returns the parkour that held them. */
    fun cancel(player: UUID): P? = holders.remove(player)

    /**
     * Drops every claim of [parkour] (claims of other parkours are kept); returns how many. A
     * start still running for a dropped claim discards what it built.
     */
    fun releaseAll(parkour: P): Int {
        var released = 0
        for ((player, holder) in holders.entries.toList()) {
            if (holder === parkour && holders.remove(player, holder)) released++
        }
        return released
    }

    /** Drops every claim. */
    fun clear() = holders.clear()
}
