package dev.slne.surf.lobby.microservice.parkour.db.table

import dev.slne.surf.database.columns.nativeUuid
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.dao.id.LongIdTable
import dev.slne.surf.lobby.microservice.LobbySchemas

/**
 * The last known name and skin of every parkour player. Kept exactly as surf-parkour created it.
 */
object ParkourTexturesTable : LongIdTable("${LobbySchemas.parkour}.parkour_textures") {
    val playerUuid = nativeUuid("player_uuid").uniqueIndex()
    val playerName = varchar("player_name", 16)
    val texture = text("texture")
}
