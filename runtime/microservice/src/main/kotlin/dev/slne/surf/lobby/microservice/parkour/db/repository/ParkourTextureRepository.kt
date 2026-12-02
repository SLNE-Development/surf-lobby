package dev.slne.surf.lobby.microservice.parkour.db.repository

import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.core.inList
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.selectAll
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.transactions.suspendTransaction
import dev.slne.surf.database.libs.org.jetbrains.exposed.v1.r2dbc.upsert
import dev.slne.surf.lobby.core.common.parkour.rpc.ParkourTextureDto
import dev.slne.surf.lobby.microservice.parkour.db.table.ParkourTexturesTable
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import java.util.*

/** The names and skins in `parkour_textures`. */
object ParkourTextureRepository {
    /** Large lookups are split so a single statement never carries too many parameters. */
    private const val CHUNK_SIZE = 1_000

    suspend fun findTextures(playerUuids: List<UUID>): List<ParkourTextureDto> {
        if (playerUuids.isEmpty()) return emptyList()

        return suspendTransaction {
            playerUuids.distinct().chunked(CHUNK_SIZE).flatMap { chunk ->
                ParkourTexturesTable.selectAll()
                    .where(ParkourTexturesTable.playerUuid inList chunk)
                    .map {
                        ParkourTextureDto(
                            playerUuid = it[ParkourTexturesTable.playerUuid],
                            playerName = it[ParkourTexturesTable.playerName],
                            texture = it[ParkourTexturesTable.texture],
                        )
                    }.toList()
            }
        }
    }

    suspend fun saveTexture(texture: ParkourTextureDto) {
        suspendTransaction {
            ParkourTexturesTable.upsert(ParkourTexturesTable.playerUuid) {
                it[playerUuid] = texture.playerUuid
                it[playerName] = texture.playerName.take(16)
                it[this.texture] = texture.texture
            }
        }
    }
}
