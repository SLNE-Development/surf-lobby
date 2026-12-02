package dev.slne.surf.lobby.core.client.parkour.service

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.lobby.api.parkour.event.ParkourRunFinishedEvent
import dev.slne.surf.lobby.api.parkour.model.ParkourInfo
import dev.slne.surf.lobby.api.parkour.result.ParkourStartResult
import dev.slne.surf.lobby.core.client.command.runServiceAction
import dev.slne.surf.lobby.core.client.parkour.config.ParkourConfig
import dev.slne.surf.lobby.core.client.parkour.config.ParkourConfigManager
import dev.slne.surf.lobby.core.client.parkour.message.ParkourMessages
import dev.slne.surf.lobby.core.client.parkour.model.Parkour
import dev.slne.surf.lobby.core.client.parkour.model.ParkourReservations
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourLocation
import dev.slne.surf.lobby.core.client.parkour.model.geometry.ParkourRegion
import dev.slne.surf.lobby.core.client.parkour.model.isNewHighscore
import dev.slne.surf.lobby.core.client.parkour.platform.ParkourPlatform
import dev.slne.surf.lobby.core.client.parkour.rpc.parkourRpcService
import dev.slne.surf.lobby.core.common.parkour.rpc.ParkourRunDto
import dev.slne.surf.lobby.core.common.parkour.rpc.SavedParkourRunDto
import kotlinx.coroutines.CancellationException
import net.kyori.adventure.audience.Audience
import java.util.*

private val log = logger()

/**
 * The parkours of this server and the runs on them.
 */
object ParkourService {
    private val writeLock = Any()

    /**
     * The parkours this server knows, as an immutable snapshot.
     */
    @Volatile
    var parkours: List<Parkour> = emptyList()
        private set

    /** Which parkour every running or starting player is claimed by. */
    private val reservations = ParkourReservations<Parkour>()

    /**
     * Builds the parkours from the config. Entries that cannot be read (unknown world, malformed
     * fields) are skipped with a warning. Returns how many parkours were loaded.
     */
    fun loadParkours(): Int {
        val loaded = ParkourConfigManager.config.parkours.mapNotNull { entry ->
            try {
                entry.toParkour()
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Skipping parkour '%s'", entry.identifier)
                null
            }
        }

        synchronized(writeLock) {
            parkours = loaded
        }

        log.atInfo().log("Loaded %d parkours", loaded.size)
        return loaded.size
    }

    /**
     * Reads `parkours.yml` again and replaces the parkours with the ones it describes. Every
     * running player is taken out of their parkour first (counted as a fall), so no blocks stay
     * behind. If the file cannot be read, nothing changes and the failure is thrown.
     */
    fun reload(): Int {
        ParkourConfigManager.reload()
        endAllRuns()
        return loadParkours()
    }

    /**
     * Ends every running parkour run, counting it as a fall. Runs that are still starting are
     * cancelled; their start removes what it built.
     */
    fun endAllRuns() {
        for (parkour in parkours) {
            for (player in parkour.players.toList()) {
                triggerFailure(player)
            }
        }

        reservations.clear()
    }

    /**
     * Takes every running player out of their parkour and removes their blocks right away, without
     * storing the runs (server shutdown).
     */
    fun abortAllRuns() {
        for (parkour in parkours) {
            for (player in parkour.players.toList()) {
                if (parkour.preExit(player)) {
                    parkour.exit(player, reservations)
                }
            }
        }

        reservations.clear()
    }

    /** Creates a parkour, starts offering it right away and writes it to `parkours.yml`. */
    fun createParkour(
        identifier: String,
        displayName: String,
        boundingBox: ParkourRegion,
        world: String,
        respawnLocation: ParkourLocation
    ): Parkour {
        val parkour = Parkour(
            uuid = UUID.randomUUID(),
            identifier = identifier,
            displayName = displayName,
            boundingBox = boundingBox,
            world = world,
            respawnLocation = respawnLocation
        )

        synchronized(writeLock) {
            parkours = parkours + parkour
        }

        ParkourConfigManager.addParkour(ParkourConfig.ConfigParkour.of(parkour))
        return parkour
    }

    /** Starts [parkour] for the player identified by [playerUuid]. */
    suspend fun start(playerUuid: UUID, parkour: Parkour): ParkourStartResult =
        parkour.start(playerUuid, reservations)

    /**
     * Ends the run of the player identified by [playerUuid] as a fall: takes them back to the
     * respawn, removes their blocks, stores the run and tells them about a new highscore.
     */
    fun triggerFailure(playerUuid: UUID) {
        val parkour = getParkourByPlayer(playerUuid) ?: run {
            // Still starting: cancelling the claim makes the start remove what it built.
            if (reservations.holder(playerUuid)?.let { playerUuid !in it.waitPlease } == true) {
                reservations.cancel(playerUuid)
            }
            return
        }
        val generator = parkour.getGenerator(playerUuid)
        val audience = ParkourPlatform.audience(playerUuid)
        val playerName = ParkourPlatform.playerName(playerUuid)
        val skinTexture = ParkourPlatform.skinTexture(playerUuid)

        if (!parkour.preExit(playerUuid)) {
            return
        }

        audience?.sendMessage(ParkourMessages.fell())
        audience?.let { ParkourSounds.playFailure(it) }

        val run = generator?.let {
            ParkourRunDto(parkour.uuid, playerUuid, it.currentIndex, System.currentTimeMillis() - it.startTime)
        }
        val info = parkour.toInfo()

        ParkourPlatform.launch {
            try {
                parkour.exit(playerUuid, reservations)
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to remove the parkour blocks of %s", playerUuid)
            }

            if (run != null) {
                finishRun(info, run, audience)
            }

            if (playerName != null) {
                try {
                    ParkourTextureService.save(playerUuid, playerName, skinTexture)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    log.atWarning().withCause(e).log("Failed to store the parkour texture of %s", playerUuid)
                }
            }
        }
    }

    /**
     * Stores [run], refreshes the cached stats of its player from the microservice's answer, tells
     * [audience] about a new highscore and fires [ParkourRunFinishedEvent].
     */
    private suspend fun finishRun(parkour: ParkourInfo, run: ParkourRunDto, audience: Audience?) {
        val cachedHighscore = ParkourStatsService.cached(run.playerUuid)?.highscore
        var saved: SavedParkourRunDto? = null

        try {
            runServiceAction(audience ?: Audience.empty(), timeout = null) {
                saved = parkourRpcService.saveRun(run)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log.atWarning().withCause(e).log("Failed to store the parkour run of %s", run.playerUuid)
        }

        val result = saved
        result?.let { ParkourStatsService.update(it.current) }

        val storedHighscore = if (result != null) result.previous?.highscore else cachedHighscore
        val newHighscore = isNewHighscore(storedHighscore, run.jumps)

        if (newHighscore) {
            audience?.sendMessage(ParkourMessages.newHighscore(run.jumps))
        }

        try {
            ParkourRunFinishedEvent(
                playerUuid = run.playerUuid,
                parkour = parkour,
                jumps = run.jumps,
                timeMillis = run.timeMillis,
                newHighscore = newHighscore,
                saved = result != null,
            ).call()
        } catch (e: Exception) {
            log.atWarning().withCause(e).log("A listener of ParkourRunFinishedEvent failed")
        }
    }

    /**
     * Counts the landing of the player identified by [playerUuid] on their target block.
     */
    fun triggerSuccess(playerUuid: UUID) {
        val parkour = getParkourByPlayer(playerUuid) ?: return
        val generator = parkour.getGenerator(playerUuid) ?: return

        if (!generator.tryAdvance()) {
            return
        }

        ParkourPlatform.launch {
            ParkourPlatform.audience(playerUuid)?.let { ParkourSounds.playSuccess(it) }
            generator.generate()
        }
    }

    fun isInParkour(playerUuid: UUID) = parkours.any { playerUuid in it.players }

    fun getParkourByPlayer(playerUuid: UUID) = parkours.find { playerUuid in it.players }

    fun getParkour(identifier: String) = parkours.find { it.identifier == identifier }

    fun getParkour(parkourUuid: UUID) = parkours.find { it.uuid == parkourUuid }

    fun exists(identifier: String) = parkours.any { it.identifier == identifier }
}
