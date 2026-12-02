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

    /**
     * Set by [close] when the parkours are reloaded or the server stops: this object is no longer
     * offered, so no run may start on it any more.
     */
    @Volatile
    var closed: Boolean = false
        private set

    /** Stops new runs on this parkour ([start] answers [ParkourStartResult.UnknownParkour]). */
    fun close() {
        closed = true
    }

    /** This parkour as the API shows it. */
    fun toInfo() = ParkourInfo(uuid, identifier, displayName, world, players.size)

    /**
     * Starts a run for [player]: builds their first blocks and puts them onto the first one.
     *
     * The player is claimed in [reservations] (shared by all parkours) before anything suspends and
     * stays claimed until [exit]. If the claim was cancelled or the player left while the blocks
     * were being built, the blocks are removed again and the start fails.
     */
    suspend fun start(player: UUID, reservations: ParkourReservations<Parkour>): ParkourStartResult {
        if (closed) {
            return ParkourStartResult.UnknownParkour
        }

        if (player in waitPlease) {
            return ParkourStartResult.StillResetting
        }

        reservations.reserve(player, this)?.let { holder ->
            return if (player in holder.waitPlease) {
                ParkourStartResult.StillResetting
            } else {
                ParkourStartResult.AlreadyInParkour(holder.toInfo())
            }
        }

        var running = false

        try {
            if (ParkourPlatform.audience(player) == null) {
                return ParkourStartResult.PlayerNotOnline
            }

            val generator = ParkourGenerator(player, this, randomBlockMaterial())
            if (generators.putIfAbsent(player, generator) != null) {
                return ParkourStartResult.AlreadyInParkour(toInfo())
            }

            var started = false
            try {
                started = generator.start()

                // The player may have quit (or the parkours were reloaded) while the blocks were built.
                if (started && (!reservations.isHeldBy(player, this) || ParkourPlatform.audience(player) == null)) {
                    started = false
                    return ParkourStartResult.PlayerNotOnline
                }
            } finally {
                if (!started) {
                    generators.remove(player, generator)
                    generator.stop()
                }
            }

            if (!started) {
                return ParkourStartResult.NoFreeSpot
            }

            players.add(player)

            // Closed while the blocks were built: whoever ends the runs of this parkour either saw
            // the player above or the player sees the flag here, so the run never outlives it.
            if (closed) {
                players.remove(player)
                generators.remove(player, generator)
                generator.stop()
                return ParkourStartResult.UnknownParkour
            }

            running = true
            return ParkourStartResult.Started(toInfo())
        } finally {
            if (!running) {
                reservations.release(player, this)
            }
        }
    }

    fun getGenerator(player: UUID) = generators[player]

    fun getCurrentIndex(player: UUID) = getGenerator(player)?.currentIndex ?: 0

    /**
     * Removes the blocks of [player]'s run and releases their claim in [reservations]. [player] may
     * start again afterwards, even if removing the blocks failed.
     */
    fun exit(player: UUID, reservations: ParkourReservations<Parkour>) {
        try {
            val generator = generators[player] ?: return

            try {
                generator.stop()
            } finally {
                generators.remove(player, generator)
            }
        } finally {
            waitPlease.remove(player)
            reservations.release(player, this)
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
