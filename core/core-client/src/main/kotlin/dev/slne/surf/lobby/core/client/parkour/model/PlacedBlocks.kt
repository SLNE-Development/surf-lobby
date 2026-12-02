package dev.slne.surf.lobby.core.client.parkour.model

import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourVector
import dev.slne.surf.lobby.core.client.parkour.platform.BlockState
import java.util.concurrent.ConcurrentHashMap

/**
 * The blocks one run has placed, each with the state it replaced, so the world can be put back
 * exactly as it was. Positions are tracked per block.
 *
 * Once [close]d (the run ended), [place] refuses to place anything, so a step that was queued
 * before the run ended cannot leave an untracked block behind. Every operation is atomic with
 * respect to [close].
 */
class PlacedBlocks {
    private val lock = Any()
    private val placed = ConcurrentHashMap<ParkourVector, BlockState>()

    @Volatile
    private var closed = false

    /** How many placed blocks are still in the world. */
    val size: Int get() = placed.size

    /** Whether [close] was called; nothing is placed any more. */
    val isClosed: Boolean get() = closed

    /**
     * Places a block at [at] through [place], which returns the replaced state or `null` if it
     * placed nothing. Returns whether a block was placed; always `false` once [close]d ([place] is
     * not called then).
     */
    fun place(at: ParkourVector, place: (ParkourVector) -> BlockState?): Boolean = synchronized(lock) {
        if (closed) return false
        val block = at.toBlockVector()
        val previous = place(block) ?: return false
        placed[block] = previous
        true
    }

    /** Puts back every block (like [restoreAll]) and refuses every later [place]; returns how many. */
    fun close(restore: (ParkourVector, BlockState) -> Unit): Int = synchronized(lock) {
        closed = true
        restoreAll(restore)
    }

    /**
     * Puts back what was at [at] before this run placed a block there, through [restore]. Returns
     * whether there was such a block; positions this run did not place are left alone.
     */
    fun restore(at: ParkourVector, restore: (ParkourVector, BlockState) -> Unit): Boolean = synchronized(lock) {
        val block = at.toBlockVector()
        val previous = placed.remove(block) ?: return false
        restore(block, previous)
        true
    }

    /** Puts back every block this run still has in the world; returns how many. */
    fun restoreAll(restore: (ParkourVector, BlockState) -> Unit): Int = synchronized(lock) {
        var restored = 0
        for (block in placed.keys.toList()) {
            val previous = placed.remove(block) ?: continue
            restore(block, previous)
            restored++
        }
        restored
    }
}
