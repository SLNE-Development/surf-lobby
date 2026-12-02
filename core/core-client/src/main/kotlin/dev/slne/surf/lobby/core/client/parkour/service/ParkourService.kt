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
     * Reads `parkours.yml` again and replaces the parkours with the ones it describes. New runs
     * only start on the new parkours from then on; every run on an old parkour is ended (counted
     * as a fall) and its blocks are removed before this returns, so a player can never start a new
     * run while blocks of their old one still exist. If the file cannot be read, nothing changes
     * and the failure is thrown.
     */
    fun reload(): Int {
        ParkourConfigManager.reload()
        val previous = parkours
        val loaded = loadParkours()
        endRuns(previous, storeRuns = true)
        return loaded
    }

    /**
     * Ends every running parkour run, counting it as a fall, and removes the blocks before it
     * returns. The parkours are closed: no run starts on them any more; runs that are still
     * starting are cancelled and remove what they built.
     */
    fun endAllRuns() {
        endRuns(parkours, storeRuns = true)
    }

    /**
     * Takes every running player out of their parkour and removes their blocks right away, without
     * storing the runs (server shutdown).
     */
    fun abortAllRuns() {
        endRuns(parkours, storeRuns = false)
    }

    /**
     * Closes [ended], takes every running player out and removes their blocks synchronously (on
     * the calling thread), then drops the claims of runs still starting there. With [storeRuns]
     * the runs are stored and announced in the background afterwards, like a fall.
     */
    private fun endRuns(ended: List<Parkour>, storeRuns: Boolean) {
        for (parkour in ended) {
            parkour.close()
            for (player in parkour.players.toList()) {
                if (storeRuns) {
                    fail(parkour, player, removeBlocksNow = true)
                } else if (parkour.preExit(player)) {
                    removeBlocks(parkour, player)
                }
            }
            reservations.releaseAll(parkour)
        }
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
        fail(parkour, playerUuid, removeBlocksNow = false)
    }

    /**
     * Ends the run of [playerUuid] on [parkour] as a fall. The blocks are removed right here with
     * [removeBlocksNow] (reload: before anything else happens), otherwise in the background.
     */
    private fun fail(parkour: Parkour, playerUuid: UUID, removeBlocksNow: Boolean) {
        val generator = parkour.getGenerator(playerUuid)
        val audience = ParkourPlatform.audience(playerUuid)
        val playerName = ParkourPlatform.playerName(playerUuid)
        val skinTexture = ParkourPlatform.skinTexture(playerUuid)

        if (!parkour.preExit(playerUuid)) {
            return
        }

        audience?.let { it.sendMessage(ParkourMessages.fell(it)) }
        audience?.let { ParkourSounds.playFailure(it) }

        val run = generator?.let {
            ParkourRunDto(parkour.uuid, playerUuid, it.currentIndex, System.currentTimeMillis() - it.startTime)
        }
        val info = parkour.toInfo()

        if (removeBlocksNow) {
            removeBlocks(parkour, playerUuid)
        }

        ParkourPlatform.launch {
            if (!removeBlocksNow) {
                removeBlocks(parkour, playerUuid)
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

    /** Removes the blocks of [playerUuid] on [parkour] and releases their claim; failures are logged. */
    private fun removeBlocks(parkour: Parkour, playerUuid: UUID) {
        try {
            parkour.exit(playerUuid, reservations)
        } catch (e: Exception) {
            log.atWarning().withCause(e).log("Failed to remove the parkour blocks of %s", playerUuid)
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
            audience?.let { it.sendMessage(ParkourMessages.newHighscore(it, run.jumps)) }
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
