package dev.slne.surf.lobby.core.client.parkour.model

import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourVector
import dev.slne.surf.lobby.core.client.parkour.platform.BlockState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlacedBlocksTest {

    /** A tiny world: every position not listed is air. */
    private val world = mutableMapOf<ParkourVector, String>()

    private fun stateAt(block: ParkourVector) = world[block] ?: AIR

    /** Places stone where the world is air, like the platform does. */
    private fun placeStone(block: ParkourVector): BlockState? {
        val previous = stateAt(block)
        if (!previous.endsWith("air")) return null

        world[block] = STONE
        return BlockState(previous)
    }

    private fun restore(block: ParkourVector, previous: BlockState) {
        world[block] = previous.state
    }

    @Test
    fun `puts back the air state a block replaced`() {
        val blocks = PlacedBlocks()
        val position = ParkourVector(1, 64, 1)
        world[position] = CAVE_AIR

        assertTrue(blocks.place(position, ::placeStone))
        assertEquals(STONE, stateAt(position))

        assertTrue(blocks.restore(position, ::restore))
        assertEquals(CAVE_AIR, stateAt(position))
    }

    @Test
    fun `never replaces a block that is not air`() {
        val blocks = PlacedBlocks()
        val position = ParkourVector(1, 64, 1)
        world[position] = GRASS

        assertFalse(blocks.place(position, ::placeStone))
        assertEquals(GRASS, stateAt(position))
    }

    @Test
    fun `leaves a position alone it did not place a block at`() {
        val blocks = PlacedBlocks()
        val position = ParkourVector(1, 64, 1)
        world[position] = GRASS
        blocks.place(position, ::placeStone)

        assertFalse(blocks.restore(position, ::restore))
        assertEquals(GRASS, stateAt(position))
    }

    @Test
    fun `tracks positions per block`() {
        val blocks = PlacedBlocks()
        blocks.place(ParkourVector(1.2, 64.0, 1.7), ::placeStone)

        assertTrue(blocks.restore(ParkourVector(1.9, 64.5, 1.1), ::restore))
        assertEquals(AIR, stateAt(ParkourVector(1, 64, 1)))
    }

    @Test
    fun `restores every placed block on stop`() {
        val blocks = PlacedBlocks()
        val positions = listOf(ParkourVector(0, 64, 0), ParkourVector(3, 64, 0), ParkourVector(6, 65, 0))
        positions.forEach { blocks.place(it, ::placeStone) }

        assertEquals(3, blocks.restoreAll(::restore))
        assertEquals(0, blocks.size)
        positions.forEach { assertEquals(AIR, stateAt(it)) }
    }

    @Test
    fun `places nothing once closed`() {
        val blocks = PlacedBlocks()
        val first = ParkourVector(0, 64, 0)
        blocks.place(first, ::placeStone)

        assertEquals(1, blocks.close(::restore))
        assertTrue(blocks.isClosed)
        assertEquals(AIR, stateAt(first))

        // A step queued before the run ended must not leave an untracked block behind.
        val late = ParkourVector(3, 64, 0)
        assertFalse(blocks.place(late) { error("must not be placed") })
        assertEquals(AIR, stateAt(late))
        assertEquals(0, blocks.size)
    }

    @Test
    fun `a place racing a close is either restored or refused`() {
        repeat(200) {
            world.clear()
            val blocks = PlacedBlocks()
            val position = ParkourVector(it, 64, 0)
            val placer = Thread { blocks.place(position) { block -> synchronized(world) { placeStone(block) } } }
            placer.start()
            blocks.close { block, previous -> synchronized(world) { restore(block, previous) } }
            placer.join()

            assertEquals(AIR, synchronized(world) { stateAt(position) })
            assertEquals(0, blocks.size)
        }
    }

    private companion object {
        const val AIR = "minecraft:air"
        const val CAVE_AIR = "minecraft:cave_air"
        const val STONE = "minecraft:stone"
        const val GRASS = "minecraft:grass_block[snowy=false]"
    }
}
