package dev.slne.surf.lobby.microservice.parkour.db.table

import dev.slne.surf.database.columns.nativeUuid
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.dao.id.LongIdTable
import dev.slne.surf.lobby.microservice.LobbySchemas

/**
 * Every finished parkour run. Kept exactly as surf-parkour created it (names, columns, defaults),
 * so the existing rows keep working.
 */
object ParkourRunsTable : LongIdTable("${LobbySchemas.parkour}.parkour_runs") {
    val parkourUuid = nativeUuid("parkour_uuid")
    val playerUuid = nativeUuid("player_uuid").index()

    val runJumps = integer("run_jumps").default(0)
    val runTime = long("run_time").default(0L)
}
