package dev.slne.surf.lobby.core.client.parkour.model

import dev.slne.surf.api.core.generated.BlockTypeKeys
import dev.slne.surf.lobby.api.parkour.model.ParkourInfo
import dev.slne.surf.lobby.api.parkour.result.ParkourStartResult
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourLocation
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourRegion
import dev.slne.surf.lobby.core.client.parkour.platform.ParkourPlatform
import net.kyori.adventure.key.Key
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap

/**
 * One parkour of the lobby: the area its blocks are generated in and everyone running it.
 */
class Parkour(
    val uuid: UUID,
    val identifier: String,
    val displayName: String,
    val boundingBox: ParkourRegion,
    val world: String,
    val respawnLocation: ParkourLocation
) {
    /**
     * The generator of everyone this parkour has built blocks for, keyed by player.
     */
    val generators: ConcurrentMap<UUID, ParkourGenerator> = ConcurrentHashMap()

    /**
     * Everyone currently counted as running this parkour.
     */
    val players: MutableSet<UUID> = ConcurrentHashMap.newKeySet()

    /**
     * Everyone who just left this parkour and may not re-enter until their blocks are cleared.
     */
    val waitPlease: MutableSet<UUID> = ConcurrentHashMap.newKeySet()

    /** This parkour as the API shows it. */
    fun toInfo() = ParkourInfo(uuid, identifier, displayName, world, players.size)

    /**
     * Starts a run for [player]: builds their first blocks and puts them onto the first one.
     *
     * [isInAnyParkour] tells whether the player already runs a parkour (this or another one).
     */
    suspend fun start(player: UUID, isInAnyParkour: (UUID) -> ParkourInfo?): ParkourStartResult {
        isInAnyParkour(player)?.let { return ParkourStartResult.AlreadyInParkour(it) }

        if (player in waitPlease) {
            return ParkourStartResult.StillResetting
        }

        if (ParkourPlatform.audience(player) == null) {
            return ParkourStartResult.PlayerNotOnline
        }

        val generator = ParkourGenerator(player, this, randomBlockMaterial())
        if (generators.putIfAbsent(player, generator) != null) {
            return ParkourStartResult.AlreadyInParkour(toInfo())
        }

        var running = false

        try {
            running = generator.start()
        } finally {
            if (!running) {
                generators.remove(player, generator)
                generator.stop()
            }
        }

        if (!running) {
            return ParkourStartResult.NoFreeSpot
        }

        players.add(player)
        return ParkourStartResult.Started(toInfo())
    }

    fun getGenerator(player: UUID) = generators[player]

    fun getCurrentIndex(player: UUID) = getGenerator(player)?.currentIndex ?: 0

    /**
     * Removes the blocks of [player]'s run. [player] may start again afterwards, even if removing
     * the blocks failed.
     */
    fun exit(player: UUID) {
        try {
            val generator = generators[player] ?: return

            try {
                generator.stop()
            } finally {
                generators.remove(player, generator)
            }
        } finally {
            waitPlease.remove(player)
        }
    }

    /**
     * Takes the player identified by [playerUuid] out of this parkour and back to its respawn.
     * Returns `false` if they were not running it. Their blocks stay until [exit].
     */
    fun preExit(playerUuid: UUID): Boolean {
        if (!players.remove(playerUuid)) {
            return false
        }

        waitPlease.add(playerUuid)

        ParkourPlatform.teleport(playerUuid, respawnLocation)

        return true
    }

    companion object {
        /** The blocks a run is built from; every run picks one of them at random. */
        val BLOCK_MATERIALS: List<Key> = listOf(
            BlockTypeKeys.RED_CONCRETE,
            BlockTypeKeys.BLUE_CONCRETE,
            BlockTypeKeys.GREEN_CONCRETE,
            BlockTypeKeys.YELLOW_CONCRETE,
            BlockTypeKeys.ORANGE_CONCRETE,
            BlockTypeKeys.PURPLE_CONCRETE,
            BlockTypeKeys.CYAN_CONCRETE,
            BlockTypeKeys.MAGENTA_CONCRETE
        )

        /** A random block of [BLOCK_MATERIALS]; the same for every player. */
        fun randomBlockMaterial(): Key = BLOCK_MATERIALS.random()
    }
}
