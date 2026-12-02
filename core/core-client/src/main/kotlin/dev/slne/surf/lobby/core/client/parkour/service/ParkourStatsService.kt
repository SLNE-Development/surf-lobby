package dev.slne.surf.lobby.core.client.parkour.service

import dev.slne.surf.lobby.api.parkour.model.ParkourStats
import dev.slne.surf.lobby.core.client.parkour.rpc.parkourRpcService
import dev.slne.surf.lobby.core.common.parkour.rpc.ParkourStatsDto
import java.util.*
import java.util.concurrent.ConcurrentHashMap

/**
 * The local cache of the parkour stats of every player, filled from the microservice at startup,
 * when a player joins and after every run (always with the stats the microservice aggregated).
 */
object ParkourStatsService {
    private val stats = ConcurrentHashMap<UUID, ParkourStats>()

    /** Every cached player's stats. */
    val all: Collection<ParkourStats> get() = stats.values

    /** The cached stats of [playerUuid], or `null` if none are cached. */
    fun cached(playerUuid: UUID): ParkourStats? = stats[playerUuid]

    /** Caches [dto] as the current stats of its player. */
    fun update(dto: ParkourStatsDto) {
        stats[dto.playerUuid] = dto.toStats()
    }

    /** Loads the stats of every player; returns how many there are. */
    suspend fun loadAll(): Int {
        val loaded = parkourRpcService.findAllStats()
        loaded.forEach(::update)
        return loaded.size
    }

    /** Loads and caches the stats of [playerUuid]. */
    suspend fun load(playerUuid: UUID): ParkourStats? {
        val loaded = parkourRpcService.findStats(playerUuid) ?: return null
        update(loaded)
        return cached(playerUuid)
    }

    /** The cached stats of [playerUuid], or the stats loaded from the microservice. */
    suspend fun stats(playerUuid: UUID): ParkourStats? = cached(playerUuid) ?: load(playerUuid)
}

fun ParkourStatsDto.toStats() = ParkourStats(
    playerUuid = playerUuid,
    totalRuns = totalRuns,
    totalJumps = totalJumps,
    highscore = highscore,
    averageTimeMillis = averageTimeMillis,
)
