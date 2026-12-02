package dev.slne.surf.lobby.core.client.parkour.service

import dev.slne.surf.api.core.util.logger
import dev.slne.surf.lobby.core.client.parkour.menu.ParkourLeaderboardPreferences
import dev.slne.surf.lobby.core.client.parkour.platform.ParkourPlatform
import kotlinx.coroutines.CancellationException
import java.util.*

private val log = logger()

/**
 * Keeps a player's parkour state in step with them joining and leaving the server.
 */
object ParkourConnectionService {

    /**
     * Caches the stats of the player identified by [playerUuid], so menus can show them without
     * waiting for a round trip.
     */
    fun onJoin(playerUuid: UUID) {
        ParkourPlatform.launch {
            try {
                ParkourStatsService.load(playerUuid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.atWarning().withCause(e).log("Failed to load the parkour stats of %s", playerUuid)
            }
        }
    }

    /**
     * Ends the run of the player identified by [playerUuid], counting it as a fall, and forgets the
     * leaderboard view they left behind.
     */
    fun onQuit(playerUuid: UUID) {
        ParkourLeaderboardPreferences.forget(playerUuid)
        ParkourService.triggerFailure(playerUuid)
    }
}
