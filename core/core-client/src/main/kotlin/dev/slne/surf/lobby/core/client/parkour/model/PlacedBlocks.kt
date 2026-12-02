package dev.slne.surf.lobby.core.client.parkour.model

import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourVector
import dev.slne.surf.lobby.core.client.parkour.platform.BlockState
import java.util.concurrent.ConcurrentHashMap

/**
 * The blocks one run has placed, each with the state it replaced, so the world can be put back
 * exactly as it was. Positions are tracked per block.
 */
class PlacedBlocks {
    private val placed = ConcurrentHashMap<ParkourVector, BlockState>()

    /** How many placed blocks are still in the world. */
    val size: Int get() = placed.size

    /**
     * Places a block at [at] through [place], which returns the replaced state or `null` if it
     * placed nothing. Returns whether a block was placed.
     */
    fun place(at: ParkourVector, place: (ParkourVector) -> BlockState?): Boolean {
        val block = at.toBlockVector()
        val previous = place(block) ?: return false
        placed[block] = previous
        return true
    }

    /**
     * Puts back what was at [at] before this run placed a block there, through [restore]. Returns
     * whether there was such a block; positions this run did not place are left alone.
     */
    fun restore(at: ParkourVector, restore: (ParkourVector, BlockState) -> Unit): Boolean {
        val block = at.toBlockVector()
        val previous = placed.remove(block) ?: return false
        restore(block, previous)
        return true
    }

    /** Puts back every block this run still has in the world; returns how many. */
    fun restoreAll(restore: (ParkourVector, BlockState) -> Unit): Int {
        var restored = 0
        for (block in placed.keys.toList()) {
            val previous = placed.remove(block) ?: continue
            restore(block, previous)
            restored++
        }
        return restored
    }
}
