package dev.slne.surf.lobby.api.parkour.model

import java.util.*

/**
 * The stats of every parkour run [playerUuid] has finished, on any parkour and lobby server.
 *
 * @property totalRuns how many runs the player has finished (always at least one)
 * @property totalJumps the jumps of all those runs together
 * @property highscore the most jumps the player made in a single run
 * @property averageTimeMillis how long a run of the player lasted on average
 */
data class ParkourStats(
    val playerUuid: UUID,
    val totalRuns: Int,
    val totalJumps: Int,
    val highscore: Int,
    val averageTimeMillis: Long,
) {
    /** The jumps the player made per run on average, rounded down. */
    val averageJumps: Int
        get() = if (totalRuns <= 0) 0 else totalJumps / totalRuns
}
