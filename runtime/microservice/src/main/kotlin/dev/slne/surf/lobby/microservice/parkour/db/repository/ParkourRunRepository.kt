package dev.slne.surf.lobby.microservice.parkour.db.repository

import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.ResultRow
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.avg
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.count
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.eq
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.max
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.sum
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.Query
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.insert
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.select
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.transactions.suspendTransaction
import dev.slne.surf.lobby.core.common.parkour.rpc.ParkourRunDto
import dev.slne.surf.lobby.core.common.parkour.rpc.ParkourStatsDto
import dev.slne.surf.lobby.core.common.parkour.rpc.SavedParkourRunDto
import dev.slne.surf.lobby.microservice.parkour.db.table.ParkourRunsTable
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import java.util.*

/**
 * The runs in `parkour_runs`. Stats are aggregated per player in SQL
 * (`count`, `sum`, `max` and `avg` grouped by `player_uuid`).
 */
object ParkourRunRepository {
    private val totalRuns = ParkourRunsTable.id.count()
    private val totalJumps = ParkourRunsTable.runJumps.sum()
    private val highscore = ParkourRunsTable.runJumps.max()
    private val averageTime = ParkourRunsTable.runTime.avg()

    private fun statsQuery(): Query = ParkourRunsTable
        .select(ParkourRunsTable.playerUuid, totalRuns, totalJumps, highscore, averageTime)
        .groupBy(ParkourRunsTable.playerUuid)

    private fun ResultRow.toStats() = ParkourStatsDto(
        playerUuid = this[ParkourRunsTable.playerUuid],
        totalRuns = this[totalRuns].toInt(),
        totalJumps = this[totalJumps] ?: 0,
        highscore = this[highscore] ?: 0,
        averageTimeMillis = this[averageTime]?.toLong() ?: 0L,
    )

    suspend fun findAllStats(): List<ParkourStatsDto> = suspendTransaction {
        statsQuery().map { it.toStats() }.toList()
    }

    suspend fun findStats(playerUuid: UUID): ParkourStatsDto? = suspendTransaction {
        statsQuery()
            .where(ParkourRunsTable.playerUuid eq playerUuid)
            .map { it.toStats() }
            .firstOrNull()
    }

    /**
     * Inserts [run] and reads the stats of its player before and after, in one transaction.
     */
    suspend fun saveRun(run: ParkourRunDto): SavedParkourRunDto = suspendTransaction {
        val previous = findStats(run.playerUuid)

        ParkourRunsTable.insert {
            it[parkourUuid] = run.parkourUuid
            it[playerUuid] = run.playerUuid
            it[runJumps] = run.jumps
            it[runTime] = run.timeMillis
        }

        val current = checkNotNull(findStats(run.playerUuid)) { "The run just stored is missing" }
        SavedParkourRunDto(previous, current)
    }
}
