package dev.slne.surf.lobby.core.client.parkour.model

import dev.slne.surf.api.core.util.random
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourLocation
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourRegion
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourVector
import dev.slne.surf.lobby.core.client.parkour.model.geometry.blockColumn
import dev.slne.surf.lobby.core.client.parkour.model.geometry.calcRotation
import dev.slne.surf.lobby.core.client.parkour.model.jump.JumpType
import dev.slne.surf.lobby.core.client.parkour.platform.ParkourPlatform
import it.unimi.dsi.fastutil.longs.LongOpenHashSet
import it.unimi.dsi.fastutil.longs.LongSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.format.NamedTextColor
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The three blocks one player currently runs on, and how they move ahead.
 *
 * Blocks are only placed where the world is air; every placed block is put back to the state it
 * replaced once the run moves past it or ends.
 */
class ParkourGenerator(
    val associatedPlayer: UUID,
    private val parkour: Parkour,
    private val material: Key
) {
    /**
     * The block the player came from, the one they are heading for and the one after it, or `null`
     * while nothing has been built for them yet.
     */
    @Volatile
    var blockLocations: Triple<ParkourVector, ParkourVector, ParkourVector>? = null

    /**
     * Whether the player has already reached their target block and the next one is on its way.
     */
    private val advanced = AtomicBoolean(false)

    private val boundingBox: ParkourRegion = parkour.boundingBox
    private val world = parkour.world
    private val placedBlocks = PlacedBlocks()

    /** When the run started, in epoch milliseconds. */
    @Volatile
    var startTime: Long = System.currentTimeMillis()
        private set

    /** The jumps the player has made in this run. */
    @Volatile
    var currentIndex = 0
        private set

    private val isGenerating = AtomicBoolean(false)

    /** Guards [generate] against [stop]: a step either completes before the stop or does nothing. */
    private val stateLock = Any()

    /** Set by [stop]; afterwards [generate] does nothing. */
    @Volatile
    private var stopped = false

    /**
     * Claims the landing on the current target block, returning whether this call is the one that
     * may advance the run.
     */
    fun tryAdvance() = advanced.compareAndSet(false, true)

    /**
     * Builds the first three blocks and puts the player onto the first one. Returns `false` if the
     * player is not online or no free spot was found in the parkour's area.
     */
    suspend fun start(): Boolean {
        ParkourPlatform.audience(associatedPlayer) ?: return false
        startTime = System.currentTimeMillis()

        if (!generateInitial()) return false
        ParkourPlatform.resetVelocity(associatedPlayer)

        val blocks = blockLocations ?: return false
        val rotation = calcRotation(blocks.first, blocks.second)
        val toTeleport = blocks.first.let {
            ParkourVector(it.blockX, it.blockY + 1, it.blockZ)
        }.toBlockCenter()

        ParkourPlatform.teleport(
            associatedPlayer,
            toTeleport.toLocation(world, rotation.first, rotation.second)
        )

        return true
    }

    /**
     * Removes the highlight and puts back every block this run placed. Afterwards the generator is
     * dead: [generate] (e.g. queued by a landing just before the run ended) and the initial build
     * place nothing, so no block can stay behind untracked.
     */
    fun stop() {
        synchronized(stateLock) {
            stopped = true
            val blocks = blockLocations
            blockLocations = null

            if (blocks != null && ParkourPlatform.audience(associatedPlayer) != null) {
                ParkourPlatform.clearHighlight(associatedPlayer, blocks.second.location)
            }

            placedBlocks.close { block, previous ->
                ParkourPlatform.restoreBlock(block.location, previous)
            }
        }
    }

    private suspend fun generateInitial(): Boolean {
        val yaw = ParkourPlatform.yaw(associatedPlayer) ?: return false

        val occupiedColumns = collectOccupiedColumns()

        val firstBlock = findInitialBlock() ?: return false
        val secondBlock = JUMP_TYPES.random().randomJump()
            .generate(firstBlock, firstBlock, yaw, boundingBox, occupiedColumns, ::isBlocked)

        val thirdBlock = JUMP_TYPES.random().randomJump()
            .generate(secondBlock, firstBlock, yaw, boundingBox, occupiedColumns, ::isBlocked)

        synchronized(stateLock) {
            // Stopped while the spot was searched: nothing may be placed any more.
            if (stopped) return false

            place(firstBlock)
            place(secondBlock)
            place(thirdBlock)

            blockLocations = Triple(firstBlock, secondBlock, thirdBlock)
            ParkourPlatform.highlightBlock(associatedPlayer, secondBlock.location, COLOR)
        }
        return true
    }

    /**
     * Counts the landing on the target block and builds the next block. Does nothing once the run
     * was [stop]ped.
     */
    fun generate() {
        if (!isGenerating.compareAndSet(false, true)) {
            return
        }

        try {
            synchronized(stateLock) {
                if (stopped) return
                step()
            }
        } finally {
            isGenerating.set(false)
        }
    }

    /** One step of [generate]; runs under the state lock of a running generator. */
    private fun step() {
        val yaw = ParkourPlatform.yaw(associatedPlayer) ?: return
        val blocks = blockLocations ?: return

        currentIndex++

        val occupiedColumns = collectOccupiedColumns()
        val newNext = JUMP_TYPES.random().randomJump().generate(
            blocks.third,
            blocks.second,
            yaw,
            boundingBox,
            occupiedColumns,
            ::isBlocked
        )

        remove(blocks.first)
        place(newNext)

        ParkourPlatform.clearHighlight(associatedPlayer, blocks.second.location)
        ParkourPlatform.highlightBlock(associatedPlayer, blocks.third.location, COLOR)

        blockLocations = Triple(blocks.second, blocks.third, newNext)
        advanced.set(false)
    }

    private suspend fun findInitialBlock(): ParkourVector? = withContext(Dispatchers.IO) {
        val midX = (boundingBox.minX + boundingBox.maxX) / 2
        val midY = (boundingBox.minY + boundingBox.maxY) / 2
        val midZ = (boundingBox.minZ + boundingBox.maxZ) / 2

        val halfX = ((boundingBox.maxX - boundingBox.minX) * 0.5).toInt()
        val halfY = ((boundingBox.maxY - boundingBox.minY) * 0.5).toInt()
        val halfZ = ((boundingBox.maxZ - boundingBox.minZ) * 0.5).toInt()

        repeat(INITIAL_BLOCK_ATTEMPTS) {
            val x = (midX + random.nextInt(-halfX, halfX + 1)).coerceIn(boundingBox.minX, boundingBox.maxX)
            val y = (midY + random.nextInt(-halfY, halfY + 1)).coerceIn(boundingBox.minY, boundingBox.maxY)
            val z = (midZ + random.nextInt(-halfZ, halfZ + 1)).coerceIn(boundingBox.minZ, boundingBox.maxZ)

            val block = ParkourVector(x, y, z).toBlockVector()

            if (!isBlocked(block)) {
                return@withContext block
            }
        }

        null
    }

    /** Whether the world leaves no room for a parkour block at [vector]. */
    private fun isBlocked(vector: ParkourVector) =
        !ParkourPlatform.isFree(vector.toBlockVector().location, FREE_SPACE_ABOVE)

    private fun place(vector: ParkourVector) {
        placedBlocks.place(vector) { block -> ParkourPlatform.placeBlock(block.location, material) }
    }

    private fun remove(vector: ParkourVector) {
        placedBlocks.restore(vector) { block, previous ->
            ParkourPlatform.restoreBlock(block.location, previous)
        }
    }

    private val ParkourVector.location: ParkourLocation get() = toLocation(world)

    /**
     * The columns the blocks of every other running player in this parkour occupy.
     */
    private fun collectOccupiedColumns(): LongSet {
        val generators = parkour.generators
        val columns = LongOpenHashSet(generators.size * 3)

        for (generator in generators.values) {
            if (generator.associatedPlayer == associatedPlayer) {
                continue
            }

            val blocks = generator.blockLocations ?: continue

            columns.add(blocks.first.blockColumn)
            columns.add(blocks.second.blockColumn)
            columns.add(blocks.third.blockColumn)
        }

        return columns
    }

    fun isRunning() = blockLocations != null

    companion object {
        /**
         * How many blocks above a spot have to be free for a player to stand on it.
         */
        private const val FREE_SPACE_ABOVE = 2

        /** How many random spots are tried for the first block before giving up. */
        private const val INITIAL_BLOCK_ATTEMPTS = 100

        private val COLOR = NamedTextColor.WHITE

        /**
         * The kinds of step a parkour is built from.
         */
        private val JUMP_TYPES: List<JumpType> = listOf(
            JumpType(2..3, 3..3, -1..1),
            JumpType(2..3, -3..-3, -1..1)
        )
    }
}
